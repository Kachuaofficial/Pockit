package com.invatech.pockit.data.coach

/*
 * Local Smart Coach state, per signed-in account: dismissed tip ids, a short history of
 * tips Momo has shown, and the coach notification preference. SharedPreferences only (no Room or
 * Firestore change); dismissed ids embed their period, so old entries are simply pruned.
 */

import android.content.Context
import com.invatech.pockit.domain.coach.CoachTip
import com.invatech.pockit.domain.coach.CoachTone
import org.json.JSONArray
import org.json.JSONObject

/** How often Momo may send a coach notification. */
enum class CoachNotifyMode { OFF, DAILY, WEEKLY }

/** A tip as remembered in history. */
data class CoachHistoryItem(val id: String, val title: String, val message: String, val tone: CoachTone, val atMillis: Long)

class CoachStore(context: Context, private val uid: String) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, 0)
    private fun key(name: String) = "$uid:$name"

    init {
        // Snoozing was removed (2026-12-05); drop any state the first build stored.
        if (prefs.contains(key("snooze"))) prefs.edit().remove(key("snooze")).apply()
    }

    fun dismissed(): Set<String> = prefs.getStringSet(key("dismissed"), emptySet()).orEmpty()

    fun dismiss(id: String) {
        val next = (dismissed().toList() + id).takeLast(MAX_DISMISSED).toSet()
        prefs.edit().putStringSet(key("dismissed"), next).apply()
    }

    fun history(): List<CoachHistoryItem> {
        val array = runCatching { JSONArray(prefs.getString(key("history"), "[]") ?: "[]") }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            CoachHistoryItem(
                o.optString("id"), o.optString("title"), o.optString("message"),
                runCatching { CoachTone.valueOf(o.optString("tone")) }.getOrDefault(CoachTone.INFO), o.optLong("at")
            )
        }
    }

    /** Adds [tip] to the top of history once per id. */
    fun record(tip: CoachTip, now: Long = System.currentTimeMillis()) {
        val current = history()
        if (current.any { it.id == tip.id }) return
        val next = (listOf(CoachHistoryItem(tip.id, tip.title, tip.message, tip.tone, now)) + current).take(MAX_HISTORY)
        val array = JSONArray()
        next.forEach {
            array.put(JSONObject().put("id", it.id).put("title", it.title).put("message", it.message).put("tone", it.tone.name).put("at", it.atMillis))
        }
        prefs.edit().putString(key("history"), array.toString()).apply()
    }

    var notifyMode: CoachNotifyMode
        get() = runCatching { CoachNotifyMode.valueOf(prefs.getString(key("notify"), null) ?: "DAILY") }.getOrDefault(CoachNotifyMode.DAILY)
        set(value) { prefs.edit().putString(key("notify"), value.name).apply() }

    var lastNotifiedAt: Long
        get() = prefs.getLong(key("notified_at"), 0L)
        set(value) { prefs.edit().putLong(key("notified_at"), value).apply() }

    var lastNotifiedId: String?
        get() = prefs.getString(key("notified_id"), null)
        set(value) { prefs.edit().putString(key("notified_id"), value).apply() }

    // Feature discovery: features the user has used, tips they said "Got it" to, and the last shown tip.
    fun exploredFeatures(): Set<String> = prefs.getStringSet(key("explored"), emptySet()).orEmpty()

    fun markExplored(ids: Collection<String>) {
        val current = exploredFeatures()
        if (current.containsAll(ids)) return
        prefs.edit().putStringSet(key("explored"), current + ids).apply()
    }

    fun gotItFeatures(): Set<String> = prefs.getStringSet(key("discovery_got_it"), emptySet()).orEmpty()

    fun gotIt(id: String) { prefs.edit().putStringSet(key("discovery_got_it"), gotItFeatures() + id).apply() }

    var lastDiscoveryId: String?
        get() = prefs.getString(key("discovery_last"), null)
        set(value) { prefs.edit().putString(key("discovery_last"), value).apply() }

    var lastDiscoveryAt: Long
        get() = prefs.getLong(key("discovery_at"), 0L)
        set(value) { prefs.edit().putLong(key("discovery_at"), value).apply() }

    companion object {
        private const val PREFS = "pockit_coach"

        /** Marks features as explored for the signed-in account (no-op when signed out). */
        fun markExplored(context: Context, ids: Collection<String>) {
            if (ids.isEmpty()) return
            val uid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: return
            CoachStore(context, uid).markExplored(ids)
        }
        private const val MAX_DISMISSED = 200
        private const val MAX_HISTORY = 30
    }
}
