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

    val uiState: StateFlow<DebtUiState> = combine(repository.observeLoans(), message) { loans, notice ->
        DebtUiState(loans, repository.summary(loans), loading = false, message = notice)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebtUiState())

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
        val paymentId = UUID.randomUUID().toString()
        runCatching {
            val transactionId = if (addExpense) walletRepository.addTransaction(
                title = "${loan.name} EMI",
                amountPaise = amountPaise,
                type = WalletTransactionType.EXPENSE,
                category = "Loan repayment",
                requestId = "emi_$paymentId"
            ).second else null
            repository.recordPayment(loan.id, amountPaise, type, notes, paymentId = paymentId, transactionId = transactionId)
        }.onSuccess { onSaved() }.onFailure { message.value = it.message ?: "Payment could not be recorded." }
    }

    fun clearMessage() { message.value = null }
}
