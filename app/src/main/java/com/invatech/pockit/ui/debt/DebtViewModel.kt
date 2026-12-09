package com.invatech.pockit.ui.debt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.invatech.pockit.data.local.entity.LoanEntity
import com.invatech.pockit.data.local.entity.LoanPaymentEntity
import com.invatech.pockit.data.repository.LoanRepository
import com.invatech.pockit.data.repository.LoanSummary
import com.invatech.pockit.data.repository.WalletRepository
import com.invatech.pockit.ui.home.model.WalletTransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

data class DebtUiState(
    val loans: List<LoanEntity> = emptyList(),
    val summary: LoanSummary = LoanSummary(),
    val loading: Boolean = true,
    val message: String? = null
)

class DebtViewModel(
    private val repository: LoanRepository = LoanRepository(),
    private val walletRepository: WalletRepository = WalletRepository()
) : ViewModel() {
    private val message = MutableStateFlow<String?>(null)
    private val paymentInProgress = AtomicBoolean(false)

    val uiState: StateFlow<DebtUiState> = combine(repository.observeLoans(), message) { loans, notice ->
        DebtUiState(loans, repository.summary(loans), loading = false, message = notice)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebtUiState())

    init {
        viewModelScope.launch {
            com.invatech.pockit.data.network.NetworkMonitor.online.collect { online ->
                if (online) reconcileWalletOutbox()
            }
        }
    }

    private suspend fun reconcileWalletOutbox() {
        repository.paymentsNeedingWalletSync().forEach { payment ->
            val loan = repository.loan(payment.loanId) ?: return@forEach
            runCatching {
                walletRepository.addTransaction(
                    title = "${loan.name} EMI", amountPaise = payment.amountPaise,
                    type = WalletTransactionType.EXPENSE, category = "Loan repayment",
                    requestId = payment.linkedTransactionId,
                    occurredAtMillis = payment.paidAtMillis, accountId = payment.walletAccountId
                )
            }.onSuccess { repository.markWalletSynced(payment.id) }
                .onFailure { message.value = "Loan payment is saved. Its wallet entry will retry: ${it.message ?: "connection unavailable"}" }
        }
    }

    fun loan(id: String) = repository.observeLoan(id)
    fun payments(id: String): StateFlow<List<LoanPaymentEntity>> = repository.observePayments(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun nextDue(loan: LoanEntity) = repository.nextDueMillis(loan)
    fun remainingInterest(loan: LoanEntity) = repository.estimateRemainingInterest(loan)

    fun saveLoan(loan: LoanEntity, onSaved: () -> Unit) = viewModelScope.launch {
        runCatching { repository.save(loan) }
            .onSuccess { onSaved() }
            .onFailure { message.value = it.message ?: "Could not save the loan." }
    }

    fun recordPayment(
        loan: LoanEntity,
        amountPaise: Long,
        type: String,
        notes: String,
        addExpense: Boolean,
        onSaved: () -> Unit
    ) = viewModelScope.launch {
        if (!paymentInProgress.compareAndSet(false, true)) return@launch
        val paymentId = UUID.randomUUID().toString()
        try { runCatching {
            val transactionId = if (addExpense) "emi_$paymentId" else null
            val accountId = if (addExpense) com.invatech.pockit.data.repository.MoneyAccountRepository.lastUsed(WalletTransactionType.EXPENSE) else null
            // The local payment and its wallet operation ID commit first. If cloud work is
            // interrupted, this Room outbox replays the same idempotent wallet request.
            val appliedPaise = repository.recordPayment(loan.id, amountPaise, type, notes, paymentId = paymentId,
                transactionId = transactionId, walletAccountId = accountId)
            if (transactionId != null) {
                runCatching {
                    walletRepository.addTransaction("${loan.name} EMI", appliedPaise, WalletTransactionType.EXPENSE,
                        "Loan repayment", requestId = transactionId, accountId = accountId)
                }.onSuccess { repository.markWalletSynced(paymentId) }
                    .onFailure { message.value = "Payment saved. The linked wallet expense will retry when connected." }
            }
            onSaved()
        }.onFailure { message.value = it.message ?: "Payment could not be recorded." }
        } finally { paymentInProgress.set(false) }
    }

    fun clearMessage() { message.value = null }
}
