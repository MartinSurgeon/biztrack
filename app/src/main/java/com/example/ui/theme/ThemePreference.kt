package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode(val label: String) {
    SYSTEM("Same as phone"),
    LIGHT("Light"),
    DARK("Dark")
}

/** Light or dark, as chosen in Settings. Belongs to this phone, so it is not synced. */
object ThemePreference {
    private const val PREFS = "ui_prefs"
    private const val KEY_MODE = "theme_mode"
    private var loaded = false

    var mode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    fun init(context: Context) {
        if (loaded) return
        val saved = prefs(context).getString(KEY_MODE, null)
        mode = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
        loaded = true
    }

    fun set(context: Context, value: ThemeMode) {
        loaded = true
        mode = value
        prefs(context).edit().putString(KEY_MODE, value.name).apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** For tests: forget the value in memory, as when the app restarts. */
    internal fun resetForTests() {
        loaded = false
        mode = ThemeMode.SYSTEM
    }
}

/** Whether the app should be dark right now: the owner's choice, or the phone's setting. */
@Composable
fun appInDarkTheme(): Boolean {
    ThemePreference.init(LocalContext.current)
    return when (ThemePreference.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}
