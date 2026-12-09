package com.invatech.pockit.data.layout

/*
 * Per-account, device-local storage for Customize Layout (SharedPreferences `pockit_layout`).
 * Keys use a SHA-256 of the UID so one account never reads another's layout on a shared device,
 * and nothing is synced to Firestore. [LayoutStorage] holds the rules over a plain key/value pair
 * of functions so it is unit tested; [HomeLayoutStore] exposes the signed-in account's layout.
 */

import android.content.Context
import androidx.core.content.edit
import com.invatech.pockit.domain.layout.HomeLayout
import com.invatech.pockit.domain.layout.LayoutCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

/** Answer recorded for the one-time setup prompt. */
enum class LayoutSetupAnswer(val id: String) { SAVED("saved"), SKIPPED("skipped") }

class LayoutStorage(
    private val read: (String) -> String?,
    private val write: (String, String) -> Unit
) {
    /** The account's layout, or [HomeLayout.DEFAULT] when nothing (or nothing readable) is stored. */
    fun load(uid: String): HomeLayout =
        if (uid.isBlank()) HomeLayout.DEFAULT else LayoutCodec.decode(read(layoutKey(uid))) ?: HomeLayout.DEFAULT

    fun save(uid: String, layout: HomeLayout): HomeLayout {
        val clean = layout.sanitized()
        if (uid.isNotBlank()) write(layoutKey(uid), LayoutCodec.encode(clean))
        return clean
    }

    fun setupAnswered(uid: String): Boolean = uid.isNotBlank() && read(setupKey(uid)) != null
    fun answerSetup(uid: String, answer: LayoutSetupAnswer) { if (uid.isNotBlank()) write(setupKey(uid), answer.id) }

    companion object {
        fun accountHash(uid: String): String =
            MessageDigest.getInstance("SHA-256").digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
        fun layoutKey(uid: String) = "layout_${accountHash(uid)}"
        fun setupKey(uid: String) = "setup_${accountHash(uid)}"
    }
}

object HomeLayoutStore {
    private const val PREFS = "pockit_layout"
    private val state = MutableStateFlow(HomeLayout.DEFAULT)
    /** Layout of the account last passed to [bind]; Home and the tab bar observe it. */
    val layout: StateFlow<HomeLayout> = state.asStateFlow()
    private var boundUid: String = ""

    fun storage(context: Context): LayoutStorage {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return LayoutStorage(read = { prefs.getString(it, null) }, write = { key, value -> prefs.edit { putString(key, value) } })
    }

    /** Loads [uid]'s layout synchronously (small prefs read) so the first frame is already right. */
    fun bind(context: Context, uid: String) {
        boundUid = uid
        state.value = storage(context).load(uid)
    }

    /** Persists and, for the bound account, applies the layout immediately. */
    fun save(context: Context, uid: String, layout: HomeLayout) {
        val clean = storage(context).save(uid, layout)
        if (uid == boundUid) state.value = clean
    }

    fun setupAnswered(context: Context, uid: String) = storage(context).setupAnswered(uid)
    fun answerSetup(context: Context, uid: String, answer: LayoutSetupAnswer) = storage(context).answerSetup(uid, answer)
}
