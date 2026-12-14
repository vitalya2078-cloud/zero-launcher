package app.zero.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zero.launcher.model.NetworkKind
import app.zero.launcher.model.SystemStats
import app.zero.launcher.model.UpcomingEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ru = Locale("ru")

fun gb(bytes: Long) = "%.1f".format(Locale.US, bytes / 1e9)

/** Big clock on the left, one thin column of status on the right, next event underneath. */
@Composable
fun Header(stats: SystemStats, event: UpcomingEvent, now: Long, onSettings: () -> Unit, onRequestCalendar: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    SimpleDateFormat("HH:mm", ru).format(Date(now)), color = Zc.Text, fontFamily = ZFont.Sans,
                    fontWeight = FontWeight.Light, fontSize = 76.sp, lineHeight = 76.sp, letterSpacing = (-2).sp,
                )
                Text(
                    SimpleDateFormat("EEEE, d MMMM", ru).format(Date(now)), color = Zc.Dim, fontFamily = ZFont.Sans,
                    fontSize = 15.sp, maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 6.dp)) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = "Настройки", role = Role.Button, onClick = onSettings),
                    contentAlignment = Alignment.Center,
                ) { Icon(ZIcons.Gear, "Настройки", tint = Zc.Dim, modifier = Modifier.size(22.dp)) }
                StatusChip("${stats.batteryPct}%") { BatteryGlyph(stats.batteryPct, stats.charging) }
                StatusChip(stats.network.label) {
                    Icon(if (stats.network == NetworkKind.WIFI) ZIcons.Wifi else ZIcons.Signal, null, tint = Zc.Dim, modifier = Modifier.size(14.dp))
                }
            }
        }
        EventLine(event, now, onRequestCalendar)
    }
}

@Composable
private fun StatusChip(text: String, icon: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, color = Zc.Text, fontFamily = ZFont.Mono, fontSize = 12.sp)
        icon()
    }
}

@Composable
private fun BatteryGlyph(pct: Int, charging: Boolean) {
    val color = when { charging -> Zc.Ok; pct <= 15 -> Zc.Err; else -> Zc.Amber }
    Canvas(Modifier.size(22.dp, 11.dp)) {
        val body = Size(size.width - 3.dp.toPx(), size.height)
        drawRoundRect(Zc.Dim, size = body, cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(1.2.dp.toPx()))
        drawRect(Zc.Dim, Offset(body.width, size.height * 0.3f), Size(2.dp.toPx(), size.height * 0.4f))
        val inset = 2.dp.toPx()
        drawRoundRect(color, Offset(inset, inset), Size((body.width - inset * 2) * pct.coerceIn(0, 100) / 100f, body.height - inset * 2), CornerRadius(1.dp.toPx()))
    }
}

/** Thin line with the next calendar event or alarm. */
@Composable
private fun EventLine(event: UpcomingEvent, now: Long, onRequestCalendar: () -> Unit) {
    val (icon, title, sub) = when (event) {
        is UpcomingEvent.Calendar -> Triple(ZIcons.Calendar, event.title, "${hhmm(event.startMillis)} · ${until(event.startMillis - now)}")
        is UpcomingEvent.Alarm -> Triple(ZIcons.Clock, "Будильник", "${hhmm(event.triggerMillis)} · ${until(event.triggerMillis - now)}")
        UpcomingEvent.NeedsPermission -> Triple(ZIcons.Calendar, "Подключить календарь", "нажми")
        UpcomingEvent.Nothing -> Triple(ZIcons.Calendar, "Свободно", "24 часа без событий")
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (event == UpcomingEvent.NeedsPermission) Modifier.clickable(onClick = onRequestCalendar) else Modifier),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = Zc.Amber, modifier = Modifier.size(15.dp))
        Text(title, color = Zc.Text, fontFamily = ZFont.Sans, fontWeight = FontWeight.Normal, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(2.dp))
        Text(sub, color = Zc.Amber, fontFamily = ZFont.Mono, fontSize = 12.sp, maxLines = 1)
    }
}

private fun hhmm(ms: Long) = SimpleDateFormat("HH:mm", ru).format(Date(ms))

fun until(deltaMs: Long): String {
    if (deltaMs <= 60_000) return "сейчас"
    val totalMin = deltaMs / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h == 0L -> "через $m мин"
        m == 0L -> "через $h ч"
        else -> "через ${h}ч ${m}м"
    }
}
