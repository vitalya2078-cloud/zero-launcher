package app.zero.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import app.zero.launcher.model.AccessId
import app.zero.launcher.model.AccessItem
import app.zero.launcher.model.AnimMode
import app.zero.launcher.model.BoardItem

data class SettingsState(
    val animMode: AnimMode,
    val themedIcons: Boolean,
    val speak: Boolean,
    val access: List<AccessItem>,
    val board: List<BoardItem>,
    val llmUrl: String,
    val llmModel: String,
    val llmKeySet: Boolean,
    val version: String,
)

interface SettingsActions {
    fun setAnimMode(mode: AnimMode)
    fun setThemedIcons(on: Boolean)
    fun setSpeak(on: Boolean)
    fun openAccess(id: AccessId)
    fun setBoard(items: List<BoardItem>)
    fun saveLlm(url: String, model: String, key: String?)
    fun close()
}

@Composable
fun SettingsScreen(s: SettingsState, a: SettingsActions) {
    var url by remember(s.llmUrl) { mutableStateOf(s.llmUrl) }
    var model by remember(s.llmModel) { mutableStateOf(s.llmModel) }
    var key by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Zc.Bg1).statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Настройки", color = Zc.Text, fontFamily = ZFont.Sans, fontWeight = FontWeight.Light, fontSize = 28.sp, modifier = Modifier.weight(1f))
            ZButton("ГОТОВО", onClick = a::close)
        }

        Section("АНИМАЦИИ") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(AnimMode.FULL to "ПОЛНЫЕ", AnimMode.ECO to "ЭКО", AnimMode.OFF to "ВЫКЛ").forEach { (m, label) ->
                    Segment(label, s.animMode == m, Modifier.weight(1f)) { a.setAnimMode(m) }
                }
            }
            Hint(when (s.animMode) {
                AnimMode.FULL -> "Плавно, 60 кадров. Работает только пока лаунчер на экране."
                AnimMode.ECO -> "Около 12 кадров в секунду: меньше нагрузки на батарею."
                AnimMode.OFF -> "Всё статично. Минимальный расход."
            })
        }

        Section("ИКОНКИ") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Segment("СТИЛЬ ZERO", s.themedIcons, Modifier.weight(1f)) { a.setThemedIcons(true) }
                Segment("ОРИГИНАЛ", !s.themedIcons, Modifier.weight(1f)) { a.setThemedIcons(false) }
            }
            Hint("Стиль ZERO: знакомые приложения получают иконки реактора, остальные перекрашиваются в янтарный.")
        }

        Section("ДОСТУП") {
            val granted = s.access.count { it.granted }
            Hint("Выдано $granted из ${s.access.size}. Нажми на строку, чтобы выдать.")
            s.access.forEach { item ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = !item.granted || item.id == AccessId.LAUNCHER, role = Role.Button) { a.openAccess(item.id) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(accessTitle(item.id), color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 15.sp)
                        Text(accessWhy(item.id), color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 12.sp)
                    }
                    val ok = item.granted
                    Text(
                        when { ok && item.id == AccessId.SHIZUKU -> "установлен"; ok -> "есть"; item.id == AccessId.SHIZUKU -> "нет"; else -> "выдать" },
                        color = if (ok) Zc.Ok else Zc.Amber, fontFamily = ZFont.Mono, fontSize = 12.sp,
                    )
                }
            }
        }

        Section("ДОСКА") {
            Hint("Какие блоки показывать и в каком порядке. Док всегда стоит над строкой команд.")
            s.board.forEachIndexed { i, item ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.block.title, color = if (item.visible) Zc.Text else Zc.Dim, fontFamily = ZFont.Sans, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    MoveButton(ZIcons.Up, "Выше: ${item.block.title}", enabled = i > 0) {
                        a.setBoard(s.board.toMutableList().apply { add(i - 1, removeAt(i)) })
                    }
                    MoveButton(ZIcons.Down, "Ниже: ${item.block.title}", enabled = i < s.board.lastIndex) {
                        a.setBoard(s.board.toMutableList().apply { add(i + 1, removeAt(i)) })
                    }
                    Segment(if (item.visible) "ВКЛ" else "ВЫКЛ", item.visible, Modifier.size(width = 76.dp, height = 44.dp)) {
                        a.setBoard(s.board.toMutableList().apply { set(i, item.copy(visible = !item.visible)) })
                    }
                }
            }
        }

        Section("ГОЛОС") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Отвечать голосом", color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Segment(if (s.speak) "ВКЛ" else "ВЫКЛ", s.speak, Modifier) { a.setSpeak(!s.speak) }
            }
            Hint("Нажми микрофон и говори — ZERO выполнит сразу. Можно несколько дел за раз: «выключи фонарик и скажи заряд». Звонки и SMS уходят через 3 секунды, их можно остановить кнопкой «Стоп».")
        }

        Section("МОЗГ (НЕОБЯЗАТЕЛЬНО)") {
            Hint("Простые команды работают без интернета. Для свободной речи подключи любую OpenAI-совместимую модель: свой сервер, Ollama или облако.")
            ZTextField(url, { url = it; saved = false }, "адрес, напр. http://192.168.1.10:11434/v1", Modifier.fillMaxWidth(), ImeAction.Next)
            ZTextField(model, { model = it; saved = false }, "модель", Modifier.fillMaxWidth(), ImeAction.Next)
            ZTextField(key, { key = it; saved = false }, if (s.llmKeySet) "ключ сохранён · введи новый, чтобы заменить" else "ключ API (если нужен)", Modifier.fillMaxWidth(), ImeAction.Done, secret = true)
            ZButton(if (saved) "СОХРАНЕНО ✓" else "СОХРАНИТЬ", onClick = { a.saveLlm(url, model, key.ifBlank { null }); key = ""; saved = true }, modifier = Modifier.fillMaxWidth())
            Hint("Ключ хранится только на телефоне, в закрытой памяти приложения.")
        }

        Text("ZERO Launcher ${s.version}", color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 11.sp)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Zc.Panel).border(1.dp, Zc.Line, RoundedCornerShape(8.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = Zc.Faint, fontFamily = ZFont.Mono, fontSize = 10.sp, letterSpacing = 2.sp)
        content()
    }
}

@Composable
private fun Segment(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.height(44.dp).clip(shape).background(if (selected) Zc.Amber else Zc.PanelDeep).border(1.dp, if (selected) Zc.Amber else Zc.Line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) Zc.Bg1 else Zc.Dim, fontFamily = ZFont.Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun MoveButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (enabled) Zc.TextSoft else Zc.Track, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun Hint(text: String) = Text(text, color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 13.sp, lineHeight = 18.sp)
