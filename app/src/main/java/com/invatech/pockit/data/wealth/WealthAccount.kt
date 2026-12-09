package com.invatech.pockit.data.wealth

enum class WealthAccountType(val label: String, val isAsset: Boolean, val isLiquid: Boolean) {
    CASH("Cash", true, true),
    BANK("Bank account", true, true),
    WALLET("Digital wallet", true, true),
    INVESTMENT("Investment", true, false),
    CREDIT_CARD("Credit card due", false, false),
    LOAN("Loan balance", false, false)
}

data class WealthAccount(
    val id: String,
    val name: String,
    val type: WealthAccountType,
    /** Assets and outstanding liabilities are both stored as positive paise. */
    val balancePaise: Long,
    /** Portion of a liquid account protected for bills, goals or emergencies. */
    val reservedPaise: Long = 0L,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    /**
     * True for a money account used by expenses and income. Its balance is moved only through
     * MoneyAccountRepository/WalletRepository transactions, which keep wallets/main in step, and
     * may go negative. Accounts saved before money accounts existed read as false.
     */
    val tracked: Boolean = false,
    /** Soft-deleted money account: hidden from pickers, still resolvable in history. */
    val archived: Boolean = false,
    val sortOrder: Int = 0
) {
    /** Can be picked for a new expense, income or transfer. */
    val isSpending: Boolean get() = tracked && !archived && type.isLiquid
}

data class WealthSummary(
    val assetsPaise: Long,
    val liabilitiesPaise: Long,
    val socialNetPaise: Long,
    val netWorthPaise: Long,
    val liquidPaise: Long,
    val reservedPaise: Long,
    val socialPayablesPaise: Long,
    val safeToSpendPaise: Long
)

fun wealthSummary(allAccounts: List<WealthAccount>, socialNetPaise: Long, socialPayablesPaise: Long): WealthSummary {
    val accounts = allAccounts.filterNot { it.archived }
    val assets = accounts.filter { it.type.isAsset }.sumOf { it.balancePaise }
    val liabilities = accounts.filterNot { it.type.isAsset }.sumOf { it.balancePaise }
    val liquid = accounts.filter { it.type.isLiquid }.sumOf { it.balancePaise }
    val reserved = accounts.filter { it.type.isLiquid }.sumOf { it.reservedPaise.coerceAtMost(it.balancePaise.coerceAtLeast(0L)) }
    return WealthSummary(
        assetsPaise = assets,
        liabilitiesPaise = liabilities,
        socialNetPaise = socialNetPaise,
        netWorthPaise = assets - liabilities + socialNetPaise,
        liquidPaise = liquid,
        reservedPaise = reserved,
        socialPayablesPaise = socialPayablesPaise,
        safeToSpendPaise = (liquid - reserved - socialPayablesPaise).coerceAtLeast(0L)
    )
}
