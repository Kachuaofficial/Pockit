package com.invatech.pockit.ui.finance

/*
 * Screen state and actions for personal udhar, goals and detected-payment review.
 * Partitions owner-scoped FinanceRecord rows by kind and serializes actions through a busy flag.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.local.database.*
import com.invatech.pockit.data.repository.WalletRepository
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.home.model.WalletTransactionType
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

class FinanceViewModel : ViewModel() {
    private val owner = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    private val dao = FinanceDatabase.get(PockitApplication.instance).records()
    private val repo = com.invatech.pockit.data.repository.FinanceRepository(owner)
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val syncGeneration = MutableStateFlow(0)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val records = syncGeneration.flatMapLatest { repo.observe().catch { _error.value = "Cloud sync failed: ${it.message}" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pending = records.map { it.filter { row -> row.kind == "UPI" && row.status == "PENDING" } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val ledger = records.map { it.filter { row -> row.kind == "UDHAR" } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val goals = records.map { it.filter { row -> row.kind == "GOAL" } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun retrySync() { _error.value = null; syncGeneration.value++ }
    fun clearError() { _error.value = null }
    /**
     * Allows one finance action at a time, validates the captured owner against the active session
     * and publishes an error on failure. finally clears busy state, including after cancellation.
     */
    private fun perform(action: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                check(owner.isNotBlank() && FirebaseAuth.getInstance().currentUser?.uid == owner) { "Please sign in again." }
                action()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _error.value = e.message ?: "Unable to save. Please try again."
            } finally { _busy.value = false }
        }
    }
    /**
     * Writes the reviewed amount/category into the wallet using a stable upi_<record ID> request
     * key, then marks the review APPROVED. These are two operations, not one cross-record
     * transaction; the stable wallet key protects a retry from a second balance effect.
     */
    fun approve(record: FinanceRecord, name: String, amount: Long, direction: String, category: String, accountId: String?) = perform {
        require(record.owner == owner && amount in 1..Money.MAX_AMOUNT && name.isNotBlank())
        val type = WalletTransactionType.valueOf(direction)
        WalletRepository().addTransaction(name, amount, type, category, "upi_${record.id}", record.occurredAt,
            accountId = accountId)
        com.invatech.pockit.data.repository.MoneyAccountRepository.rememberUsed(type, accountId)
        repo.status(record, "APPROVED")
    }
    fun reject(record: FinanceRecord) = perform { repo.status(record, "REJECTED") }
    /**
     * Normalizes the person name and checks that a repayment does not exceed the outstanding
     * position. Saves a personal-ledger record; this is separate from the connected-friend
     * repository.
     */
    fun addUdhar(name: String, amount: Long, direction: String, note: String, accountId: String? = null, onSaved: () -> Unit) = perform {
        require(name.isNotBlank() && amount in 1..Money.MAX_AMOUNT)
        require(direction in listOf("LENT", "BORROWED", "RECEIVED", "REPAID"))
        val canonicalName = name.trim().replace(Regex("\\s+"), " ")
        val existing = records.value.filter { it.kind == "UDHAR" }.filter { it.name.equals(canonicalName, true) }
        val balance = udharBalance(existing)
        if (direction == "RECEIVED") require(balance > 0 && amount <= balance) { "Repayment exceeds the amount owed to you." }
        if (direction == "REPAID") require(balance < 0 && amount <= -balance) { "Repayment exceeds what you owe." }
        val id = UUID.randomUUID().toString()
        val personName = existing.firstOrNull()?.name ?: canonicalName
        repo.save(FinanceRecord(id, owner, "UDHAR", personName, amount, direction, note = note.trim(), status = "SAVED"))
        if (accountId != null) {
            val kind = when (direction) {
                "LENT" -> com.invatech.pockit.data.repository.MoveKind.LENT
                "BORROWED" -> com.invatech.pockit.data.repository.MoveKind.BORROWED
                "RECEIVED" -> com.invatech.pockit.data.repository.MoveKind.SETTLE_RECEIVED
                else -> com.invatech.pockit.data.repository.MoveKind.SETTLE_PAID
            }
            val incoming = direction == "BORROWED" || direction == "RECEIVED"
            com.invatech.pockit.data.repository.MoneyAccountRepository().recordMove("udhar_$id", kind, accountId,
                cashPaise = if (incoming) amount else -amount, spendPaise = 0, title = "${kind.label} · $personName")
        }
        onSaved()
    }
    fun deleteEntry(record: FinanceRecord) = perform {
        require(record.owner == owner)
        repo.status(record, "DELETED")
        if (record.kind == "UDHAR") com.invatech.pockit.data.repository.MoneyAccountRepository().reverseMove("udhar_${record.id}")
    }
    /**
     * Creates a goal whose amountPaise is the target and whose direction initially stores zero
     * contributed paise.
     */
    fun addGoal(name: String, target: Long, onSaved: () -> Unit) = perform {
        require(name.isNotBlank() && target in 1..Money.MAX_AMOUNT)
        repo.save(FinanceRecord(UUID.randomUUID().toString(), owner, "GOAL", name.trim(), target, "0", status = "SAVED"))
        onSaved()
    }
    fun contribute(goal: FinanceRecord, amount: Long, onSaved: () -> Unit) = perform {
        require(amount > 0 && goal.owner == owner)
        repo.contribute(goal, amount)
        onSaved()
    }
}

/**
 * Positive means the named person owes the user; negative means the user owes that person. LENT
 * and REPAID increase the net position, while BORROWED and RECEIVED reduce it.
 */
fun udharBalance(rows: List<FinanceRecord>): Long = Money.sum(rows.map {
    if (it.direction == "LENT" || it.direction == "REPAID") it.amountPaise else -it.amountPaise
})
