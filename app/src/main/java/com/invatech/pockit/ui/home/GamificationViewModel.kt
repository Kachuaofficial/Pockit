package com.invatech.pockit.ui.home

/*
 * Rewards state for Home, the Store, the spin wheel and the Themes screen. Every coin, spin and
 * theme unlock is decided by Cloud Functions; this ViewModel only calls them and mirrors results
 * until the gamification profile listener confirms them.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.gamification.GamificationProgress
import com.invatech.pockit.data.gamification.RewardPlacement
import com.invatech.pockit.data.gamification.SpinWheel
import com.invatech.pockit.data.gamification.StoreTheme
import com.invatech.pockit.data.repository.GamificationRepository
import com.invatech.pockit.data.repository.SpinCooldownException
import com.invatech.pockit.ui.theme.ThemeSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A server-decided spin the wheel must land on. [id] changes per spin so the UI animates once. */
/** [segmentIndex] is null when the awarded prize is not on the wheel (backend/app table mismatch). */
data class SpinOutcome(val id: Long, val segmentIndex: Int?, val reward: Int, val bonus: Boolean)

data class GamificationUiState(
    val progress: GamificationProgress = GamificationProgress(),
    val loading: Boolean = true,
    val actionInProgress: Boolean = false,
    val errorMessage: String? = null,
    val rewardMessage: String? = null,
    val pendingAdSessionId: String? = null,
    /** True from the spin request until the server answers. */
    val spinning: Boolean = false,
    val spinOutcome: SpinOutcome? = null,
    /** Balance shown while a spin is in flight; the won coins appear only once the wheel stops. */
    val coinsHeldForSpin: Long? = null,
    /** Theme currently being unlocked (coins or ad), for per-card progress. */
    val unlockingTheme: StoreTheme? = null
) {
    val displayCoins: Long get() = coinsHeldForSpin ?: progress.coins
}

class GamificationViewModel(
    private val repository: GamificationRepository = GamificationRepository()
) : ViewModel() {
    private val _uiState = MutableStateFlow(GamificationUiState())
    val uiState: StateFlow<GamificationUiState> = _uiState.asStateFlow()

    init {
        observe()
    }

    private fun observe() {
        viewModelScope.launch {
            runCatching {
                repository.observeProgress().collect { progress ->
                    _uiState.value = _uiState.value.copy(progress = progress, loading = false, errorMessage = null)
                    if (progress.synced) {
                        enforceOwnedTheme(progress.unlockedThemes)
                        syncWidgetAccess(progress.widgetUnlocked)
                    }
                }
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(loading = false, errorMessage = error.message ?: "Rewards could not sync.")
            }
        }
    }

    /** Retry after a failed initial load. */
    fun retry() {
        _uiState.value = _uiState.value.copy(loading = true, errorMessage = null)
        observe()
    }

    /** A theme applied on this device that this account does not own falls back to the default. */
    private fun enforceOwnedTheme(owned: Set<String>) {
        val current = ThemeSettings.storeTheme.value
        if (current != StoreTheme.SUNSHINE.name && current !in owned) {
            ThemeSettings.setStoreTheme(PockitApplication.instance, StoreTheme.SUNSHINE.name)
        }
    }

    /** Mirrors the server widget unlock for the signed-in account so the home-screen widget can read it. */
    private fun syncWidgetAccess(unlocked: Boolean) {
        val uid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        com.invatech.pockit.glance.WidgetAccess.sync(PockitApplication.instance, uid, unlocked)
    }

    fun completeMoneyCheckIn() {
        if (_uiState.value.actionInProgress || "MONEY_CHECK_IN" in _uiState.value.progress.completedMissionIds) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(actionInProgress = true, errorMessage = null)
            runCatching { repository.completeMoneyCheckIn() }
                .onFailure { error ->
                    val raw = error.message.orEmpty()
                    _uiState.value = _uiState.value.copy(
                        errorMessage = if (raw.contains("unauthenticated", ignoreCase = true)) {
                            "Your session could not be verified. Reopen the app or sign in again."
                        } else raw.ifBlank { "Check-in failed. Please try again." }
                    )
                }
            _uiState.value = _uiState.value.copy(actionInProgress = false)
        }
    }

    /** Free daily spin; the result arrives as [GamificationUiState.spinOutcome]. */
    fun spinWheel() {
        if (_uiState.value.actionInProgress) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                actionInProgress = true, spinning = true, errorMessage = null, rewardMessage = null, spinOutcome = null,
                coinsHeldForSpin = _uiState.value.displayCoins
            )
            runCatching { repository.spinCoinWheel() }
                .onSuccess { result ->
                    _uiState.value = _uiState.value.copy(
                        progress = _uiState.value.progress.copy(
                            coins = result.balance,
                            spinNextAtMillis = result.nextSpinAtMillis ?: _uiState.value.progress.spinNextAtMillis
                        ),
                        spinOutcome = SpinOutcome(
                            System.nanoTime(), SpinWheel.landingIndex(result.segmentIndex, result.reward), result.reward, bonus = false
                        )
                    )
                }
                .onFailure { error ->
                    val progress = (error as? SpinCooldownException)?.let {
                        _uiState.value.progress.copy(spinNextAtMillis = it.nextSpinAtMillis)
                    } ?: _uiState.value.progress
                    _uiState.value = _uiState.value.copy(
                        progress = progress, errorMessage = friendlyRewardError(error), coinsHeldForSpin = null
                    )
                }
            _uiState.value = _uiState.value.copy(actionInProgress = false, spinning = false)
        }
    }

    /** The wheel has stopped on the outcome: reveal the updated balance. */
    fun onSpinLanded() {
        _uiState.value = _uiState.value.copy(coinsHeldForSpin = null)
    }

    /** Called once the wheel has stopped and the result dialog is dismissed. */
    fun consumeSpinOutcome() {
        _uiState.value = _uiState.value.copy(spinOutcome = null, coinsHeldForSpin = null)
    }

    /**
     * Opens a single-use reward receipt for [placement] before an ad is shown. [onReady] receives
     * the session id to claim after the ad's reward callback.
     */
    fun prepareAd(placement: RewardPlacement, theme: StoreTheme? = null, onReady: (String) -> Unit) {
        if (_uiState.value.actionInProgress) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                actionInProgress = true, errorMessage = null, rewardMessage = null,
                unlockingTheme = theme
            )
            runCatching { repository.beginRewardedCoinSession(placement, theme?.name) }
                .onSuccess { session ->
                    _uiState.value = _uiState.value.copy(pendingAdSessionId = session)
                    onReady(session)
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(errorMessage = friendlyRewardError(error), unlockingTheme = null)
                }
            _uiState.value = _uiState.value.copy(actionInProgress = false)
        }
    }

    /** Legacy entry point for the +200 coin ad. */
    fun prepareCoinAd(onReady: (String) -> Unit) = prepareAd(RewardPlacement.POCKIT_COINS_200, onReady = onReady)

    /** Claims a completed ad's reward: coins, a bonus spin or a theme, per the session's placement. */
    fun claimCoinAd(sessionId: String) {
        viewModelScope.launch {
            // Freeze the balance until we know whether this was a bonus spin that still has to land.
            _uiState.value = _uiState.value.copy(
                actionInProgress = true, errorMessage = null, coinsHeldForSpin = _uiState.value.displayCoins
            )
            runCatching { repository.claimRewardedCoinSession(sessionId) }
                .onSuccess { result ->
                    val state = _uiState.value
                    val progress = state.progress.copy(
                        coins = result.balance,
                        unlockedThemes = result.themeId?.let { state.progress.unlockedThemes + it } ?: state.progress.unlockedThemes,
                        widgetUnlocked = state.progress.widgetUnlocked || result.widgetUnlocked
                    )
                    if (result.widgetUnlocked) syncWidgetAccess(true)
                    _uiState.value = when {
                        result.segmentIndex != null -> state.copy(
                            progress = progress,
                            spinOutcome = SpinOutcome(
                                System.nanoTime(), SpinWheel.landingIndex(result.segmentIndex, result.reward), result.reward, bonus = true
                            ),
                            rewardMessage = result.remainingToday?.let { "$it bonus spins left today" }
                        )
                        result.widgetUnlocked -> state.copy(
                            progress = progress,
                            rewardMessage = "Home-screen widget unlocked!"
                        )
                        result.themeId != null -> state.copy(
                            progress = progress,
                            rewardMessage = "${StoreTheme.fromId(result.themeId).title} unlocked!"
                        )
                        else -> state.copy(
                            progress = progress,
                            rewardMessage = "+${result.reward} Pockit Coins added!" +
                                result.remainingToday?.let { " · $it ad rewards left today" }.orEmpty()
                        )
                    }.let { next ->
                        next.copy(
                            pendingAdSessionId = null,
                            coinsHeldForSpin = if (next.spinOutcome != null) next.coinsHeldForSpin else null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(errorMessage = friendlyRewardError(error), coinsHeldForSpin = null)
                }
            _uiState.value = _uiState.value.copy(actionInProgress = false, unlockingTheme = null)
        }
    }

    /** Ad closed without a reward: clear any per-theme progress. */
    fun cancelPendingAd() {
        _uiState.value = _uiState.value.copy(unlockingTheme = null, pendingAdSessionId = null)
    }

    /** Buys [theme] with coins (server-validated), then applies it. */
    fun unlockThemeWithCoins(theme: StoreTheme) {
        if (_uiState.value.actionInProgress) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(actionInProgress = true, unlockingTheme = theme, errorMessage = null, rewardMessage = null)
            runCatching { repository.unlockTheme(theme.name) }
                .onSuccess { balance ->
                    val progress = _uiState.value.progress
                    _uiState.value = _uiState.value.copy(
                        progress = progress.copy(coins = balance, unlockedThemes = progress.unlockedThemes + theme.name),
                        rewardMessage = "${theme.title} unlocked and applied!"
                    )
                    ThemeSettings.setStoreTheme(PockitApplication.instance, theme.name)
                }
                .onFailure { error -> _uiState.value = _uiState.value.copy(errorMessage = friendlyRewardError(error)) }
            _uiState.value = _uiState.value.copy(actionInProgress = false, unlockingTheme = null)
        }
    }

    fun clearRewardMessage() {
        _uiState.value = _uiState.value.copy(rewardMessage = null, errorMessage = null)
    }

    private fun friendlyRewardError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            error is SpinCooldownException -> "Your next free spin isn't ready yet."
            raw.contains("bonus spin limit", true) -> "Today's bonus spins are used up. Come back tomorrow."
            raw.contains("not enough coins", true) -> "You need more coins for this theme."
            raw.contains("required level", true) -> "Level up to unlock this theme."
            raw.contains("already", true) -> "This reward was already used."
            raw.contains("limit", true) -> "Today's rewarded-ad coin limit is complete."
            raw.contains("unauthenticated", true) || raw.contains("sign in again", true) -> "Your session is refreshing. Please tap Unlock once more."
            raw.contains("not found", true) -> "Coin service is updating. Please try again shortly."
            raw.contains("unavailable", true) || raw.contains("network", true) -> "You're offline. Connect to the internet and try again."
            else -> raw.ifBlank { "Reward could not be added. Please try again." }
        }
    }
}
