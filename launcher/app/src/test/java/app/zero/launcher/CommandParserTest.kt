package app.zero.launcher

import app.zero.launcher.agent.CommandParser
import app.zero.launcher.agent.ContactNames
import app.zero.launcher.agent.LlmClient
import app.zero.launcher.data.AppMatcher
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.Command
import app.zero.launcher.model.SettingsPanel
import app.zero.launcher.model.Risk
import app.zero.launcher.model.risk
import app.zero.launcher.model.QuickKind
import app.zero.launcher.model.BoardBlock
import app.zero.launcher.data.Prefs
import app.zero.launcher.agent.Suggest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {
    private fun p(s: String) = CommandParser.parse(s)

    @Test fun openApp() {
        assertEquals(Command.OpenApp("телеграм"), p("Открой телеграм"))
        assertEquals(Command.OpenApp("youtube"), p("Zero, запусти YouTube"))
        assertEquals(Command.OpenApp("камеру"), p("открой приложение камеру"))
    }

    @Test fun call() {
        assertEquals(Command.Call("маме"), p("Позвони маме"))
        assertEquals(Command.Call("+7 999 123-45-67"), p("набери +7 999 123-45-67"))
        assertEquals(Risk.RISKY, p("позвони маме").risk)
        assertEquals(Risk.SAFE, p("фонарик").risk)
    }

    @Test fun sms() {
        assertEquals(Command.Sms("маме", "я опоздаю"), p("Напиши маме что я опоздаю"))
        assertEquals(Command.Sms("пете", "буду в 7"), p("отправь смс пете текст буду в 7"))
        assertEquals(Command.Sms("саше", "привет"), p("напиши сообщение саше: привет"))
        assertTrue(p("напиши маме что я опоздаю").risk == Risk.RISKY)
    }

    @Test fun flashlight() {
        assertEquals(Command.Flashlight(true), p("включи фонарик"))
        assertEquals(Command.Flashlight(false), p("Выключи фонарик!"))
        assertEquals(Command.Flashlight(null), p("фонарик"))
    }

    @Test fun alarmAndTimer() {
        assertEquals(Command.SetAlarm(7, 30), p("поставь будильник на 7:30"))
        assertEquals(Command.SetAlarm(6, 0), p("разбуди в 6"))
        assertEquals(Command.Timer(300), p("таймер на 5 минут"))
        assertEquals(Command.Timer(600), p("засеки десять минут"))
        assertEquals(Command.Timer(1800), p("таймер на полчаса"))
    }

    @Test fun settings() {
        assertEquals(Command.OpenSettings(SettingsPanel.WIFI), p("включи вайфай"))
        assertEquals(Command.OpenSettings(SettingsPanel.BLUETOOTH), p("открой настройки блютуз"))
        assertEquals(Command.OpenSettings(SettingsPanel.MAIN), p("открой настройки"))
    }

    @Test fun infoAndSearch() {
        assertEquals(Command.TellTime, p("который час"))
        assertEquals(Command.TellBattery, p("сколько заряда"))
        assertEquals(Command.WebSearch("погода в москве"), p("найди погода в москве"))
        assertEquals(Command.OpenDrawer, p("все приложения"))
    }

    @Test fun unknown() {
        assertTrue(p("расскажи анекдот") is Command.Unknown)
        assertTrue(p("") is Command.Unknown)
    }

    @Test fun contactDeclension() {
        assertTrue("мама" in ContactNames.variants("маме"))
        assertTrue("Саша" in ContactNames.variants("Саше"))
        assertTrue("Иван" in ContactNames.variants("Ивану"))
    }

    @Test fun appMatching() {
        val apps = listOf(
            AppEntry("Telegram", "org.telegram.messenger", "a"),
            AppEntry("YouTube", "com.google.android.youtube", "b"),
            AppEntry("Камера", "com.android.camera", "c"),
            AppEntry("Chrome", "com.android.chrome", "d"),
        )
        assertEquals("Telegram", AppMatcher.best(apps, "телеграм")?.label)
        assertEquals("YouTube", AppMatcher.best(apps, "ютуб")?.label)
        assertEquals("Камера", AppMatcher.best(apps, "камеру")?.label)
        assertEquals("Chrome", AppMatcher.best(apps, "chrome")?.label)
        assertNull(AppMatcher.best(apps, "фотошоп"))
    }

    @Test fun llmReplyParsing() {
        assertEquals(Command.Call("мама"), LlmClient.parseAction("""{"action":"call","args":{"contact":"мама"}}"""))
        assertEquals(Command.SetAlarm(7, 0), LlmClient.parseAction("Вот: ```json\n{\"action\":\"alarm\",\"args\":{\"hour\":7,\"minute\":0}}\n```"))
        assertEquals(Command.Say("Привет"), LlmClient.parseAction("""{"action":"say","args":{"text":"Привет"}}"""))
        assertNull(LlmClient.parseAction("не знаю"))
        assertNull(LlmClient.parseAction("""{"action":"rm -rf","args":{}}"""))
    }

    @Test fun manyCommands() {
        assertEquals(listOf(Command.Flashlight(false), Command.TellBattery), CommandParser.parseMany("выключи фонарик и скажи заряд"))
        assertEquals(listOf(Command.Toggle(QuickKind.DND, true), Command.SetAlarm(7, 30)),
            CommandParser.parseMany("Джарвис, включи не беспокоить, потом поставь будильник на 7:30"))
        // The body of a message keeps its «и».
        assertEquals(listOf(Command.Sms("маме", "я и петя едем")), CommandParser.parseMany("напиши маме что я и петя едем"))
        // Not split when a part is not understood.
        assertEquals(1, CommandParser.parseMany("открой телеграм и что-то непонятное").size)
    }

    @Test fun toggles() {
        assertEquals(Command.Toggle(QuickKind.DND, true), p("включи режим не беспокоить"))
        assertEquals(Command.Toggle(QuickKind.DND, false), p("выключи беззвучный"))
        assertEquals(Command.Toggle(QuickKind.ROTATION, null), p("автоповорот"))
        assertEquals(Command.Toggle(QuickKind.AUTO_BRIGHTNESS, false), p("отключи автояркость"))
    }

    @Test fun suggestions() {
        val apps = listOf(AppEntry("Telegram", "org.telegram.messenger", "M"), AppEntry("Телефон", "com.android.dialer", "M"))
        assertEquals("Telegram", Suggest.of("tel", apps, emptyList()).first().label)
        assertEquals("Телефон", Suggest.of("откр тел".replace("откр", "открой"), apps, emptyList()).first().label)
        assertTrue(Suggest.of("тай", apps, emptyList()).any { it.label == "таймер 5 минут" })
        assertEquals("позвони маме", Suggest.of("", apps, listOf("заряд", "позвони маме")).first().label)
    }

    @Test fun boardLayout() {
        val d = Prefs.decodeBoard(null)
        assertEquals(BoardBlock.STATUS, d.first().block)
        assertTrue(d.first { it.block == BoardBlock.REACTOR }.visible.not())
        val custom = Prefs.decodeBoard("JOURNAL:1,STATUS:0,BOGUS:1")
        assertEquals(listOf(BoardBlock.JOURNAL, BoardBlock.STATUS), custom.take(2).map { it.block })
        assertEquals(BoardBlock.entries.size, custom.size)
    }
}
