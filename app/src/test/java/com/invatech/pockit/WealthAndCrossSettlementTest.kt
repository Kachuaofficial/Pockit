package com.invatech.pockit

import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.data.wealth.WealthAccountType
import com.invatech.pockit.data.wealth.wealthSummary
import com.invatech.pockit.ui.friends.model.ExpenseDirection
import com.invatech.pockit.ui.friends.model.Friend
import com.invatech.pockit.ui.friends.model.FriendTransaction
import com.invatech.pockit.ui.friends.model.FriendWithBalance
import com.invatech.pockit.ui.space.model.Member
import com.invatech.pockit.ui.space.model.Space
import com.invatech.pockit.ui.space.model.SpaceExpense
import com.invatech.pockit.ui.space.util.CrossSpaceSettlementCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class WealthAndCrossSettlementTest {
    @Test
    fun safeToSpendProtectsReservesAndSocialPayables() {
        val accounts = listOf(
            WealthAccount("bank", "Salary", WealthAccountType.BANK, 50_000_00, 10_000_00),
            WealthAccount("fund", "Index", WealthAccountType.INVESTMENT, 80_000_00),
            WealthAccount("card", "Card", WealthAccountType.CREDIT_CARD, 5_000_00)
        )
        val result = wealthSummary(accounts, socialNetPaise = 2_000_00, socialPayablesPaise = 3_000_00)
        assertEquals(1_27_000_00, result.netWorthPaise)
        assertEquals(37_000_00, result.safeToSpendPaise)
    }

    @Test
    fun crossSpaceNetsFriendLedgerWithSharedSpace() {
        val friend = Friend("friend", "Rahul")
        val direct = FriendWithBalance(
            friend,
            listOf(FriendTransaction("tx", "friend", 1_500.0, ExpenseDirection.GAVE_UDHAR, "Direct"))
        )
        val space = Space(
            id = "trip", name = "Trip", emoji = "T", themeIndex = 0, inviteCode = "TRIP",
            members = listOf(Member("me", "Me"), Member("friend", "Rahul")),
            expenses = listOf(
                SpaceExpense("expense", "Hotel", 1_800.0, "friend", mapOf("me" to 900.0, "friend" to 900.0), "Today")
            )
        )
        val result = CrossSpaceSettlementCalculator.calculate("me", listOf(direct), listOf(space)).single()
        assertEquals(600_00, result.netPaise)
        assertEquals(2, result.sourceCount)
    }
}
