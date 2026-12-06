package com.invatech.pockit.ui.theme

/*
 * Observable appearance preferences: light/dark mode and the selected Store theme. Both are stored
 * locally and synced as account preferences, mirroring MotionSettings.
 */

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark") }

object ThemeSettings {
    private const val PREFS = "pockit_appearance"
    private const val KEY = "theme"
    private const val THEME_KEY = "store_theme"
    const val DEFAULT_THEME = "SUNSHINE"
    private val state = MutableStateFlow(ThemeMode.System)
    val mode = state.asStateFlow()
    private val themeState = MutableStateFlow(DEFAULT_THEME)
    /** Selected Store theme id (StoreTheme.name); colours resolve in PockitPalette.withTheme. */
    val storeTheme = themeState.asStateFlow()

    fun refresh(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, 0)
        state.value = parse(prefs.getString(KEY, null))
        themeState.value = prefs.getString(THEME_KEY, null) ?: DEFAULT_THEME
    }

    /** Applies a Store theme locally and syncs it as account preference `storeTheme`. */
    fun setStoreTheme(context: Context, themeId: String) {
        com.invatech.pockit.data.repository.AccountPreferences.write("storeTheme", themeId)
        context.getSharedPreferences(PREFS, 0).edit { putString(THEME_KEY, themeId) }
        themeState.value = themeId
    }

    fun storedTheme(context: Context): String =
        context.getSharedPreferences(PREFS, 0).getString(THEME_KEY, DEFAULT_THEME)!!

    fun setMode(context: Context, mode: ThemeMode) {
        com.invatech.pockit.data.repository.AccountPreferences.write(KEY, mode.name)
        context.getSharedPreferences(PREFS, 0).edit().putString(KEY, mode.name).apply()
        state.value = mode
    }

    fun stored(context: Context): String = context.getSharedPreferences(PREFS, 0).getString(KEY, ThemeMode.System.name)!!

    fun parse(value: String?): ThemeMode = ThemeMode.entries.firstOrNull { it.name == value } ?: ThemeMode.System
}
