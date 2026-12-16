package com.dre698.nadeko.player.yt

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest

/** Cookie of the Google account signed in through the in-app WebView. Kept in private app storage. */
class YtAuth(context: Context) {
    private val prefs = context.getSharedPreferences("nadeko_yt", Context.MODE_PRIVATE)

    private val _cookie = MutableStateFlow(prefs.getString("cookie", "").orEmpty())
    val cookie: String get() = _cookie.value

    private val _loggedIn = MutableStateFlow(hasSapisid(_cookie.value))
    val loggedIn: StateFlow<Boolean> = _loggedIn

    fun save(cookie: String): Boolean {
        if (!hasSapisid(cookie)) return false
        _cookie.value = cookie
        _loggedIn.value = true
        prefs.edit().putString("cookie", cookie).apply()
        return true
    }

    fun clear() {
        _cookie.value = ""
        _loggedIn.value = false
        prefs.edit().remove("cookie").apply()
    }

    private fun value(name: String): String? =
        cookie.split(';').map { it.trim() }.firstOrNull { it.startsWith("$name=") }?.substringAfter('=')

    private fun hasSapisid(c: String) = c.contains("SAPISID=") || c.contains("__Secure-3PAPISID=")

    /** Value for the Authorization header: SAPISIDHASH <time>_<sha1("<time> <SAPISID> <origin>")>. */
    fun authorization(origin: String): String? {
        val sapisid = value("SAPISID") ?: value("__Secure-3PAPISID") ?: return null
        val ts = System.currentTimeMillis() / 1000
        val hash = MessageDigest.getInstance("SHA-1").digest("$ts $sapisid $origin".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hash"
    }
}
