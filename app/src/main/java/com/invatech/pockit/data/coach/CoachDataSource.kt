package com.invatech.pockit.data.coach

/*
 * Builds the Smart Coach snapshot from on-device caches only (Room wallet rows plus queued offline
 * entries, the owner-keyed recorded balance, budgets, active loans, subscriptions, goals and udhar).
 * No network, so the Home card, Coach screen and the background worker all agree and work offline.
 */

import android.content.Context
import com.invatech.pockit.data.local.database.FinanceDatabase
import com.invatech.pockit.data.local.database.PockitDatabase
import com.invatech.pockit.data.repository.LoanRepository
import com.invatech.pockit.domain.coach.CoachBudget
import com.invatech.pockit.domain.coach.CoachEntry
import com.invatech.pockit.domain.coach.CoachGoal
import com.invatech.pockit.domain.coach.CoachPayment
import com.invatech.pockit.domain.coach.CoachSnapshot
import com.invatech.pockit.domain.coach.buildCoachSnapshot
import com.invatech.pockit.ui.home.model.WalletTransactionType
import java.util.Calendar
import kotlin.math.ceil

object CoachDataSource {
    /** Loads the snapshot for [uid]. Must run off the main thread. */
    suspend fun load(context: Context, uid: String, now: Calendar = Calendar.getInstance()): CoachSnapshot {
        val app = context.applicationContext
        val db = runCatching { PockitDatabase.getDatabase(app) }.getOrNull()
        val pending = runCatching { db?.pendingWalletDao()?.all() }.getOrNull().orEmpty()
        val cached = runCatching { db?.walletDao()?.getAllTransactions() }.getOrNull().orEmpty()
        val rows = (cached + pending.map { it.cached() }).distinctBy { it.id }

        val recorded = app.getSharedPreferences("wallet_balance", 0).getLong(uid, 0L)
        val balance = runCatching {
            pending.fold(recorded) { total, row ->
                Math.addExact(total, if (row.type == WalletTransactionType.INCOME) row.amountPaise else -row.amountPaise)
            }
        }.getOrDefault(recorded)

        val budgets = runCatching { db?.budgetDao()?.getAllBudgets() }.getOrNull().orEmpty()
            .map { CoachBudget(it.category, it.monthlyLimitPaise) }

        val nowMillis = now.timeInMillis
        val loanRepository = LoanRepository()
        val emis = runCatching { db?.loanDao()?.getActiveLoans() }.getOrNull().orEmpty().map { loan ->
            val due = loanRepository.nextDueMillis(loan)
            CoachPayment(loan.id, loan.name, loan.monthlyEmiPaise, ceil((due - nowMillis) / 86_400_000.0).toInt(), isEmi = true)
        }
        val bills = runCatching { db?.subscriptionDao()?.getActiveSubscriptions() }.getOrNull().orEmpty().map { sub ->
            CoachPayment(sub.id, sub.title, sub.amountPaise, daysUntilDay(sub.dueDayOfMonth, now), isEmi = false)
        }

        val finance = runCatching { FinanceDatabase.get(app).records() }.getOrNull()
        val goals = runCatching { finance?.list(uid, "GOAL") }.getOrNull().orEmpty().filter { it.status != "DELETED" }.map {
            CoachGoal(it.id, it.name, it.direction.toLongOrNull() ?: 0L, it.amountPaise)
        }
        // Same sign convention as FinanceRepository's udhar aggregate: LENT/REPAID are owed to the user.
        val udharNets = runCatching { finance?.list(uid, "UDHAR") }.getOrNull().orEmpty().filter { it.status != "DELETED" }
            .groupBy { it.name.trim().lowercase() }
            .values.map { entries -> entries.sumOf { it.amountPaise * if (it.direction in setOf("LENT", "REPAID")) 1 else -1 } }

        return buildCoachSnapshot(
            entries = rows.map { CoachEntry(it.amountPaise, it.type == WalletTransactionType.EXPENSE, it.category, it.createdAtMillis) },
            balancePaise = balance,
            budgets = budgets,
            payments = emis + bills,
            goals = goals,
            receivablePaise = udharNets.filter { it > 0 }.sum(),
            payablePaise = -udharNets.filter { it < 0 }.sum(),
            now = now
        )
    }

    /** Days until the next [dueDay] of a month (0 = today), clamped to short months. */
    internal fun daysUntilDay(dueDay: Int, now: Calendar): Int {
        val current = now.get(Calendar.DAY_OF_MONTH)
        val max = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val target = dueDay.coerceIn(1, max)
        return if (target >= current) target - current else max - current + dueDay.coerceAtLeast(1)
    }
}
