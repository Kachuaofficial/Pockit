package com.invatech.pockit.data.accounts

/*
 * "Hide amounts" (eye button). A per-device privacy choice, deliberately not synced: hiding
 * amounts on a phone shown to others should not hide them on a tablet at home.
 */

import android.content.Context
import com.invatech.pockit.domain.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AmountPrivacy {
    private const val PREFS = "pockit_appearance"
    private const val KEY = "hide_amounts"
    private const val WIDGET_KEY = "hide_amounts_widget"
    const val MASK = "₹ ••••"

    private val state = MutableStateFlow(false)
    val hidden: StateFlow<Boolean> = state.asStateFlow()

    fun load(context: Context) {
        state.value = context.getSharedPreferences(PREFS, 0).getBoolean(KEY, false)
    }

    fun setHidden(context: Context, hide: Boolean) {
        state.value = hide
        context.getSharedPreferences(PREFS, 0).edit().putBoolean(KEY, hide).apply()
        runCatching { com.invatech.pockit.glance.PockitWidgetManager.updateWidget(context.applicationContext) }
    }

    /** The widget follows the eye button unless the user chose to always hide it there. */
    fun widgetHidden(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, 0)
        return prefs.getBoolean(KEY, false) || prefs.getBoolean(WIDGET_KEY, false)
    }

    fun format(paise: Long, hidden: Boolean): String = if (hidden) MASK else Money.format(paise)
}
