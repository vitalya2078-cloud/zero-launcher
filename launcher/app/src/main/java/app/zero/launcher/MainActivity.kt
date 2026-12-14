package app.zero.launcher

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.zero.launcher.data.AccessChecker
import app.zero.launcher.model.AccessId
import app.zero.launcher.model.AccessItem
import app.zero.launcher.model.BoardItem
import app.zero.launcher.model.QuickKind
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.LogTag
import app.zero.launcher.ui.AnimBudget
import app.zero.launcher.ui.HomeActions
import app.zero.launcher.ui.HomeScreen
import app.zero.launcher.ui.HomeState
import app.zero.launcher.ui.LocalAnimBudget
import app.zero.launcher.ui.LocalThemedIcons
import app.zero.launcher.ui.Overlay
import app.zero.launcher.ui.SettingsActions
import app.zero.launcher.ui.SettingsScreen
import app.zero.launcher.ui.SettingsState
import app.zero.launcher.ui.rememberAnimTime
import app.zero.launcher.voice.VoiceController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), VoiceController.Listener {
    private val vm: ZeroViewModel by viewModels()
    private lateinit var voice: VoiceController

    private var homeVisible by mutableStateOf(false)
    private var igniteKey by mutableIntStateOf(0)
    private var overlay by mutableStateOf(Overlay.NONE)
    private var settingsTick by mutableIntStateOf(0)
    private var dock by mutableStateOf<List<String>>(emptyList())

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startVoice() else vm.append(LogTag.WARN, "нет доступа к микрофону")
    }
    private val singlePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.append(if (ok) LogTag.OK else LogTag.WARN, if (ok) "доступ выдан" else "доступ не выдан")
        vm.refreshAccess()
    }
    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.refreshAccess() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        voice = VoiceController(this)
        dock = vm.prefsStore.favorites

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.effects.collect { e ->
                    when (e) {
                        is UiEffect.RequestPermission -> singlePermission.launch(e.permission)
                        is UiEffect.Speak -> voice.speak(e.text)
                        is UiEffect.OpenAccess -> openAccess(e.id)
                        is UiEffect.StartAction -> runCatching { startActivity(Intent(e.action)) }
                        UiEffect.OpenDrawer -> overlay = Overlay.DRAWER
                    }
                }
            }
        }

        setContent {
            val stats by vm.stats.collectAsStateWithLifecycle()
            val event by vm.event.collectAsStateWithLifecycle()
            val lamps by vm.lamps.collectAsStateWithLifecycle()
            val log by vm.log.collectAsStateWithLifecycle()
            val core by vm.core.collectAsStateWithLifecycle()
            val apps by vm.apps.collectAsStateWithLifecycle()
            val mode by vm.animMode.collectAsStateWithLifecycle()
            val run by vm.run.collectAsStateWithLifecycle()
            val quick by vm.quick.collectAsStateWithLifecycle()
            val access by vm.access.collectAsStateWithLifecycle()
            val board by vm.board.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val level by voice.level.collectAsStateWithLifecycle()
            val counts by vm.launchCounts.collectAsStateWithLifecycle()
            val themed by vm.themedIcons.collectAsStateWithLifecycle()

            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(homeVisible) {
                while (homeVisible) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000) }
            }

            val ignition = remember { Animatable(0f) }
            LaunchedEffect(igniteKey, mode) {
                if (mode == AnimMode.OFF) { ignition.snapTo(1f); return@LaunchedEffect }
                if (igniteKey > 0) { ignition.snapTo(0f); ignition.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
                else ignition.snapTo(1f)
            }

            val budget = AnimBudget(mode, homeVisible)
            val time by rememberAnimTime(budget)
            val dockApps = remember(apps, dock) { resolveDock(apps, dock) }
            val frequent = remember(apps, counts) {
                val byKey = apps.associateBy { it.key }
                counts.entries.sortedByDescending { it.value }.mapNotNull { byKey[it.key] }.take(4)
            }

            CompositionLocalProvider(LocalAnimBudget provides budget, LocalThemedIcons provides themed) {
                HomeScreen(
                    state = HomeState(
                        stats = stats, now = now, event = event, lamps = lamps, log = log, apps = apps, dock = dockApps,
                        animMode = mode, frequent = frequent, quick = quick, access = access, board = board,
                        run = run, history = history, core = core, level = level, ignition = ignition.value,
                    ),
                    actions = homeActions,
                    overlay = overlay,
                    onOverlay = { overlay = it },
                    time = time,
                    settingsContent = {
                        key(settingsTick) { SettingsScreen(settingsState(mode, themed, access, board), settingsActions) }
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeVisible = true
        if (vm.onVisible()) igniteKey++
        settingsTick++
    }

    override fun onPause() {
        homeVisible = false
        vm.onHidden()
        voice.stopListening()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button pressed while already home: close any overlay.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) overlay = Overlay.NONE
    }

    override fun onDestroy() {
        voice.release()
        super.onDestroy()
    }

    // ---- Voice ----
    private fun startVoice() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO); return
        }
        if (!voice.isAvailable) { vm.onVoiceError("на телефоне нет службы распознавания речи"); return }
        voice.listen(this)
    }

    override fun onPartial(text: String) = vm.onPartial(text)
    override fun onFinal(text: String) = vm.submit(text, fromVoice = true)
    override fun onVoiceError(message: String) = vm.onVoiceError(message)
    override fun onListeningChanged(listening: Boolean) = vm.onListeningChanged(listening)

    // ---- Dock ----
    private fun resolveDock(apps: List<AppEntry>, keys: List<String>): List<AppEntry> {
        val byKey = apps.associateBy { it.key }
        val chosen = keys.mapNotNull { byKey[it] }
        if (chosen.isNotEmpty()) return chosen.take(4)
        // Sensible defaults until the user picks: phone, messages, camera, browser.
        return listOf("phone", "messages", "camera", "chrome").mapNotNull { vm.appRepository.findApp(apps, it) }.distinct().take(4)
    }

    private val homeActions = object : HomeActions {
        override fun onVoiceStart() = startVoice()
        override fun onVoiceEnd() = voice.finish()
        override fun onSubmit(text: String) = vm.submit(text)
        override fun onCancelRun() { voice.stopListening(); vm.cancelRun() }
        override fun onDismissRun() = vm.dismissRun()
        override fun onLaunch(app: AppEntry) = vm.launch(app)
        override fun onAppInfo(app: AppEntry) = vm.appRepository.openAppInfo(app)
        override fun onToggleDock(app: AppEntry) {
            val current = resolveDock(vm.apps.value, dock).map { it.key }.toMutableList()
            if (app.key in current) current.remove(app.key) else { if (current.size >= 4) current.removeAt(0); current.add(app.key) }
            dock = current
            vm.prefsStore.favorites = current
        }
        override fun onRequestCalendar() = singlePermission.launch(Manifest.permission.READ_CALENDAR)
        override fun onClearLog() = vm.clearLog()
        override fun onQuick(kind: QuickKind) = vm.onQuick(kind)
        override fun onAccess(id: AccessId) = openAccess(id)
        override suspend fun icon(app: AppEntry): ImageBitmap? = vm.appRepository.icon(app, (resources.displayMetrics.density * 40).toInt())
    }

    /** Opens whatever screen grants [id]: a permission dialog, a special-access page or the Shizuku app. */
    private fun openAccess(id: AccessId) {
        AccessChecker.permissionFor(id)?.let { singlePermission.launch(it); return }
        val intent = when (id) {
            AccessId.LAUNCHER -> { makeDefaultLauncher(); return }
            AccessId.NOTIFICATIONS -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            AccessId.DND -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            AccessId.WRITE_SETTINGS -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
            AccessId.SHIZUKU -> packageManager.getLaunchIntentForPackage(AccessChecker.SHIZUKU_PACKAGE)
                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))
            else -> return
        }
        runCatching { startActivity(intent) }.onFailure { vm.append(LogTag.ERR, "не открылся экран доступа") }
    }

    private fun makeDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                roleRequest.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)); return
            }
        }
        roleRequest.launch(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    // ---- Settings ----
    private fun settingsState(mode: AnimMode, themed: Boolean, access: List<AccessItem>, board: List<BoardItem>) = SettingsState(
        animMode = mode,
        themedIcons = themed,
        speak = vm.prefsStore.speakReplies,
        access = access,
        board = board,
        llmUrl = vm.prefsStore.llmUrl,
        llmModel = vm.prefsStore.llmModel,
        llmKeySet = vm.prefsStore.llmKey.isNotBlank(),
        version = BuildConfig.VERSION_NAME,
    )

    private val settingsActions = object : SettingsActions {
        override fun setAnimMode(mode: AnimMode) = vm.setAnimMode(mode)
        override fun setThemedIcons(on: Boolean) = vm.setThemedIcons(on)
        override fun setSpeak(on: Boolean) { vm.prefsStore.speakReplies = on; settingsTick++ }
        override fun openAccess(id: AccessId) = this@MainActivity.openAccess(id)
        override fun setBoard(items: List<BoardItem>) = vm.setBoard(items)
        override fun saveLlm(url: String, model: String, key: String?) {
            vm.prefsStore.llmUrl = url
            vm.prefsStore.llmModel = model
            if (key != null) vm.prefsStore.llmKey = key
            vm.append(LogTag.OK, if (vm.prefsStore.llmConfigured) "ai: подключено ($model)" else "ai: отключено")
            settingsTick++
        }
        override fun close() { overlay = Overlay.NONE }
    }
}
