package app.zero.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.LogTag
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
private val shortFmt = SimpleDateFormat("HH:mm", Locale.US)

fun tagColor(tag: LogTag): Color = when (tag) {
    LogTag.OK -> Zc.Ok
    LogTag.INFO -> Zc.Dim
    LogTag.WARN -> Zc.Amber
    LogTag.ERR -> Zc.Err
    LogTag.USER -> Zc.Blue
    LogTag.ZERO -> Zc.AmberPale
}

/** Compact live log on the home screen. The newest line is typed out character by character. */
@Composable
fun TerminalPanel(entries: List<LogEntry>, partial: String, blinkOn: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val budget = LocalAnimBudget.current
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Zc.PanelDeep)
            .border(1.dp, Zc.Line, RoundedCornerShape(6.dp))
            .clickable(onClickLabel = "Открыть полный журнал", onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 3.dp)) {
            Text("LOG", color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.weight(1f))
            Text("ЖУРНАЛ ›", color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Zc.Line))
        // Bottom-anchored and clipped: the newest line is always visible, older ones scroll off the top.
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.BottomStart) {
            Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Bottom, unbounded = true), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val visible = entries.takeLast(8)
                visible.forEachIndexed { i, e ->
                    val isNewest = i == visible.lastIndex
                    LogLine(e, typewriter = isNewest && budget.mode != AnimMode.OFF && budget.visible)
                }
            }
        }
        Row {
            Text("$ ", color = Zc.Amber, fontFamily = ZFont.Mono, fontSize = 11.sp)
            if (partial.isNotEmpty()) Text(partial, color = Zc.Blue, fontFamily = ZFont.Mono, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (blinkOn) "█" else " ", color = Zc.Amber, fontFamily = ZFont.Mono, fontSize = 11.sp)
        }
    }
}

@Composable
private fun LogLine(e: LogEntry, typewriter: Boolean) {
    var shown by remember(e.id) { mutableIntStateOf(if (typewriter) 0 else e.text.length) }
    if (typewriter) {
        LaunchedEffect(e.id) {
            while (shown < e.text.length) { delay(16); shown = (shown + 2).coerceAtMost(e.text.length) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(shortFmt.format(Date(e.time)), color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 11.sp)
        Text(
            e.tag.label.padEnd(4), color = tagColor(e.tag), fontFamily = ZFont.Mono, fontSize = 11.sp,
            fontWeight = FontWeight.Medium, modifier = Modifier.width(30.dp)
        )
        Text(
            e.text.take(shown), color = if (e.tag == LogTag.USER) Zc.BluePale else Zc.AmberSoft,
            fontFamily = ZFont.Mono, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

/** Full-screen history of everything ZERO did. */
@Composable
fun FullLogScreen(entries: List<LogEntry>, onClose: () -> Unit, onClear: () -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(entries.size) { if (entries.isNotEmpty()) state.scrollToItem(entries.lastIndex) }
    Column(
        Modifier.fillMaxSize().background(Zc.Bg1).statusBarsPadding().navigationBarsPadding().padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Журнал", color = Zc.Text, fontFamily = ZFont.Sans, fontWeight = FontWeight.Light, fontSize = 28.sp)
                Text("${entries.size} записей · до перезапуска", color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 11.sp)
            }
            ZButton("ЗАКРЫТЬ", onClick = onClose)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            LogTag.entries.forEach { t -> Text("■ ${t.label}  ", color = tagColor(t), fontFamily = ZFont.Mono, fontSize = 10.sp) }
            Spacer(Modifier.weight(1f))
            Text("ОЧИСТИТЬ", color = Zc.Dim, fontFamily = ZFont.Mono, fontSize = 11.sp, letterSpacing = 1.sp,
                modifier = Modifier.clickable(onClick = onClear).padding(8.dp))
        }
        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Zc.PanelDeep)
                .border(1.dp, Zc.Line, RoundedCornerShape(6.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(entries, key = { it.id }) { e ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(timeFmt.format(Date(e.time)), color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 11.sp)
                    Text(e.tag.label, color = tagColor(e.tag), fontFamily = ZFont.Mono, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                    Text(e.text, color = if (e.tag == LogTag.USER) Zc.BluePale else Zc.AmberSoft, fontFamily = ZFont.Mono, fontSize = 11.sp)
                }
            }
        }
    }
}
