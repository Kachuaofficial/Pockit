package com.invatech.pockit.domain.accounts

/*
 * Pure money-account arithmetic shared by repositories, the offline overlay and tests.
 * All values are paise (Long); every sum uses exact arithmetic so an overflow fails loudly.
 */

import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.home.model.WalletTransactionType

/** How a new account's opening balance is funded: first from Not assigned money, the rest is new. */
data class OpeningSplit(val fromUnassignedPaise: Long, val newMoneyPaise: Long)

/** Account balances after pending offline entries, plus the Not assigned remainder of the total. */
data class AccountsSnapshot(
    val totalPaise: Long,
    val accounts: List<WealthAccount>,
    val notAssignedPaise: Long
) {
    val spending: List<WealthAccount> get() = accounts.filter { it.isSpending }
}

object AccountLedger {
    /** Accounts allowed per user, which also bounds reads inside one sync transaction. */
    const val MAX_SPENDING_ACCOUNTS = 20
    const val MAX_NAME_LENGTH = 40

    fun signed(type: WalletTransactionType, amountPaise: Long): Long =
        if (type == WalletTransactionType.INCOME) amountPaise else Math.negateExact(amountPaise)

    fun requireInRange(value: Long, message: String = "The resulting balance is outside the supported range."): Long {
        check(value in -Money.MAX_AMOUNT..Money.MAX_AMOUNT) { message }
        return value
    }

    /** Opening money covers positive Not assigned money first so existing totals are not counted twice. */
    fun openingSplit(openingPaise: Long, notAssignedPaise: Long): OpeningSplit {
        require(openingPaise >= 0) { "Opening balance cannot be negative." }
        val fromUnassigned = minOf(openingPaise, notAssignedPaise.coerceAtLeast(0L))
        return OpeningSplit(fromUnassigned, openingPaise - fromUnassigned)
    }

    /** Not assigned = recorded total minus every active money account. Can be negative. */
    fun notAssigned(totalPaise: Long, accounts: List<WealthAccount>): Long =
        Math.subtractExact(totalPaise, Money.sum(accounts.filter { it.tracked && !it.archived }.map { it.balancePaise }))

    /**
     * Applies queued offline entries to the accounts they name, so balances shown offline match
     * what the server will compute. Entries naming an unknown or untracked account stay Not assigned.
     */
    fun project(
        totalPaise: Long,
        accounts: List<WealthAccount>,
        pending: List<Triple<String?, WalletTransactionType, Long>>
    ): AccountsSnapshot {
        val deltas = HashMap<String, Long>()
        pending.forEach { (accountId, type, amount) ->
            if (accountId != null) deltas[accountId] = Math.addExact(deltas[accountId] ?: 0L, signed(type, amount))
        }
        val projected = accounts.map { account ->
            val delta = deltas[account.id]
            if (delta == null || !account.tracked) account else account.copy(balancePaise = Math.addExact(account.balancePaise, delta))
        }.sortedWith(compareBy<WealthAccount>({ !it.tracked }, { it.sortOrder }, { it.name.lowercase() }))
        return AccountsSnapshot(totalPaise, projected, notAssigned(totalPaise, projected))
    }

    fun validName(name: String): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Please enter an account name." }
        require(trimmed.length <= MAX_NAME_LENGTH) { "Keep the account name under $MAX_NAME_LENGTH characters." }
        return trimmed
    }
}
