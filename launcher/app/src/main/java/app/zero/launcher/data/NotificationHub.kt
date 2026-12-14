package app.zero.launcher.data

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import app.zero.launcher.model.NotificationLamp
import app.zero.launcher.service.ZeroNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shared, in-memory view of active notifications, fed by [ZeroNotificationListener]. */
object NotificationHub {
    private val _lamps = MutableStateFlow<List<NotificationLamp>>(emptyList())
    val lamps: StateFlow<List<NotificationLamp>> = _lamps.asStateFlow()

    fun publish(lamps: List<NotificationLamp>) { _lamps.value = lamps }

    fun isAccessGranted(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(context, ZeroNotificationListener::class.java)
        return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    /** Short label for a lamp: first word of the app name, max 6 chars, upper case. */
    fun shortLabel(appLabel: String): String =
        appLabel.trim().split(' ', '-', '.').firstOrNull { it.isNotBlank() }.orEmpty().take(6).uppercase()
}
