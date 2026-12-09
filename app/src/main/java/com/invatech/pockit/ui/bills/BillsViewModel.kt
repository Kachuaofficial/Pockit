package com.invatech.pockit.ui.bills

/*
 * State and actions for Bills & subscriptions. Rows come from SubscriptionRepository (Room cache +
 * Firestore). [buildBillsState] is pure: it orders active bills by their next unpaid due date and
 * derives the monthly commitment, overdue and due-this-week figures. Marking a bill paid advances
 * its stored due date by one cycle and can log the amount as a wallet expense, using a request ID
 * tied to that due date so a retry never adds the expense twice.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.invatech.pockit.data.local.entity.SubscriptionEntity
import com.invatech.pockit.data.network.NetworkMonitor
import com.invatech.pockit.data.repository.SubscriptionRepository
import com.invatech.pockit.data.repository.WalletRepository
import com.invatech.pockit.domain.BillCycle
import com.invatech.pockit.domain.BillSchedule
import com.invatech.pockit.domain.BillStatus
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.home.model.WalletTransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

/** One bill as shown in the list. */
data class BillUi(
    val entity: SubscriptionEntity,
    val cycle: BillCycle,
    val dueMillis: Long,
    val daysUntil: Int,
    val status: BillStatus,
    val monthlyPaise: Long
) {
    val id: String get() = entity.id
}

data class BillsUiState(
    /** Active bills, soonest (or most overdue) first. */
    val bills: List<BillUi> = emptyList(),
    val paused: List<BillUi> = emptyList(),
    val monthlyTotalPaise: Long = 0L,
    val dueThisWeekPaise: Long = 0L,
    val overdueCount: Int = 0,
    val overduePaise: Long = 0L,
    val loading: Boolean = true,
    val busyId: String? = null,
    val message: String? = null
) {
    val next: BillUi? get() = bills.firstOrNull()
    val isEmpty: Boolean get() = bills.isEmpty() && paused.isEmpty()
}

/** Pure derivation of the list state from stored rows. */
fun buildBillsState(rows: List<SubscriptionEntity>, now: Calendar = Calendar.getInstance()): BillsUiState {
    val mapped = rows.map { row ->
        val cycle = BillCycle.of(row.billingCycle)
        val due = BillSchedule.dueMillis(row.nextDueMillis, cycle, row.dueDayOfMonth, now)
        val days = BillSchedule.daysUntil(due, now)
        BillUi(row, cycle, due, days, BillSchedule.status(days, row.reminderDaysBefore), BillSchedule.monthlyPaise(row.amountPaise, cycle))
    }
    val active = mapped.filter { it.entity.isActive }.sortedWith(compareBy<BillUi> { it.dueMillis }.thenBy { it.entity.title.lowercase() })
    val overdue = active.filter { it.status == BillStatus.OVERDUE }
    return BillsUiState(
        bills = active,
        paused = mapped.filter { !it.entity.isActive }.sortedBy { it.entity.title.lowercase() },
        monthlyTotalPaise = Money.sum(active.map { it.monthlyPaise }),
        dueThisWeekPaise = Money.sum(active.filter { it.daysUntil in 0..6 }.map { it.entity.amountPaise }),
        overdueCount = overdue.size,
        overduePaise = Money.sum(overdue.map { it.entity.amountPaise }),
        loading = false
    )
}

/** Wallet category used when a paid bill is logged as an expense. */
internal fun walletCategoryFor(billCategory: String): String =
    if (billCategory.equals("Entertainment", ignoreCase = true)) "Entertainment" else "Bills"

class BillsViewModel(
    private val repository: SubscriptionRepository = SubscriptionRepository(),
    private val walletRepository: WalletRepository = WalletRepository()
) : ViewModel() {
    private val message = MutableStateFlow<String?>(null)
    private val busyId = MutableStateFlow<String?>(null)

    /** Title/category a quick-start chip hands to the add form; consumed once by the form. */
    var preset: Pair<String, String>? = null

    val uiState: StateFlow<BillsUiState> = combine(repository.observeSubscriptions(), message, busyId, repository.syncError) { rows, notice, busy, sync ->
        buildBillsState(rows).copy(busyId = busy, message = notice ?: sync)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BillsUiState())

    fun bill(id: String): SubscriptionEntity? = uiState.value.let { s -> (s.bills + s.paused).firstOrNull { it.id == id }?.entity }

    /** Saves a new or edited bill. New bills get a fresh ID; [onSaved] runs only after the cloud accepts it. */
    fun save(
        existing: SubscriptionEntity?,
        title: String,
        amountPaise: Long,
        cycle: BillCycle,
        dueMillis: Long,
        category: String,
        reminderDays: Int,
        paymentMethod: String,
        isActive: Boolean,
        onSaved: () -> Unit
    ) = viewModelScope.launch {
        busyId.value = existing?.id ?: NEW_ID
        runCatching {
            require(title.isNotBlank()) { "Give the bill a name." }
            require(amountPaise in 1..Money.MAX_AMOUNT) { "Enter an amount above zero." }
            val day = Calendar.getInstance().apply { timeInMillis = dueMillis }.get(Calendar.DAY_OF_MONTH)
            val row = (existing ?: SubscriptionEntity(id = UUID.randomUUID().toString(), title = "", amountPaise = 0, billingCycle = "", dueDayOfMonth = 1, category = ""))
                .copy(
                    title = title.trim(),
                    amountPaise = amountPaise,
                    billingCycle = cycle.storage,
                    dueDayOfMonth = day,
                    category = category,
                    reminderDaysBefore = reminderDays,
                    paymentMethod = paymentMethod,
                    isActive = isActive,
                    nextDueMillis = BillSchedule.startOfDay(dueMillis)
                )
            repository.addOrUpdateSubscription(row, expected = existing)
        }.onSuccess { message.value = null; onSaved() }
            .onFailure { message.value = it.message ?: "Could not save the bill." }
        busyId.value = null
    }

    fun delete(id: String, onDeleted: () -> Unit = {}) = viewModelScope.launch {
        busyId.value = id
        runCatching { repository.deleteSubscription(id) }
            .onSuccess { onDeleted() }
            .onFailure { message.value = it.message ?: "Could not delete the bill." }
        busyId.value = null
    }

    fun setActive(bill: BillUi, active: Boolean) = viewModelScope.launch {
        busyId.value = bill.id
        runCatching { repository.addOrUpdateSubscription(bill.entity.copy(isActive = active), expected = bill.entity) }
            .onFailure { message.value = it.message ?: "Could not update the bill." }
        busyId.value = null
    }

    /**
     * Marks the current cycle paid: optionally logs a wallet expense, then moves the due date one
     * cycle ahead. Requires connectivity up front so the two writes do not split.
     */
    fun markPaid(bill: BillUi, logExpense: Boolean, onPaid: () -> Unit) = viewModelScope.launch {
        busyId.value = bill.id
        runCatching {
            NetworkMonitor.requireOnline()
            if (logExpense) walletRepository.addTransaction(
                title = bill.entity.title,
                amountPaise = bill.entity.amountPaise,
                type = WalletTransactionType.EXPENSE,
                category = walletCategoryFor(bill.entity.category),
                requestId = "bill_${bill.id}_${bill.dueMillis}",
                // Paid from the account last used for an expense; a removed one falls back to Not assigned.
                accountId = com.invatech.pockit.data.repository.MoneyAccountRepository.lastUsed(WalletTransactionType.EXPENSE)
            )
            val next = BillSchedule.advance(bill.dueMillis, bill.cycle, bill.entity.dueDayOfMonth)
            repository.addOrUpdateSubscription(bill.entity.copy(nextDueMillis = next), expected = bill.entity)
        }.onSuccess { message.value = null; onPaid() }
            .onFailure { message.value = it.message ?: "Could not mark the bill paid." }
        busyId.value = null
    }

    fun clearMessage() { message.value = null; repository.syncError.value = null }

    fun retrySync() = viewModelScope.launch { repository.syncFromFirebase() }

    companion object { const val NEW_ID = "__new__" }
}
