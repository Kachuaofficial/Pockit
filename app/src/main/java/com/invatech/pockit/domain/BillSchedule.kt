package com.invatech.pockit.domain

/*
 * Pure due-date maths for recurring bills and subscriptions: billing cycles, the next unpaid due
 * date, days until due (negative = overdue), advancing a paid bill to its next cycle and the
 * normalised monthly cost. No Android or Firebase types, so it is unit-tested directly.
 */

import java.util.Calendar

/** Billing cycle of a recurring bill; [storage] is the string kept in Room/Firestore. */
enum class BillCycle(val storage: String, val label: String, val shortLabel: String) {
    WEEKLY("WEEKLY", "Weekly", "/wk"),
    MONTHLY("MONTHLY", "Monthly", "/mo"),
    QUARTERLY("QUARTERLY", "Quarterly", "/qtr"),
    YEARLY("YEARLY", "Yearly", "/yr");

    companion object {
        fun of(raw: String?): BillCycle = entries.firstOrNull { it.storage.equals(raw?.trim(), ignoreCase = true) } ?: MONTHLY
    }
}

/** Where a bill stands today. */
enum class BillStatus { OVERDUE, DUE_TODAY, DUE_SOON, UPCOMING }

object BillSchedule {
    private const val DAY_MS = 86_400_000L

    /** Local midnight of [millis]. */
    fun startOfDay(millis: Long, base: Calendar = Calendar.getInstance()): Long =
        (base.clone() as Calendar).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    /**
     * First due date on or after today for a bill without a stored anchor: [dueDayOfMonth] in this
     * month (clamped to the month's length), else next month. Weekly bills without an anchor are due today.
     */
    fun firstDue(cycle: BillCycle, dueDayOfMonth: Int, now: Calendar = Calendar.getInstance()): Long {
        val today = startOfDay(now.timeInMillis, now)
        if (cycle == BillCycle.WEEKLY) return today
        val cal = (now.clone() as Calendar).apply { timeInMillis = today }
        cal.set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
        if (cal.timeInMillis < today) {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, 1)
            cal.set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        return cal.timeInMillis
    }

    /** The bill's next unpaid due date: the stored anchor when set, otherwise [firstDue]. */
    fun dueMillis(nextDueMillis: Long, cycle: BillCycle, dueDayOfMonth: Int, now: Calendar = Calendar.getInstance()): Long =
        if (nextDueMillis > 0L) startOfDay(nextDueMillis, now) else firstDue(cycle, dueDayOfMonth, now)

    /**
     * Due date one cycle after [dueMillis]. Month-based cycles keep [dueDayOfMonth] (clamped), so a
     * bill on the 31st lands on 28/29/30 in shorter months and returns to the 31st afterwards.
     */
    fun advance(dueMillis: Long, cycle: BillCycle, dueDayOfMonth: Int, base: Calendar = Calendar.getInstance()): Long {
        val cal = (base.clone() as Calendar).apply { timeInMillis = startOfDay(dueMillis, base) }
        when (cycle) {
            BillCycle.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
            else -> {
                val months = when (cycle) { BillCycle.QUARTERLY -> 3; BillCycle.YEARLY -> 12; else -> 1 }
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, months)
                cal.set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }
        return cal.timeInMillis
    }

    /** Whole calendar days from today to [dueMillis]; negative when overdue. DST-safe via rounding. */
    fun daysUntil(dueMillis: Long, now: Calendar = Calendar.getInstance()): Int {
        val today = startOfDay(now.timeInMillis, now)
        val due = startOfDay(dueMillis, now)
        return Math.round((due - today).toDouble() / DAY_MS).toInt()
    }

    /** OVERDUE before today, DUE_TODAY, DUE_SOON within [reminderDays] (at least 3), else UPCOMING. */
    fun status(daysUntil: Int, reminderDays: Int): BillStatus = when {
        daysUntil < 0 -> BillStatus.OVERDUE
        daysUntil == 0 -> BillStatus.DUE_TODAY
        daysUntil <= maxOf(3, reminderDays) -> BillStatus.DUE_SOON
        else -> BillStatus.UPCOMING
    }

    /** Monthly-equivalent cost in paise: weekly × 52/12, quarterly ÷ 3, yearly ÷ 12. */
    fun monthlyPaise(amountPaise: Long, cycle: BillCycle): Long = when (cycle) {
        BillCycle.WEEKLY -> Math.multiplyExact(amountPaise, 52L) / 12L
        BillCycle.MONTHLY -> amountPaise
        BillCycle.QUARTERLY -> amountPaise / 3L
        BillCycle.YEARLY -> amountPaise / 12L
    }
}
