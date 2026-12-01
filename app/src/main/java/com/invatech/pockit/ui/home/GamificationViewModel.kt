package com.invatech.pockit.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.invatech.pockit.data.gamification.GamificationProgress
import com.invatech.pockit.data.repository.GamificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GamificationUiState(
    val progress: GamificationProgress = GamificationProgress(),
    val loading: Boolean = true,
    val actionInProgress: Boolean = false,
    val errorMessage: String? = null,
    val rewardMessage: String? = null,
    val pendingAdSessionId: String? = null,
    val lastSpinReward: Int? = null
)

class GamificationViewModel(
    private val repository: GamificationRepository = GamificationRepository()
) : ViewModel() {
    private val _uiState = MutableStateFlow(GamificationUiState())
    val uiState: StateFlow<GamificationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                repository.observeProgress().collect { progress ->
                    _uiState.value = _uiState.value.copy(progress = progress, loading = false, errorMessage = null)
                }
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(loading = false, errorMessage = error.message ?: "Rewards could not sync.")
            }
        }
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

    fun spinWheel() {
        if (_uiState.value.actionInProgress) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                actionInProgress = true,
                errorMessage = null,
                rewardMessage = null,
                lastSpinReward = null
            )
            runCatching { repository.spinCoinWheel() }
                .onSuccess { result ->
                    // Apply the callable response immediately; the Firestore listener confirms it later.
                    _uiState.value = _uiState.value.copy(
                        progress = _uiState.value.progress.copy(coins = result.balance),
                        rewardMessage = "You won ${result.reward} Pockit Coins!",
                        lastSpinReward = result.reward
                    )
                }
                .onFailure { error -> _uiState.value = _uiState.value.copy(errorMessage = friendlyRewardError(error)) }
            _uiState.value = _uiState.value.copy(actionInProgress = false)
        }
    }

    fun prepareCoinAd(onReady: (String) -> Unit) {
        if (_uiState.value.actionInProgress) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(actionInProgress = true, errorMessage = null, rewardMessage = null, lastSpinReward = null)
            runCatching { repository.beginRewardedCoinSession() }
                .onSuccess { session ->
                    _uiState.value = _uiState.value.copy(pendingAdSessionId = session)
                    onReady(session)
                }
                .onFailure { error -> _uiState.value = _uiState.value.copy(errorMessage = friendlyRewardError(error)) }
            _uiState.value = _uiState.value.copy(actionInProgress = false)
        }
    }

    fun claimCoinAd(sessionId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(actionInProgress = true, errorMessage = null)
            runCatching { repository.claimRewardedCoinSession(sessionId) }
                .onSuccess { result ->
                    val left = result.remainingToday?.let { " · $it ad rewards left today" }.orEmpty()
                    _uiState.value = _uiState.value.copy(
                        progress = _uiState.value.progress.copy(coins = result.balance),
                        rewardMessage = "+${result.reward} Pockit Coins added!$left",
                        pendingAdSessionId = null,
                        lastSpinReward = null
                    )
                }
                .onFailure { error -> _uiState.value = _uiState.value.copy(errorMessage = friendlyRewardError(error)) }
            _uiState.value = _uiState.value.copy(actionInProgress = false)
        }
    }

    fun clearRewardMessage() {
        _uiState.value = _uiState.value.copy(rewardMessage = null, errorMessage = null)
    }

    private fun friendlyRewardError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("already", true) -> "Today's spin is complete. Come back tomorrow."
            raw.contains("limit", true) -> "Today's rewarded-ad coin limit is complete."
            raw.contains("unauthenticated", true) -> "Please sign in again."
            raw.contains("not found", true) -> "Coin service is updating. Please try again shortly."
            else -> raw.ifBlank { "Reward could not be added. Please try again." }
        }
    }
}
