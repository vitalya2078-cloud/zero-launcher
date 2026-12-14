package app.zero.launcher.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.zero.launcher.data.NotificationHub
import app.zero.launcher.model.NotificationLamp

/**
 * Counts active, user-visible notifications per app. Event driven: the system calls us only when
 * something changes, so it costs nothing while idle.
 */
class ZeroNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() = refresh()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()
    override fun onListenerDisconnected() = NotificationHub.publish(emptyList())

    private fun refresh() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val pm = packageManager
        val lamps = active.asSequence()
            .filter { it.isClearable && !it.isOngoing && it.packageName != packageName }
            .filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .groupBy { it.packageName }
            .map { (pkg, list) ->
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                NotificationLamp(pkg, NotificationHub.shortLabel(label), list.size)
            }
            .sortedByDescending { it.count }
            .take(8)
        NotificationHub.publish(lamps)
    }
}
