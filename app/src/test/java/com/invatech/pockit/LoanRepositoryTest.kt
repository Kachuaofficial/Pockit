package com.invatech.pockit

import com.invatech.pockit.data.local.entity.LoanEntity
import com.invatech.pockit.data.repository.LoanRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanRepositoryTest {
    @Test
    fun reducingBalanceEmi_matchesReferenceCalculation() {
        val emi = LoanRepository.calculateEmi(10_000_000, 14.0, 24)
        assertTrue(emi in 479_900..480_300)
    }

    @Test
    fun monthlyEmi_usesSelectedInterestModel() {
        assertEquals(250_000, LoanRepository.calculateMonthlyEmi(3_000_000, 0.0, 12, "INTEREST_FREE"))
        assertEquals(280_000, LoanRepository.calculateMonthlyEmi(3_000_000, 12.0, 12, "FLAT"))
        assertTrue(LoanRepository.calculateMonthlyEmi(3_000_000, 12.0, 12, "REDUCING") in 266_000..267_000)
    }

    @Test
    fun summary_usesOnlyActiveLoans() {
        val repository = LoanRepository()
        val active = loan("active", 3_000_000, 1_200_000, 250_000, "ACTIVE")
        val closed = loan("closed", 2_000_000, 0, 100_000, "CLOSED")
        val summary = repository.summary(listOf(active, closed))

        assertEquals(1_200_000, summary.totalOutstandingPaise)
        assertEquals(250_000, summary.monthlyEmiPaise)
        assertEquals(1, summary.activeLoans)
        assertEquals(0.6f, summary.repaidFraction, 0.001f)
    }

    @Test
    fun paymentAllocations_conserveAppliedAmountAndCapPrepayment() {
        val partial = LoanRepository.allocatePayment(10_000, 500, 700, "PARTIAL")
        assertEquals(700L, partial.appliedPaise)
        assertEquals(500L, partial.interestPaise)
        assertEquals(200L, partial.principalPaise)
        assertEquals(9_800L, partial.newOutstandingPaise)

        val extra = LoanRepository.allocatePayment(600, 500, 2_000, "EXTRA_PRINCIPAL")
        assertEquals(600L, extra.appliedPaise)
        assertEquals(600L, extra.principalPaise)
        assertEquals(0L, extra.interestPaise)
        assertEquals(0L, extra.newOutstandingPaise)

        val finalEmi = LoanRepository.allocatePayment(100, 50, 5_000, "FULL")
        assertEquals(150L, finalEmi.appliedPaise)
        assertEquals(finalEmi.appliedPaise, finalEmi.principalPaise + finalEmi.interestPaise)
        assertEquals(0L, finalEmi.newOutstandingPaise)
    }

    private fun loan(id: String, original: Long, outstanding: Long, emi: Long, status: String) = LoanEntity(
        id = id,
        name = "Phone loan",
        lenderName = "Pockit Finance",
        category = "Mobile EMI",
        originalAmountPaise = original,
        outstandingAmountPaise = outstanding,
        annualInterestRate = 12.0,
        monthlyEmiPaise = emi,
        startDateMillis = 1,
        tenureMonths = 14,
        firstEmiDateMillis = 1,
        dueDayOfMonth = 5,
        emisPaid = 8,
        status = status
    )
}
