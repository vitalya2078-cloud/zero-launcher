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
import app.zero.launcher.model.AnimMode

data class SettingsState(
    val animMode: AnimMode,
    val themedIcons: Boolean,
    val speak: Boolean,
    val isDefaultLauncher: Boolean,
    val notificationAccess: Boolean,
    val llmUrl: String,
    val llmModel: String,
    val llmKeySet: Boolean,
    val version: String,
)

interface SettingsActions {
    fun setAnimMode(mode: AnimMode)
    fun setThemedIcons(on: Boolean)
    fun setSpeak(on: Boolean)
    fun makeDefaultLauncher()
    fun openNotificationAccess()
    fun requestPermissions()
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

        Section("ЛАУНЧЕР") {
            StatusLine("Основной лаунчер", s.isDefaultLauncher)
            if (!s.isDefaultLauncher) ZButton("СДЕЛАТЬ ОСНОВНЫМ", onClick = a::makeDefaultLauncher, modifier = Modifier.fillMaxWidth())
            StatusLine("Доступ к уведомлениям (лампы реактора)", s.notificationAccess)
            if (!s.notificationAccess) ZButton("ДАТЬ ДОСТУП", onClick = a::openNotificationAccess, primary = false, modifier = Modifier.fillMaxWidth())
            ZButton("РАЗРЕШЕНИЯ: МИКРОФОН, КОНТАКТЫ, ЗВОНКИ, SMS, КАЛЕНДАРЬ", onClick = a::requestPermissions, primary = false, modifier = Modifier.fillMaxWidth())
        }

        Section("ГОЛОС") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Отвечать голосом", color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Segment(if (s.speak) "ВКЛ" else "ВЫКЛ", s.speak, Modifier) { a.setSpeak(!s.speak) }
            }
            Hint("Удерживай реактор и говори, отпусти — команда выполнится сразу, без подтверждения. Напечатанные звонки и SMS по-прежнему подтверждаются.")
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
private fun StatusLine(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Zc.Text, fontFamily = ZFont.Sans, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(if (ok) "● ОК" else "● НЕТ", color = if (ok) Zc.Ok else Zc.Amber, fontFamily = ZFont.Mono, fontSize = 12.sp)
    }
}

@Composable
private fun Hint(text: String) = Text(text, color = Zc.Dim, fontFamily = ZFont.Sans, fontSize = 13.sp, lineHeight = 18.sp)
