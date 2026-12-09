package com.astrosodo.roxy

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Entry(val title: String, val url: String)

object HistoryStore {
    private lateinit var prefs: android.content.SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("roxy_data", Context.MODE_PRIVATE)
    }

    fun getAll(kind: String): List<Entry> {
        val key = if (kind == "bookmarks") "bookmarks" else "history"
        val raw = prefs.getString(key, "[]") ?: "[]"
        val result = mutableListOf<Entry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(Entry(o.optString("title", ""), o.optString("url", "")))
            }
        } catch (_: Exception) { }
        return result
    }

    private fun save(kind: String, items: List<Entry>) {
        val arr = JSONArray()
        items.forEach { e ->
            arr.put(JSONObject().put("title", e.title).put("url", e.url))
        }
        val key = if (kind == "bookmarks") "bookmarks" else "history"
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun add(kind: String, title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        val items = getAll(kind).filter { it.url != url }.toMutableList()
        items.add(0, Entry(title.ifBlank { url }, url))
        save(kind, items.take(200))
    }

    fun remove(kind: String, url: String) {
        save(kind, getAll(kind).filter { it.url != url })
    }

    fun has(kind: String, url: String) = getAll(kind).any { it.url == url }

    fun clear(kind: String) = save(kind, emptyList())

    fun clearAll() {
        clear("history")
        clear("bookmarks")
    }
}
