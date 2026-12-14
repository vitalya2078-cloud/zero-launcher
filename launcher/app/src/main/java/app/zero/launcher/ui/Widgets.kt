package app.zero.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Flat button. Primary: solid accent. Secondary: hairline outline. No gradients. */
@Composable
fun ZButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true, danger: Boolean = false) {
    val shape = RoundedCornerShape(6.dp)
    val look = when {
        danger -> Modifier.background(Zc.Err, shape)
        primary -> Modifier.background(Zc.Amber, shape)
        else -> Modifier.border(1.dp, Zc.Line, shape)
    }
    Box(
        modifier.defaultMinSize(minHeight = 44.dp).clip(shape).then(look)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = if (primary || danger) Zc.Bg1 else Zc.Text, fontFamily = ZFont.Sans,
            fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center,
        )
    }
}
