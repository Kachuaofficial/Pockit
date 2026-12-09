package com.invatech.pockit

import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.data.wealth.WealthAccountType
import com.invatech.pockit.domain.accounts.AccountLedger
import com.invatech.pockit.ui.accounts.defaultAccountId
import com.invatech.pockit.ui.home.model.WalletTransactionType.EXPENSE
import com.invatech.pockit.ui.home.model.WalletTransactionType.INCOME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AccountLedgerTest {
    private fun account(id: String, balance: Long, tracked: Boolean = true, archived: Boolean = false, type: WealthAccountType = WealthAccountType.BANK, order: Int = 0) =
        WealthAccount(id, id.uppercase(), type, balance, tracked = tracked, archived = archived, sortOrder = order)

    @Test fun openingUsesNotAssignedMoneyFirst() {
        assertEquals(40_000L, AccountLedger.openingSplit(40_000, 55_000).fromUnassignedPaise)
        assertEquals(0L, AccountLedger.openingSplit(40_000, 55_000).newMoneyPaise)
        AccountLedger.openingSplit(70_000, 55_000).let { assertEquals(55_000L, it.fromUnassignedPaise); assertEquals(15_000L, it.newMoneyPaise) }
        AccountLedger.openingSplit(5_000, -2_000).let { assertEquals(0L, it.fromUnassignedPaise); assertEquals(5_000L, it.newMoneyPaise) }
        assertThrows(IllegalArgumentException::class.java) { AccountLedger.openingSplit(-1, 0) }
    }

    @Test fun notAssignedIgnoresUntrackedAndArchived() {
        val accounts = listOf(account("icici", 40_000), account("sbi", 12_000), account("old", 9_999, archived = true), account("fd", 50_000, tracked = false))
        assertEquals(3_000L, AccountLedger.notAssigned(55_000, accounts))
        assertEquals(-2_000L, AccountLedger.notAssigned(50_000, accounts))
    }

    @Test fun pendingEntriesMoveOnlyTheirTrackedAccount() {
        val accounts = listOf(account("icici", 40_000, order = 1), account("cash", 3_000, type = WealthAccountType.CASH, order = 0), account("fd", 100, tracked = false))
        val snap = AccountLedger.project(
            totalPaise = 42_500,
            accounts = accounts,
            pending = listOf(Triple("icici", EXPENSE, 500L), Triple("icici", INCOME, 1_000L), Triple(null, EXPENSE, 1_000L), Triple("fd", EXPENSE, 50L), Triple("gone", EXPENSE, 7L))
        )
        assertEquals(listOf("cash", "icici", "fd"), snap.accounts.map { it.id })
        assertEquals(40_500L, snap.accounts.first { it.id == "icici" }.balancePaise)
        assertEquals(100L, snap.accounts.first { it.id == "fd" }.balancePaise)
        assertEquals(42_500L - 43_500L, snap.notAssignedPaise)
        assertEquals(listOf("cash", "icici"), snap.spending.map { it.id })
    }

    @Test fun signsAndNames() {
        assertEquals(-250L, AccountLedger.signed(EXPENSE, 250))
        assertEquals(250L, AccountLedger.signed(INCOME, 250))
        assertEquals("SBI", AccountLedger.validName("  SBI "))
        assertThrows(IllegalArgumentException::class.java) { AccountLedger.validName("  ") }
        assertThrows(IllegalArgumentException::class.java) { AccountLedger.validName("x".repeat(41)) }
        assertThrows(IllegalStateException::class.java) { AccountLedger.requireInRange(100_000_000_001L) }
    }

    @Test fun defaultAccountPrefersLastUsedStillActive() {
        val accounts = listOf(account("a", 0), account("b", 0))
        assertEquals("b", defaultAccountId(accounts, "b"))
        assertEquals("a", defaultAccountId(accounts, "removed"))
        assertEquals(null, defaultAccountId(emptyList(), "b"))
    }

    @Test fun upiAlertSuggestsTheNamedBankOnly() {
        val accounts = listOf(account("icici", 0).copy(name = "ICICI Bank"), account("sbi", 0).copy(name = "SBI Savings"), account("cash", 0).copy(name = "Cash"))
        assertEquals("icici", com.invatech.pockit.ui.accounts.suggestAccountFor("Rs 250 debited from ICICI Bank a/c XX12 via UPI", accounts))
        assertEquals("sbi", com.invatech.pockit.ui.accounts.suggestAccountFor("SBI: credited by UPI", accounts))
        assertEquals(null, com.invatech.pockit.ui.accounts.suggestAccountFor("Paid via bank account UPI cash", accounts))
        assertEquals(null, com.invatech.pockit.ui.accounts.suggestAccountFor("ICICI to SBI transfer", accounts))
    }
}
