package com.invatech.pockit.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.invatech.pockit.data.local.entity.LoanEntity
import com.invatech.pockit.data.local.entity.LoanPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY CASE status WHEN 'ACTIVE' THEN 0 ELSE 1 END, createdAtMillis DESC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :id LIMIT 1")
    fun observeLoan(id: String): Flow<LoanEntity?>

    @Query("SELECT * FROM loans WHERE id = :id LIMIT 1")
    suspend fun getLoan(id: String): LoanEntity?

    @Query("SELECT * FROM loans WHERE status = 'ACTIVE'")
    suspend fun getActiveLoans(): List<LoanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(loan: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: String)

    @Query("SELECT * FROM loan_payments WHERE loanId = :loanId ORDER BY paidAtMillis DESC")
    fun observePayments(loanId: String): Flow<List<LoanPaymentEntity>>

    @Query("SELECT * FROM loan_payments WHERE id = :id LIMIT 1")
    suspend fun getPayment(id: String): LoanPaymentEntity?

    @Query("SELECT * FROM loan_payments WHERE walletSyncRequested = 1 ORDER BY paidAtMillis, id")
    suspend fun paymentsNeedingWalletSync(): List<LoanPaymentEntity>

    @Query("UPDATE loan_payments SET walletSyncRequested = 0 WHERE id = :paymentId")
    suspend fun markWalletSynced(paymentId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: LoanPaymentEntity)

    @Query("UPDATE loans SET outstandingAmountPaise = :outstanding, emisPaid = :emisPaid, status = :status WHERE id = :loanId")
    suspend fun applyLoanBalance(loanId: String, outstanding: Long, emisPaid: Int, status: String)

    @Transaction
    suspend fun recordPayment(payment: LoanPaymentEntity, newOutstanding: Long, newEmisPaid: Int) {
        if (getPayment(payment.id) != null) return
        insertPayment(payment)
        applyLoanBalance(payment.loanId, newOutstanding, newEmisPaid, if (newOutstanding == 0L) "CLOSED" else "ACTIVE")
    }
}
