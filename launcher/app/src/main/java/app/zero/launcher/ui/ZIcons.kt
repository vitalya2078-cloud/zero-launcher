package app.zero.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import app.zero.launcher.model.AppEntry

/**
 * ZERO's own line icon set (24×24 grid, 1.8 stroke). Generic symbols drawn for this app,
 * tinted at draw time, so one set serves every colour state.
 */
object ZIcons {
    private val cache = HashMap<String, ImageVector>()

    private fun line(name: String, d: String): ImageVector = cache.getOrPut(name) {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(d),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }

    // ---- Interface ----
    val Mic get() = line("mic", "M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3M5 11a7 7 0 0 0 14 0M12 18v3")
    val Search get() = line("search", "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14M21 21l-5-5")
    val Close get() = line("close", "M6 6l12 12M18 6L6 18")
    val Grid get() = line("grid", "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z")
    val Terminal get() = line("terminal", "M3 5h18v14H3zM7 9l3 3-3 3M12 15h5")
    val Keyboard get() = line("keyboard", "M3 6h18v12H3zM7 10h.01M11 10h.01M15 10h.01M7 14h10")
    val Bolt get() = line("bolt", "M13 2L4 14h7l-1 8 9-12h-7z")
    val Wifi get() = line("wifi", "M2 9a15 15 0 0 1 20 0M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0M12 19.5h.01")
    val Signal get() = line("signal", "M4 20v-3M9 20v-7M14 20v-11M19 20V5")
    val Shield get() = line("shield", "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z")
    val Check get() = line("check", "M5 12l5 5L20 7")
    val Settings get() = Gear
    val Send get() = line("send", "M4 12h14M13 6l6 6-6 6")
    val Bluetooth get() = line("bt", "M7 7l10 10-5 5V2l5 5L7 17")
    val Moon get() = line("moon", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5")
    val Rotate get() = line("rotate", "M3 12a9 9 0 0 1 15-6.7L21 8M21 3v5h-5M21 12a9 9 0 0 1-15 6.7L3 16M3 21v-5h5")
    val Sun get() = line("sun", "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4")
    val Volume get() = line("volume", "M4 9h4l5-4v14l-5-4H4zM17 9a4 4 0 0 1 0 6M19.5 6.5a8 8 0 0 1 0 11")
    val Screenshot get() = line("screenshot", "M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4M9 12h6")
    val Lock get() = line("lock", "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3")
    val Up get() = line("up", "M6 15l6-6 6 6")
    val Down get() = line("down", "M6 9l6 6 6-6")
    val Stop get() = line("stop", "M7 7h10v10H7z")
    val Undo get() = line("undo", "M9 14L4 9l5-5M4 9h10a6 6 0 0 1 0 12h-3")

    // ---- App glyphs ----
    val Phone get() = line("phone", "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2")
    val Message get() = line("message", "M4 5h16v11H9l-5 4z")
    val Camera get() = line("camera", "M3 8h4l2-3h6l2 3h4v11H3zM12 16a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7")
    val Globe get() = line("globe", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M3 12h18M12 3c3 3.5 3 14.5 0 18M12 3c-3 3.5-3 14.5 0 18")
    val Plane get() = line("plane", "M21 4L3 11l6 2.5L11 20l3.5-4.5L19 19zM9 13.5L21 4")
    val Play get() = line("play", "M3 6h18v12H3zM10 9v6l5-3z")
    val Pin get() = line("pin", "M12 21s-7-6.5-7-12a7 7 0 0 1 14 0c0 5.5-7 12-7 12M12 11.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5")
    val Music get() = line("music", "M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0M20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0")
    val Mail get() = line("mail", "M3 5h18v14H3zM3 6l9 7 9-7")
    val Image get() = line("image", "M3 4h18v16H3zM3 16l5-5 4 4 3-3 6 6M16 9h.01")
    /** Settings: three sliders (a gear at this size reads as a sun). */
    val Gear get() = line("sliders", "M4 6h9M17 6h3M15 4v4M4 12h3M11 12h9M9 10v4M4 18h11M19 18h1M17 16v4")
    val Calc get() = line("calc", "M5 2h14v20H5zM8 6h8v4H8zM8 14h.01M12 14h.01M16 14h.01M8 18h.01M12 18h.01M16 18h.01")
    val Clock get() = line("clock", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M12 7v5l3 2")
    val Calendar get() = line("calendar", "M3 5h18v16H3zM3 10h18M8 3v4M16 3v4")
    val Person get() = line("person", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8M4 21c0-4 4-6 8-6s8 2 8 6")
    val Folder get() = line("folder", "M3 6h7l2 2h9v11H3z")
    val Chat get() = line("chat", "M12 3a9 9 0 0 0-7.8 13.5L3 21l4.6-1.2A9 9 0 1 0 12 3M8 12h.01M12 12h.01M16 12h.01")
    val Cart get() = line("cart", "M3 4h2l2.5 11h11L21 7H6.5M9 20h.01M18 20h.01")
    val Card get() = line("card", "M3 6h18v12H3zM3 10h18M7 15h4")
    val Notes get() = line("notes", "M5 3h14v18H5zM8 8h8M8 12h8M8 16h5")
    val People get() = line("people", "M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7M2 20c0-3.5 3-5.5 7-5.5s7 2 7 5.5M16 4a3.5 3.5 0 0 1 0 7M18 14.5c2.5.5 4 2.5 4 5.5")
    val Download get() = line("download", "M12 3v12M7 10l5 5 5-5M4 20h16")
    val Book get() = line("book", "M4 4h7a2 2 0 0 1 2 2v14a2 2 0 0 0-2-2H4zM20 4h-7a2 2 0 0 0-2 2v14a2 2 0 0 1 2-2h7z")
    val Game get() = line("game", "M6 8h12a4 4 0 0 1 4 4v1a4 4 0 0 1-7 2.6L14 15h-4l-1 .6A4 4 0 0 1 2 13v-1a4 4 0 0 1 4-4M7 11v3M5.5 12.5h3M16 12h.01M18 13.5h.01")
    val Heart get() = line("heart", "M12 20s-8-5-8-11a4.5 4.5 0 0 1 8-2.8A4.5 4.5 0 0 1 20 9c0 6-8 11-8 11")
    val Car get() = line("car", "M4 16v-4l2-5h12l2 5v4zM4 16v3h3v-3M17 16v3h3v-3M7.5 13h.01M16.5 13h.01")

    /** Keyword → glyph. Checked against package name and label (lower case). First match wins. */
    private val rules: List<Pair<Regex, () -> ImageVector>> = listOf(
        Regex("telegram|телеграм") to { Plane },
        Regex("whatsapp|viber|signal|messenger|wechat|ватсап") to { Chat },
        Regex("youtube|video|tv\\b|кино|netflix|ivi|okko|кинопоиск|rutube") to { Play },
        Regex("dialer|\\.phone|^phone|телефон|звонки|contacts\\.call") to { Phone },
        Regex("mms|messaging|messages|сообщения|sms") to { Message },
        Regex("camera|камера") to { Camera },
        Regex("chrome|browser|firefox|opera|браузер|samsung\\.android\\.app\\.sbrowser|duckduckgo") to { Globe },
        Regex("maps|карты|navi|2gis|waze") to { Pin },
        Regex("taxi|такси|uber|авто") to { Car },
        Regex("music|spotify|музыка|audio|radio|podcast|soundcloud") to { Music },
        Regex("mail|gmail|почта|outlook") to { Mail },
        Regex("gallery|photos|галерея|фото") to { Image },
        Regex("settings|настройки") to { Gear },
        Regex("calculator|калькулятор") to { Calc },
        Regex("deskclock|clock|часы|alarm|будильник") to { Clock },
        Regex("calendar|календарь") to { Calendar },
        Regex("contacts|контакты") to { Person },
        Regex("files|documents|файлы|filemanager|explorer|проводник") to { Folder },
        Regex("vkontakte|\\bvk\\b|\\.vk\\.|вконтакте|instagram|facebook|tiktok|twitter|threads|social") to { People },
        Regex("sber|bank|банк|tinkoff|т-банк|wallet|pay\\b|кошел") to { Card },
        Regex("notes|keep|заметки|notion|evernote") to { Notes },
        Regex("vending|store|market|ozon|wildberries|shop|магазин|avito|aliexpress") to { Cart },
        Regex("download|torrent|загрузки") to { Download },
        Regex("books|reader|книги|литрес") to { Book },
        Regex("game|игр|steam") to { Game },
        Regex("health|fit|здоров|спорт") to { Heart },
    )

    /** Glyph for an app, or null to fall back to the tinted original icon. */
    fun forApp(app: AppEntry): ImageVector? {
        val hay = (app.packageName + " " + app.label).lowercase()
        return rules.firstOrNull { it.first.containsMatchIn(hay) }?.second?.invoke()
    }
}
