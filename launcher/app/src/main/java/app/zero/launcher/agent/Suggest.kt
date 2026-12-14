package app.zero.launcher.agent

import app.zero.launcher.model.AppEntry

/** One chip above the command line. [app] set: tapping launches it; otherwise [text] goes into the line. */
data class Suggestion(val label: String, val text: String, val app: AppEntry? = null, val complete: Boolean = true)

/** Autocomplete for the command line. Pure and fast: runs on every keystroke. */
object Suggest {
    private val templates = listOf(
        "позвони " to false, "напиши " to false, "открой " to false, "найди " to false,
        "таймер 5 минут" to true, "будильник 7:00" to true,
        "фонарик" to true, "выключи фонарик" to true, "не беспокоить" to true, "автоповорот" to true,
        "заряд" to true, "который час" to true, "какое сегодня число" to true,
        "настройки wi-fi" to true, "bluetooth" to true, "громкость" to true,
    )

    private val defaults = listOf("заряд", "фонарик", "таймер 5 минут", "не беспокоить")

    fun of(query: String, apps: List<AppEntry>, history: List<String>, limit: Int = 6): List<Suggestion> {
        val q = query.trim().lowercase().replace('ё', 'е')
        if (q.isEmpty()) {
            val recent = history.asReversed().map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(3)
            return (recent + defaults).distinct().take(limit).map { Suggestion(it, it) }
        }
        val out = ArrayList<Suggestion>()
        // "открой тел…" / "тел…" → apps
        val appQuery = q.removePrefix("открой ").removePrefix("запусти ").trim()
        if (appQuery.length >= 2) {
            apps.asSequence()
                .map { it to it.label.lowercase().replace('ё', 'е') }
                .filter { (_, l) -> l.startsWith(appQuery) || l.split(' ').any { w -> w.startsWith(appQuery) } }
                .sortedBy { (_, l) -> if (l.startsWith(appQuery)) 0 else 1 }
                .take(3)
                .forEach { (a, _) -> out += Suggestion(a.label, "открой ${a.label}", app = a) }
        }
        templates.filter { (t, _) -> t.startsWith(q) && t.trim() != q }
            .forEach { (t, complete) -> out += Suggestion(t.trim(), t, complete = complete) }
        history.asReversed().filter { it.lowercase().startsWith(q) && it.lowercase() != q }.distinct().take(2)
            .forEach { out += Suggestion(it, it) }
        return out.distinctBy { it.label.lowercase() }.take(limit)
    }
}
