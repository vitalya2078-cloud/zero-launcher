package app.zero.launcher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.zero.launcher.agent.CommandParser
import app.zero.launcher.agent.LlmClient
import app.zero.launcher.agent.SkillExecutor
import app.zero.launcher.data.AppRepository
import app.zero.launcher.data.EventRepository
import app.zero.launcher.data.NotificationHub
import app.zero.launcher.data.Prefs
import app.zero.launcher.data.SystemMonitor
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.Command
import app.zero.launcher.model.CoreState
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.LogTag
import app.zero.launcher.model.NetworkKind
import app.zero.launcher.model.PendingConfirm
import app.zero.launcher.model.SystemStats
import app.zero.launcher.model.UpcomingEvent
import app.zero.launcher.model.needsConfirmation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/** One-off requests from the agent to the Activity (things that need an Activity). */
sealed interface UiEffect {
    data class RequestPermission(val permission: String) : UiEffect
    data class Speak(val text: String) : UiEffect
    data object OpenDrawer : UiEffect
}

class ZeroViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val appsRepo = AppRepository(app)
    private val monitor = SystemMonitor(app)
    private val events = EventRepository(app)
    private val skills = SkillExecutor(app, appsRepo, monitor)

    private val ids = AtomicLong()

    private val _log = MutableStateFlow<List<LogEntry>>(emptyList())
    val log: StateFlow<List<LogEntry>> = _log.asStateFlow()

    private val _core = MutableStateFlow(CoreState.IDLE)
    val core: StateFlow<CoreState> = _core.asStateFlow()

    private val _stats = MutableStateFlow(SystemStats())
    val stats: StateFlow<SystemStats> = _stats.asStateFlow()

    private val _event = MutableStateFlow<UpcomingEvent>(UpcomingEvent.Nothing)
    val event: StateFlow<UpcomingEvent> = _event.asStateFlow()

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val _confirm = MutableStateFlow<PendingConfirm?>(null)
    val confirm: StateFlow<PendingConfirm?> = _confirm.asStateFlow()

    private val _animMode = MutableStateFlow(prefs.animMode)
    val animMode: StateFlow<AnimMode> = _animMode.asStateFlow()

    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial.asStateFlow()

    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<UiEffect> = _effects

    val lamps = NotificationHub.lamps
    val prefsStore: Prefs get() = prefs
    val appRepository: AppRepository get() = appsRepo

    private var visibleJob: Job? = null
    private var errorJob: Job? = null
    private var lastHidden = 0L

    init { refreshApps() }

    fun refreshApps() = viewModelScope.launch { _apps.value = runCatching { appsRepo.loadApps() }.getOrDefault(emptyList()) }

    /** Called when the home screen becomes visible. Returns true when the ignition sequence should play. */
    fun onVisible(): Boolean {
        val ignite = lastHidden == 0L || System.currentTimeMillis() - lastHidden > 20_000
        visibleJob?.cancel()
        visibleJob = viewModelScope.launch {
            refresh()
            if (ignite) bootSequence()
            var tick = 0
            while (isActive) {
                delay(5_000)
                refresh()
                // A calm heartbeat line every ~30 s, only while the screen is visible and animations are on.
                if (++tick % 6 == 0 && _animMode.value == AnimMode.FULL && _core.value == CoreState.IDLE) heartbeat()
            }
        }
        return ignite
    }

    fun onHidden() {
        visibleJob?.cancel()
        visibleJob = null
        lastHidden = System.currentTimeMillis()
    }

    private suspend fun refresh() {
        val s = withContext(Dispatchers.IO) { monitor.read() }
        _stats.value = s
        _event.value = withContext(Dispatchers.IO) { events.next() }
    }

    private suspend fun bootSequence() {
        val s = _stats.value
        val lines = buildList {
            add(LogTag.OK to "reactor: зажигание")
            add(LogTag.OK to "pwr: ${s.batteryPct}%${if (s.charging) " · зарядка" else ""} · ${"%.0f".format(s.batteryTempC)}°C")
            add(LogTag.INFO to "net: ${s.network.label}")
            val l = lamps.value.sumOf { it.count }
            add(if (l > 0) LogTag.INFO to "notify: $l новых" else LogTag.OK to "notify: тихо")
            add(LogTag.OK to "skills: 12 загружено")
            add(LogTag.ZERO to "готов")
        }
        for ((tag, text) in lines) { append(tag, text); delay(260) }
    }

    private fun heartbeat() {
        val s = _stats.value
        val gb = s.ramUsedBytes / 1e9
        append(LogTag.INFO, "status: pwr ${s.batteryPct}% · mem ${"%.1f".format(gb)} GB" +
            if (s.network == NetworkKind.NONE) " · нет сети" else "")
    }

    fun append(tag: LogTag, text: String) {
        val e = LogEntry(ids.incrementAndGet(), System.currentTimeMillis(), tag, text)
        _log.value = (_log.value + e).takeLast(300)
    }

    fun clearLog() { _log.value = emptyList() }

    fun setAnimMode(mode: AnimMode) { prefs.animMode = mode; _animMode.value = mode }

    // ---- Voice ----
    fun onListeningChanged(listening: Boolean) {
        if (listening) { _core.value = CoreState.LISTENING; append(LogTag.INFO, "mic: слушаю") }
        else if (_core.value == CoreState.LISTENING) _core.value = CoreState.IDLE
    }

    fun onPartial(text: String) { _partial.value = text }

    fun onVoiceError(message: String) { _partial.value = ""; flashError(message) }

    // ---- Commands ----
    /**
     * Runs a command. Spoken commands are executed immediately (the user asked for that):
     * ZERO says out loud what it is doing instead of asking. Typed commands that call or
     * message someone still show the confirmation panel.
     */
    fun submit(text: String, fromVoice: Boolean = false) {
        _partial.value = ""
        val clean = text.trim()
        if (clean.isEmpty()) return
        append(LogTag.USER, clean)
        _core.value = CoreState.THINKING
        viewModelScope.launch {
            var cmd = CommandParser.parse(clean)
            if (cmd is Command.Unknown && prefs.llmConfigured) {
                append(LogTag.INFO, "ai: думаю…")
                cmd = runCatching { LlmClient(prefs.llmUrl, prefs.llmModel, prefs.llmKey).interpret(clean) }
                    .onFailure { append(LogTag.WARN, "ai недоступен: ${it.message?.take(50)}") }
                    .getOrDefault(cmd)
            }
            append(LogTag.INFO, "plan: ${describe(cmd)}")
            if (cmd.needsConfirmation && fromVoice) {
                val (_, detail) = withContext(Dispatchers.IO) { skills.describe(cmd) } ?: ("" to clean)
                val who = detail.lineSequence().first().substringBefore(" · ")
                speak(if (cmd is Command.Call) "Звоню: $who" else "Отправляю сообщение: $who")
                append(LogTag.INFO, "voice: выполняю без подтверждения")
                run(cmd)
            } else if (cmd.needsConfirmation) {
                val (title, detail) = withContext(Dispatchers.IO) { skills.describe(cmd) } ?: ("ПОДТВЕРДИТЕ" to clean)
                _confirm.value = PendingConfirm(title, detail, cmd)
                _core.value = CoreState.CONFIRM
                append(LogTag.WARN, "confirm: ждёт подтверждения")
                speak("Подтверди действие")
            } else run(cmd)
        }
    }

    fun confirmPending(ok: Boolean) {
        val p = _confirm.value ?: return
        _confirm.value = null
        if (ok) { append(LogTag.OK, "confirm: да"); viewModelScope.launch { run(p.command) } }
        else { append(LogTag.INFO, "confirm: отменено"); _core.value = CoreState.IDLE }
    }

    private suspend fun run(cmd: Command) {
        _core.value = CoreState.THINKING
        if (cmd is Command.OpenDrawer) { _effects.tryEmit(UiEffect.OpenDrawer) }
        val r = withContext(Dispatchers.Main) { skills.execute(cmd, _apps.value) }
        append(r.tag, r.log)
        r.say?.let(::speak)
        r.missingPermission?.let { _effects.tryEmit(UiEffect.RequestPermission(it)) }
        if (r.tag == LogTag.ERR || r.tag == LogTag.WARN) flashError(null) else _core.value = CoreState.IDLE
    }

    private fun flashError(message: String?) {
        message?.let { append(LogTag.WARN, it) }
        _core.value = CoreState.ERROR
        errorJob?.cancel()
        errorJob = viewModelScope.launch { delay(1800); if (_core.value == CoreState.ERROR) _core.value = CoreState.IDLE }
    }

    private fun speak(text: String) { if (prefs.speakReplies) _effects.tryEmit(UiEffect.Speak(text)) }

    private val _launchCounts = MutableStateFlow(prefs.launchCounts())
    val launchCounts: StateFlow<Map<String, Int>> = _launchCounts.asStateFlow()

    private val _themedIcons = MutableStateFlow(prefs.themedIcons)
    val themedIcons: StateFlow<Boolean> = _themedIcons.asStateFlow()

    fun setThemedIcons(on: Boolean) { prefs.themedIcons = on; _themedIcons.value = on }

    private fun recordLaunch(app: AppEntry) {
        prefs.recordLaunch(app.key)
        _launchCounts.value = prefs.launchCounts()
    }

    fun launch(app: AppEntry) {
        recordLaunch(app)
        if (appsRepo.launch(app)) append(LogTag.OK, "open(${app.label})") else append(LogTag.ERR, "не удалось открыть ${app.label}")
    }

    private fun describe(c: Command): String = when (c) {
        is Command.OpenApp -> "open_app(${c.query})"
        is Command.Call -> "call(${c.contact})"
        is Command.Sms -> "sms(${c.contact})"
        is Command.Flashlight -> "torch(${c.on ?: "toggle"})"
        is Command.SetAlarm -> "alarm(%02d:%02d)".format(c.hour, c.minute)
        is Command.Timer -> "timer(${c.seconds}s)"
        is Command.OpenSettings -> "settings(${c.panel.name.lowercase()})"
        is Command.WebSearch -> "search"
        Command.TellTime -> "time()"
        Command.TellDate -> "date()"
        Command.TellBattery -> "battery()"
        Command.OpenDrawer -> "drawer()"
        is Command.Say -> "say()"
        is Command.Unknown -> "unknown"
    }
}
