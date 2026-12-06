package com.invatech.pockit

/*
 * Due-date maths for bills (domain/BillSchedule) and the pure list state (buildBillsState).
 */

import com.invatech.pockit.data.local.entity.SubscriptionEntity
import com.invatech.pockit.domain.BillCycle
import com.invatech.pockit.domain.BillSchedule
import com.invatech.pockit.domain.BillStatus
import com.invatech.pockit.ui.bills.buildBillsState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class BillScheduleTest {
    private fun day(y: Int, m: Int, d: Int): Calendar = Calendar.getInstance().apply { clear(); set(y, m, d, 10, 30) }
    private fun millis(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { clear(); set(y, m, d) }.timeInMillis

    @Test fun firstDueRollsToNextMonthAndClamps() {
        val now = day(2026, Calendar.JANUARY, 31)
        assertEquals(millis(2026, Calendar.JANUARY, 31), BillSchedule.firstDue(BillCycle.MONTHLY, 31, now))
        assertEquals(millis(2026, Calendar.FEBRUARY, 5), BillSchedule.firstDue(BillCycle.MONTHLY, 5, now))
        val feb = day(2026, Calendar.FEBRUARY, 10)
        assertEquals(millis(2026, Calendar.FEBRUARY, 28), BillSchedule.firstDue(BillCycle.MONTHLY, 31, feb))
    }

    @Test fun advanceKeepsIntendedDay() {
        val base = day(2026, Calendar.JANUARY, 1)
        val feb = BillSchedule.advance(millis(2026, Calendar.JANUARY, 31), BillCycle.MONTHLY, 31, base)
        assertEquals(millis(2026, Calendar.FEBRUARY, 28), feb)
        assertEquals(millis(2026, Calendar.MARCH, 31), BillSchedule.advance(feb, BillCycle.MONTHLY, 31, base))
        assertEquals(millis(2026, Calendar.APRIL, 15), BillSchedule.advance(millis(2026, Calendar.JANUARY, 15), BillCycle.QUARTERLY, 15, base))
        assertEquals(millis(2027, Calendar.JANUARY, 15), BillSchedule.advance(millis(2026, Calendar.JANUARY, 15), BillCycle.YEARLY, 15, base))
        assertEquals(millis(2026, Calendar.JANUARY, 22), BillSchedule.advance(millis(2026, Calendar.JANUARY, 15), BillCycle.WEEKLY, 15, base))
    }

    @Test fun daysUntilAndStatus() {
        val now = day(2026, Calendar.MARCH, 10)
        assertEquals(-2, BillSchedule.daysUntil(millis(2026, Calendar.MARCH, 8), now))
        assertEquals(0, BillSchedule.daysUntil(millis(2026, Calendar.MARCH, 10), now))
        assertEquals(BillStatus.OVERDUE, BillSchedule.status(-1, 1))
        assertEquals(BillStatus.DUE_TODAY, BillSchedule.status(0, 1))
        assertEquals(BillStatus.DUE_SOON, BillSchedule.status(3, 1))
        assertEquals(BillStatus.DUE_SOON, BillSchedule.status(7, 7))
        assertEquals(BillStatus.UPCOMING, BillSchedule.status(5, 1))
    }

    @Test fun monthlyEquivalent() {
        assertEquals(43_333L, BillSchedule.monthlyPaise(10_000, BillCycle.WEEKLY))
        assertEquals(10_000L, BillSchedule.monthlyPaise(30_000, BillCycle.QUARTERLY))
        assertEquals(12_500L, BillSchedule.monthlyPaise(150_000, BillCycle.YEARLY))
        assertEquals(BillCycle.MONTHLY, BillCycle.of("nonsense"))
    }

    @Test fun stateSortsByDueAndTotalsActiveOnly() {
        val now = day(2026, Calendar.MARCH, 10)
        fun row(id: String, amount: Long, due: Long, active: Boolean = true, cycle: String = "MONTHLY") =
            SubscriptionEntity(id, id, amount, cycle, 1, "Other", nextDueMillis = due, isActive = active)
        val state = buildBillsState(
            listOf(
                row("rent", 1_000_000, millis(2026, Calendar.MARCH, 20)),
                row("netflix", 64_900, millis(2026, Calendar.MARCH, 8)),
                row("gym", 120_000, millis(2026, Calendar.MARCH, 12), cycle = "QUARTERLY"),
                row("old", 50_000, millis(2026, Calendar.MARCH, 11), active = false)
            ),
            now
        )
        assertEquals(listOf("netflix", "gym", "rent"), state.bills.map { it.id })
        assertEquals(listOf("old"), state.paused.map { it.id })
        assertEquals(1_000_000L + 64_900L + 40_000L, state.monthlyTotalPaise)
        assertEquals(1, state.overdueCount)
        assertEquals(120_000L, state.dueThisWeekPaise)
    }
}
