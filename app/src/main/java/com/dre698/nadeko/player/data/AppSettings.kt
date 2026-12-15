package com.dre698.nadeko.player.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class BoolPref(private val prefs: SharedPreferences, private val key: String, default: Boolean) {
    private val _flow = MutableStateFlow(prefs.getBoolean(key, default))
    val flow: StateFlow<Boolean> = _flow

    fun set(value: Boolean) {
        _flow.value = value
        prefs.edit().putBoolean(key, value).apply()
    }
}

class StringPref(private val prefs: SharedPreferences, private val key: String, default: String) {
    private val _flow = MutableStateFlow(prefs.getString(key, default) ?: default)
    val flow: StateFlow<String> = _flow

    fun set(value: String) {
        _flow.value = value
        prefs.edit().putString(key, value).apply()
    }
}

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("nadeko_settings", Context.MODE_PRIVATE)

    val dynamicColor = BoolPref(prefs, "dynamic_color", true)
    val colorSpec = StringPref(prefs, "color_spec", "SPEC_2025")

    val fetchOnline = BoolPref(prefs, "fetch_online", true)
    val preferTtml = BoolPref(prefs, "prefer_ttml", true)
    val showTranslation = BoolPref(prefs, "show_translation", true)
    val showRomanization = BoolPref(prefs, "show_romanization", true)
    val blurLyrics = BoolPref(prefs, "blur_lyrics", true)
}
