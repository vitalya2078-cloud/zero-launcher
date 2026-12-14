package app.zero.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import app.zero.launcher.model.AnimMode
import kotlinx.coroutines.delay

/** Whether animations may run right now: the screen is visible and the user allows them. */
data class AnimBudget(val mode: AnimMode, val visible: Boolean) {
    val running: Boolean get() = visible && mode != AnimMode.OFF
}

val LocalAnimBudget = staticCompositionLocalOf { AnimBudget(AnimMode.FULL, true) }

/**
 * One shared clock (seconds) for every looping animation on the home screen.
 * FULL: every frame. ECO: ~12 fps. OFF or screen hidden: frozen, so the GPU sleeps.
 * [fixedTime] freezes time for screenshot tests.
 */
@Composable
fun rememberAnimTime(budget: AnimBudget, fixedTime: Float? = null): State<Float> {
    val t = remember { mutableFloatStateOf(fixedTime ?: 0f) }
    LaunchedEffect(budget, fixedTime) {
        if (fixedTime != null || !budget.running) return@LaunchedEffect
        var last = 0L
        if (budget.mode == AnimMode.FULL) {
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) t.floatValue += (now - last) / 1e9f
                    last = now
                }
            }
        } else {
            while (true) {
                delay(83)
                t.floatValue += 0.083f
            }
        }
    }
    return t
}
