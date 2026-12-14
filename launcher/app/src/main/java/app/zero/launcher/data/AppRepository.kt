package app.zero.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.net.Uri
import android.os.Process
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import app.zero.launcher.model.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/** Installed launchable apps, their icons, and launching. */
class AppRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val iconCache = LruCache<String, ImageBitmap>(160)

    suspend fun loadApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val collator = Collator.getInstance(Locale("ru"))
        launcherApps.getActivityList(null, Process.myUserHandle())
            .filter { it.applicationInfo.packageName != context.packageName }
            .map { AppEntry(it.label.toString(), it.componentName.packageName, it.componentName.className) }
            .distinctBy { it.key }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    suspend fun icon(app: AppEntry, sizePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        iconCache.get(app.key)?.let { return@withContext it }
        runCatching {
            val info = launcherApps.resolveActivity(
                Intent(Intent.ACTION_MAIN).setComponent(ComponentName(app.packageName, app.activityName)),
                Process.myUserHandle()
            ) ?: return@runCatching null
            info.getBadgedIcon(0).toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull()?.also { iconCache.put(app.key, it) }
    }

    fun launch(app: AppEntry): Boolean = runCatching {
        launcherApps.startMainActivity(ComponentName(app.packageName, app.activityName), Process.myUserHandle(), null, null)
        true
    }.getOrDefault(false)

    fun openAppInfo(app: AppEntry) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Best fuzzy match of a spoken name against installed apps. */
    fun findApp(apps: List<AppEntry>, query: String): AppEntry? = AppMatcher.best(apps, query)
}

/** Pure matching logic, unit tested. */
object AppMatcher {
    private val translit = mapOf(
        "телеграм" to "telegram", "телеграмм" to "telegram", "ватсап" to "whatsapp", "вотсап" to "whatsapp",
        "ютуб" to "youtube", "ютюб" to "youtube", "хром" to "chrome", "камера" to "camera", "камеру" to "camera",
        "карты" to "maps", "музыка" to "music", "музыку" to "music", "галерея" to "gallery", "галерею" to "gallery",
        "фото" to "photos", "почта" to "mail", "почту" to "mail", "калькулятор" to "calculator",
        "настройки" to "settings", "вк" to "vk", "вконтакте" to "vk", "инстаграм" to "instagram", "тикток" to "tiktok",
        "спотифай" to "spotify", "яндекс" to "yandex", "браузер" to "browser", "часы" to "clock", "контакты" to "contacts",
        "сообщения" to "messages", "телефон" to "phone", "звонки" to "phone", "календарь" to "calendar",
    )

    fun best(apps: List<AppEntry>, rawQuery: String): AppEntry? {
        val q = rawQuery.lowercase().trim()
        if (q.isEmpty()) return null
        val alt = translit[q]
        var best: AppEntry? = null
        var bestScore = 0
        for (app in apps) {
            val label = app.label.lowercase()
            val pkg = app.packageName.lowercase()
            val score = listOfNotNull(q, alt).maxOf { s ->
                when {
                    label == s -> 100
                    label.startsWith(s) -> 80
                    label.split(' ').any { it.startsWith(s) } -> 70
                    label.contains(s) -> 60
                    pkg.contains(s.replace(" ", "")) -> 50
                    s.length >= 4 && label.startsWith(s.dropLast(1)) -> 40 // "телеграма" -> "телеграм"
                    else -> 0
                }
            }
            if (score > bestScore) { bestScore = score; best = app }
        }
        return best
    }
}
