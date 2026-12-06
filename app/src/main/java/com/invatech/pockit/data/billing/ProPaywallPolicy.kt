package com.invatech.pockit.data.billing

/*
 * When the Pockit Pro paywall may pop up by itself. Pure rules in ProPaywallPolicy (unit tested);
 * device-local bookkeeping in ProPaywallStore (prefs "pockit_paywall"). The paywall never shows on
 * the first few opens, never twice in one app session, and backs off further each time it is closed.
 */

import android.content.Context

object ProPaywallPolicy {
    /** App opens (counted once per process) before the first automatic pop-up. */
    const val MIN_OPENS = 4
    /** Days since the first recorded open before the first automatic pop-up. */
    const val MIN_DAYS_INSTALLED = 3
    /** Quiet days after each automatic showing. */
    const val COOLDOWN_DAYS = 5
    /** Longer quiet period once the user has closed it this many times. */
    const val BACKOFF_AFTER_DISMISSALS = 3
    const val BACKOFF_COOLDOWN_DAYS = 14
    /** How long Home must stay on screen before it appears. */
    const val HOME_DWELL_MILLIS = 4_000L

    private const val DAY = 24L * 60 * 60 * 1000

    data class Record(val firstOpenAt: Long, val openCount: Int, val lastShownAt: Long, val dismissCount: Int)

    fun shouldShow(record: Record, now: Long, isPro: Boolean?, plansReady: Boolean, online: Boolean, shownThisSession: Boolean): Boolean {
        if (isPro != false || !plansReady || !online || shownThisSession) return false
        if (record.firstOpenAt <= 0L || record.openCount < MIN_OPENS) return false
        if (now - record.firstOpenAt < MIN_DAYS_INSTALLED * DAY) return false
        if (record.lastShownAt > 0L) {
            val cooldown = if (record.dismissCount >= BACKOFF_AFTER_DISMISSALS) BACKOFF_COOLDOWN_DAYS else COOLDOWN_DAYS
            // A clock moved backwards counts as "just shown".
            if (now < record.lastShownAt || now - record.lastShownAt < cooldown * DAY) return false
        }
        return true
    }
}

class ProPaywallStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pockit_paywall", Context.MODE_PRIVATE)

    fun record() = ProPaywallPolicy.Record(
        firstOpenAt = prefs.getLong(KEY_FIRST_OPEN, 0L),
        openCount = prefs.getInt(KEY_OPENS, 0),
        lastShownAt = prefs.getLong(KEY_LAST_SHOWN, 0L),
        dismissCount = prefs.getInt(KEY_DISMISSALS, 0)
    )

    /** Counts one app open per process. */
    fun countOpen(now: Long = System.currentTimeMillis()) {
        if (openCounted) return
        openCounted = true
        val edit = prefs.edit().putInt(KEY_OPENS, prefs.getInt(KEY_OPENS, 0) + 1)
        if (prefs.getLong(KEY_FIRST_OPEN, 0L) <= 0L) edit.putLong(KEY_FIRST_OPEN, now)
        edit.apply()
    }

    fun markShown(now: Long = System.currentTimeMillis()) {
        shownThisSession = true
        prefs.edit().putLong(KEY_LAST_SHOWN, now).apply()
    }

    fun markDismissed() = prefs.edit().putInt(KEY_DISMISSALS, prefs.getInt(KEY_DISMISSALS, 0) + 1).apply()

    val shownThisSessionFlag: Boolean get() = shownThisSession

    private companion object {
        const val KEY_FIRST_OPEN = "first_open_at"
        const val KEY_OPENS = "open_count"
        const val KEY_LAST_SHOWN = "last_shown_at"
        const val KEY_DISMISSALS = "dismiss_count"
        // Process-scoped: a new process is a new app session.
        @Volatile var openCounted = false
        @Volatile var shownThisSession = false
    }
}
