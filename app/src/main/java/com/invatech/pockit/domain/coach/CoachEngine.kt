package com.invatech.pockit.domain.coach

/*
 * Smart Coach: a small, prioritised, rule-based engine (no AI/LLM, no network) that turns the
 * user's local money data into short tips Momo can say. Everything here is pure Kotlin so the
 * rules are unit-tested (CoachEngineTest). Data loading lives in data/coach, UI in ui/coach.
 */

import com.invatech.pockit.domain.Money
import java.util.Calendar
import kotlin.math.ceil

/** How a tip feels; the UI maps it to Momo's mood. */
enum class CoachTone { ALERT, WARNING, INFO, POSITIVE, CELEBRATE, REST }

/** Where a tip's button leads. Routes are resolved by the UI layer. */
enum class CoachAction(val label: String) {
    BUDGETS("Open budgets"),
    DEBT("Open EMIs"),
    GOALS("Open goals"),
    FRIENDS("Open friends"),
    TRANSACTIONS("See transactions"),
    ADD_EXPENSE("Add expense"),
    INSIGHTS("See insights")
}

/**
 * One coach message. [id] embeds its period (month, day or due date) so a dismissal only hides
 * that occurrence and the tip can return when the situation recurs.
 */
data class CoachTip(
    val id: String,
    val priority: Int,
    val tone: CoachTone,
    val title: String,
    val message: String,
    val action: CoachAction? = null
)

/** Inputs for [buildCoachSnapshot]; kept free of Room/Firebase types. */
data class CoachEntry(val amountPaise: Long, val isExpense: Boolean, val category: String, val atMillis: Long)
data class CoachBudget(val category: String, val limitPaise: Long)
data class CoachPayment(val id: String, val title: String, val amountPaise: Long, val dueInDays: Int, val isEmi: Boolean)
data class CoachGoal(val id: String, val name: String, val savedPaise: Long, val targetPaise: Long)
data class CategorySpend(val category: String, val limitPaise: Long, val spentPaise: Long)

/** Everything the rules look at, already aggregated. */
data class CoachSnapshot(
    val dayKey: String,
    val monthKey: String,
    val weekKey: String,
    val dayOfMonth: Int,
    val daysInMonth: Int,
    val balancePaise: Long,
    val spentThisMonthPaise: Long,
    val spentTodayPaise: Long,
    val overallLimitPaise: Long?,
    val categories: List<CategorySpend>,
    val payments: List<CoachPayment>,
    val goals: List<CoachGoal>,
    val noSpendStreakDays: Int,
    val receivablePaise: Long,
    val payablePaise: Long,
    val last7DaysSpentPaise: Long,
    val previous7DaysSpentPaise: Long,
    val hasAnyEntries: Boolean,
    val daysSinceLastEntry: Int?
) {
    val daysLeft: Int get() = (daysInMonth - dayOfMonth + 1).coerceAtLeast(1)
}

private const val DAY_MS = 86_400_000L
const val OVERALL_BUDGET = "Overall"

private fun startOfDay(cal: Calendar): Calendar = (cal.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}

/** Aggregates raw entries and records into a [CoachSnapshot] for the day of [now]. Pure. */
fun buildCoachSnapshot(
    entries: List<CoachEntry>,
    balancePaise: Long,
    budgets: List<CoachBudget>,
    payments: List<CoachPayment>,
    goals: List<CoachGoal>,
    receivablePaise: Long,
    payablePaise: Long,
    now: Calendar = Calendar.getInstance()
): CoachSnapshot {
    val today = startOfDay(now).timeInMillis
    val monthStart = startOfDay(now).apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
    val expenses = entries.filter { it.isExpense && it.amountPaise > 0 }
    val monthExpenses = expenses.filter { it.atMillis >= monthStart }
    fun sumOf(rows: List<CoachEntry>) = Money.sum(rows.map { it.amountPaise })

    // Consecutive finished days (yesterday backwards) with no expense, only while the user was tracking.
    val firstEntry = entries.minOfOrNull { it.atMillis }
    var streak = 0
    if (firstEntry != null) {
        val expenseDays = expenses.map { (it.atMillis - today).floorDiv(DAY_MS) }.toSet()
        var day = -1L
        while (streak < 30 && day !in expenseDays && today + day * DAY_MS >= startOfDay(Calendar.getInstance().apply { timeInMillis = firstEntry }).timeInMillis) {
            streak++; day--
        }
    }
    val lastEntry = entries.maxOfOrNull { it.atMillis }
    val lastEntryDay = lastEntry?.let { startOfDay(Calendar.getInstance().apply { timeInMillis = it }).timeInMillis }

    val overall = budgets.firstOrNull { it.category.equals(OVERALL_BUDGET, ignoreCase = true) && it.limitPaise > 0 }
    val categories = budgets.filter { !it.category.equals(OVERALL_BUDGET, ignoreCase = true) && it.limitPaise > 0 }.map { budget ->
        CategorySpend(budget.category, budget.limitPaise, sumOf(monthExpenses.filter { it.category.equals(budget.category, ignoreCase = true) }))
    }
    return CoachSnapshot(
        dayKey = "%04d-%02d-%02d".format(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)),
        monthKey = "%04d-%02d".format(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1),
        weekKey = "%04d-w%02d".format(now.get(Calendar.YEAR), now.get(Calendar.WEEK_OF_YEAR)),
        dayOfMonth = now.get(Calendar.DAY_OF_MONTH),
        daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH),
        balancePaise = balancePaise,
        spentThisMonthPaise = sumOf(monthExpenses),
        spentTodayPaise = sumOf(expenses.filter { it.atMillis >= today }),
        overallLimitPaise = overall?.limitPaise,
        categories = categories,
        payments = payments,
        goals = goals,
        noSpendStreakDays = streak,
        receivablePaise = receivablePaise.coerceAtLeast(0L),
        payablePaise = payablePaise.coerceAtLeast(0L),
        last7DaysSpentPaise = sumOf(expenses.filter { it.atMillis >= today - 6 * DAY_MS }),
        previous7DaysSpentPaise = sumOf(expenses.filter { it.atMillis >= today - 13 * DAY_MS && it.atMillis < today - 6 * DAY_MS }),
        hasAnyEntries = entries.isNotEmpty(),
        daysSinceLastEntry = lastEntryDay?.let { ((today - it) / DAY_MS).toInt().coerceAtLeast(0) }
    )
}

/** "1st", "2nd", "23rd", "20th". */
internal fun ordinal(day: Int): String {
    val suffix = if (day % 100 in 11..13) "th" else when (day % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$day$suffix"
}

/** Computed per-day figures are shown in whole rupees (rounded down) so tips stay easy to read. */
private fun wholeRupees(paise: Long) = paise / 100 * 100

private fun plural(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"

private fun dueText(days: Int) = when (days) {
    0 -> "today"
    1 -> "tomorrow"
    else -> "in $days days"
}

/**
 * The rule set. Each rule adds at most a few tips; the result is sorted by priority (highest first).
 * Thresholds are deliberately conservative so Momo nudges rather than nags.
 */
object CoachEngine {
    private const val MIN_DUES_PAISE = 100_00L

    fun evaluate(s: CoachSnapshot): List<CoachTip> {
        val tips = mutableListOf<CoachTip>()
        val f = Money::format

        if (!s.hasAnyEntries) {
            tips += CoachTip("start", 20, CoachTone.INFO, "Let's start your Pockit",
                "Add your first expense and I'll start spotting patterns for you.", CoachAction.ADD_EXPENSE)
            return tips
        }

        // 1. Overdue EMIs.
        s.payments.filter { it.isEmi && it.dueInDays < 0 }.forEach { p ->
            tips += CoachTip("overdue-${p.id}-${s.monthKey}", 100, CoachTone.ALERT, "${p.title} EMI is overdue",
                "${f(p.amountPaise)} was due ${plural(-p.dueInDays, "day")} ago. Pay it and record it to stay on track.", CoachAction.DEBT)
        }

        // 2-3. Overall budget: crossed, or on pace to run out early. Without a budget, the balance runway.
        val dailyAvg = s.spentThisMonthPaise / s.dayOfMonth.coerceAtLeast(1)
        val limit = s.overallLimitPaise
        if (limit != null) {
            val remaining = limit - s.spentThisMonthPaise
            if (remaining < 0) {
                tips += CoachTip("over-${s.monthKey}", 95, CoachTone.ALERT, "Budget crossed",
                    "You're ${f(-remaining)} over this month's budget. A no-spend day or two will steady things.", CoachAction.BUDGETS)
            } else if (s.dayOfMonth >= 3 && dailyAvg > 0) {
                val runOutDay = ceil(limit.toDouble() / dailyAvg).toInt()
                if (runOutDay < s.daysInMonth) {
                    val perDay = remaining / s.daysLeft
                    tips += CoachTip("pace-${s.monthKey}", 90, CoachTone.WARNING,
                        "At this speed, your budget ends on the ${ordinal(runOutDay.coerceAtLeast(s.dayOfMonth))}",
                        "Keep it under ${f(wholeRupees(perDay))} a day to last till month end.", CoachAction.BUDGETS)
                } else if (s.dayOfMonth >= 7 && s.spentThisMonthPaise * s.daysInMonth <= limit * s.dayOfMonth * 9 / 10) {
                    tips += CoachTip("under-pace-${s.monthKey}", 30, CoachTone.POSITIVE, "You're ahead of your budget",
                        "${f(s.spentThisMonthPaise)} of ${f(limit)} used with ${plural(s.daysLeft, "day")} to go. Nicely done!", CoachAction.BUDGETS)
                }
            }
        } else if (s.dayOfMonth >= 3 && dailyAvg > 0 && s.balancePaise > 0) {
            val lastsDays = (s.balancePaise / dailyAvg).toInt()
            if (lastsDays < s.daysLeft) {
                tips += CoachTip("runway-${s.monthKey}", 85, CoachTone.WARNING,
                    "Balance may run out by the ${ordinal(s.dayOfMonth + lastsDays)}",
                    "You're averaging ${f(wholeRupees(dailyAvg))} a day. Setting a monthly budget helps me plan with you.", CoachAction.BUDGETS)
            }
        }

        // 4. Upcoming EMIs and bills in the next 3 days (nearest two).
        s.payments.filter { it.dueInDays in 0..3 }.sortedBy { it.dueInDays }.take(2).forEach { p ->
            tips += CoachTip("due-${p.id}-${s.monthKey}-${p.dueInDays.coerceAtMost(1)}", 80 - p.dueInDays, CoachTone.WARNING,
                "${p.title} due ${dueText(p.dueInDays)}", "Keep ${f(p.amountPaise)} ready so it goes through smoothly.",
                if (p.isEmi) CoachAction.DEBT else null)
        }

        // 5. Category budgets: crossed (75) or above 80% (70); two hottest only.
        s.categories.filter { it.spentPaise * 100 >= it.limitPaise * 80 }
            .sortedByDescending { Money.percent(it.spentPaise, it.limitPaise) }.take(2).forEach { c ->
                val pct = Money.percent(c.spentPaise, c.limitPaise)
                tips += if (c.spentPaise > c.limitPaise) CoachTip("cat-${c.category}-${s.monthKey}-100", 75, CoachTone.WARNING,
                    "${c.category} budget crossed", "You've spent ${f(c.spentPaise)} of ${f(c.limitPaise)}. Let's pause ${c.category.lowercase()} for a bit.", CoachAction.BUDGETS)
                else CoachTip("cat-${c.category}-${s.monthKey}-80", 70, CoachTone.INFO,
                    "${c.category} is at $pct% of budget", "${f(c.limitPaise - c.spentPaise)} left for ${plural(s.daysLeft, "day")}.", CoachAction.BUDGETS)
            }

        // 6. Safe to spend today.
        if (s.balancePaise > 0) {
            val pool = limit?.let { minOf(s.balancePaise, (it - s.spentThisMonthPaise + s.spentTodayPaise).coerceAtLeast(0L)) } ?: s.balancePaise
            val safe = wholeRupees(pool / s.daysLeft)
            tips += if (s.spentTodayPaise > safe && safe > 0) CoachTip("safe-over-${s.dayKey}", 72, CoachTone.WARNING,
                "Today's spend is past the safe limit", "You've spent ${f(s.spentTodayPaise)} today against a safe ${f(safe)}. Easy does it tomorrow.", CoachAction.TRANSACTIONS)
            else CoachTip("safe-${s.dayKey}", 50, CoachTone.INFO, "Safe to spend today: ${f(safe - s.spentTodayPaise.coerceAtMost(safe))}",
                "Stay under this and the rest of the month stays comfy.", CoachAction.INSIGHTS)
        }

        // 7. Goals: reached or past halfway.
        s.goals.filter { it.targetPaise > 0 }.forEach { g ->
            val pct = Money.percent(g.savedPaise, g.targetPaise)
            if (pct >= 100) tips += CoachTip("goal-done-${g.id}", 65, CoachTone.CELEBRATE, "Goal reached: ${g.name}!",
                "You saved ${f(g.targetPaise)}. Treat yourself, then set the next one.", CoachAction.GOALS)
            else if (pct >= 50) tips += CoachTip("goal-${g.id}-${pct / 25}", 40, CoachTone.POSITIVE, "${g.name} is $pct% there",
                "Just ${f(g.targetPaise - g.savedPaise)} more to go. Keep it up!", CoachAction.GOALS)
        }

        // 8. No-spend streak.
        if (s.noSpendStreakDays >= 2) tips += CoachTip("streak-${s.dayKey}", 60, CoachTone.CELEBRATE,
            "${s.noSpendStreakDays}-day no-spend streak!", "Your wallet says thank you. Can we make it one more?")

        // 9. Friend dues.
        if (s.receivablePaise >= MIN_DUES_PAISE) tips += CoachTip("owed-${s.weekKey}", 45, CoachTone.INFO,
            "Friends owe you ${f(s.receivablePaise)}", "A friendly reminder today keeps things easy.", CoachAction.FRIENDS)
        if (s.payablePaise >= MIN_DUES_PAISE) tips += CoachTip("owe-${s.weekKey}", 44, CoachTone.INFO,
            "You owe friends ${f(s.payablePaise)}", "Settling up soon keeps the friendship and the balance clean.", CoachAction.FRIENDS)

        // 10. Weekly summary.
        if (s.last7DaysSpentPaise > 0 && s.previous7DaysSpentPaise > 0) {
            val change = Money.percent(s.last7DaysSpentPaise, s.previous7DaysSpentPaise) - 100
            tips += when {
                change <= -10 -> CoachTip("week-${s.weekKey}", 35, CoachTone.POSITIVE, "You spent ${-change}% less this week",
                    "${f(s.last7DaysSpentPaise)} in the last 7 days. That's real progress!", CoachAction.INSIGHTS)
                change >= 15 -> CoachTip("week-${s.weekKey}", 38, CoachTone.INFO, "Spending is up $change% this week",
                    "${f(s.last7DaysSpentPaise)} in the last 7 days vs ${f(s.previous7DaysSpentPaise)} the week before.", CoachAction.INSIGHTS)
                else -> CoachTip("week-${s.weekKey}", 25, CoachTone.INFO, "Steady week",
                    "${f(s.last7DaysSpentPaise)} in the last 7 days, about the same as before.", CoachAction.INSIGHTS)
            }
        }

        // 11. Quiet for a while.
        if ((s.daysSinceLastEntry ?: 0) >= 3) tips += CoachTip("quiet-${s.dayKey}", 55, CoachTone.REST,
            "It's been quiet for ${s.daysSinceLastEntry} days", "Spent anything? Log it so your numbers stay true.", CoachAction.ADD_EXPENSE)

        return tips.sortedByDescending { it.priority }
    }

    /** Drops dismissed tips; keeps priority order. */
    fun visible(tips: List<CoachTip>, dismissed: Set<String>): List<CoachTip> = tips.filter { it.id !in dismissed }
}
