package com.invatech.pockit.ui.accounts

/*
 * State for money accounts: total, per-account balances (with offline entries applied), Not
 * assigned, recent transfers, and the account actions. One instance per screen that needs it.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.invatech.pockit.data.repository.AccountTransfer
import com.invatech.pockit.data.repository.MoneyAccountRepository
import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.data.wealth.WealthAccountType
import com.invatech.pockit.domain.accounts.AccountsSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

data class MoneyAccountsUiState(
    val snapshot: AccountsSnapshot? = null,
    val transfers: List<AccountTransfer> = emptyList(),
    /** Group and friend money that moved an account (lent, paid back, received). */
    val moves: List<com.invatech.pockit.data.repository.MoneyMove> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null
) {
    val spending: List<WealthAccount> get() = snapshot?.spending.orEmpty()
    /** Cash, bank and wallet accounts from Net worth that are not used for spending yet. */
    val untrackedLiquid: List<WealthAccount> get() = snapshot?.accounts.orEmpty().filter { it.type.isLiquid && !it.tracked && !it.archived }
    fun nameOf(id: String?): String = when (id) {
        null -> "Not assigned"
        else -> snapshot?.accounts?.firstOrNull { it.id == id }?.let { if (it.archived) "${it.name} (archived)" else it.name } ?: "Removed account"
    }
}

class MoneyAccountsViewModel(
    private val repository: MoneyAccountRepository = MoneyAccountRepository()
) : ViewModel() {
    private val mutable = MutableStateFlow(MoneyAccountsUiState())
    val state = mutable.asStateFlow()
    // Kept across retries of the same transfer so a lost response can never move money twice.
    private var transferRequest: Pair<String, String>? = null

    init {
        viewModelScope.launch {
            repository.observeSnapshot()
                .catch { mutable.value = mutable.value.copy(message = it.message ?: "Accounts could not load.") }
                .collect { mutable.value = mutable.value.copy(snapshot = it) }
        }
        viewModelScope.launch {
            repository.observeTransfers()
                .catch { /* Transfers are secondary; accounts still work. */ }
                .collect { mutable.value = mutable.value.copy(transfers = it) }
        }
        viewModelScope.launch {
            repository.observeMoves()
                .catch { /* Secondary list; accounts still work. */ }
                .collect { mutable.value = mutable.value.copy(moves = it) }
        }
    }

    private fun perform(onDone: () -> Unit = {}, block: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.value = mutable.value.copy(busy = true, message = null)
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { onDone() }
                .onFailure { mutable.value = mutable.value.copy(message = it.message ?: "Something went wrong. Try again.") }
            mutable.value = mutable.value.copy(busy = false)
        }
    }

    fun clearMessage() { mutable.value = mutable.value.copy(message = null) }

    fun create(name: String, type: WealthAccountType, openingPaise: Long, onDone: () -> Unit) =
        perform(onDone) { repository.createAccount(name, type, openingPaise, mutable.value.spending.size) }

    fun startTracking(accountId: String) = perform { repository.startTracking(accountId, mutable.value.spending.size) }

    fun saveEdits(account: WealthAccount, newName: String?, newBalance: Long?, onDone: () -> Unit) = perform(onDone) {
        newName?.let { repository.rename(account.id, it) }
        newBalance?.let { repository.setBalance(account.id, it, expected = account.balancePaise) }
    }

    fun archive(accountId: String, onDone: () -> Unit) = perform(onDone) { repository.archive(accountId) }

    fun move(accountId: String, up: Boolean) {
        val ids = mutable.value.spending.map { it.id }.toMutableList()
        val index = ids.indexOf(accountId)
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in ids.indices) return
        ids.add(target, ids.removeAt(index))
        perform { repository.reorder(ids) }
    }

    fun transfer(fromId: String?, toId: String?, amountPaise: Long, note: String, onDone: () -> Unit) {
        val fingerprint = "$fromId|$toId|$amountPaise|$note"
        val request = transferRequest?.takeIf { it.first == fingerprint }
            ?: (fingerprint to UUID.randomUUID().toString()).also { transferRequest = it }
        perform({ transferRequest = null; onDone() }) { repository.transfer(fromId, toId, amountPaise, note, request.second) }
    }

    fun deleteTransfer(id: String) = perform { repository.deleteTransfer(id) }
}
