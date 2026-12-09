package com.invatech.pockit.data.repository

import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.local.entity.LoanEntity
import com.invatech.pockit.data.local.entity.LoanPaymentEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

data class LoanSummary(
    val totalOutstandingPaise: Long = 0,
    val monthlyEmiPaise: Long = 0,
    val principalRepaidPaise: Long = 0,
    val interestRemainingPaise: Long = 0,
    val overdueAmountPaise: Long = 0,
    val activeLoans: Int = 0,
    val repaidFraction: Float = 0f,
    val debtFreeDateMillis: Long? = null
)

data class LoanPaymentAllocation(val appliedPaise: Long, val principalPaise: Long, val interestPaise: Long, val newOutstandingPaise: Long)

class LoanRepository {
    private val dao get() = PockitApplication.instance.database.loanDao()

    fun observeLoans(): Flow<List<LoanEntity>> = dao.observeLoans()
    fun observeLoan(id: String): Flow<LoanEntity?> = dao.observeLoan(id)
    fun observePayments(id: String): Flow<List<LoanPaymentEntity>> = dao.observePayments(id)
    suspend fun loan(id: String) = dao.getLoan(id)
    suspend fun save(loan: LoanEntity) = dao.upsertLoan(loan)
    suspend fun delete(id: String) = dao.deleteLoan(id)
    suspend fun paymentsNeedingWalletSync() = dao.paymentsNeedingWalletSync()
    suspend fun markWalletSynced(paymentId: String) = dao.markWalletSynced(paymentId)

    fun summary(loans: List<LoanEntity>): LoanSummary {
        val active = loans.filter { it.status == "ACTIVE" }
        val original = active.sumOf { it.originalAmountPaise }
        val outstanding = active.sumOf { it.outstandingAmountPaise }
        val longestRemaining = active.maxOfOrNull { max(0, it.tenureMonths - it.emisPaid) }
        val debtFree = longestRemaining?.let {
            Calendar.getInstance().apply { add(Calendar.MONTH, it) }.timeInMillis
        }
        return LoanSummary(
            totalOutstandingPaise = outstanding,
            monthlyEmiPaise = active.sumOf { it.monthlyEmiPaise },
            principalRepaidPaise = active.sumOf { max(0, it.originalAmountPaise - it.outstandingAmountPaise) },
            interestRemainingPaise = active.sumOf { estimateRemainingInterest(it) },
            overdueAmountPaise = active.filter { nextDueMillis(it) < System.currentTimeMillis() }.sumOf { it.monthlyEmiPaise },
            activeLoans = active.size,
            repaidFraction = if (original == 0L) 0f else ((original - outstanding).toFloat() / original).coerceIn(0f, 1f),
            debtFreeDateMillis = debtFree
        )
    }

    fun nextDueMillis(loan: LoanEntity): Long {
        val due = Calendar.getInstance().apply {
            timeInMillis = loan.firstEmiDateMillis
            add(Calendar.MONTH, loan.emisPaid)
            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            set(Calendar.DAY_OF_MONTH, min(loan.dueDayOfMonth, getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        return due.timeInMillis
    }

    fun estimateRemainingInterest(loan: LoanEntity): Long {
        val months = max(0, loan.tenureMonths - loan.emisPaid)
        return max(0, loan.monthlyEmiPaise * months - loan.outstandingAmountPaise)
    }

    suspend fun recordPayment(
        loanId: String,
        amountPaise: Long,
        type: String,
        notes: String,
        paidAtMillis: Long = System.currentTimeMillis(),
        paymentId: String = UUID.randomUUID().toString(),
        transactionId: String? = null,
        walletAccountId: String? = null
    ): Long {
        val loan = dao.getLoan(loanId) ?: error("Loan not found")
        require(amountPaise > 0) { "Enter an amount greater than zero." }
        val monthlyRate = loan.annualInterestRate / 1200.0
        val calculatedInterest = when (loan.interestType) {
            "INTEREST_FREE" -> 0L
            "FLAT" -> (loan.originalAmountPaise * loan.annualInterestRate / 1200.0).roundToLong()
            else -> (loan.outstandingAmountPaise * monthlyRate).roundToLong()
        }.coerceAtLeast(0)
        val allocation = allocatePayment(loan.outstandingAmountPaise, calculatedInterest, amountPaise, type)
        val countAsEmi = type in setOf("FULL", "PARTIAL", "LATE") && allocation.appliedPaise >= loan.monthlyEmiPaise
        dao.recordPayment(
            LoanPaymentEntity(paymentId, loanId, allocation.appliedPaise, allocation.principalPaise, allocation.interestPaise, type, paidAtMillis, transactionId, notes, transactionId != null, walletAccountId),
            allocation.newOutstandingPaise,
            loan.emisPaid + if (countAsEmi) 1 else 0
        )
        return allocation.appliedPaise
    }

    companion object {
        fun allocatePayment(outstandingPaise: Long, calculatedInterestPaise: Long, requestedPaise: Long, type: String): LoanPaymentAllocation {
            require(outstandingPaise >= 0 && calculatedInterestPaise >= 0 && requestedPaise > 0)
            val principalOnly = type == "EXTRA_PRINCIPAL" || type == "FORECLOSURE"
            val applied = if (principalOnly) min(requestedPaise, outstandingPaise)
                else min(requestedPaise, Math.addExact(outstandingPaise, calculatedInterestPaise))
            require(applied > 0) { "This loan has no remaining balance." }
            val interest = if (principalOnly) 0L else min(calculatedInterestPaise, applied)
            val principal = min(outstandingPaise, applied - interest)
            check(Math.addExact(principal, interest) == applied) { "Payment allocation did not balance." }
            return LoanPaymentAllocation(applied, principal, interest, outstandingPaise - principal)
        }

        /** Calculates the contractual monthly installment for the selected interest model. */
        fun calculateMonthlyEmi(
            principalPaise: Long,
            annualRate: Double,
            months: Int,
            interestType: String
        ): Long {
            if (principalPaise <= 0 || months <= 0) return 0
            return when (interestType) {
                "INTEREST_FREE" -> (principalPaise.toDouble() / months).roundToLong()
                "FLAT" -> {
                    val interest = principalPaise * (annualRate.coerceAtLeast(0.0) / 100.0) * (months / 12.0)
                    ((principalPaise + interest) / months).roundToLong()
                }
                else -> calculateEmi(principalPaise, annualRate.coerceAtLeast(0.0), months)
            }
        }

        fun calculateEmi(principalPaise: Long, annualRate: Double, months: Int): Long {
            if (months <= 0) return 0
            val r = annualRate / 1200.0
            if (r == 0.0) return principalPaise / months
            val factor = (1 + r).pow(months)
            return (principalPaise * r * factor / (factor - 1)).roundToLong()
        }
    }
}
