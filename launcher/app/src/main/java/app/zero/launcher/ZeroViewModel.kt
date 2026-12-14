package app.zero.launcher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.zero.launcher.agent.CommandParser
import app.zero.launcher.agent.LlmClient
import app.zero.launcher.agent.SkillExecutor
import app.zero.launcher.agent.SkillResult
import app.zero.launcher.data.AccessChecker
import app.zero.launcher.data.AppRepository
import app.zero.launcher.data.EventRepository
import app.zero.launcher.data.NotificationHub
import app.zero.launcher.data.Prefs
import app.zero.launcher.data.QuickControls
import app.zero.launcher.data.QuickResult
import app.zero.launcher.data.SystemMonitor
import app.zero.launcher.model.AccessId
import app.zero.launcher.model.AccessItem
import app.zero.launcher.model.AgentRun
import app.zero.launcher.model.AgentStep
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.BoardItem
import app.zero.launcher.model.Command
import app.zero.launcher.model.CoreState
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.LogTag
import app.zero.launcher.model.QuickKind
import app.zero.launcher.model.QuickTile
import app.zero.launcher.model.Risk
import app.zero.launcher.model.RunPhase
import app.zero.launcher.model.StepStatus
import app.zero.launcher.model.SystemStats
import app.zero.launcher.model.UpcomingEvent
import app.zero.launcher.model.risk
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
    data class OpenAccess(val id: AccessId) : UiEffect
    data class StartAction(val action: String) : UiEffect
    data object OpenDrawer : UiEffect
}

class ZeroViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val appsRepo = AppRepository(app)
    private val monitor = SystemMonitor(app)
    private val events = EventRepository(app)
    private val quickControls = QuickControls(app)
    private val accessChecker = AccessChecker(app)
    private val skills = SkillExecutor(app, appsRepo, monitor, quickControls)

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

    private val _animMode = MutableStateFlow(prefs.animMode)
    val animMode: StateFlow<AnimMode> = _animMode.asStateFlow()

    private val _run = MutableStateFlow<AgentRun?>(null)
    /** The current voice / command run shown in the agent sheet, or null. */
    val run: StateFlow<AgentRun?> = _run.asStateFlow()

    private val _quick = MutableStateFlow<List<QuickTile>>(emptyList())
    val quick: StateFlow<List<QuickTile>> = _quick.asStateFlow()

    private val _access = MutableStateFlow<List<AccessItem>>(emptyList())
    val access: StateFlow<List<AccessItem>> = _access.asStateFlow()

    private val _board = MutableStateFlow(prefs.board)
    val board: StateFlow<List<BoardItem>> = _board.asStateFlow()

    private val _history = MutableStateFlow<List<String>>(emptyList())
    /** Commands the user typed or said this session, oldest first. */
    val history: StateFlow<List<String>> = _history.asStateFlow()

    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<UiEffect> = _effects

    val lamps = NotificationHub.lamps
    val prefsStore: Prefs get() = prefs
    val appRepository: AppRepository get() = appsRepo

    private var visibleJob: Job? = null
    private var runJob: Job? = null
    private var dismissJob: Job? = null
    private var lastHidden = 0L

    init { refreshApps() }

    fun refreshApps() = viewModelScope.launch { _apps.value = runCatching { appsRepo.loadApps() }.getOrDefault(emptyList()) }

    /** Called when the home screen becomes visible. Returns true when the ignition sequence should play. */
    fun onVisible(): Boolean {
        val first = lastHidden == 0L
        val ignite = first || System.currentTimeMillis() - lastHidden > 20_000
        quickControls.start { _quick.value = quickControls.read() }
        visibleJob?.cancel()
        visibleJob = viewModelScope.launch {
            _access.value = withContext(Dispatchers.IO) { accessChecker.read() }
            refresh()
            if (first) greet()
            while (isActive) {
                delay(5_000)
                refresh()
            }
        }
        return ignite
    }

    fun onHidden() {
        visibleJob?.cancel()
        visibleJob = null
        quickControls.stop()
        lastHidden = System.currentTimeMillis()
    }

    private suspend fun refresh() {
        _stats.value = withContext(Dispatchers.IO) { monitor.read() }
        _event.value = withContext(Dispatchers.IO) { events.next() }
        _quick.value = withContext(Dispatchers.IO) { quickControls.read() }
    }

    private fun greet() {
        val s = _stats.value
        append(LogTag.OK, "zero: готов · pwr ${s.batteryPct}% · ${s.network.label.lowercase()}")
        val missing = _access.value.count { !it.granted && it.id != AccessId.SHIZUKU }
        if (missing > 0) append(LogTag.INFO, "доступ: $missing не выдано · настройки → доступ")
    }

    fun append(tag: LogTag, text: String) {
        val e = LogEntry(ids.incrementAndGet(), System.currentTimeMillis(), tag, text)
        _log.value = (_log.value + e).takeLast(300)
    }

    fun clearLog() { _log.value = emptyList() }

    fun setAnimMode(mode: AnimMode) { prefs.animMode = mode; _animMode.value = mode }

    fun setBoard(items: List<BoardItem>) { prefs.board = items; _board.value = items }

    fun refreshAccess() = viewModelScope.launch {
        _access.value = withContext(Dispatchers.IO) { accessChecker.read() }
        _quick.value = withContext(Dispatchers.IO) { quickControls.read() }
    }

    // ---- Quick tiles ----
    fun onQuick(kind: QuickKind) {
        when (val r = quickControls.set(kind)) {
            is QuickResult.Done -> append(LogTag.OK, r.log)
            is QuickResult.OpenPanel -> { append(LogTag.INFO, r.log); _effects.tryEmit(UiEffect.StartAction(r.action)) }
            is QuickResult.NeedAccess -> { append(LogTag.WARN, r.log); _effects.tryEmit(UiEffect.OpenAccess(r.access)) }
            is QuickResult.Failed -> append(LogTag.ERR, r.log)
        }
        _quick.value = quickControls.read()
    }

    // ---- Voice ----
    fun onListeningChanged(listening: Boolean) {
        if (listening) {
            dismissJob?.cancel()
            runJob?.cancel()
            _core.value = CoreState.LISTENING
            _run.value = AgentRun(ids.incrementAndGet(), "", RunPhase.LISTENING, fromVoice = true)
        } else if (_core.value == CoreState.LISTENING) {
            _core.value = CoreState.IDLE
        }
    }

    fun onPartial(text: String) {
        val r = _run.value ?: return
        if (r.phase == RunPhase.LISTENING) _run.value = r.copy(heard = text)
    }

    fun onVoiceError(message: String) {
        val r = _run.value
        if (r != null && r.phase == RunPhase.LISTENING) {
            _run.value = r.copy(phase = RunPhase.DONE, reply = message)
            scheduleDismiss(r.id, 3_000)
        }
        append(LogTag.WARN, message)
        flashError()
    }

    // ---- Commands ----
    /**
     * Understands a phrase and runs it step by step in the agent sheet. Nothing asks for a tap:
     * calls and SMS get a 3-second countdown that one tap on «Стоп» cancels.
     */
    fun submit(text: String, fromVoice: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _history.value = (_history.value + clean).takeLast(50)
        append(LogTag.USER, clean)
        val id = _run.value?.takeIf { it.phase == RunPhase.LISTENING }?.id ?: ids.incrementAndGet()
        dismissJob?.cancel()
        runJob?.cancel()
        runJob = viewModelScope.launch { execute(id, clean, fromVoice) }
    }

    private suspend fun execute(id: Long, text: String, fromVoice: Boolean) {
        _core.value = CoreState.THINKING
        var run = AgentRun(id, text, RunPhase.PLANNING, fromVoice = fromVoice)
        _run.value = run

        val t0 = System.nanoTime()
        var cmds = CommandParser.parseMany(text)
        var via = "правила · ${(System.nanoTime() - t0) / 1_000_000} мс"
        if (cmds.size == 1 && cmds[0] is Command.Unknown && prefs.llmConfigured) {
            append(LogTag.INFO, "ai: думаю…")
            val t1 = System.currentTimeMillis()
            runCatching { LlmClient(prefs.llmUrl, prefs.llmModel, prefs.llmKey).interpret(text) }
                .onSuccess { cmds = listOf(it); via = "модель · %.1f с".format((System.currentTimeMillis() - t1) / 1000f) }
                .onFailure { append(LogTag.WARN, "ai недоступен: ${it.message?.take(50)}") }
        }
        val labels = withContext(Dispatchers.IO) { cmds.map { label(it) } }
        run = run.copy(steps = labels.map { AgentStep(it) }, via = via)
        _run.value = run
        append(LogTag.INFO, "plan: ${labels.joinToString(" → ")}")

        if (cmds.any { it.risk == Risk.RISKY }) {
            _core.value = CoreState.CONFIRM
            for (s in 3 downTo 1) {
                run = run.copy(phase = RunPhase.COUNTDOWN, countdown = s)
                _run.value = run
                delay(1_000)
            }
        }

        _core.value = CoreState.THINKING
        run = run.copy(phase = RunPhase.RUNNING, countdown = 0)
        val says = ArrayList<String>()
        var failed = false
        cmds.forEachIndexed { i, cmd ->
            run = run.withStep(i) { it.copy(status = StepStatus.RUNNING) }
            _run.value = run
            if (cmd is Command.OpenDrawer) _effects.tryEmit(UiEffect.OpenDrawer)
            val r: SkillResult = withContext(Dispatchers.Main) { skills.execute(cmd, _apps.value) }
            append(r.tag, r.log)
            r.missingPermission?.let { _effects.tryEmit(UiEffect.RequestPermission(it)) }
            r.needAccess?.let { _effects.tryEmit(UiEffect.OpenAccess(it)) }
            val status = when (r.tag) {
                LogTag.ERR -> StepStatus.ERR
                LogTag.WARN -> StepStatus.WARN
                else -> StepStatus.OK
            }
            if (status == StepStatus.ERR || status == StepStatus.WARN) failed = true
            r.say?.let { says += it }
            run = run.withStep(i) { it.copy(status = status, result = r.say ?: r.log) }
            _run.value = run
        }
        _quick.value = quickControls.read()

        val reply = says.joinToString(". ").ifBlank { if (failed) "Не всё получилось" else "Готово" }
        run = run.copy(phase = RunPhase.DONE, reply = reply)
        _run.value = run
        if (says.isNotEmpty()) speak(reply)
        if (failed) flashError() else _core.value = CoreState.IDLE
        scheduleDismiss(id, if (failed) 7_000 else 3_500)
    }

    /** «Стоп» in the sheet: cancels a countdown or the steps that have not run yet. */
    fun cancelRun() {
        val r = _run.value ?: return
        if (r.phase == RunPhase.DONE || r.phase == RunPhase.CANCELLED) { dismissRun(); return }
        runJob?.cancel()
        val steps = r.steps.map { if (it.status == StepStatus.PENDING || it.status == StepStatus.RUNNING) it.copy(status = StepStatus.SKIPPED, result = "отменено") else it }
        _run.value = r.copy(phase = RunPhase.CANCELLED, steps = steps, reply = "Отменено", countdown = 0)
        append(LogTag.INFO, "отменено")
        _core.value = CoreState.IDLE
        scheduleDismiss(r.id, 1_500)
    }

    fun dismissRun() {
        val r = _run.value ?: return
        if (r.phase == RunPhase.DONE || r.phase == RunPhase.CANCELLED || (r.phase == RunPhase.LISTENING && r.heard.isEmpty())) {
            dismissJob?.cancel()
            _run.value = null
            if (_core.value == CoreState.LISTENING) _core.value = CoreState.IDLE
        }
    }

    private fun scheduleDismiss(id: Long, ms: Long) {
        dismissJob?.cancel()
        dismissJob = viewModelScope.launch { delay(ms); if (_run.value?.id == id) _run.value = null }
    }

    private inline fun AgentRun.withStep(i: Int, f: (AgentStep) -> AgentStep) =
        copy(steps = steps.mapIndexed { j, s -> if (j == i) f(s) else s })

    private fun flashError() {
        _core.value = CoreState.ERROR
        viewModelScope.launch { delay(1800); if (_core.value == CoreState.ERROR) _core.value = CoreState.IDLE }
    }

    private fun speak(text: String) { if (prefs.speakReplies) _effects.tryEmit(UiEffect.Speak(text)) }

    private val _launchCounts = MutableStateFlow(prefs.launchCounts())
    val launchCounts: StateFlow<Map<String, Int>> = _launchCounts.asStateFlow()

    private val _themedIcons = MutableStateFlow(prefs.themedIcons)
    val themedIcons: StateFlow<Boolean> = _themedIcons.asStateFlow()

    fun setThemedIcons(on: Boolean) { prefs.themedIcons = on; _themedIcons.value = on }

    fun launch(app: AppEntry) {
        prefs.recordLaunch(app.key)
        _launchCounts.value = prefs.launchCounts()
        if (appsRepo.launch(app)) append(LogTag.OK, "open(${app.label})") else append(LogTag.ERR, "не удалось открыть ${app.label}")
    }

    /** Short, command-like label for a step. Risky steps show the resolved contact. */
    private fun label(c: Command): String = when (c) {
        is Command.OpenApp -> "открыть ${c.query}"
        is Command.Call -> "звонок · ${skills.describe(c) ?: c.contact}"
        is Command.Sms -> "sms · ${skills.describe(c) ?: c.contact}"
        is Command.Flashlight -> "фонарик ${onOff(c.on)}"
        is Command.Toggle -> "${toggleName(c.kind)} ${onOff(c.on)}"
        is Command.SetAlarm -> "будильник %02d:%02d".format(c.hour, c.minute)
        is Command.Timer -> "таймер ${formatSeconds(c.seconds)}"
        is Command.OpenSettings -> "настройки ${c.panel.name.lowercase()}"
        is Command.WebSearch -> "поиск «${c.query}»"
        Command.TellTime -> "время"
        Command.TellDate -> "дата"
        Command.TellBattery -> "заряд"
        Command.OpenDrawer -> "все приложения"
        is Command.Say -> "сказать"
        is Command.Unknown -> "не понял: «${c.text}»"
    }

    private fun onOff(on: Boolean?) = when (on) { true -> "вкл"; false -> "выкл"; null -> "переключить" }

    private fun toggleName(k: QuickKind) = when (k) {
        QuickKind.DND -> "не беспокоить"
        QuickKind.ROTATION -> "автоповорот"
        QuickKind.AUTO_BRIGHTNESS -> "автояркость"
        else -> k.name.lowercase()
    }

    private fun formatSeconds(s: Int) = when {
        s % 3600 == 0 -> "${s / 3600} ч"
        s % 60 == 0 -> "${s / 60} мин"
        else -> "$s с"
    }
}
