package app.zero.launcher

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.Command
import app.zero.launcher.model.CoreState
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.LogTag
import app.zero.launcher.model.NetworkKind
import app.zero.launcher.model.NotificationLamp
import app.zero.launcher.model.PendingConfirm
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
        LogTag.OK to "reactor: зажигание",
        LogTag.OK to "pwr: 69% · 31°C",
        LogTag.INFO to "net: WI-FI",
        LogTag.INFO to "notify: 4 новых",
        LogTag.OK to "skills: 12 загружено",
        LogTag.USER to "позвони маме",
        LogTag.WARN to "confirm: ждёт подтверждения",
        LogTag.ZERO to "готов",
    )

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
        log = sampleLog, partial = "", core = CoreState.IDLE, level = 0f, ignition = 1f, confirm = null,
        apps = apps, dock = apps.filter { it.label in listOf("Телефон", "Сообщения", "Камера", "Chrome") },
        animMode = AnimMode.FULL,
        frequent = apps.filter { it.label in listOf("Telegram", "YouTube", "СберБанк", "Такси") },
    )

    private val actions = object : HomeActions {
        override fun onTapCore() {}
        override fun onVoiceStart() {}
        override fun onVoiceEnd() {}
        override fun onSubmit(text: String) {}
        override fun onConfirm(ok: Boolean) {}
        override fun onLaunch(app: AppEntry) {}
        override fun onAppInfo(app: AppEntry) {}
        override fun onToggleDock(app: AppEntry) {}
        override fun onRequestCalendar() {}
        override fun onClearLog() {}
        override suspend fun icon(app: AppEntry): ImageBitmap? = null
    }

    private fun shot(name: String, s: HomeState = state, overlay: Overlay = Overlay.NONE, time: Float = 1.3f, themed: Boolean = true) {
        compose.setContent {
            CompositionLocalProvider(LocalAnimBudget provides AnimBudget(AnimMode.FULL, visible = false), LocalThemedIcons provides themed) {
                HomeScreen(s, actions, overlay, {}, time) { SettingsScreen(settings, settingsActions) }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    private val settings = SettingsState(AnimMode.ECO, true, true, false, false, "http://192.168.1.10:11434/v1", "qwen", false, "0.1.0")
    private val settingsActions = object : SettingsActions {
        override fun setAnimMode(mode: AnimMode) {}
        override fun setThemedIcons(on: Boolean) {}
        override fun setSpeak(on: Boolean) {}
        override fun makeDefaultLauncher() {}
        override fun openNotificationAccess() {}
        override fun requestPermissions() {}
        override fun saveLlm(url: String, model: String, key: String?) {}
        override fun close() {}
    }

    @Test fun s01_home_idle() = shot("01_home_idle")
    @Test fun s02_listening() = shot("02_listening", state.copy(core = CoreState.LISTENING, level = 0.8f, partial = "позвони ма…"), time = 2.1f)
    @Test fun s03_thinking() = shot("03_thinking", state.copy(core = CoreState.THINKING), time = 0.7f)
    @Test fun s04_confirm() = shot("04_confirm", state.copy(core = CoreState.CONFIRM,
        confirm = PendingConfirm("ПОЗВОНИТЬ", "Мама\n+7 999 123-45-67", Command.Call("маме"))))
    @Test fun s05_error() = shot("05_error", state.copy(core = CoreState.ERROR, log = sampleLog + log(LogTag.ERR to "нет доступа к микрофону").map { it.copy(id = 99) }))
    @Test fun s06_ignition() = shot("06_ignition", state.copy(ignition = 0.45f, log = sampleLog.take(2)))
    @Test fun s07_drawer() = shot("07_drawer", overlay = Overlay.DRAWER)
    @Test fun s08_full_log() = shot("08_full_log", overlay = Overlay.LOG)
    @Test fun s09_command() = shot("09_command", overlay = Overlay.COMMAND)
    @Test fun s10_settings() = shot("10_settings", overlay = Overlay.SETTINGS)
    @Test fun s12_launcher_icon() {
        compose.setContent {
            Box(Modifier.size(200.dp).background(Color(0xFF0E1013)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(200.dp))
            }
        }
        compose.onRoot().captureRoboImage("../screenshots/12_launcher_icon.png")
    }
    @Test fun s11_alarm_no_lamps() = shot("11_alarm", state.copy(event = UpcomingEvent.Alarm(now + 16 * 3600_000L + 58 * 60_000L), lamps = emptyList()))
}
