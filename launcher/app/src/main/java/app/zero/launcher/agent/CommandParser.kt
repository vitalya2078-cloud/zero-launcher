package app.zero.launcher.agent

import app.zero.launcher.model.Command
import app.zero.launcher.model.QuickKind
import app.zero.launcher.model.SettingsPanel

/**
 * Rule-based understanding of the most common phone commands (Russian first, some English).
 * Works offline and instantly; anything it does not recognise becomes [Command.Unknown]
 * and may be handed to the optional language model.
 */
object CommandParser {

    private val numberWords = mapOf(
        "ноль" to 0, "один" to 1, "одну" to 1, "одна" to 1, "два" to 2, "две" to 2, "три" to 3, "четыре" to 4,
        "пять" to 5, "шесть" to 6, "семь" to 7, "восемь" to 8, "девять" to 9, "десять" to 10,
        "одиннадцать" to 11, "двенадцать" to 12, "пятнадцать" to 15, "двадцать" to 20, "тридцать" to 30,
        "сорок" to 40, "пятьдесят" to 50, "полчаса" to 30,
    )

    private val joiner = Regex("\\s*,?\\s+(?:и|а потом|потом|затем|and then|then)\\s+")

    /**
     * Splits "выключи фонарик и скажи заряд" into separate commands. A phrase is only split
     * when every part is understood on its own, so «напиши маме что я и Петя едем» stays one SMS.
     */
    fun parseMany(raw: String): List<Command> {
        val whole = parse(raw)
        if (whole is Command.Sms || whole is Command.WebSearch || whole is Command.Say) return listOf(whole)
        val parts = normalize(raw).split(joiner).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 2) return listOf(whole)
        val cmds = parts.map { parse(it) }
        return if (cmds.none { it is Command.Unknown }) cmds else listOf(whole)
    }

    fun parse(raw: String): Command {
        val text = normalize(raw)
        if (text.isEmpty()) return Command.Unknown(raw)

        flashlight(text)?.let { return it }
        toggle(text)?.let { return it }
        alarm(text)?.let { return it }
        timer(text)?.let { return it }
        sms(text)?.let { return it }
        call(text)?.let { return it }
        settings(text)?.let { return it }
        info(text)?.let { return it }
        search(text)?.let { return it }
        if (Regex("^(все |список )?приложени[яй]$|^(open )?app drawer$|^меню$").matches(text)) return Command.OpenDrawer
        openApp(text)?.let { return it }
        return Command.Unknown(raw.trim())
    }

    internal fun normalize(s: String): String =
        s.lowercase().replace('ё', 'е')
            .replace(Regex("^(zero|зеро|джарвис|jarvis)[,!. ]*"), "")
            .replace(Regex("^(пожалуйста|please)[, ]+"), "")
            .replace(Regex("[,!?.]+$"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun flashlight(t: String): Command? {
        if (!Regex("фонар|flashlight|torch").containsMatchIn(t)) return null
        return when {
            Regex("выключ|погас|off").containsMatchIn(t) -> Command.Flashlight(false)
            Regex("включ|зажги|\\bon\\b").containsMatchIn(t) -> Command.Flashlight(true)
            else -> Command.Flashlight(null)
        }
    }

    private fun toggle(t: String): Command? {
        val kind = when {
            Regex("не беспокоить|тих(ий|ого) режим|беззвучн|do not disturb").containsMatchIn(t) -> QuickKind.DND
            Regex("автоповорот|поворот экрана|auto-?rotat").containsMatchIn(t) -> QuickKind.ROTATION
            Regex("авто-?яркост|автоматическ\\S* яркост|auto-?brightness").containsMatchIn(t) -> QuickKind.AUTO_BRIGHTNESS
            else -> return null
        }
        val on = when {
            Regex("выключ|отключ|убери|\\boff\\b").containsMatchIn(t) -> false
            Regex("включ|поставь|\\bon\\b").containsMatchIn(t) -> true
            else -> null
        }
        return Command.Toggle(kind, on)
    }

    private fun alarm(t: String): Command? {
        if (!Regex("будильник|разбуди|wake me|alarm").containsMatchIn(t)) return null
        val m = Regex("(\\d{1,2})(?:[:. ](\\d{2}))?").find(t) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
        if (h !in 0..23 || min !in 0..59) return null
        return Command.SetAlarm(h, min)
    }

    private fun timer(t: String): Command? {
        if (!Regex("таймер|timer|засеки").containsMatchIn(t)) return null
        // A number is either digits ("5мин", "5 минут") or a whole word followed by a space ("десять минут").
        val m = Regex("(?:^|\\s)(?:(\\d+)\\s*|([а-я]+)\\s+)(секунд|сек|минут|мин|час|second|minute|hour)").find(t)
        if (m == null) {
            return if (t.contains("полчаса")) Command.Timer(30 * 60) else null
        }
        val n = m.groupValues[1].toIntOrNull() ?: numberWords[m.groupValues[2]] ?: return null
        val unit = m.groupValues[3]
        val secs = when {
            unit.startsWith("сек") || unit.startsWith("second") -> n
            unit.startsWith("мин") || unit.startsWith("minute") -> n * 60
            else -> n * 3600
        }
        return if (secs > 0) Command.Timer(secs) else null
    }

    private val smsRegex = Regex(
        "^(?:напиши|отправь|написать|send)(?: (?:смс|sms|сообщение|эсэмэску|message))?(?: (?:для|to))? (.+?)(?:,? (?:что|текст|:)|:) ?(.+)$"
    )

    private fun sms(t: String): Command? {
        val m = smsRegex.find(t) ?: return null
        val contact = m.groupValues[1].trim()
        val body = m.groupValues[2].trim()
        if (contact.isEmpty() || body.isEmpty()) return null
        return Command.Sms(contact, body)
    }

    private fun call(t: String): Command? {
        val m = Regex("^(?:позвони|набери|звонок|вызови|call)(?: (?:на|номер|to))? (.+)$").find(t) ?: return null
        return Command.Call(m.groupValues[1].trim())
    }

    private fun settings(t: String): Command? {
        val opensSettings = Regex("настройк|settings|открой|включи|выключи|покажи").containsMatchIn(t)
        val panel = when {
            Regex("wi-?fi|вай-?фай|вайфай").containsMatchIn(t) -> SettingsPanel.WIFI
            Regex("bluetooth|блютуз|блютус").containsMatchIn(t) -> SettingsPanel.BLUETOOTH
            Regex("яркост|экран|display").containsMatchIn(t) && opensSettings -> SettingsPanel.DISPLAY
            Regex("звук|громкост|sound").containsMatchIn(t) && opensSettings -> SettingsPanel.SOUND
            Regex("настройки (батаре|аккумулятор)|battery settings").containsMatchIn(t) -> SettingsPanel.BATTERY
            Regex("^(открой )?настройки$|^settings$").matches(t) -> SettingsPanel.MAIN
            else -> return null
        }
        return Command.OpenSettings(panel)
    }

    private fun info(t: String): Command? = when {
        Regex("котор(ый|ой) час|сколько (сейчас )?времени|what time").containsMatchIn(t) -> Command.TellTime
        Regex("какое (сегодня )?число|какой (сегодня )?день|what day|дата").containsMatchIn(t) -> Command.TellDate
        Regex("заряд|батаре|аккумулятор|battery").containsMatchIn(t) -> Command.TellBattery
        else -> null
    }

    private fun search(t: String): Command? {
        val m = Regex("^(?:найди в интернете|найди|поищи|загугли|search(?: for)?|google) (.+)$").find(t) ?: return null
        return Command.WebSearch(m.groupValues[1].trim())
    }

    private fun openApp(t: String): Command? {
        val m = Regex("^(?:открой|запусти|включи|открыть|запустить|open|launch|start)(?: приложение| app)? (.+)$").find(t)
            ?: return null
        return Command.OpenApp(m.groupValues[1].trim())
    }
}
