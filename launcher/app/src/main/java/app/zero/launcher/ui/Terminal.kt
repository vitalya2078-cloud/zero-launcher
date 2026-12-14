package app.zero.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.LogTag
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val shortFmt = SimpleDateFormat("HH:mm", Locale.US)

fun tagColor(tag: LogTag): Color = when (tag) {
    LogTag.OK -> Zc.Ok
    LogTag.INFO -> Zc.Dim
    LogTag.WARN -> Zc.Amber
    LogTag.ERR -> Zc.ErrSoft
    LogTag.USER -> Zc.Blue
    LogTag.ZERO -> Zc.AmberPale
}

private fun tagMark(tag: LogTag) = when (tag) {
    LogTag.OK -> "ok"
    LogTag.INFO -> "··"
    LogTag.WARN -> "!"
    LogTag.ERR -> "e"
    LogTag.USER -> "$"
    LogTag.ZERO -> "»"
}

/** One line of the journal: time, short status mark, text. */
@Composable
fun LogRow(e: LogEntry) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(shortFmt.format(Date(e.time)), color = Zc.Dim, fontFamily = ZFont.Mono, fontSize = 12.sp)
        Text(tagMark(e.tag), color = tagColor(e.tag), fontFamily = ZFont.Mono, fontWeight = FontWeight.Medium, fontSize = 12.sp, modifier = Modifier.width(18.dp))
        Text(e.text, color = if (e.tag == LogTag.USER) Zc.BluePale else Zc.TextSoft, fontFamily = ZFont.Mono, fontSize = 12.sp, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** A command the user gave and everything ZERO logged after it. */
private data class TermBlock(val key: Long, val command: LogEntry?, val output: List<LogEntry>)

private fun blocks(log: List<LogEntry>): List<TermBlock> {
    val out = ArrayList<TermBlock>()
    var cmd: LogEntry? = null
    var lines = ArrayList<LogEntry>()
    fun flush() { if (cmd != null || lines.isNotEmpty()) out += TermBlock(cmd?.id ?: lines.first().id, cmd, lines) }
    for (e in log) {
        if (e.tag == LogTag.USER) { flush(); cmd = e; lines = ArrayList() } else lines += e
    }
    flush()
    return out
}

/** Full-screen terminal: history grouped by command, suggestions and the same command line as home. */
@Composable
fun TerminalScreen(state: HomeState, actions: HomeActions, listening: Boolean, onClose: () -> Unit) {
    val items = remember(state.log) { blocks(state.log) }
    val list = rememberLazyListState()
    LaunchedEffect(items.size) { if (items.isNotEmpty()) list.scrollToItem(items.lastIndex) }
    Column(Modifier.fillMaxSize().background(Zc.Bg1).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Терминал", color = Zc.Text, fontFamily = ZFont.Sans, fontWeight = FontWeight.Medium, fontSize = 24.sp)
                Text("${items.count { it.command != null }} команд · до перезапуска", color = Zc.Dim, fontFamily = ZFont.Mono, fontSize = 11.sp)
            }
            Text("Очистить", color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = actions::onClearLog).padding(10.dp))
            IconButton(ZIcons.Close, "Закрыть", onClick = onClose)
        }
        LazyColumn(
            state = list, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(items, key = { it.key }) { b ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    b.command?.let {
                        Row {
                            Text("$ ", color = Zc.Amber, fontFamily = ZFont.Mono, fontSize = 13.sp)
                            Text(it.text, color = Zc.Text, fontFamily = ZFont.Mono, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(shortFmt.format(Date(it.time)), color = Zc.Dim, fontFamily = ZFont.Mono, fontSize = 11.sp)
                        }
                    }
                    b.output.forEach { e ->
                        Row(Modifier.padding(start = if (b.command != null) 14.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tagMark(e.tag), color = tagColor(e.tag), fontFamily = ZFont.Mono, fontWeight = FontWeight.Medium, fontSize = 12.sp, modifier = Modifier.width(18.dp))
                            Text(e.text, color = if (e.tag == LogTag.ERR) Zc.ErrSoft else Zc.TextSoft, fontFamily = ZFont.Mono, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        CommandLine(
            apps = state.apps, history = state.history, listening = listening,
            onSubmit = actions::onSubmit, onLaunch = actions::onLaunch,
            onVoiceStart = actions::onVoiceStart, onVoiceEnd = actions::onVoiceEnd, alwaysSuggest = true,
        )
    }
}
