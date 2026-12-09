package com.astrosodo.roxy

import android.content.Context
import android.content.SharedPreferences

data class SearchEngine(val name: String, val template: String)

object RoxyPrefs {
    val ENGINES = listOf(
        SearchEngine("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        SearchEngine("Brave", "https://search.brave.com/search?q=%s"),
        SearchEngine("Startpage", "https://www.startpage.com/sp/search?query=%s"),
        SearchEngine("Google", "https://www.google.com/search?q=%s"),
        SearchEngine("Bing", "https://www.bing.com/search?q=%s"),
        SearchEngine("Ecosia", "https://www.ecosia.org/search?q=%s")
    )

    val ACCENTS = listOf("#7C4DFF", "#00BFA5", "#F06292", "#2962FF", "#FF6D00")

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("roxy_prefs", Context.MODE_PRIVATE)
    }

    private fun get(key: String, default: Boolean) = prefs.getBoolean(key, default)
    private fun get(key: String, default: Int) = prefs.getInt(key, default)
    private fun get(key: String, default: String) = prefs.getString(key, default) ?: default
    var engineIndex: Int
        get() = get("engine_index", 0).coerceIn(0, ENGINES.lastIndex)
        set(value) { prefs.edit().putInt("engine_index", value).apply() }

    var customEngine: String
        get() = get("custom_engine", "https://duckduckgo.com/?q=%s")
        set(value) { prefs.edit().putString("custom_engine", value).apply() }

    var useCustomEngine: Boolean
        get() = get("use_custom_engine", false)
        set(value) { prefs.edit().putBoolean("use_custom_engine", value).apply() }

    var trackingProtection: Boolean
        get() = get("tracking_protection", true)
        set(value) { prefs.edit().putBoolean("tracking_protection", value).apply() }

    var blockThirdPartyCookies: Boolean
        get() = get("block_3p_cookies", true)
        set(value) { prefs.edit().putBoolean("block_3p_cookies", value).apply() }

    var httpsOnly: Boolean
        get() = get("https_only", false)
        set(value) { prefs.edit().putBoolean("https_only", value).apply() }

    var javascript: Boolean
        get() = get("javascript", true)
        set(value) { prefs.edit().putBoolean("javascript", value).apply() }

    var clearOnExit: Boolean
        get() = get("clear_on_exit", false)
        set(value) { prefs.edit().putBoolean("clear_on_exit", value).apply() }

    var darkMode: Int
        get() = get("dark_mode", 0)
        set(value) { prefs.edit().putInt("dark_mode", value).apply() }

    var accentIndex: Int
        get() = get("accent_index", 0).coerceIn(0, ACCENTS.lastIndex)
        set(value) { prefs.edit().putInt("accent_index", value).apply() }

    var showTabBar: Boolean
        get() = get("show_tab_bar", true)
        set(value) { prefs.edit().putBoolean("show_tab_bar", value).apply() }

    var bottomToolbar: Boolean
        get() = get("bottom_toolbar", false)
        set(value) { prefs.edit().putBoolean("bottom_toolbar", value).apply() }

    var textSize: Int
        get() = get("text_size", 100)
        set(value) { prefs.edit().putInt("text_size", value).apply() }

    var homepage: String
        get() = get("homepage", "about:blank")
        set(value) { prefs.edit().putString("homepage", value).apply() }

    var language: String
        get() = get("language", "system")
        set(value) { prefs.edit().putString("language", value).apply() }

    fun currentEngine(): SearchEngine =
        if (useCustomEngine) SearchEngine("Custom", customEngine) else ENGINES[engineIndex]
}
