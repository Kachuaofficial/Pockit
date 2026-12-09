package com.invatech.pockit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val lenderName: String,
    val category: String,
    val originalAmountPaise: Long,
    val outstandingAmountPaise: Long,
    val annualInterestRate: Double,
    val processingFeesPaise: Long = 0,
    val monthlyEmiPaise: Long,
    val startDateMillis: Long,
    val tenureMonths: Int,
    val firstEmiDateMillis: Long,
    val dueDayOfMonth: Int,
    val emisPaid: Int = 0,
    val interestType: String = "REDUCING",
    val autoDebitEnabled: Boolean = false,
    val agreementUri: String = "",
    val notes: String = "",
    val reminderDaysCsv: String = "7,3,1,0",
    val status: String = "ACTIVE",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "loan_payments", indices = [Index("loanId")])
data class LoanPaymentEntity(
    @PrimaryKey val id: String,
    val loanId: String,
    val amountPaise: Long,
    val principalPaise: Long,
    val interestPaise: Long,
    val paymentType: String,
    val paidAtMillis: Long,
    val linkedTransactionId: String? = null,
    val notes: String = "",
    val walletSyncRequested: Boolean = false,
    val walletAccountId: String? = null
)
