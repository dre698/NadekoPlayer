package com.dre698.nadeko.player.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone

data class Play(val id: Long, val count: Int, val at: Long)

/** What was listened to, newest first, plus the days with at least one play (for the streak). */
class PlayHistory(context: Context) {
    private val prefs = context.getSharedPreferences("nadeko_history", Context.MODE_PRIVATE)

    private val _plays = MutableStateFlow(load())
    val plays: StateFlow<List<Play>> = _plays

    private val _streak = MutableStateFlow(countStreak(days()))
    val streak: StateFlow<Int> = _streak

    /** Plays per local calendar day (see [today]); counting starts from the version that added it. */
    private val _daily = MutableStateFlow(loadDaily())
    val daily: StateFlow<Map<Long, Int>> = _daily

    fun activeDays(): Int = days().size

    fun record(id: Long) {
        val old = _plays.value.firstOrNull { it.id == id }
        val next = (listOf(Play(id, (old?.count ?: 0) + 1, System.currentTimeMillis())) + _plays.value.filter { it.id != id }).take(MAX)
        _plays.value = next
        val days = (days() + today()).sorted().takeLast(MAX_DAYS).toSet()
        _streak.value = countStreak(days)
        val today = today()
        val daily = (_daily.value + (today to ((_daily.value[today] ?: 0) + 1))).toSortedMap().entries.toList().takeLast(MAX_DAYS)
            .associate { it.key to it.value }
        _daily.value = daily
        val arr = JSONArray()
        next.forEach { arr.put(JSONObject().put("i", it.id).put("c", it.count).put("a", it.at)) }
        prefs.edit().putString("plays", arr.toString()).putString("days", days.joinToString(","))
            .putString("daily", daily.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
    }

    private fun load(): List<Play> = runCatching {
        val arr = JSONArray(prefs.getString("plays", "[]"))
        List(arr.length()) { arr.getJSONObject(it).let { o -> Play(o.getLong("i"), o.getInt("c"), o.getLong("a")) } }
    }.getOrDefault(emptyList())

    private fun loadDaily(): Map<Long, Int> = prefs.getString("daily", "").orEmpty().split(',').mapNotNull {
        val (d, c) = it.split(':').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
        val day = d.toLongOrNull() ?: return@mapNotNull null
        val count = c.toIntOrNull() ?: return@mapNotNull null
        day to count
    }.toMap()

    private fun days(): Set<Long> = prefs.getString("days", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toSet()

    /** Local calendar day number. */
    fun today(): Long {
        val now = System.currentTimeMillis()
        return (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L
    }

    /** Consecutive days up to today; yesterday still counts, the streak isn't lost until today ends. */
    private fun countStreak(days: Set<Long>): Int {
        var day = today()
        if (day !in days) day--
        var n = 0
        while (day in days) {
            n++
            day--
        }
        return n
    }

    private companion object {
        const val MAX = 500
        const val MAX_DAYS = 400
    }
}
