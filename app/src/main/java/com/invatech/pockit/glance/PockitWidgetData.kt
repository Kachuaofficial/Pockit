package com.invatech.pockit.glance

/*
 * Widget access mirror and the local data snapshot the home-screen widget renders. Everything is
 * read from on-device caches (Room, the owner-keyed recorded balance) so the widget never needs a
 * network call or a running activity.
 */

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.invatech.pockit.data.local.database.PockitDatabase
import com.invatech.pockit.data.repository.BudgetHealth
import com.invatech.pockit.data.repository.CategoryBudgetProgress
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.navigation.moneyToolsSummary
import java.util.Calendar

/**
 * Owner-keyed local mirror of the server-written `widgetUnlocked` flag on the gamification profile.
 * The server profile is the source of truth: the app rewrites this on every profile snapshot (and
 * revokes it if the server says locked), so editing the prefs file only lasts until the next sync.
 */
object WidgetAccess {
    private const val PREFS = "pockit_widget_access"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, 0)

    fun isUnlocked(context: Context, uid: String?): Boolean =
        !uid.isNullOrBlank() && prefs(context).getBoolean(uid, false)

    /** Stores the server value for [uid] and refreshes placed widgets when it changes. */
    fun sync(context: Context, uid: String?, unlocked: Boolean) {
        if (uid.isNullOrBlank()) return
        val store = prefs(context)
        if (store.contains(uid) && store.getBoolean(uid, false) == unlocked) return
        store.edit().putBoolean(uid, unlocked).apply()
        PockitWidgetManager.updateWidget(context)
    }
}

internal data class WidgetTransaction(
    val title: String,
    val category: String,
    val amountPaise: Long,
    val income: Boolean,
    val createdAtMillis: Long
)

internal sealed interface WidgetSnapshot {
    data object SignedOut : WidgetSnapshot
    data object Locked : WidgetSnapshot
    data class Ready(
        val balancePaise: Long,
        val safeTodayPaise: Long,
        val spentTodayPaise: Long,
        val recent: List<WidgetTransaction>,
        /** Eye button on the Home card (or the widget-only setting) masks every amount. */
        val hideAmounts: Boolean = false
    ) : WidgetSnapshot
}

/** Builds the widget snapshot from local caches. Must run off the main thread. */
internal suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot {
    val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    if (uid.isNullOrBlank()) return WidgetSnapshot.SignedOut
    if (!WidgetAccess.isUnlocked(context, uid)) return WidgetSnapshot.Locked

    val db = runCatching { PockitDatabase.getDatabase(context) }.getOrNull()
    val pending = runCatching { db?.pendingWalletDao()?.all() }.getOrNull().orEmpty()
    val cached = runCatching { db?.walletDao()?.getAllTransactions() }.getOrNull().orEmpty()
    val rows = (cached + pending.map { it.cached() }).distinctBy { it.id }.sortedByDescending { it.createdAtMillis }

    // Same recorded balance the app shows: owner-keyed cache plus queued offline entries.
    val recorded = context.applicationContext.getSharedPreferences("wallet_balance", 0).getLong(uid, 0L)
    val balance = runCatching {
        pending.fold(recorded) { total, row ->
            Math.addExact(total, if (row.type == WalletTransactionType.INCOME) row.amountPaise else -row.amountPaise)
        }
    }.getOrDefault(recorded)

    val now = Calendar.getInstance()
    val startOfToday = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val startOfMonth = (startOfToday.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val expenses = rows.filter { it.type == WalletTransactionType.EXPENSE }
    val spentToday = expenses.filter { it.createdAtMillis >= startOfToday.timeInMillis }.sumOf { it.amountPaise }
    val spentMonth = expenses.filter { it.createdAtMillis >= startOfMonth.timeInMillis }.sumOf { it.amountPaise }

    // Reuse the Money tab rule so the widget and the app always agree on safe-to-spend.
    val overall = runCatching { db?.budgetDao()?.getBudgetForCategory("Overall") }.getOrNull()
        ?.let { CategoryBudgetProgress("Overall", it.monthlyLimitPaise, spentMonth, it.monthlyLimitPaise - spentMonth, 0, BudgetHealth.HEALTHY) }
    val safeToday = moneyToolsSummary(balance, emptyList(), overall, now).safeToSpendTodayPaise

    return WidgetSnapshot.Ready(
        balancePaise = balance,
        safeTodayPaise = safeToday,
        spentTodayPaise = spentToday,
        recent = rows.take(4).map {
            WidgetTransaction(it.title, it.category, it.amountPaise, it.type == WalletTransactionType.INCOME, it.createdAtMillis)
        },
        hideAmounts = com.invatech.pockit.data.accounts.AmountPrivacy.widgetHidden(context)
    )
}
