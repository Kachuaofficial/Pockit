package com.invatech.pockit.ui.space

/*
 * Combines the space list with one expense observer per active space.
 * Cancels observers for removed spaces and coordinates optimistic actions with rollback on supported failures.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.invatech.pockit.data.repository.SpaceRepository
import com.invatech.pockit.ui.space.model.JoinResult
import com.invatech.pockit.ui.space.model.Space
import com.invatech.pockit.ui.space.model.SpaceExpense
import com.invatech.pockit.ui.space.util.Settlement
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Production SpaceViewModel connected to Firebase Firestore.
 * Provides real-time synchronization of spaces, members, expenses, and settlements across devices.
 */
class SpaceViewModel(
    private val repository: SpaceRepository = SpaceRepository()
) : ViewModel() {

    private val _spaces = MutableStateFlow<List<Space>>(emptyList())
    val spaces: StateFlow<List<Space>> = _spaces.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Personal account side of group records (never written into the shared space docs).
    private val money by lazy { com.invatech.pockit.data.repository.MoneyAccountRepository() }
    private val _accountMessage = MutableStateFlow<String?>(null)
    /** Set when a group record saved but its account change didn't (e.g. offline entries pending). */
    val accountMessage: StateFlow<String?> = _accountMessage.asStateFlow()
    fun clearAccountMessage() { _accountMessage.value = null }
    private var pendingMoves: Set<String> = emptySet()
    private val applying = mutableSetOf<String>()
    private val reversedMoves = mutableMapOf<String, com.invatech.pockit.data.repository.MoneyMove>()

    private suspend fun accountStep(block: suspend () -> Unit) {
        runCatching { block() }.onFailure { _accountMessage.value = "Saved in the group, but your account wasn't updated: ${it.message ?: "try again"}" }
    }

    private val expenseJobs = mutableMapOf<String, Job>()
    private val expensesBySpace = mutableMapOf<String, List<SpaceExpense>>()
    private var rawSpacesList: List<Space> = emptyList()

    init {
        observeSpaces()
        viewModelScope.launch {
            runCatching { money.observePendingMoveIds().collect { pendingMoves = it; applyConfirmedSettlements() } }
        }
    }

    /** Settle-ups you sent or received move your account only once they are confirmed. */
    private fun applyConfirmedSettlements() {
        if (pendingMoves.isEmpty()) return
        expensesBySpace.values.flatten().filter { it.isSettlement && it.isConfirmed }.forEach { expense ->
            val link = "space_${expense.id}"
            if (link in pendingMoves && applying.add(link)) viewModelScope.launch {
                accountStep { money.applyMove(link) }
                applying.remove(link)
            }
        }
    }

    /**
     * Maintains one expense-collection job per available space, cancels jobs for removed spaces
     * and merges current histories into the space list. Job ownership follows viewModelScope
     * rather than individual cards.
     */
    private fun observeSpaces() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                repository.observeSpaces().collectLatest { spacesList ->
                    rawSpacesList = spacesList

                    // Cancel listeners for deleted/removed spaces
                    val currentSpaceIds = spacesList.map { it.id }.toSet()
                    val removedIds = expenseJobs.keys - currentSpaceIds
                    removedIds.forEach { id ->
                        expenseJobs.remove(id)?.cancel()
                        expensesBySpace.remove(id)
                    }

                    // Attach real-time expense listener for each space
                    spacesList.forEach { space ->
                        if (!expenseJobs.containsKey(space.id)) {
                            expenseJobs[space.id] = viewModelScope.launch {
                                repository.observeExpenses(space.id).collectLatest { expenses ->
                                    expensesBySpace[space.id] = expenses
                                    updateMergedSpaces()
                                }
                            }
                        }
                    }

                    updateMergedSpaces()
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                _isLoading.value = false
            }
        }
    }

    private fun updateMergedSpaces() {
        _spaces.value = rawSpacesList.map { space ->
            val expenses = expensesBySpace[space.id] ?: space.expenses
            space.copy(expenses = expenses)
        }
        applyConfirmedSettlements()
    }

    fun createSpace(
        name: String,
        emoji: String,
        themeIndex: Int,
        type: com.invatech.pockit.ui.space.model.SpaceType = com.invatech.pockit.ui.space.model.SpaceType.BILL_SPLIT,
        onComplete: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val spaceId = repository.createSpace(name, emoji, themeIndex, type)
                onComplete(spaceId)
            } catch (e: Exception) {
                // Error handling fallback
            }
        }
    }

    suspend fun joinSpace(code: String): JoinResult {
        return repository.joinSpace(code)
    }

    fun addMember(spaceId: String, name: String) {
        viewModelScope.launch {
            repository.addMember(spaceId, name)
        }
    }

    fun addExpense(
        spaceId: String,
        title: String,
        amount: Double,
        paidById: String,
        shares: Map<String, Double>,
        /** Account you paid from; null leaves your balance unchanged (the old behaviour). */
        accountId: String? = null,
        onComplete: (Result<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                val expenseId = repository.addExpense(spaceId, title, amount, paidById, shares)
                if (accountId != null) accountStep {
                    // Money that left the account = the whole bill; only your share is spending.
                    val total = com.invatech.pockit.domain.Money.legacyPaise(amount)
                    val mine = com.invatech.pockit.domain.Money.legacyPaise(shares[repository.currentUserId] ?: 0.0).coerceIn(0L, total)
                    val spaceName = rawSpacesList.firstOrNull { it.id == spaceId }?.name.orEmpty()
                    money.recordMove("space_$expenseId", com.invatech.pockit.data.repository.MoveKind.GROUP_PAID, accountId,
                        cashPaise = -(total - mine), spendPaise = mine,
                        title = if (spaceName.isBlank()) title.trim() else "${title.trim()} · $spaceName", category = "Groups")
                }
                expenseId
            }.also(onComplete)
        }
    }

    fun settle(spaceId: String, settlement: Settlement, accountId: String? = null, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val id = java.util.UUID.randomUUID().toString()
            runCatching {
                repository.settle(spaceId, settlement, id)
                val me = repository.currentUserId
                if (accountId != null && (settlement.fromId == me || settlement.toId == me)) accountStep {
                    val paid = settlement.fromId == me
                    val amount = com.invatech.pockit.domain.Money.legacyPaise(settlement.amount)
                    val spaceName = rawSpacesList.firstOrNull { it.id == spaceId }?.name.orEmpty()
                    // Stored now, applied when the other side confirms the payment.
                    money.recordMove("space_$id",
                        if (paid) com.invatech.pockit.data.repository.MoveKind.SETTLE_PAID else com.invatech.pockit.data.repository.MoveKind.SETTLE_RECEIVED,
                        accountId, cashPaise = if (paid) -amount else amount, spendPaise = 0,
                        title = "Settle-up · $spaceName", applyNow = false)
                }
            }.onSuccess {
                com.invatech.pockit.ui.common.mascot.SaveCelebrations.play(com.invatech.pockit.ui.common.mascot.SaveCelebrationKind.SETTLED, 0, label = "Settle-up sent")
                onComplete(Result.success(Unit))
            }.onFailure { error ->
                onComplete(Result.failure(error))
            }
        }
    }

    /**
     * Marks the receipt confirmed optimistically, then restores the previous history and reports
     * the error if the repository rejects the update.
     */
    fun confirmSettlement(spaceId: String, expenseId: String, accountId: String? = null, onError: (String) -> Unit = {}) {
        val currentExpenses = expensesBySpace[spaceId] ?: emptyList()
        expensesBySpace[spaceId] = currentExpenses.map {
            if (it.id == expenseId) it.copy(isConfirmed = true) else it
        }
        updateMergedSpaces()

        viewModelScope.launch {
            val result = repository.confirmSettlement(spaceId, expenseId)
            result.onSuccess {
                val expense = currentExpenses.firstOrNull { it.id == expenseId }
                if (accountId != null && expense != null) accountStep {
                    val spaceName = rawSpacesList.firstOrNull { it.id == spaceId }?.name.orEmpty()
                    money.recordMove("space_$expenseId", com.invatech.pockit.data.repository.MoveKind.SETTLE_RECEIVED, accountId,
                        cashPaise = com.invatech.pockit.domain.Money.legacyPaise(expense.amount), spendPaise = 0, title = "Settle-up · $spaceName")
                }
            }
            result.onFailure { error ->
                expensesBySpace[spaceId] = currentExpenses
                updateMergedSpaces()
                onError(error.message ?: "Failed to confirm payment")
            }
        }
    }

    /**
     * Declines or rejects an unconfirmed settlement with optimistic UI update.
     */
    fun rejectSettlement(spaceId: String, expenseId: String, onError: (String) -> Unit = {}) {
        val currentExpenses = expensesBySpace[spaceId] ?: emptyList()
        expensesBySpace[spaceId] = currentExpenses.filterNot { it.id == expenseId }
        updateMergedSpaces()

        viewModelScope.launch {
            val result = repository.rejectSettlement(spaceId, expenseId)
            result.onFailure { error ->
                expensesBySpace[spaceId] = currentExpenses
                updateMergedSpaces()
                onError(error.message ?: "Failed to decline payment")
            }
        }
    }

    /**
     * Deletes an expense from the space in Firestore with optimistic UI update.
     */
    fun deleteExpense(spaceId: String, expenseId: String, onComplete: (Result<Unit>) -> Unit = {}) {
        val currentExpenses = expensesBySpace[spaceId] ?: emptyList()
        // Optimistic update for instantaneous 60/120fps UI response
        expensesBySpace[spaceId] = currentExpenses.filter { it.id != expenseId }
        updateMergedSpaces()

        viewModelScope.launch {
            try {
                repository.deleteExpense(spaceId, expenseId).getOrThrow()
                accountStep { money.reverseMove("space_$expenseId")?.let { reversedMoves[expenseId] = it } }
                onComplete(Result.success(Unit))
            } catch (e: Exception) {
                // Rollback on failure
                expensesBySpace[spaceId] = currentExpenses
                updateMergedSpaces()
                onComplete(Result.failure(e))
            }
        }
    }

    /**
     * Restores a deleted expense document back to Firestore with optimistic UI update.
     */
    fun restoreExpense(spaceId: String, expense: SpaceExpense) {
        val currentExpenses = expensesBySpace[spaceId] ?: emptyList()
        // Optimistic update
        expensesBySpace[spaceId] = (listOf(expense) + currentExpenses.filter { it.id != expense.id })
            .sortedByDescending { it.dateLabel }
        updateMergedSpaces()

        viewModelScope.launch {
            try {
                repository.restoreExpense(spaceId, expense)
                reversedMoves.remove(expense.id)?.let { move ->
                    accountStep {
                        money.recordMove("space_${expense.id}", move.kind, move.accountId, move.cashPaise, move.spendPaise,
                            move.title, move.category, applyNow = move.applied)
                    }
                }
            } catch (e: Exception) {
                // Rollback on failure
                expensesBySpace[spaceId] = currentExpenses
                updateMergedSpaces()
            }
        }
    }

    /**
     * Renames a space with optimistic UI update.
     */
    fun renameSpace(spaceId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return

        rawSpacesList = rawSpacesList.map { space ->
            if (space.id == spaceId) space.copy(name = trimmed) else space
        }
        updateMergedSpaces()

        viewModelScope.launch {
            try {
                repository.renameSpace(spaceId, trimmed)
            } catch (e: Exception) {
                // Real-time listener will resync state if error
            }
        }
    }

    /**
     * Removes a member from a space (only creator can do this) with optimistic UI update.
     */
    fun removeMember(spaceId: String, memberId: String, onError: (String) -> Unit = {}) {
        val originalList = rawSpacesList
        rawSpacesList = rawSpacesList.map { space ->
            if (space.id == spaceId) {
                space.copy(members = space.members.filterNot { it.id == memberId })
            } else space
        }
        updateMergedSpaces()

        viewModelScope.launch {
            val result = repository.removeMember(spaceId, memberId)
            result.onFailure { error ->
                rawSpacesList = originalList
                updateMergedSpaces()
                onError(error.message ?: "Failed to remove member")
            }
        }
    }

    /**
     * Deletes a space and all its expenses with optimistic UI update.
     */
    fun deleteSpace(spaceId: String, onDeleted: () -> Unit = {}, onError: (String) -> Unit = {}) {
        val originalList = rawSpacesList
        val originalExpenses = expensesBySpace[spaceId]

        rawSpacesList = rawSpacesList.filterNot { it.id == spaceId }
        updateMergedSpaces()

        expenseJobs.remove(spaceId)?.cancel()
        expensesBySpace.remove(spaceId)

        viewModelScope.launch {
            val result = repository.deleteSpace(spaceId)
            result.onSuccess {
                onDeleted()
            }.onFailure { error ->
                rawSpacesList = originalList
                if (originalExpenses != null) {
                    expensesBySpace[spaceId] = originalExpenses
                }
                updateMergedSpaces()
                onError(error.message ?: "Failed to delete space")
            }
        }
    }
}
