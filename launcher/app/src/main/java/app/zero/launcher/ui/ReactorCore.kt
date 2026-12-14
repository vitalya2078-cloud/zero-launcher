package app.zero.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.zero.launcher.model.CoreState
import app.zero.launcher.model.NotificationLamp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The reactor. Everything is drawn on one Canvas from a single time value, so a frame costs
 * one draw pass and nothing is allocated per frame except paths for the triangle.
 *
 * @param time seconds from the shared anim clock
 * @param ignition 0..1 start-up progress (1 = fully lit)
 * @param level microphone level 0..1 for the oscilloscope ring
 */
@Composable
fun ReactorCore(
    state: CoreState,
    time: Float,
    ignition: Float,
    level: Float,
    lamps: List<NotificationLamp>,
    size: Dp,
    onTap: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val holding = remember { booleanArrayOf(false) }
    Box(
        modifier
            .size(size)
            .semantics {
                contentDescription = "Ядро ZERO. Удерживай и говори. Нажми для текстовой команды"
                onClick("Текстовая команда") { onTap(); true }
                onLongClick("Голосовая команда") { onHoldStart(); true }
            }
            // Push-to-talk: hold to speak, release to run. A short tap opens the keyboard.
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = { holding[0] = true; onHoldStart() },
                    onPress = {
                        tryAwaitRelease()
                        if (holding[0]) { holding[0] = false; onHoldEnd() }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            drawReactor(state, time, ignition, level)
            drawLamps(lamps, time, ignition)
        }
    }
}

private fun stage(ignition: Float, from: Float, to: Float) = ((ignition - from) / (to - from)).coerceIn(0f, 1f)

private fun DrawScope.drawReactor(state: CoreState, t: Float, ignition: Float, level: Float) {
    val c = center
    val r = size.minDimension / 2f
    val ringColor = Zc.ring(state)
    val coreColor = Zc.core(state)
    val speed = when (state) {
        CoreState.LISTENING -> 3.2f
        CoreState.THINKING -> 2.4f
        CoreState.CONFIRM -> 1.6f
        else -> 1f
    }

    // 1. Tick ring (120 ticks). In LISTENING it becomes an oscilloscope driven by the mic level.
    val s1 = stage(ignition, 0f, 0.35f)
    val ticks = 120
    val litTicks = (ticks * s1).toInt()
    val baseRot = t * 9f
    for (i in 0 until litTicks) {
        val a = (i * 360f / ticks + baseRot) * (PI / 180).toFloat()
        val major = i % 10 == 0
        var len = if (major) r * 0.075f else r * 0.04f
        if (state == CoreState.LISTENING) {
            val wave = abs(sin(i * 0.45f + t * 9f) * cos(i * 0.17f - t * 5f))
            len += r * (0.02f + 0.16f * level) * wave
        }
        val outer = r * 0.985f
        val inner = outer - len
        drawLine(
            color = ringColor.copy(alpha = if (major) 0.75f else 0.3f),
            start = Offset(c.x + cos(a) * inner, c.y + sin(a) * inner),
            end = Offset(c.x + cos(a) * outer, c.y + sin(a) * outer),
            strokeWidth = if (major) 1.6f * density else 1f * density,
            cap = StrokeCap.Round,
        )
    }

    // 2. Static frame ring.
    val s2 = stage(ignition, 0.2f, 0.55f)
    drawCircle(Zc.Line.copy(alpha = s2), radius = r * 0.86f, style = Stroke(1f * density))

    // 3. Segmented counter-rotating ring.
    val segR = r * 0.77f
    rotate(-t * 26f * speed, c) {
        val segs = 8
        for (i in 0 until segs) {
            drawArc(
                color = (if (state == CoreState.IDLE) Zc.Amber else ringColor).copy(alpha = 0.55f * s2),
                startAngle = i * 360f / segs,
                sweepAngle = 360f / segs * 0.62f * s2,
                useCenter = false,
                topLeft = Offset(c.x - segR, c.y - segR),
                size = androidx.compose.ui.geometry.Size(segR * 2, segR * 2),
                style = Stroke(1.8f * density),
            )
        }
    }

    // 4. Fast scanning arc.
    val s3 = stage(ignition, 0.4f, 0.75f)
    val scanR = r * 0.65f
    rotate(t * 72f * speed, c) {
        drawArc(
            brush = Brush.sweepGradient(listOf(Color.Transparent, ringColor.copy(alpha = s3)), center = c),
            startAngle = 0f, sweepAngle = 70f, useCenter = false,
            topLeft = Offset(c.x - scanR, c.y - scanR),
            size = androidx.compose.ui.geometry.Size(scanR * 2, scanR * 2),
            style = Stroke(1.6f * density, cap = StrokeCap.Round),
        )
    }

    // 5. Core: dark disc, triangle, glowing heart.
    val s4 = stage(ignition, 0.6f, 1f)
    val pulseHz = when (state) {
        CoreState.CONFIRM -> 2.2f
        CoreState.ERROR -> 3f
        CoreState.LISTENING -> 1.6f + level * 2f
        CoreState.THINKING -> 1.4f
        CoreState.IDLE -> 0.38f
    }
    val pulse = 0.5f + 0.5f * sin(t * pulseHz * 2f * PI.toFloat())
    val discR = r * 0.5f
    drawCircle(Color(0xFF0E161C).copy(alpha = s4.coerceAtLeast(0.6f)), discR, c)
    drawCircle(coreColor.copy(alpha = 0.3f * s4), discR, c, style = Stroke(1f * density))

    // Soft glow.
    drawCircle(
        brush = Brush.radialGradient(
            listOf(coreColor.copy(alpha = (0.16f + 0.12f * pulse) * s4), Color.Transparent),
            center = c, radius = discR * 1.15f
        ),
        radius = discR * 1.15f, center = c,
    )

    // Triangle.
    val triR = discR * 0.78f
    val path = Path().apply {
        for (k in 0..2) {
            val a = (-90f + k * 120f) * (PI / 180).toFloat()
            val p = Offset(c.x + cos(a) * triR, c.y + sin(a) * triR)
            if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(path, coreColor.copy(alpha = 0.12f * s4), style = Stroke(5f * density))
    drawPath(path, coreColor.copy(alpha = 0.9f * s4), style = Stroke(1.4f * density))

    // Heart.
    val heartR = discR * (0.22f + 0.03f * pulse)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(lerp(coreColor, Color.White, 0.7f), coreColor.copy(alpha = 0.55f), coreColor.copy(alpha = 0f)),
            center = c, radius = heartR * 1.6f
        ),
        radius = heartR * 1.6f * s4, center = c,
    )
}

/** Notification lamps on the lower arc of the reactor; labels are shown under the reactor by the caller. */
private fun DrawScope.drawLamps(lamps: List<NotificationLamp>, t: Float, ignition: Float) {
    if (ignition < 1f) return
    val c = center
    val r = size.minDimension / 2f * 0.915f
    val slots = 8
    for (i in 0 until slots) {
        val angle = (35f + i * (110f / (slots - 1))) * (PI / 180).toFloat()
        val p = Offset(c.x + cos(angle) * r, c.y + sin(angle) * r)
        val lamp = lamps.getOrNull(i)
        if (lamp == null) {
            drawCircle(Zc.Line, 2f * density, p)
        } else {
            val blink = 0.75f + 0.25f * sin(t * 2.4f + i)
            drawCircle(Zc.Amber.copy(alpha = 0.18f * blink), 6f * density, p)
            drawCircle(Zc.Amber.copy(alpha = blink), 2.8f * density, p)
        }
    }
}
