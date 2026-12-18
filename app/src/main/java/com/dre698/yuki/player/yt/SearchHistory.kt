package com.dre698.yuki.player.yt

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The searches typed in the YouTube tab, newest first. */
class SearchHistory(context: Context) {
    private val prefs = context.getSharedPreferences("yt_search_history", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<String>> = _items

    private fun load(): List<String> = prefs.getString(KEY, "").orEmpty().split('\n').filter { it.isNotBlank() }

    private fun save(list: List<String>) {
        _items.value = list
        prefs.edit().putString(KEY, list.joinToString("\n")).apply()
    }

    /** Reads the list again, after a restore wrote it. */
    fun reload() { _items.value = load() }

    fun add(query: String) {
        val q = query.trim().replace('\n', ' ')
        if (q.isEmpty()) return
        save((listOf(q) + _items.value.filterNot { it.equals(q, ignoreCase = true) }).take(MAX))
    }

    fun remove(query: String) = save(_items.value - query)

    fun clear() = save(emptyList())

    private companion object {
        const val KEY = "items"
        const val MAX = 30
    }
}
