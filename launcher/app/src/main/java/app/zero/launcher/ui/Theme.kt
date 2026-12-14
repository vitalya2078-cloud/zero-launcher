package app.zero.launcher.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.zero.launcher.R
import app.zero.launcher.model.CoreState

/**
 * "Reactor" palette, restrained: neutral graphite, warm off-white text, ONE amber accent used
 * only for what is active or interactive. Orange and red are reserved for confirm/error.
 */
object Zc {
    val Bg0 = Color(0xFF111316)
    val Bg1 = Color(0xFF0A0B0D)
    val Panel = Color(0xFF14161A)
    val PanelDeep = Color(0xFF0D0E11)
    val Line = Color(0xFF25282D)
    val Track = Color(0xFF1D2024)
    val Amber = Color(0xFFD9A54C)
    val AmberSoft = Color(0xFFC9B48E)
    val AmberPale = Color(0xFFECE6DA)
    val Orange = Color(0xFFE07A45)
    val Blue = Color(0xFF7DB9DA)
    val BluePale = Color(0xFFC6E2F0)
    val Text = Color(0xFFE6E3DD)
    val Dim = Color(0xFF8D9096)
    val Faint = Color(0xFF5E6268)
    val Ok = Color(0xFF79C48F)
    val Err = Color(0xFFE0564F)
    val ErrSoft = Color(0xFFF08A84)
    val ErrBg = Color(0xFF1A1312)
    val ErrLine = Color(0xFF4A2724)
    /** Active tile / selected chip: dark amber fill with a muted amber outline. */
    val AmberBg = Color(0xFF1F1A10)
    val AmberLine = Color(0xFF6B5527)
    val TextSoft = Color(0xFFB9B6B0)

    val background = Brush.verticalGradient(listOf(Bg0, Color(0xFF0D0F11), Bg1))

    /** Core glow colour for each state. */
    fun core(state: CoreState): Color = when (state) {
        CoreState.IDLE -> Blue
        CoreState.LISTENING -> BluePale
        CoreState.THINKING -> Amber
        CoreState.CONFIRM -> Orange
        CoreState.ERROR -> Err
    }

    /** Outer ring colour for each state. */
    fun ring(state: CoreState): Color = when (state) {
        CoreState.IDLE -> Dim
        CoreState.THINKING -> Amber
        CoreState.LISTENING -> Blue
        CoreState.CONFIRM -> Orange
        CoreState.ERROR -> Err
    }
}

object ZFont {
    val Sans = FontFamily(
        Font(R.font.plex_light, FontWeight.Light),
        Font(R.font.plex_regular, FontWeight.Normal),
        Font(R.font.plex_medium, FontWeight.Medium),
        Font(R.font.plex_semibold, FontWeight.SemiBold),
    )
    val Mono = FontFamily(
        Font(R.font.jbmono_regular, FontWeight.Normal),
        Font(R.font.jbmono_medium, FontWeight.Medium),
    )
}
