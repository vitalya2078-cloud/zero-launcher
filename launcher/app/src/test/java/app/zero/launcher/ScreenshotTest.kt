package app.zero.launcher

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.AccessId
import app.zero.launcher.model.AccessItem
import app.zero.launcher.model.AgentRun
import app.zero.launcher.model.AgentStep
import app.zero.launcher.model.BoardBlock
import app.zero.launcher.model.BoardItem
import app.zero.launcher.model.CoreState
import app.zero.launcher.model.QuickKind
import app.zero.launcher.model.QuickTile
import app.zero.launcher.model.RunPhase
import app.zero.launcher.model.StepStatus
import app.zero.launcher.data.Prefs
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.LogTag
import app.zero.launcher.model.NetworkKind
import app.zero.launcher.model.NotificationLamp
import app.zero.launcher.model.SystemStats
import app.zero.launcher.model.UpcomingEvent
import app.zero.launcher.ui.AnimBudget
import app.zero.launcher.ui.HomeActions
import app.zero.launcher.ui.HomeScreen
import app.zero.launcher.ui.HomeState
import app.zero.launcher.ui.LocalAnimBudget
import app.zero.launcher.ui.LocalThemedIcons
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.zero.launcher.ui.Overlay
import app.zero.launcher.ui.SettingsActions
import app.zero.launcher.ui.SettingsScreen
import app.zero.launcher.ui.SettingsState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar

/** Renders real app composables with sample data. Sample data only lives in this test. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now: Long = Calendar.getInstance().apply { set(2026, 11, 14, 14, 32, 0) }.timeInMillis

    private fun log(vararg l: Pair<LogTag, String>) = l.mapIndexed { i, (t, s) -> LogEntry(i.toLong(), now - (l.size - i) * 7_000L, t, s) }

    private val sampleLog = log(
        LogTag.OK to "zero: готов · pwr 69% · wi-fi",
        LogTag.USER to "выключи фонарик и скажи заряд",
        LogTag.INFO to "plan: фонарик выкл → заряд",
        LogTag.OK to "torch(off)",
        LogTag.ZERO to "pwr: 69%",
        LogTag.USER to "сделай скриншот",
        LogTag.WARN to "скриншот: нужен Shizuku (следующий этап)",
        LogTag.OK to "open(Telegram)",
    )

    private val tiles = listOf(
        QuickTile(QuickKind.TORCH, false), QuickTile(QuickKind.WIFI, true, opensPanel = true),
        QuickTile(QuickKind.BLUETOOTH, false, opensPanel = true), QuickTile(QuickKind.DND, true),
        QuickTile(QuickKind.ROTATION, true), QuickTile(QuickKind.AUTO_BRIGHTNESS, false),
        QuickTile(QuickKind.SOUND, true, opensPanel = true), QuickTile(QuickKind.SCREENSHOT, null, locked = true),
    )

    private val allAccess = AccessId.entries.map { AccessItem(it, it != AccessId.SHIZUKU) }

    private val apps = listOf(
        "Telegram" to "org.telegram.messenger", "YouTube" to "com.google.android.youtube", "Камера" to "com.android.camera",
        "Chrome" to "com.android.chrome", "Карты" to "ru.yandex.yandexmaps", "Музыка" to "com.android.music",
        "Почта" to "com.google.android.gm", "СберБанк" to "ru.sberbankmobile", "Такси" to "ru.yandex.taxi",
        "WhatsApp" to "com.whatsapp", "Галерея" to "com.android.gallery3d", "Калькулятор" to "com.android.calculator2",
        "Настройки" to "com.android.settings", "Телефон" to "com.android.dialer", "Сообщения" to "com.google.android.apps.messaging",
        "Spotify" to "com.spotify.music", "VK" to "com.vkontakte.android", "Часы" to "com.android.deskclock",
        "Заметки" to "com.google.android.keep", "Файлы" to "com.android.documentsui", "Календарь" to "com.android.calendar",
        "Контакты" to "com.android.contacts", "Play Маркет" to "com.android.vending", "Notion" to "notion.id",
        "Ozon" to "ru.ozon.app.android", "Шагомер" to "com.fit.steps", "Duolingo" to "com.duolingo",
    ).map { (l, p) -> AppEntry(l, p, "Main") }.sortedBy { it.label }

    private val state = HomeState(
        stats = SystemStats(69, false, 31f, 3_100_000_000, 8_000_000_000, 92_000_000_000, 128_000_000_000, NetworkKind.WIFI, 3),
        now = now,
        event = UpcomingEvent.Calendar("Созвон по проекту", now + 88 * 60_000L),
        lamps = listOf(NotificationLamp("tg", "TELEGR", 3), NotificationLamp("mail", "ПОЧТА", 1)),
        log = sampleLog,
        apps = apps, dock = apps.filter { it.label in listOf("Телефон", "Сообщения", "Камера", "Chrome") },
        animMode = AnimMode.FULL,
        frequent = apps.filter { it.label in listOf("Telegram", "YouTube", "СберБанк", "Такси") },
        quick = tiles, access = allAccess, board = Prefs.DEFAULT_BOARD,
        history = listOf("заряд", "выключи фонарик и скажи заряд"),
    )

    private val actions = object : HomeActions {
        override fun onVoiceStart() {}
        override fun onVoiceEnd() {}
        override fun onSubmit(text: String) {}
        override fun onCancelRun() {}
        override fun onDismissRun() {}
        override fun onLaunch(app: AppEntry) {}
        override fun onAppInfo(app: AppEntry) {}
        override fun onToggleDock(app: AppEntry) {}
        override fun onRequestCalendar() {}
        override fun onClearLog() {}
        override fun onQuick(kind: QuickKind) {}
        override fun onAccess(id: AccessId) {}
        override suspend fun icon(app: AppEntry): ImageBitmap? = null
    }

    private fun shot(name: String, s: HomeState = state, overlay: Overlay = Overlay.NONE, time: Float = 1.3f, themed: Boolean = true, before: () -> Unit = {}) {
        compose.setContent {
            CompositionLocalProvider(LocalAnimBudget provides AnimBudget(AnimMode.FULL, visible = false), LocalThemedIcons provides themed) {
                HomeScreen(s, actions, overlay, {}, time) { SettingsScreen(settings, settingsActions) }
            }
        }
        compose.waitForIdle()
        before()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    private val settings = SettingsState(
        AnimMode.ECO, true, true,
        access = AccessId.entries.map { AccessItem(it, it in listOf(AccessId.LAUNCHER, AccessId.MIC, AccessId.CONTACTS, AccessId.NOTIFICATIONS)) },
        board = Prefs.DEFAULT_BOARD, llmUrl = "http://192.168.1.10:11434/v1", llmModel = "qwen", llmKeySet = false, version = "0.3.0",
    )
    private val settingsActions = object : SettingsActions {
        override fun setAnimMode(mode: AnimMode) {}
        override fun setThemedIcons(on: Boolean) {}
        override fun setSpeak(on: Boolean) {}
        override fun openAccess(id: AccessId) {}
        override fun setBoard(items: List<BoardItem>) {}
        override fun saveLlm(url: String, model: String, key: String?) {}
        override fun close() {}
    }

    private fun run(phase: RunPhase, heard: String, vararg steps: AgentStep, via: String = "правила · 3 мс", reply: String = "", countdown: Int = 0) =
        AgentRun(1, heard, phase, steps.toList(), via, reply, countdown, fromVoice = true)

    @Test fun s01_board() = shot("01_board")
    @Test fun s02_board_needs_access() = shot("02_board_access", state.copy(
        access = AccessId.entries.map { AccessItem(it, it in listOf(AccessId.LAUNCHER, AccessId.MIC)) },
        quick = tiles.map { if (it.kind == QuickKind.DND || it.kind == QuickKind.ROTATION || it.kind == QuickKind.AUTO_BRIGHTNESS) it.copy(locked = true) else it },
        lamps = emptyList(), event = UpcomingEvent.Alarm(now + 16 * 3600_000L + 58 * 60_000L)))
    @Test fun s03_listening() = shot("03_listening", state.copy(core = CoreState.LISTENING, level = 0.7f,
        run = run(RunPhase.LISTENING, "выключи фонарик и скажи", via = "")), time = 2.1f)
    @Test fun s04_running() = shot("04_running", state.copy(core = CoreState.THINKING, run = run(RunPhase.RUNNING, "выключи фонарик, включи тишину и скажи заряд",
        AgentStep("фонарик выкл", StepStatus.OK, "torch(off)"), AgentStep("не беспокоить вкл", StepStatus.RUNNING), AgentStep("заряд"))))
    @Test fun s05_countdown() = shot("05_countdown", state.copy(core = CoreState.CONFIRM, run = run(RunPhase.COUNTDOWN, "напиши маме что я буду через 20 минут",
        AgentStep("sms · Мама · +7 999 123-45-67 — «я буду через 20 минут»"), countdown = 2)))
    @Test fun s06_done_with_error() = shot("06_done_error", state.copy(run = run(RunPhase.DONE, "сделай скриншот и открой телеграм",
        AgentStep("скриншот", StepStatus.ERR, "скриншот: нужен Shizuku (следующий этап)"), AgentStep("открыть телеграм", StepStatus.OK, "open(Telegram)"),
        reply = "Скриншот пока не могу: нужен Shizuku. Телеграм открыл")))
    @Test fun s07_drawer() = shot("07_drawer", overlay = Overlay.DRAWER)
    @Test fun s08_terminal() = shot("08_terminal", overlay = Overlay.TERMINAL)
    @Test fun s09_settings() = shot("09_settings", overlay = Overlay.SETTINGS)
    @Test fun s10_typing() = shot("10_typing") {
        compose.onNode(hasContentDescription("Команда для ZERO")).performClick()
        compose.onNode(hasContentDescription("Команда для ZERO")).performTextInput("тай")
    }
    @Test fun s11_reactor_block() = shot("11_reactor_block", state.copy(board = listOf(
        BoardItem(BoardBlock.REACTOR, true), BoardItem(BoardBlock.QUICK, true), BoardItem(BoardBlock.DOCK, true))))
    @Test fun s12_launcher_icon() {
        compose.setContent {
            Box(Modifier.size(200.dp).background(Color(0xFF0E1013)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(200.dp))
            }
        }
        compose.onRoot().captureRoboImage("../screenshots/12_launcher_icon.png")
    }
}
