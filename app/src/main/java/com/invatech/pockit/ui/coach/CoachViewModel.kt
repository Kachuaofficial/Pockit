package com.invatech.pockit.ui.coach

/*
 * Smart Coach state for the Home card and the Coach screen: evaluates CoachEngine on the local
 * snapshot, hides dismissed tips and records the top tip in Momo's history. Also picks the one
 * feature-discovery tip Momo shows when the app is opened (see FeatureDiscovery).
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.coach.CoachDataSource
import com.invatech.pockit.data.coach.CoachHistoryItem
import com.invatech.pockit.data.coach.CoachNotifyMode
import com.invatech.pockit.data.coach.CoachStore
import com.invatech.pockit.domain.coach.CoachEngine
import com.invatech.pockit.domain.coach.CoachTip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CoachUiState(
    val loading: Boolean = true,
    val tips: List<CoachTip> = emptyList(),
    val history: List<CoachHistoryItem> = emptyList(),
    val notifyMode: CoachNotifyMode = CoachNotifyMode.DAILY,
    /** Unexplored feature Momo is introducing on this app open, if any. */
    val discovery: com.invatech.pockit.domain.coach.AppFeature? = null
) {
    val top: CoachTip? get() = tips.firstOrNull()
}

class CoachViewModel : ViewModel() {
    private val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    private val context get() = PockitApplication.instance
    private val store by lazy { CoachStore(context, uid) }
    private var all: List<CoachTip> = emptyList()

    private val _state = MutableStateFlow(CoachUiState())
    val state: StateFlow<CoachUiState> = _state.asStateFlow()

    init { refresh() }

    /** Re-reads local data; call when wallet data changes or the screen resumes. */
    fun refresh() {
        if (uid.isBlank()) { _state.value = CoachUiState(loading = false); return }
        viewModelScope.launch {
            all = runCatching { withContext(Dispatchers.IO) { CoachEngine.evaluate(CoachDataSource.load(context, uid)) } }
                .getOrElse { emptyList() }
            publish()
        }
    }

    /**
     * Called by Home: at most once per app process, picks an unexplored feature to introduce
     * (rotating, with a cooldown). Does nothing on later Home visits in the same session.
     */
    fun checkDiscovery() {
        if (uid.isBlank() || discoveryChecked) return
        discoveryChecked = true
        val now = System.currentTimeMillis()
        val feature = com.invatech.pockit.domain.coach.FeatureDiscovery.next(
            explored = store.exploredFeatures(),
            gotIt = store.gotItFeatures(),
            lastShownId = store.lastDiscoveryId,
            lastShownAt = store.lastDiscoveryAt,
            nowMillis = now
        ) ?: return
        store.lastDiscoveryId = feature.id
        store.lastDiscoveryAt = now
        _state.update { it.copy(discovery = feature) }
    }

    /** "Got it": never suggest this feature again. */
    fun discoveryGotIt() {
        _state.value.discovery?.let { store.gotIt(it.id) }
        _state.update { it.copy(discovery = null) }
    }

    /** Hides the tip for now; rotation shows a different one on a later app open. */
    fun closeDiscovery() { _state.update { it.copy(discovery = null) } }

    /** The user is opening the feature, so it counts as explored. */
    fun discoveryOpened() {
        _state.value.discovery?.let { store.markExplored(listOf(it.id)) }
        _state.update { it.copy(discovery = null) }
    }

    fun dismiss(tip: CoachTip) { store.dismiss(tip.id); publish() }

    fun setNotifyMode(mode: CoachNotifyMode) {
        if (uid.isBlank()) return
        store.notifyMode = mode
        _state.update { it.copy(notifyMode = mode) }
    }

    private fun publish() {
        if (uid.isBlank()) return
        val now = System.currentTimeMillis()
        val visible = CoachEngine.visible(all, store.dismissed())
        visible.firstOrNull()?.let { store.record(it, now) }
        _state.update { it.copy(loading = false, tips = visible, history = store.history(), notifyMode = store.notifyMode) }
    }

    companion object {
        /** One discovery check per app open; reset when the activity leaves the foreground. */
        @Volatile private var discoveryChecked = false

        /** Called from MainActivity.onStop so the next app open may show a discovery tip. */
        fun onAppBackgrounded() { discoveryChecked = false }
    }
}
