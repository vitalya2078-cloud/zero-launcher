package app.zero.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.PendingConfirm
import kotlin.math.sin

/** All apps as a 4-column grid: frequent apps on top, search at the bottom under the thumb. */
@Composable
fun AppDrawer(apps: List<AppEntry>, frequent: List<AppEntry>, dock: List<AppEntry>, actions: HomeActions, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.contains(q) }
    }
    val showFrequent = query.isBlank() && frequent.isNotEmpty()
    val dockKeys = remember(dock) { dock.map { it.key }.toSet() }

    Column(Modifier.fillMaxSize().background(Zc.Bg1).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp).pointerInput(Unit) {
                var dy = 0f
                detectVerticalDragGestures(onDragStart = { dy = 0f }, onDragEnd = { if (dy > 120f) onClose() }) { _, d -> dy += d }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Приложения", color = Zc.Text, fontFamily = ZFont.Sans, fontWeight = FontWeight.Light, fontSize = 28.sp)
                Text("${apps.size} · удерживай иконку для меню", color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 11.sp)
            }
            IconButton(ZIcons.Close, "Закрыть", onClick = onClose)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (showFrequent) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "fh") { GridHeader("ЧАСТЫЕ") }
                items(frequent.take(4), key = { "f" + it.key }) { app -> GridApp(app, app.key in dockKeys, actions, onClose) }
                item(span = { GridItemSpan(maxLineSpan) }, key = "div") {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(Zc.Line))
                }
            }
            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    Text("Ничего не найдено. Нажми ↵, чтобы спросить ZERO", color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 14.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
                }
            }
            items(filtered, key = { it.key }) { app -> GridApp(app, app.key in dockKeys, actions, onClose) }
        }

        // Search lives at the bottom, where the thumb is.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ZTextField(query, { query = it }, "поиск или команда", Modifier.weight(1f), imeAction = ImeAction.Go, leading = ZIcons.Search) {
                val first = filtered.firstOrNull()
                when {
                    first != null -> { actions.onLaunch(first); onClose() }
                    query.isNotBlank() -> { actions.onSubmit(query); onClose() }
                }
            }
            RoundIconButton(ZIcons.Mic, "Голосовая команда") { onClose(); actions.onVoiceStart() }
        }
    }
}

@Composable
private fun GridHeader(text: String) =
    Text(text, color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.padding(start = 8.dp))

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridApp(app: AppEntry, inDock: Boolean, actions: HomeActions, onLaunched: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .combinedClickable(onClickLabel = app.label, onClick = { actions.onLaunch(app); onLaunched() }, onLongClick = { menu = true })
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ZAppIcon(app, actions::icon, 56.dp)
            Text(app.label, color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 2.dp))
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = Zc.Panel) {
            DropdownMenuItem(text = { Text(if (inDock) "Убрать из дока" else "В док", color = Zc.Text, fontFamily = ZFont.Sans) },
                onClick = { menu = false; actions.onToggleDock(app) })
            DropdownMenuItem(text = { Text("О приложении", color = Zc.Text, fontFamily = ZFont.Sans) },
                onClick = { menu = false; actions.onAppInfo(app) })
        }
    }
}

/** Plain icon button, 44dp touch target. */
@Composable
fun IconButton(icon: ImageVector, label: String, tint: Color = Zc.Dim, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp)) }
}

/** Filled round amber button with an icon. */
@Composable
fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Zc.Amber)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Zc.Bg1, modifier = Modifier.size(22.dp)) }
}

/** Styled single-line input. */
@Composable
fun ZTextField(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done, secret: Boolean = false, focus: FocusRequester? = null,
    leading: ImageVector? = null, onAction: () -> Unit = {},
) {
    val shape = RoundedCornerShape(if (leading != null) 24.dp else 6.dp)
    Row(modifier.height(48.dp).clip(shape).background(Zc.PanelDeep).border(1.dp, Zc.Line, shape).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      if (leading != null) Icon(leading, null, tint = Zc.Faint, modifier = Modifier.size(20.dp))
      Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, color = Zc.Faint, fontFamily = ZFont.Sans, fontSize = 15.sp)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 15.sp),
            cursorBrush = SolidColor(Zc.Amber),
            visualTransformation = if (secret) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(onAny = { onAction() }),
            modifier = Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier),
        )
      }
    }
}

/** Text command input, opened by tapping the core. */
@Composable
fun CommandBar(onSubmit: (String) -> Unit, onVoice: () -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier.fillMaxSize().background(Color(0xB30A0D11))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .background(Zc.Panel, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .border(1.dp, Zc.Line, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("КОМАНДА ДЛЯ ZERO", color = Zc.Amber, fontFamily = ZFont.Mono, fontSize = 11.sp, letterSpacing = 2.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZTextField(text, { text = it }, "например: позвони маме", Modifier.weight(1f), ImeAction.Send, focus = focus, leading = ZIcons.Keyboard) { onSubmit(text) }
                IconButton(ZIcons.Mic, "Голос", tint = Zc.Amber, onClick = onVoice)
                RoundIconButton(ZIcons.Send, "Выполнить") { onSubmit(text) }
            }
        }
    }
}

/** Mandatory confirmation for calls, SMS and other sensitive actions. */
@Composable
fun ConfirmOverlay(p: PendingConfirm, time: Float, onAnswer: (Boolean) -> Unit) {
    val glow = 0.55f + 0.45f * sin(time * 3.2f)
    Box(
        Modifier.fillMaxSize().background(Color(0xCC07090C))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.padding(24.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Zc.Panel)
                .border(1.dp, Zc.Orange.copy(alpha = glow), RoundedCornerShape(8.dp)).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("ПОДТВЕРДИТЕ ДЕЙСТВИЕ", color = Zc.Orange, fontFamily = ZFont.Mono, fontSize = 12.sp, letterSpacing = 2.sp)
            Text(p.title.lowercase().replaceFirstChar { it.uppercase() }, color = Zc.Text, fontFamily = ZFont.Sans, fontWeight = FontWeight.Light, fontSize = 30.sp, textAlign = TextAlign.Center)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Zc.PanelDeep).border(1.dp, Zc.Line, RoundedCornerShape(6.dp)).padding(14.dp)) {
                Text(p.detail, color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 17.sp, lineHeight = 24.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ZButton("ОТМЕНА", onClick = { onAnswer(false) }, primary = false, modifier = Modifier.weight(1f))
                ZButton("ВЫПОЛНИТЬ", onClick = { onAnswer(true) }, modifier = Modifier.weight(1f))
            }
        }
    }
}
