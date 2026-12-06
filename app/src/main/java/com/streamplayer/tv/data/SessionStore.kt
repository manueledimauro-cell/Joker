package com.streamplayer.tv.data

import android.content.Context
import android.content.SharedPreferences

/** Credenziali e impostazioni salvate in SharedPreferences. */
class SessionStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val username: String?
        get() = prefs.getString(KEY_USER, null)

    val password: String?
        get() = prefs.getString(KEY_PASS, null)

    var useTor: Boolean
        get() = prefs.getBoolean(KEY_TOR, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TOR, value).apply()
        }

    fun hasCredentials(): Boolean = !username.isNullOrBlank() && !password.isNullOrBlank()

    fun save(user: String, pass: String) {
        prefs.edit().putString(KEY_USER, user).putString(KEY_PASS, pass).apply()
    }

    fun clearCredentials() {
        prefs.edit().remove(KEY_PASS).apply()
    }

    companion object {
        private const val PREFS_NAME = "xtream_session"
        private const val KEY_USER = "username"
        private const val KEY_PASS = "password"
        private const val KEY_TOR = "use_tor"
    }
}
