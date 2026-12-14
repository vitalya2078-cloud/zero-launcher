package app.zero.launcher.data

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import app.zero.launcher.model.UpcomingEvent

/** Finds the next calendar event (within 24h) or the next alarm, whichever comes first. */
class EventRepository(private val context: Context) {

    fun next(now: Long = System.currentTimeMillis()): UpcomingEvent {
        val alarm = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime
        val hasCalendar = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        val event = if (hasCalendar) nextCalendarEvent(now) else null

        return when {
            event != null && (alarm == null || event.startMillis <= alarm) -> event
            alarm != null -> UpcomingEvent.Alarm(alarm)
            !hasCalendar -> UpcomingEvent.NeedsPermission
            else -> UpcomingEvent.Nothing
        }
    }

    private fun nextCalendarEvent(now: Long): UpcomingEvent.Calendar? = runCatching {
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now)
            ContentUris.appendId(it, now + 24 * 3600 * 1000L)
        }.build()
        context.contentResolver.query(
            uri,
            arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
            "${CalendarContract.Instances.ALL_DAY} = 0",
            null,
            "${CalendarContract.Instances.BEGIN} ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val begin = c.getLong(1)
                if (begin >= now) return@use UpcomingEvent.Calendar(c.getString(0) ?: "Событие", begin)
            }
            null
        }
    }.getOrNull()
}
