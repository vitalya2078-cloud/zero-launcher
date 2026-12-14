package app.zero.launcher.data

import android.content.Context
import app.zero.launcher.model.AnimMode

/** Small settings store. Lives in the app's private storage. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("zero", Context.MODE_PRIVATE)

    var animMode: AnimMode
        get() = runCatching { AnimMode.valueOf(sp.getString("anim", AnimMode.FULL.name)!!) }.getOrDefault(AnimMode.FULL)
        set(v) = sp.edit().putString("anim", v.name).apply()

    var llmUrl: String
        get() = sp.getString("llm_url", "") ?: ""
        set(v) = sp.edit().putString("llm_url", v.trim()).apply()

    var llmModel: String
        get() = sp.getString("llm_model", "") ?: ""
        set(v) = sp.edit().putString("llm_model", v.trim()).apply()

    var llmKey: String
        get() = sp.getString("llm_key", "") ?: ""
        set(v) = sp.edit().putString("llm_key", v.trim()).apply()

    var speakReplies: Boolean
        get() = sp.getBoolean("speak", true)
        set(v) = sp.edit().putBoolean("speak", v).apply()

    var favorites: List<String>
        get() = sp.getString("favs", null)?.split('|')?.filter { it.isNotBlank() } ?: emptyList()
        set(v) = sp.edit().putString("favs", v.joinToString("|")).apply()

    /** true: ZERO-styled icons; false: original app icons. */
    var themedIcons: Boolean
        get() = sp.getBoolean("themed_icons", true)
        set(v) = sp.edit().putBoolean("themed_icons", v).apply()

    /** How often each app was opened from ZERO, for the "frequent" row. */
    fun launchCounts(): Map<String, Int> =
        sp.getString("launches", null)?.split(';')?.mapNotNull {
            val i = it.lastIndexOf('=')
            if (i <= 0) null else it.substring(0, i) to (it.substring(i + 1).toIntOrNull() ?: 0)
        }?.toMap() ?: emptyMap()

    fun recordLaunch(key: String) {
        val m = launchCounts().toMutableMap()
        m[key] = (m[key] ?: 0) + 1
        // Keep the 40 most used so the string stays small.
        val trimmed = m.entries.sortedByDescending { it.value }.take(40)
        sp.edit().putString("launches", trimmed.joinToString(";") { "${it.key}=${it.value}" }).apply()
    }

    val llmConfigured: Boolean get() = llmUrl.isNotBlank() && llmModel.isNotBlank()
}
