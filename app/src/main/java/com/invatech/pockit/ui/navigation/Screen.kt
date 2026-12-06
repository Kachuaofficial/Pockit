package com.invatech.pockit.ui.navigation

/*
 * Route names, labels and icons used by navigation and the bottom bar.
 * Keeping route identifiers together prevents screens from inventing inconsistent destination strings.
 */

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector

/** [icon] is the outlined line icon from the mockups; [selectedIcon] is shown inside the active pill. */
sealed class Screen(
    val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector = icon
) {
    object Home : Screen("home", "Home", Icons.Outlined.Home)
    object Friends : Screen("friends", "Friends", Icons.Outlined.People)
    object Groups : Screen("groups", "Groups", Icons.Outlined.Group)
    object Space : Screen("space", "Space", Icons.Outlined.Layers)
    object Transactions :
        Screen("all_transactions", "Transactions", Icons.Outlined.SwapHoriz)

    object Insights : Screen("insights", "Insights", Icons.Outlined.BarChart)
    object Budgets : Screen("budgets", "Budgets", Icons.Outlined.PieChart)
    object Profile : Screen("profile", "Profile", Icons.Outlined.Person)
    object Debt : Screen("debt", "Debt Space", Icons.Outlined.AccountBalanceWallet)
    object MoneyTools : Screen("money_tools", "Money", Icons.Outlined.AccountBalanceWallet)
}

/** Primary destinations shown in the bottom navigation. Insights is on Home quick actions. */
val bottomBarScreens = listOf(
    Screen.Home,
    Screen.Transactions,
    Screen.Groups,
    Screen.MoneyTools,
    Screen.Profile
)
