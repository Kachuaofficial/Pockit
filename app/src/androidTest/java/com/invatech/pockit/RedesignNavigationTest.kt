package com.invatech.pockit

/*
 * Instrumentation checks for the redesigned flows: full-page Add Expense/Income with validation and
 * back navigation, the shared app bar back button, and group member taps opening member detail.
 */

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.home.HomeViewModel
import com.invatech.pockit.ui.home.TransactionFormScreen
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.space.components.MembersCard
import com.invatech.pockit.ui.space.model.Member
import com.invatech.pockit.ui.theme.PockitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RedesignNavigationTest {
    @get:Rule val compose = createComposeRule()

    private fun setNavGraph() {
        compose.setContent {
            PockitTheme {
                val nav = rememberNavController()
                val vm = androidx.lifecycle.viewmodel.compose.viewModel<HomeViewModel>()
                NavHost(nav, startDestination = "home") {
                    composable("home") {
                        androidx.compose.foundation.layout.Column {
                            Button(onClick = { nav.navigate("transaction/new/expense") }) { Text("Open add expense") }
                            Button(onClick = { nav.navigate("transaction/new/income") }) { Text("Open add income") }
                        }
                    }
                    composable("transaction/new/{type}") { entry ->
                        val type = if (entry.arguments?.getString("type") == "income") WalletTransactionType.INCOME else WalletTransactionType.EXPENSE
                        TransactionFormScreen(homeViewModel = vm, initialType = type, onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }

    @Test fun addExpenseIsFullPageValidatesAndReturnsHomeOnBack() {
        setNavGraph()
        compose.onNodeWithText("Open add expense").performClick()
        compose.onNodeWithText("Add expense").assertIsDisplayed()
        compose.onNodeWithText("Category").assertIsDisplayed()
        compose.onNodeWithText("Save expense").performClick()
        // Errors fade in alongside the amount shake; let that settle before asserting visibility.
        compose.waitUntil(2_000) {
            compose.onAllNodesWithText("Enter an amount greater than ₹0").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onNodeWithText("Enter an amount greater than ₹0").assertIsDisplayed()
        compose.onNodeWithText("Add a short description").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Open add expense").assertIsDisplayed()
    }

    @Test fun addIncomeOpensOnIncomeAndSystemBackReturnsHome() {
        setNavGraph()
        compose.onNodeWithText("Open add income").performClick()
        compose.onNodeWithText("Add income").assertIsDisplayed()
        compose.onNodeWithText("Save income").assertIsDisplayed()
        compose.onNodeWithText("Expense").performClick()
        compose.onNodeWithText("Add expense").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("Open add income").assertIsDisplayed()
    }

    @Test fun appBarShowsVisibleBackButton() {
        var backs = 0
        compose.setContent { PockitTheme { PockitAppBar(title = "Groups", onBack = { backs++ }) } }
        compose.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }

    @Test fun tappingGroupMemberOpensTheirDetail() {
        var opened: String? = null
        val members = listOf(Member("a1", "Aarav"), Member("b2", "Bhavya"))
        compose.setContent {
            PockitTheme {
                MembersCard(
                    members = members,
                    balances = mapOf("a1" to 250.0, "b2" to -250.0),
                    onMemberClick = { opened = it.id }
                )
            }
        }
        compose.onNodeWithText("owes ₹250").assertIsDisplayed()
        compose.onNodeWithText("Bhavya").performClick()
        compose.runOnIdle { assertTrue(opened == "b2") }
    }

    @Test fun friendLentEntryIsFullPageForOnlyThatFriend() {
        var saved: Triple<com.invatech.pockit.ui.friends.model.ExpenseDirection, Double, String?>? = null
        var backs = 0
        compose.setContent {
            PockitTheme {
                com.invatech.pockit.ui.friends.FriendEntryScreen(
                    friend = com.invatech.pockit.ui.friends.model.Friend(id = "f1", name = "Riya"),
                    initialDirection = com.invatech.pockit.ui.friends.model.ExpenseDirection.GAVE_UDHAR,
                    onBack = { backs++ },
                    onSave = { dir, amount, _, note -> saved = Triple(dir, amount, note) }
                )
            }
        }
        compose.onNodeWithText("Lent to Riya").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onNodeWithText("Borrowed").performClick()
        compose.onNodeWithText("Borrowed from Riya").assertIsDisplayed()
        compose.onNodeWithText("+₹500").performClick()
        compose.onNodeWithText("Save borrowed amount").performClick()
        compose.runOnIdle {
            assertEquals(com.invatech.pockit.ui.friends.model.ExpenseDirection.TOOK_UDHAR, saved?.first)
            assertEquals(500.0, saved?.second ?: 0.0, 0.001)
            assertEquals(1, backs)
        }
    }
}
