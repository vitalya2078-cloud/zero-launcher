package app.zero.launcher.agent

import app.zero.launcher.model.Command
import app.zero.launcher.model.SettingsPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional "brain": any OpenAI-compatible chat endpoint (local server, Ollama, cloud).
 * It only translates free text into one [Command]; execution and confirmation stay on the phone.
 */
class LlmClient(private val baseUrl: String, private val model: String, private val apiKey: String) {

    suspend fun interpret(userText: String): Command = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                .put(JSONObject().put("role", "user").put("content", userText)))
        val url = URL(baseUrl.trimEnd('/') + "/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8000
            readTimeout = 25000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val content = JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            parseAction(content) ?: Command.Unknown(userText)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        val SYSTEM_PROMPT = """
            Ты ZERO, голосовой ассистент телефона. Переведи просьбу пользователя в ОДНО действие.
            Ответь только JSON-объектом без пояснений:
            {"action": "...", "args": {...}}
            Действия:
            open_app {"name"}; call {"contact"}; sms {"contact","text"}; flashlight {"on": true|false};
            alarm {"hour","minute"}; timer {"seconds"}; settings {"panel": wifi|bluetooth|display|sound|battery|main};
            search {"query"}; time {}; date {}; battery {}; say {"text"} — короткий ответ, если действие не нужно.
        """.trimIndent()

        /** Extracts the first JSON object from the model's reply and maps it to a command. */
        fun parseAction(content: String): Command? {
            val start = content.indexOf('{')
            val end = content.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            val obj = runCatching { JSONObject(content.substring(start, end + 1)) }.getOrNull() ?: return null
            val a = obj.optJSONObject("args") ?: JSONObject()
            return when (obj.optString("action")) {
                "open_app" -> a.optString("name").takeIf { it.isNotBlank() }?.let { Command.OpenApp(it) }
                "call" -> a.optString("contact").takeIf { it.isNotBlank() }?.let { Command.Call(it) }
                "sms" -> {
                    val c = a.optString("contact"); val t = a.optString("text")
                    if (c.isNotBlank() && t.isNotBlank()) Command.Sms(c, t) else null
                }
                "flashlight" -> Command.Flashlight(if (a.has("on")) a.optBoolean("on") else null)
                "alarm" -> {
                    val h = a.optInt("hour", -1); val m = a.optInt("minute", 0)
                    if (h in 0..23 && m in 0..59) Command.SetAlarm(h, m) else null
                }
                "timer" -> a.optInt("seconds", 0).takeIf { it > 0 }?.let { Command.Timer(it) }
                "settings" -> Command.OpenSettings(
                    runCatching { SettingsPanel.valueOf(a.optString("panel", "main").uppercase()) }.getOrDefault(SettingsPanel.MAIN)
                )
                "search" -> a.optString("query").takeIf { it.isNotBlank() }?.let { Command.WebSearch(it) }
                "time" -> Command.TellTime
                "date" -> Command.TellDate
                "battery" -> Command.TellBattery
                "say" -> a.optString("text").takeIf { it.isNotBlank() }?.let { Command.Say(it.take(300)) }
                else -> null
            }
        }
    }
}
