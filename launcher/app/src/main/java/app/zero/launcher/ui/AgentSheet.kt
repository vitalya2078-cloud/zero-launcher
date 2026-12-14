package app.zero.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zero.launcher.agent.Suggest
import app.zero.launcher.model.AgentRun
import app.zero.launcher.model.AgentStep
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.RunPhase
import app.zero.launcher.model.StepStatus
import kotlin.math.abs
import kotlin.math.sin

// ---------- Command line ----------

/**
 * The one input of ZERO: types commands or plain phrases, suggests apps and commands while
 * typing, and turns into a voice button when empty. Lives at the bottom, under the thumb.
 */
@Composable
fun CommandLine(
    apps: List<AppEntry>,
    history: List<String>,
    listening: Boolean,
    onSubmit: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onVoiceStart: () -> Unit,
    onVoiceEnd: () -> Unit,
    modifier: Modifier = Modifier,
    alwaysSuggest: Boolean = false,
) {
    var value by remember { mutableStateOf(TextFieldValue("")) }
    var focused by remember { mutableStateOf(false) }
    val suggestions = remember(value.text, apps, history) { Suggest.of(value.text, apps, history) }
    fun submit(text: String) { if (text.isNotBlank()) { onSubmit(text); value = TextFieldValue("") } }

    Column(modifier.fillMaxWidth().background(Zc.PanelDeep)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Zc.Track))
        if ((focused || alwaysSuggest || value.text.isNotEmpty()) && suggestions.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.forEach { s ->
                    Row(
                        Modifier.height(34.dp).clip(RoundedCornerShape(8.dp)).background(Zc.Panel).border(1.dp, Zc.Line, RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = s.label) {
                                when {
                                    s.app != null -> { onLaunch(s.app); value = TextFieldValue("") }
                                    s.complete -> submit(s.text)
                                    else -> value = TextFieldValue(s.text, TextRange(s.text.length))
                                }
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (s.app != null) Icon(ZIcons.Grid, null, tint = Zc.Dim, modifier = Modifier.size(13.dp))
                        Text(s.label, color = Zc.Text, fontFamily = ZFont.Mono, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, if (focused) Zc.AmberLine else Zc.Line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("$", color = Zc.Amber, fontFamily = ZFont.Mono, fontSize = 15.sp)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) Text("команда или фраза", color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 15.sp, maxLines = 1)
                    BasicTextField(
                        value = value, onValueChange = { value = it }, singleLine = true,
                        textStyle = TextStyle(color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 15.sp),
                        cursorBrush = SolidColor(Zc.Amber),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit(value.text) }, onDone = { submit(value.text) }),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                            .semantics { contentDescription = "Команда для ZERO" },
                    )
                }
            }
            if (value.text.isNotBlank()) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Zc.Amber)
                        .clickable(onClickLabel = "Выполнить") { submit(value.text) },
                    contentAlignment = Alignment.Center,
                ) { Icon(ZIcons.Send, "Выполнить", tint = Zc.Bg1, modifier = Modifier.size(22.dp)) }
            } else {
                MicButton(listening, onVoiceStart, onVoiceEnd)
            }
        }
    }
}

/** Tap: listen until silence (tap again to finish). Hold: talk while held, release to run. */
@Composable
fun MicButton(listening: Boolean, onStart: () -> Unit, onEnd: () -> Unit, size: androidx.compose.ui.unit.Dp = 48.dp) {
    val holding = remember { booleanArrayOf(false) }
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (listening) Zc.Amber else Zc.AmberBg)
            .border(1.dp, if (listening) Zc.Amber else Zc.AmberLine, CircleShape)
            .semantics {
                contentDescription = if (listening) "Закончить и выполнить" else "Говорить: нажми или удерживай"
                onClick(label = if (listening) "Закончить" else "Говорить") { if (listening) onEnd() else onStart(); true }
                onLongClick(label = "Удерживать и говорить") { onStart(); true }
            }
            .pointerInput(listening) {
                detectTapGestures(
                    onTap = { if (listening) onEnd() else onStart() },
                    onLongPress = { holding[0] = true; if (!listening) onStart() },
                    onPress = {
                        tryAwaitRelease()
                        if (holding[0]) { holding[0] = false; onEnd() }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) { Icon(ZIcons.Mic, null, tint = if (listening) Zc.Bg1 else Zc.Amber, modifier = Modifier.size(22.dp)) }
}

// ---------- Agent sheet ----------

private fun phaseLabel(r: AgentRun) = when (r.phase) {
    RunPhase.LISTENING -> "СЛУШАЮ"
    RunPhase.PLANNING -> "РАЗБИРАЮ"
    RunPhase.COUNTDOWN -> "ВЫПОЛНЮ ЧЕРЕЗ ${r.countdown}"
    RunPhase.RUNNING -> "ВЫПОЛНЯЮ"
    RunPhase.DONE -> "ГОТОВО"
    RunPhase.CANCELLED -> "ОТМЕНЕНО"
}

/**
 * What ZERO heard, how it understood it, and each step as it runs. Never asks for a tap:
 * risky steps count down from 3 and «Стоп» is the only button.
 */
@Composable
fun AgentSheet(run: AgentRun, level: Float, time: Float, actions: HomeActions) {
    val finished = run.phase == RunPhase.DONE || run.phase == RunPhase.CANCELLED
    Box(
        Modifier.fillMaxSize().background(Color(0x99060708))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Закрыть") { actions.onDismissRun() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .background(Zc.Panel, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .border(1.dp, Zc.Line, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(phaseLabel(run), color = if (run.phase == RunPhase.COUNTDOWN) Zc.Amber else Zc.Dim, fontFamily = ZFont.Mono,
                    fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                if (run.via.isNotEmpty()) Text(run.via, color = Zc.Dim, fontFamily = ZFont.Mono, fontSize = 11.sp)
            }

            if (run.phase == RunPhase.LISTENING) Waveform(level, time)

            Text(
                run.heard.ifEmpty { "Говори…" },
                color = if (run.heard.isEmpty()) Zc.Dim else Zc.Text, fontFamily = ZFont.Sans, fontWeight = FontWeight.Light,
                fontSize = 22.sp, lineHeight = 29.sp,
            )

            if (run.phase == RunPhase.COUNTDOWN) Countdown(run.countdown)

            if (run.steps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { run.steps.forEach { StepRow(it) } }
            }

            if (finished && run.reply.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(ZIcons.Volume, null, tint = Zc.Amber, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                    Text(run.reply, color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 16.sp, lineHeight = 22.sp)
                }
            }

            when (run.phase) {
                RunPhase.LISTENING -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZButton("ОТМЕНА", onClick = actions::onCancelRun, primary = false, modifier = Modifier.weight(1f))
                    ZButton("ГОТОВО", onClick = actions::onVoiceEnd, modifier = Modifier.weight(1f))
                }
                RunPhase.PLANNING, RunPhase.COUNTDOWN, RunPhase.RUNNING ->
                    ZButton("СТОП", onClick = actions::onCancelRun, danger = run.phase == RunPhase.COUNTDOWN, primary = false, modifier = Modifier.fillMaxWidth())
                RunPhase.DONE, RunPhase.CANCELLED ->
                    ZButton("ЗАКРЫТЬ", onClick = actions::onDismissRun, primary = false, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Waveform(level: Float, time: Float) {
    Canvas(Modifier.fillMaxWidth().height(44.dp)) {
        val n = 32
        val gap = size.width / n
        val w = gap * 0.32f
        for (i in 0 until n) {
            val wave = abs(sin(i * 0.55f + time * 5f) * sin(i * 0.23f - time * 2.3f))
            val h = size.height * (0.08f + (0.25f + 0.75f * level.coerceIn(0f, 1f)) * wave * 0.92f)
            drawRoundRect(Zc.Amber, Offset(i * gap + (gap - w) / 2, (size.height - h) / 2), Size(w, h), CornerRadius(w / 2))
        }
    }
}

@Composable
private fun Countdown(secondsLeft: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Звонок или сообщение уйдёт через $secondsLeft с. Не то — жми «Стоп».", color = Zc.AmberPale, fontFamily = ZFont.Sans, fontSize = 14.sp)
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Zc.Track)) {
            Box(Modifier.fillMaxWidth(secondsLeft / 3f).height(3.dp).background(Zc.Amber))
        }
    }
}

@Composable
private fun StepRow(s: AgentStep) {
    val (mark, markColor, resultColor) = when (s.status) {
        StepStatus.PENDING -> Triple("··", Zc.Dim, Zc.Dim)
        StepStatus.RUNNING -> Triple("▸", Zc.Amber, Zc.Dim)
        StepStatus.OK -> Triple("ok", Zc.Ok, Zc.TextSoft)
        StepStatus.WARN -> Triple("!", Zc.Amber, Zc.Amber)
        StepStatus.ERR -> Triple("e", Zc.ErrSoft, Zc.ErrSoft)
        StepStatus.SKIPPED -> Triple("—", Zc.Dim, Zc.Dim)
    }
    val bad = s.status == StepStatus.ERR
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (bad) Zc.ErrBg else Zc.PanelDeep)
            .border(1.dp, if (bad) Zc.ErrLine else Zc.Line, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(mark, color = markColor, fontFamily = ZFont.Mono, fontSize = 12.sp, modifier = Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(s.command, color = Zc.Amber, fontFamily = ZFont.Mono, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val result = when (s.status) { StepStatus.PENDING -> "в очереди"; StepStatus.RUNNING -> "выполняю…"; else -> s.result }
            if (result.isNotEmpty()) Text(result, color = resultColor, fontFamily = ZFont.Sans, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
