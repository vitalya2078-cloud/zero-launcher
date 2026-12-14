package app.zero.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.CoreState
import app.zero.launcher.model.LogEntry
import app.zero.launcher.model.NotificationLamp
import app.zero.launcher.model.PendingConfirm
import app.zero.launcher.model.SystemStats
import app.zero.launcher.model.UpcomingEvent
import kotlin.math.abs
import kotlin.math.sin

/** Everything the home screen shows. Plain data so screenshots can be rendered with fake values. */
data class HomeState(
    val stats: SystemStats,
    val now: Long,
    val event: UpcomingEvent,
    val lamps: List<NotificationLamp>,
    val log: List<LogEntry>,
    val partial: String,
    val core: CoreState,
    val level: Float,
    val ignition: Float,
    val confirm: PendingConfirm?,
    val apps: List<AppEntry>,
    val dock: List<AppEntry>,
    val animMode: AnimMode,
    /** Most launched apps, for the top row of the drawer. */
    val frequent: List<AppEntry> = emptyList(),
)

interface HomeActions {
    fun onTapCore()
    /** Start listening. Recognition also ends by itself on silence. */
    fun onVoiceStart()
    /** Finger released: stop listening and run what was heard. */
    fun onVoiceEnd()
    fun onSubmit(text: String)
    fun onConfirm(ok: Boolean)
    fun onLaunch(app: AppEntry)
    fun onAppInfo(app: AppEntry)
    fun onToggleDock(app: AppEntry)
    fun onRequestCalendar()
    fun onClearLog()
    suspend fun icon(app: AppEntry): ImageBitmap?
}

enum class Overlay { NONE, DRAWER, LOG, COMMAND, SETTINGS }

fun statusText(s: CoreState) = when (s) {
    CoreState.IDLE -> "РЕАКТОР СТАБИЛЕН"
    CoreState.LISTENING -> "СЛУШАЮ"
    CoreState.THINKING -> "ОБРАБОТКА"
    CoreState.CONFIRM -> "ЖДУ ПОДТВЕРЖДЕНИЯ"
    CoreState.ERROR -> "СБОЙ"
}

@Composable
fun HomeScreen(
    state: HomeState,
    actions: HomeActions,
    overlay: Overlay,
    onOverlay: (Overlay) -> Unit,
    time: Float,
    settingsContent: @Composable () -> Unit,
) {
    BackHandler(enabled = overlay != Overlay.NONE) { onOverlay(Overlay.NONE) }
    val dragThreshold = with(LocalDensity.current) { 90.dp.toPx() }

    Box(Modifier.fillMaxSize().background(Zc.background)) {
        var dragged by remember { mutableFloatStateOf(0f) }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { if (dragged < -dragThreshold) onOverlay(Overlay.DRAWER); dragged = 0f },
                    ) { _, dy -> dragged += dy }
                }
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp),
        ) {
            Header(state.stats, state.event, state.now, onSettings = { onOverlay(Overlay.SETTINGS) }, onRequestCalendar = actions::onRequestCalendar)
            Spacer(Modifier.height(14.dp))
            TerminalPanel(
                entries = state.log, partial = state.partial,
                blinkOn = state.animMode == AnimMode.OFF || (time * 1.6f).toInt() % 2 == 0,
                onOpen = { onOverlay(Overlay.LOG) },
                modifier = Modifier.fillMaxWidth().height(128.dp),
            )

            // The reactor sits in the lower half, under the thumb: it is the voice button.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                val side = min(min(maxWidth * 0.9f, maxHeight - 58.dp), 310.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ReactorCore(
                        state = state.core, time = time, ignition = state.ignition, level = state.level, lamps = state.lamps,
                        size = side, onTap = actions::onTapCore, onHoldStart = actions::onVoiceStart, onHoldEnd = actions::onVoiceEnd,
                    )
                    StatusRow(state.core, state.lamps, time)
                }
            }
            Spacer(Modifier.height(12.dp))
            Dock(state.dock, actions, onAll = { onOverlay(Overlay.DRAWER) })
        }

        AnimatedVisibility(overlay == Overlay.DRAWER, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            AppDrawer(state.apps, state.frequent, state.dock, actions, onClose = { onOverlay(Overlay.NONE) })
        }
        AnimatedVisibility(overlay == Overlay.LOG, enter = fadeIn(), exit = fadeOut()) {
            FullLogScreen(state.log, onClose = { onOverlay(Overlay.NONE) }, onClear = actions::onClearLog)
        }
        AnimatedVisibility(overlay == Overlay.SETTINGS, enter = slideInVertically { it / 3 } + fadeIn(), exit = fadeOut()) {
            settingsContent()
        }
        if (overlay == Overlay.COMMAND) {
            CommandBar(onSubmit = { actions.onSubmit(it); onOverlay(Overlay.NONE) }, onVoice = { onOverlay(Overlay.NONE); actions.onVoiceStart() }, onDismiss = { onOverlay(Overlay.NONE) })
        }
        state.confirm?.let { ConfirmOverlay(it, time, onAnswer = actions::onConfirm) }
    }
}

@Composable
private fun StatusRow(core: CoreState, lamps: List<NotificationLamp>, time: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val color = Zc.ring(core)
            Canvas(Modifier.size(22.dp, 16.dp)) {
                val w = size.width / 4
                for (i in 0 until 4) {
                    val speed = if (core == CoreState.IDLE) 2f else 7f
                    val h = size.height * (0.3f + 0.7f * abs(sin(time * speed + i * 1.3f)))
                    drawRect(color, Offset(i * w + w * 0.2f, size.height - h), Size(w * 0.6f, h))
                }
            }
            Text(statusText(core), color = color, fontFamily = ZFont.Mono, fontSize = 11.sp, letterSpacing = 2.sp)
        }
        if (core == CoreState.IDLE) {
            Text("удерживай — говори · нажми — текст", color = Zc.Faint, fontFamily = ZFont.Sans, fontSize = 11.sp)
        }
        if (lamps.isNotEmpty()) {
            Text(
                lamps.take(4).joinToString("   ") { "● ${it.shortLabel} ${it.count}" },
                color = Zc.AmberSoft, fontFamily = ZFont.Mono, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Dock(dock: List<AppEntry>, actions: HomeActions, onAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        dock.take(4).forEach { app ->
            DockItem(app.label, onClick = { actions.onLaunch(app) }) { ZAppIcon(app, actions::icon, 54.dp) }
        }
        repeat((4 - dock.size).coerceAtLeast(0)) { Spacer(Modifier.width(64.dp)) }
        DockItem("Все", onClick = onAll) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(13.dp)).background(Zc.Panel).border(1.dp, Zc.Line, RoundedCornerShape(13.dp)),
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
