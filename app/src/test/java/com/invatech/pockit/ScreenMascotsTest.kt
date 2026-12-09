package com.invatech.pockit

/* Which mascot lives on each screen header (ScreenMascots.forRoute). */

import com.invatech.pockit.ui.common.mascot.MascotCharacter
import com.invatech.pockit.ui.common.mascot.ScreenMascots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenMascotsTest {
    private val routes = listOf(
        "home", "customize_layout", "all_tools", "coach", "experience", "notifications", "all_transactions",
        "upi_review", "insights", "perks", "perks/widget", "spin", "themes", "advanced_reports", "goals", "planner",
        "budgets", "money_tools", "wealth", "groups", "friends", "space", "debt", "bills", "bills/new",
        "bills/edit/{billId}", "debt_add", "debt_calendar", "debt_detail/{loanId}", "debt_edit/{loanId}",
        "space_detail/{spaceId}", "space_detail/{spaceId}/add_expense", "space_detail/{spaceId}/member/{memberId}", "profile",
    )

    @Test
    fun everyRouteHasACompanionWithATip() {
        routes.forEach { assertTrue(it, ScreenMascots.forRoute(it).line.isNotBlank()) }
        assertTrue(ScreenMascots.forRoute("unknown_route").line.isNotBlank())
    }

    @Test
    fun suzuTakesSocialScreensAndMomoTakesMoney() {
        listOf("groups", "friends", "space", "space_detail/{spaceId}", "space_detail/{spaceId}/add_expense", "themes", "perks")
            .forEach { assertEquals(it, MascotCharacter.SUZU, ScreenMascots.forRoute(it).character) }
        listOf("budgets", "bills", "debt_detail/{loanId}", "all_transactions", "money_tools", "wealth", "upi_review")
            .forEach { assertEquals(it, MascotCharacter.MOMO, ScreenMascots.forRoute(it).character) }
    }
}
