package com.invatech.pockit

/*
 * Smart Coach rules: snapshot aggregation, budget pace, dues, goals, streaks, filtering.
 */

import com.invatech.pockit.domain.coach.CoachBudget
import com.invatech.pockit.domain.coach.CoachEngine
import com.invatech.pockit.domain.coach.CoachEntry
import com.invatech.pockit.domain.coach.CoachGoal
import com.invatech.pockit.domain.coach.CoachPayment
import com.invatech.pockit.domain.coach.CoachSnapshot
import com.invatech.pockit.domain.coach.CoachTone
import com.invatech.pockit.domain.coach.buildCoachSnapshot
import com.invatech.pockit.domain.coach.ordinal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CoachEngineTest {
    private val dec10 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 12, 0, 0); set(Calendar.MILLISECOND, 0) }
    private fun daysAgo(n: Int) = (dec10.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -n) }.timeInMillis
    private fun expense(rupees: Long, daysAgo: Int = 0, category: String = "Food") = CoachEntry(rupees * 100, true, category, daysAgo(daysAgo))

    private fun snapshot(
        entries: List<CoachEntry> = listOf(expense(100)),
        balance: Long = 50_000_00L,
        budgets: List<CoachBudget> = emptyList(),
        payments: List<CoachPayment> = emptyList(),
        goals: List<CoachGoal> = emptyList(),
        receivable: Long = 0, payable: Long = 0
    ): CoachSnapshot = buildCoachSnapshot(entries, balance, budgets, payments, goals, receivable, payable, dec10)

    private fun ids(s: CoachSnapshot) = CoachEngine.evaluate(s).map { it.id }

    @Test
    fun ordinalsUseEnglishSuffixes() {
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "20th", "21st", "22nd", "23rd"),
            listOf(1, 2, 3, 4, 11, 12, 13, 20, 21, 22, 23).map(::ordinal))
    }

    @Test
    fun snapshotAggregatesMonthTodayWeeksAndCategories() {
        val s = snapshot(
            entries = listOf(expense(100), expense(200, 3, "Travel"), expense(400, 9), expense(999, 12), CoachEntry(5_000_00, false, "Salary", daysAgo(1))),
            budgets = listOf(CoachBudget("Overall", 10_000_00), CoachBudget("Food", 600_00))
        )
        assertEquals("2026-12", s.monthKey)
        assertEquals(700_00L, s.spentThisMonthPaise) // 999 was in November
        assertEquals(100_00L, s.spentTodayPaise)
        assertEquals(10_000_00L, s.overallLimitPaise)
        assertEquals(500_00L, s.categories.single().spentPaise)
        assertEquals(300_00L, s.last7DaysSpentPaise)
        assertEquals(400_00L + 999_00L, s.previous7DaysSpentPaise)
        assertEquals(22, s.daysLeft)
        assertEquals(0, s.daysSinceLastEntry)
    }

    @Test
    fun noEntriesGivesOnlyTheStarterTip() {
        assertEquals(listOf("start"), ids(snapshot(entries = emptyList())))
    }

    @Test
    fun fastSpendingPredictsBudgetRunOutDay() {
        // ₹8,000 by the 10th against ₹16,000 -> ₹800/day -> runs out on the 20th.
        val tips = CoachEngine.evaluate(snapshot(entries = (0 until 8).map { expense(1_000, it) }, budgets = listOf(CoachBudget("Overall", 16_000_00))))
        val pace = tips.first { it.id == "pace-2026-12" }
        assertTrue(pace.title, pace.title.endsWith("ends on the 20th"))
        assertEquals(CoachTone.WARNING, pace.tone)
        assertTrue(pace.message.contains("₹363")) // ₹8,000 left / 22 days
    }

    @Test
    fun crossedBudgetIsAnAlertAboveEverythingButOverdueEmi() {
        val tips = CoachEngine.evaluate(snapshot(
            entries = listOf(expense(6_000)), budgets = listOf(CoachBudget("Overall", 5_000_00)),
            payments = listOf(CoachPayment("l1", "Bike loan", 3_000_00, -2, isEmi = true))
        ))
        assertEquals(listOf("overdue-l1-2026-12", "over-2026-12"), tips.take(2).map { it.id })
        assertTrue(tips[1].message.contains("₹1,000 over"))
    }

    @Test
    fun underPaceSpendingGetsPraise() {
        assertTrue("under-pace-2026-12" in ids(snapshot(entries = listOf(expense(1_000)), budgets = listOf(CoachBudget("Overall", 30_000_00)))))
    }

    @Test
    fun withoutBudgetWarnsWhenBalanceRunsOutBeforeMonthEnd() {
        // ₹10,000 spent by the 10th = ₹1,000/day, balance ₹5,000 lasts 5 days -> 15th.
        val tip = CoachEngine.evaluate(snapshot(entries = listOf(expense(10_000)), balance = 5_000_00)).first { it.id.startsWith("runway") }
        assertTrue(tip.title, tip.title.endsWith("15th"))
    }

    @Test
    fun upcomingBillsAndCategoryOverspend() {
        val tips = CoachEngine.evaluate(snapshot(
            entries = listOf(expense(900), expense(100, 1, "Fun")),
            budgets = listOf(CoachBudget("Food", 800_00), CoachBudget("Fun", 120_00)),
            payments = listOf(CoachPayment("s1", "Netflix", 649_00, 1, isEmi = false), CoachPayment("s2", "Gym", 999_00, 9, isEmi = false))
        ))
        val byId = tips.associateBy { it.id }
        assertEquals("Netflix due tomorrow", byId.getValue("due-s1-2026-12-1").title)
        assertFalse(byId.keys.any { it.startsWith("due-s2") })
        assertEquals("Food budget crossed", byId.getValue("cat-Food-2026-12-100").title)
        assertEquals("Fun is at 83% of budget", byId.getValue("cat-Fun-2026-12-80").title)
    }

    @Test
    fun goalsStreaksDuesAndQuietDays() {
        val s = snapshot(
            entries = listOf(expense(50, 4), CoachEntry(100_00, false, "Gift", daysAgo(20))),
            goals = listOf(CoachGoal("g1", "Laptop", 60_000_00, 60_000_00), CoachGoal("g2", "Trip", 6_000_00, 10_000_00)),
            receivable = 1_500_00, payable = 50_00
        )
        assertEquals(3, s.noSpendStreakDays)
        assertEquals(4, s.daysSinceLastEntry)
        val ids = ids(s)
        assertTrue("goal-done-g1" in ids)
        assertTrue("goal-g2-2" in ids)
        assertTrue("streak-2026-12-10" in ids)
        assertTrue(ids.any { it.startsWith("owed-") })
        assertFalse(ids.any { it.startsWith("owe-") }) // below ₹100
        assertTrue("quiet-2026-12-10" in ids)
    }

    @Test
    fun streakStopsAtFirstEverEntry() {
        assertEquals(1, snapshot(entries = listOf(CoachEntry(100_00, false, "Salary", daysAgo(1)))).noSpendStreakDays)
        assertNull(snapshot(entries = emptyList()).daysSinceLastEntry)
    }

    @Test
    fun safeToSpendTipFlipsToWarningWhenTodayIsOverspent() {
        val calm = CoachEngine.evaluate(snapshot(entries = listOf(expense(100)), balance = 22_000_00))
        assertEquals("Safe to spend today: ₹900", calm.first { it.id == "safe-2026-12-10" }.title)
        val busy = CoachEngine.evaluate(snapshot(entries = listOf(expense(3_000)), balance = 22_000_00))
        assertTrue(busy.any { it.id == "safe-over-2026-12-10" })
    }

    @Test
    fun weeklySummaryComparesRollingWeeks() {
        val tip = CoachEngine.evaluate(snapshot(entries = listOf(expense(500, 2), expense(1_000, 9)))).first { it.id.startsWith("week-") }
        assertEquals("You spent 50% less this week", tip.title)
    }

    @Test
    fun tipsAreSortedAndFilteredByDismiss() {
        val tips = CoachEngine.evaluate(snapshot(entries = listOf(expense(6_000)), budgets = listOf(CoachBudget("Overall", 5_000_00))))
        assertEquals(tips.sortedByDescending { it.priority }, tips)
        val visible = CoachEngine.visible(tips, setOf("over-2026-12", "safe-over-2026-12-10"))
        assertFalse(visible.any { it.id == "over-2026-12" || it.id == "safe-over-2026-12-10" })
        assertEquals(tips.size - 2, visible.size)
    }
}
