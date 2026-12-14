package app.zero.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zero.launcher.model.AppEntry

/** Whether app icons are drawn in ZERO style. Provided once at the root. */
val LocalThemedIcons = staticCompositionLocalOf { true }

/** Original icon → monochrome amber, so third-party icons match the instrument panel. */
private val amberTint = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0.36f, 0.70f, 0.14f, 0f, 10f,
    0.26f, 0.50f, 0.10f, 0f, 4f,
    0.10f, 0.20f, 0.04f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)))

/**
 * App icon in an instrument tile. Themed: known apps get a ZERO glyph, others their own icon
 * tinted amber. Not themed: the original icon, untouched.
 */
@Composable
fun ZAppIcon(app: AppEntry, loader: suspend (AppEntry) -> ImageBitmap?, size: Dp, modifier: Modifier = Modifier) {
    val themed = LocalThemedIcons.current
    val glyph = remember(app.key, themed) { if (themed) ZIcons.forApp(app) else null }
    val shape = RoundedCornerShape(size * 0.24f)
    if (!themed) {
        val bmp by produceState<ImageBitmap?>(null, app.key) { value = loader(app) }
        val b = bmp
        if (b != null) { Image(b, contentDescription = null, modifier = modifier.size(size)); return }
    }
    Box(
        modifier.size(size).clip(shape).background(Zc.Panel).border(1.dp, Zc.Line, shape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            glyph != null -> Icon(glyph, contentDescription = null, tint = Zc.AmberSoft, modifier = Modifier.size(size * 0.46f))
            themed -> {
                val bmp by produceState<ImageBitmap?>(null, app.key) { value = loader(app) }
                val b = bmp
                if (b != null) Image(b, null, Modifier.size(size * 0.62f), colorFilter = amberTint)
                else Letter(app, size)
            }
            else -> Letter(app, size)
        }
    }
}

@Composable
private fun Letter(app: AppEntry, size: Dp) =
    Text(app.label.take(1).uppercase(), color = Zc.Amber, fontFamily = ZFont.Sans, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
