package com.dre698.yuki.player.stream

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * One addon server: a plain HTTP server that answers /manifest.json, /search and /stream/{id} with JSON.
 * [quality] is the rendition the user picked from the addon's own quality list (null = its first, best one).
 */
data class AddonConfig(
    val id: String,
    val url: String,
    val name: String,
    val enabled: Boolean = true,
    val quality: String? = null,
)

/** The addons the user added, in the order they are asked. Saved as JSON in its own preferences file. */
class AddonStore(context: Context) {
    private val prefs = context.getSharedPreferences("yuki_addons", Context.MODE_PRIVATE)
    private val _flow = MutableStateFlow(read())
    val flow: StateFlow<List<AddonConfig>> = _flow

    /** Reads the list again, after a restore wrote it. */
    fun reload() { _flow.value = read() }

    fun active(): List<AddonConfig> = _flow.value.filter { it.enabled }

    fun get(id: String): AddonConfig? = _flow.value.firstOrNull { it.id == id }

    /** Adds an addon, or updates the name of the one already saved for the same address. */
    fun add(url: String, name: String) {
        val list = _flow.value
        val existing = list.firstOrNull { it.url.equals(url, ignoreCase = true) }
        if (existing != null) {
            save(list.map { if (it.id == existing.id) it.copy(name = name) else it })
        } else {
            save(list + AddonConfig(UUID.randomUUID().toString(), url, name))
        }
    }

    fun remove(id: String) = save(_flow.value.filterNot { it.id == id })

    fun setEnabled(id: String, enabled: Boolean) = update(id) { it.copy(enabled = enabled) }

    fun setQuality(id: String, quality: String?) = update(id) { it.copy(quality = quality) }

    /** Asked earlier than the addon above it. */
    fun moveUp(id: String) {
        val list = _flow.value.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        if (i <= 0) return
        list.add(i - 1, list.removeAt(i))
        save(list)
    }

    private fun update(id: String, change: (AddonConfig) -> AddonConfig) =
        save(_flow.value.map { if (it.id == id) change(it) else it })

    private fun save(list: List<AddonConfig>) {
        _flow.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("url", it.url).put("name", it.name)
                    .put("enabled", it.enabled).put("quality", it.quality ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }

    private fun read(): List<AddonConfig> = runCatching {
        val arr = JSONArray(prefs.getString("list", "[]"))
        List(arr.length()) {
            val o = arr.getJSONObject(it)
            AddonConfig(
                id = o.getString("id"),
                url = o.getString("url"),
                name = o.optString("name"),
                enabled = o.optBoolean("enabled", true),
                quality = if (o.isNull("quality")) null else o.optString("quality").ifEmpty { null },
            )
        }
    }.getOrDefault(emptyList())
}
