package app.zero.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zero.launcher.model.AccessId
import app.zero.launcher.model.AccessItem
import app.zero.launcher.model.AgentRun
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.BoardBlock
import app.zero.launcher.model.BoardItem
import app.zero.launcher.model.CoreState
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.NotificationLamp
import app.zero.launcher.model.QuickKind
import app.zero.launcher.model.QuickTile
import app.zero.launcher.model.RunPhase
import app.zero.launcher.model.SystemStats
import app.zero.launcher.model.UpcomingEvent

/** Everything the home board shows. Plain data so screenshots can be rendered with fake values. */
data class HomeState(
    val stats: SystemStats,
    val now: Long,
    val event: UpcomingEvent,
    val lamps: List<NotificationLamp>,
    val log: List<LogEntry>,
    val apps: List<AppEntry>,
    val dock: List<AppEntry>,
    val animMode: AnimMode,
    val frequent: List<AppEntry> = emptyList(),
    val quick: List<QuickTile> = emptyList(),
    val access: List<AccessItem> = emptyList(),
    val board: List<BoardItem> = emptyList(),
    val run: AgentRun? = null,
    val history: List<String> = emptyList(),
    val core: CoreState = CoreState.IDLE,
    val level: Float = 0f,
    val ignition: Float = 1f,
)

interface HomeActions {
    /** Start listening. Recognition also ends by itself on silence. */
    fun onVoiceStart()
    /** Finger released or «Готово»: stop listening and run what was heard. */
    fun onVoiceEnd()
    fun onSubmit(text: String)
    /** «Стоп» / «Отмена» in the agent sheet. */
    fun onCancelRun()
    fun onDismissRun()
    fun onLaunch(app: AppEntry)
    fun onAppInfo(app: AppEntry)
    fun onToggleDock(app: AppEntry)
    fun onRequestCalendar()
    fun onClearLog()
    fun onQuick(kind: QuickKind)
    fun onAccess(id: AccessId)
    suspend fun icon(app: AppEntry): ImageBitmap?
}

enum class Overlay { NONE, DRAWER, TERMINAL, SETTINGS }

@Composable
fun HomeScreen(
    state: HomeState,
    actions: HomeActions,
    overlay: Overlay,
    onOverlay: (Overlay) -> Unit,
    time: Float,
    settingsContent: @Composable () -> Unit,
) {
    val listening = state.run?.phase == RunPhase.LISTENING
    BackHandler(enabled = overlay != Overlay.NONE || state.run != null) {
        if (state.run != null) actions.onCancelRun() else onOverlay(Overlay.NONE)
    }
    val dragThreshold = with(LocalDensity.current) { 80.dp.toPx() }
    val swipeUpToDrawer = Modifier.pointerInput(Unit) {
        var dy = 0f
        detectVerticalDragGestures(onDragStart = { dy = 0f }, onDragEnd = { if (dy < -dragThreshold) onOverlay(Overlay.DRAWER) }) { _, d -> dy += d }
    }
    val visible = remember(state.board) { state.board.filter { it.visible }.map { it.block } }

    Box(Modifier.fillMaxSize().background(Zc.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Column(swipeUpToDrawer.padding(start = 20.dp, end = 12.dp, top = 6.dp)) {
                Header(state.event, state.now, onSettings = { onOverlay(Overlay.SETTINGS) }, onRequestCalendar = actions::onRequestCalendar)
                AccessChips(state.access, actions::onAccess)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                visible.forEach { block ->
                    when (block) {
                        BoardBlock.STATUS -> StatusBlock(state.stats)
                        BoardBlock.QUICK -> QuickBlock(state.quick, actions::onQuick)
                        BoardBlock.NOTIFY -> NotifyBlock(state.lamps, state.access.firstOrNull { it.id == AccessId.NOTIFICATIONS }?.granted ?: true) {
                            actions.onAccess(AccessId.NOTIFICATIONS)
                        }
                        BoardBlock.JOURNAL -> JournalBlock(state.log) { onOverlay(Overlay.TERMINAL) }
                        BoardBlock.REACTOR -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            ReactorCore(
                                state = state.core, time = time, ignition = state.ignition, level = state.level, lamps = state.lamps,
                                size = 200.dp, onTap = actions::onVoiceStart, onHoldStart = actions::onVoiceStart, onHoldEnd = actions::onVoiceEnd,
                            )
                        }
                        BoardBlock.DOCK -> Unit // fixed above the command line
                    }
                }
            }
            if (BoardBlock.DOCK in visible) {
                Dock(state.dock, actions, onAll = { onOverlay(Overlay.DRAWER) }, modifier = swipeUpToDrawer.padding(horizontal = 14.dp, vertical = 6.dp))
            }
            CommandLine(
                apps = state.apps, history = state.history, listening = listening,
                onSubmit = actions::onSubmit, onLaunch = actions::onLaunch,
                onVoiceStart = actions::onVoiceStart, onVoiceEnd = actions::onVoiceEnd,
            )
        }

        AnimatedVisibility(overlay == Overlay.DRAWER, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            AppDrawer(state.apps, state.frequent, state.dock, actions, onClose = { onOverlay(Overlay.NONE) })
        }
        AnimatedVisibility(overlay == Overlay.TERMINAL, enter = slideInVertically { it / 4 } + fadeIn(), exit = fadeOut()) {
            TerminalScreen(state, actions, listening, onClose = { onOverlay(Overlay.NONE) })
        }
        AnimatedVisibility(overlay == Overlay.SETTINGS, enter = slideInVertically { it / 3 } + fadeIn(), exit = fadeOut()) {
            settingsContent()
        }

        // The agent sheet sits above everything, including the terminal.
        var lastRun by remember { mutableStateOf<AgentRun?>(null) }
        if (state.run != null) lastRun = state.run
        AnimatedVisibility(state.run != null, enter = slideInVertically { it / 2 } + fadeIn(), exit = slideOutVertically { it / 2 } + fadeOut()) {
            lastRun?.let { AgentSheet(it, state.level, time, actions) }
        }
    }
}

// ---------- Blocks ----------

@Composable
fun BlockTitle(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title.uppercase(), color = Zc.Dim, fontFamily = ZFont.Mono, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, color = Zc.Amber, fontFamily = ZFont.Sans, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 6.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun AccessChips(access: List<AccessItem>, onAccess: (AccessId) -> Unit) {
    val important = listOf(AccessId.LAUNCHER, AccessId.MIC, AccessId.NOTIFICATIONS, AccessId.DND, AccessId.WRITE_SETTINGS)
    val missing = access.filter { !it.granted && it.id in important }.sortedBy { important.indexOf(it.id) }.take(3)
    if (missing.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        missing.forEach { item ->
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, Zc.AmberLine, RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Выдать доступ: ${accessTitle(item.id)}", role = Role.Button) { onAccess(item.id) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(6.dp).border(1.dp, Zc.Amber, RoundedCornerShape(3.dp)))
                Text(accessShort(item.id), color = Zc.Amber, fontFamily = ZFont.Sans, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun StatusBlock(s: SystemStats) {
    val shape = RoundedCornerShape(10.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Zc.Track, shape).background(Zc.Track), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            val batColor = when { s.charging -> Zc.Ok; s.batteryPct <= 15 -> Zc.Err; else -> Zc.Amber }
            StatCell("БАТАРЕЯ", "${s.batteryPct}", "%", if (s.charging) "заряжается · ${"%.0f".format(s.batteryTempC)}°C" else "${"%.0f".format(s.batteryTempC)}°C",
                bar = s.batteryPct / 100f, barColor = batColor, modifier = Modifier.weight(1f))
            StatCell("СЕТЬ", networkName(s), "", signalText(s), modifier = Modifier.weight(1f))
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            val free = (s.storageTotalBytes - s.storageUsedBytes).coerceAtLeast(0)
            StatCell("ПАМЯТЬ", gb0(free), " ГБ", "свободно из ${gb0(s.storageTotalBytes)}",
                bar = if (s.storageTotalBytes > 0) s.storageUsedBytes.toFloat() / s.storageTotalBytes else 0f, barColor = Zc.Blue, modifier = Modifier.weight(1f))
            StatCell("ОЗУ", gb(s.ramUsedBytes), " / ${gb0(s.ramTotalBytes)} ГБ", "занято",
                bar = if (s.ramTotalBytes > 0) s.ramUsedBytes.toFloat() / s.ramTotalBytes else 0f, barColor = Zc.Blue, modifier = Modifier.weight(1f))
        }
    }
}

private fun networkName(s: SystemStats) = when (s.network) {
    app.zero.launcher.model.NetworkKind.WIFI -> "Wi-Fi"
    app.zero.launcher.model.NetworkKind.CELLULAR -> "Мобильная"
    app.zero.launcher.model.NetworkKind.VPN -> "VPN"
    app.zero.launcher.model.NetworkKind.NONE -> "Нет"
    app.zero.launcher.model.NetworkKind.OTHER -> "Сеть"
}

private fun signalText(s: SystemStats) = if (s.signalLevel >= 0) "сигнал ${s.signalLevel}/4" else "сигнал —"

private fun gb0(bytes: Long) = "%.0f".format(bytes / 1e9)

@Composable
private fun StatCell(label: String, value: String, unit: String, sub: String, modifier: Modifier = Modifier, bar: Float? = null, barColor: androidx.compose.ui.graphics.Color = Zc.Amber) {
    Column(modifier.fillMaxHeight().background(Zc.Panel).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, color = Zc.Dim, fontFamily = ZFont.Mono, fontSize = 11.sp)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
            Text(value, color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 22.sp, maxLines = 1)
            if (unit.isNotEmpty()) Text(unit, color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(bottom = 3.dp))
        }
        if (bar != null) {
            Box(Modifier.padding(top = 7.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Zc.Track)) {
                Box(Modifier.fillMaxWidth(bar.coerceIn(0f, 1f)).height(3.dp).background(barColor))
            }
        }
        Text(sub, color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun QuickBlock(tiles: List<QuickTile>, onQuick: (QuickKind) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BlockTitle("Быстрые")
        tiles.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t -> QuickTileView(t, Modifier.weight(1f)) { onQuick(t.kind) } }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (tiles.any { it.locked }) Text("С замком — нужен доступ, нажми, чтобы выдать", color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 12.sp)
    }
}

fun quickIcon(k: QuickKind) = when (k) {
    QuickKind.TORCH -> ZIcons.Bolt
    QuickKind.WIFI -> ZIcons.Wifi
    QuickKind.BLUETOOTH -> ZIcons.Bluetooth
    QuickKind.DND -> ZIcons.Moon
    QuickKind.ROTATION -> ZIcons.Rotate
    QuickKind.AUTO_BRIGHTNESS -> ZIcons.Sun
    QuickKind.SOUND -> ZIcons.Volume
    QuickKind.SCREENSHOT -> ZIcons.Screenshot
}

fun quickName(k: QuickKind) = when (k) {
    QuickKind.TORCH -> "Фонарик"
    QuickKind.WIFI -> "Wi-Fi"
    QuickKind.BLUETOOTH -> "Bluetooth"
    QuickKind.DND -> "Тишина"
    QuickKind.ROTATION -> "Поворот"
    QuickKind.AUTO_BRIGHTNESS -> "Авто-ярк."
    QuickKind.SOUND -> "Звук"
    QuickKind.SCREENSHOT -> "Скриншот"
}

@Composable
private fun QuickTileView(t: QuickTile, modifier: Modifier, onClick: () -> Unit) {
    val on = t.on == true && !t.locked
    val shape = RoundedCornerShape(10.dp)
    val fg = when { t.locked -> Zc.Faint; on -> Zc.Amber; else -> Zc.TextSoft }
    val state = when { t.locked -> "нужен доступ"; t.on == true -> "включено"; t.on == false -> "выключено"; else -> "" }
    Box(
        modifier.height(70.dp).clip(shape).background(if (on) Zc.AmberBg else Zc.Panel).border(1.dp, if (on) Zc.AmberLine else Zc.Line, shape)
            .clickable(onClickLabel = "${quickName(t.kind)}: $state", role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(quickIcon(t.kind), null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            Text(quickName(t.kind), color = fg, fontFamily = ZFont.Sans, fontSize = 11.sp, maxLines = 1)
        }
        if (t.locked) Icon(ZIcons.Lock, null, tint = Zc.Faint, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(12.dp))
        else if (t.opensPanel) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(4.dp).background(Zc.Faint, RoundedCornerShape(2.dp)))
    }
}

@Composable
private fun NotifyBlock(lamps: List<NotificationLamp>, accessGranted: Boolean, onGrant: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BlockTitle("Уведомления", if (!accessGranted) "Подключить" else null, if (!accessGranted) onGrant else null)
        when {
            !accessGranted -> Text("Нужен доступ к уведомлениям, чтобы видеть счётчики.", color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 13.sp)
            lamps.isEmpty() -> Text("Тихо. Новых нет.", color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 14.sp)
            else -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lamps.forEach { l ->
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).background(Zc.Panel).border(1.dp, Zc.Line, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(l.shortLabel, color = Zc.Text, fontFamily = ZFont.Mono, fontSize = 12.sp)
                        Text("${l.count}", color = Zc.Amber, fontFamily = ZFont.Mono, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalBlock(log: List<LogEntry>, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BlockTitle("Журнал", "Терминал ›", onOpen)
        val last = log.takeLast(4)
        if (last.isEmpty()) Text("Пока пусто", color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 13.sp)
        Column(Modifier.clickable(onClickLabel = "Открыть терминал", onClick = onOpen), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            last.forEach { LogRow(it) }
        }
    }
}

@Composable
private fun Dock(dock: List<AppEntry>, actions: HomeActions, onAll: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        dock.take(4).forEach { app ->
            DockItem(app.label, onClick = { actions.onLaunch(app) }) { ZAppIcon(app, actions::icon, 50.dp) }
        }
        repeat((4 - dock.size).coerceAtLeast(0)) { Spacer(Modifier.width(64.dp)) }
        DockItem("Все", onClick = onAll) {
            Box(Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(Zc.Panel).border(1.dp, Zc.Line, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) {
                Icon(ZIcons.Grid, null, tint = Zc.Dim, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun DockItem(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = label, role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        icon()
        Text(label, color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- Access names (shared with settings) ----------

fun accessTitle(id: AccessId) = when (id) {
    AccessId.LAUNCHER -> "Основной лаунчер"
    AccessId.MIC -> "Микрофон"
    AccessId.CONTACTS -> "Контакты"
    AccessId.CALLS -> "Звонки"
    AccessId.SMS -> "SMS"
    AccessId.CALENDAR -> "Календарь"
    AccessId.NOTIFICATIONS -> "Уведомления"
    AccessId.DND -> "Режим «Не беспокоить»"
    AccessId.WRITE_SETTINGS -> "Системные настройки"
    AccessId.SHIZUKU -> "Shizuku"
}

fun accessShort(id: AccessId) = when (id) {
    AccessId.LAUNCHER -> "Сделать основным"
    AccessId.DND -> "Тишина"
    AccessId.WRITE_SETTINGS -> "Поворот и яркость"
    else -> accessTitle(id)
}

fun accessWhy(id: AccessId) = when (id) {
    AccessId.LAUNCHER -> "кнопка «Домой» открывает ZERO"
    AccessId.MIC -> "голосовые команды"
    AccessId.CONTACTS -> "звонки и SMS по имени"
    AccessId.CALLS -> "звонить сразу, без номеронабирателя"
    AccessId.SMS -> "отправка SMS голосом"
    AccessId.CALENDAR -> "ближайшее событие в шапке"
    AccessId.NOTIFICATIONS -> "счётчики уведомлений на доске"
    AccessId.DND -> "переключатель «Тишина»"
    AccessId.WRITE_SETTINGS -> "автоповорот и автояркость"
    AccessId.SHIZUKU -> "полное управление: касания, ввод, скриншоты · следующий этап"
}
