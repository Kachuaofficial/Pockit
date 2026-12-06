package com.invatech.pockit

/*
 * Safe-to-spend and runway maths behind the Money tab (moneyToolsSummary).
 */

import com.invatech.pockit.data.repository.BudgetHealth
import com.invatech.pockit.data.repository.CategoryBudgetProgress
import com.invatech.pockit.ui.home.HomeTransactionUi
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.navigation.moneyToolsSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class MoneyToolsSummaryTest {
    private val day10 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 12, 0, 0) }

    private fun expense(paise: Long) = HomeTransactionUi("e$paise", "x", paise, WalletTransactionType.EXPENSE, "Food")

    @Test
    fun withoutBudgetSpreadsBalanceOverRemainingDays() {
        val s = moneyToolsSummary(22_000_00L, emptyList(), null, day10)
        assertEquals(22, s.daysLeftInMonth)
        assertEquals(1_000_00L, s.safeToSpendTodayPaise)
        assertNull(s.balanceLastsDays)
    }

    @Test
    fun budgetRemainingCapsSafeToSpendAndOverspendGivesZero() {
        val within = CategoryBudgetProgress("Overall", 10_000_00L, 5_600_00L, 4_400_00L, 56, BudgetHealth.HEALTHY)
        assertEquals(20_000L, moneyToolsSummary(50_000_00L, emptyList(), within, day10).safeToSpendTodayPaise)
        val over = within.copy(spentPaise = 12_000_00L, remainingPaise = -2_000_00L)
        assertEquals(0L, moneyToolsSummary(50_000_00L, emptyList(), over, day10).safeToSpendTodayPaise)
    }

    @Test
    fun runwayUsesAverageDailySpend() {
        val s = moneyToolsSummary(10_000_00L, listOf(expense(5_000_00L)), null, day10)
        assertEquals(5_000_00L, s.spentThisMonthPaise)
        assertEquals(20, s.balanceLastsDays)
    }
}
