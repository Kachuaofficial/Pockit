package com.invatech.pockit.data.intro

/*
 * Show-once bookkeeping for Momo's animated introduction. The device stores the highest intro
 * version it has started (prefs `pockit_intro` / `intro_seen_version`); bumping
 * [MomoIntroPolicy.CURRENT_VERSION] in a future release shows a new intro once. Pure rules live in
 * [MomoIntroPolicy] so they can be unit tested without Android.
 */

import android.content.Context
import androidx.core.content.edit

object MomoIntroPolicy {
    /** Bump to show a new intro once to everyone who saw an older one. */
    const val CURRENT_VERSION = 1

    /** Auto-advancing scenes (entry, hello, features, home tip); the tap scene waits for the user. */
    val SCENE_DURATIONS_MS = longArrayOf(2_600L, 3_200L, 4_500L, 3_400L)

    /** "Let's go" appears on its own if Momo is not tapped within this time. */
    const val LETS_GO_FALLBACK_MS = 3_500L

    /** Hard cap: the intro always closes itself after this, whatever happens. */
    const val SAFETY_TIMEOUT_MS = 45_000L

    /**
     * True when this open should play the intro: the stored version is older than [current] and
     * the app was not opened by a widget/notification deep link (that destination comes first; the
     * intro waits for the next normal open).
     */
    fun shouldShow(seenVersion: Int, openedExternally: Boolean, current: Int = CURRENT_VERSION): Boolean =
        !openedExternally && seenVersion < current

    /** Never move the stored version backwards (e.g. after a replay of an older intro). */
    fun nextSeenVersion(stored: Int, shown: Int): Int = maxOf(stored, shown)
}

class MomoIntroStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val seenVersion: Int get() = prefs.getInt(KEY_SEEN_VERSION, 0)

    /** Recorded when the intro starts, so a crash or kill mid-intro can never loop it. */
    fun markSeen(version: Int = MomoIntroPolicy.CURRENT_VERSION) {
        prefs.edit { putInt(KEY_SEEN_VERSION, MomoIntroPolicy.nextSeenVersion(seenVersion, version)) }
    }

    private companion object {
        const val PREFS = "pockit_intro"
        const val KEY_SEEN_VERSION = "intro_seen_version"
    }
}
