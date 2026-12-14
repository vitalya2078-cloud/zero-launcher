package app.zero.launcher.model

/** Visual/behavioural state of the reactor core. */
enum class CoreState { IDLE, LISTENING, THINKING, CONFIRM, ERROR }

/** Animation budget chosen by the user. */
enum class AnimMode { FULL, ECO, OFF }

enum class LogTag(val label: String) { OK("OK"), INFO("INF"), WARN("WARN"), ERR("ERR"), USER("YOU"), ZERO("ZERO") }

data class LogEntry(val id: Long, val time: Long, val tag: LogTag, val text: String)

data class AppEntry(val label: String, val packageName: String, val activityName: String) {
    val key: String get() = "$packageName/$activityName"
    /** Letter used for grouping in the drawer. */
    val letter: Char get() = label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'
}

data class SystemStats(
    val batteryPct: Int = 0,
    val charging: Boolean = false,
    val batteryTempC: Float = 0f,
    val ramUsedBytes: Long = 0,
    val ramTotalBytes: Long = 0,
    val storageUsedBytes: Long = 0,
    val storageTotalBytes: Long = 0,
    val network: NetworkKind = NetworkKind.NONE,
    /** 0..4, -1 when unknown. */
    val signalLevel: Int = -1,
)

enum class NetworkKind(val label: String) { NONE("НЕТ СЕТИ"), WIFI("WI-FI"), CELLULAR("МОБ."), VPN("VPN"), OTHER("СЕТЬ") }

/** Next upcoming thing shown on the event card. */
sealed interface UpcomingEvent {
    data class Calendar(val title: String, val startMillis: Long) : UpcomingEvent
    data class Alarm(val triggerMillis: Long) : UpcomingEvent
    data object NeedsPermission : UpcomingEvent
    data object Nothing : UpcomingEvent
}

/** One lamp around the reactor: an app with active notifications. */
data class NotificationLamp(val packageName: String, val shortLabel: String, val count: Int)

/** An action waiting for the user's explicit confirmation. */
data class PendingConfirm(val title: String, val detail: String, val command: Command)

/** Everything the agent can do. Pure data so the parser can be unit tested. */
sealed interface Command {
    data class OpenApp(val query: String) : Command
    data class Call(val contact: String) : Command
    data class Sms(val contact: String, val body: String) : Command
    data class Flashlight(val on: Boolean?) : Command
    data class SetAlarm(val hour: Int, val minute: Int) : Command
    data class Timer(val seconds: Int) : Command
    data class OpenSettings(val panel: SettingsPanel) : Command
    data class WebSearch(val query: String) : Command
    data object TellTime : Command
    data object TellDate : Command
    data object TellBattery : Command
    data object OpenDrawer : Command
    data class Say(val text: String) : Command
    data class Unknown(val text: String) : Command
}

enum class SettingsPanel { WIFI, BLUETOOTH, DISPLAY, SOUND, BATTERY, MAIN }

/** Actions that touch other people or cost money need a confirmation. */
val Command.needsConfirmation: Boolean get() = this is Command.Call || this is Command.Sms
