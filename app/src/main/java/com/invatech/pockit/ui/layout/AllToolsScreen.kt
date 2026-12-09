package com.invatech.pockit.ui.layout

/*
 * "All tools" (route `all_tools`): a fixed directory of every Pockit feature, reachable from the
 * Home Shortcuts row and Profile however the layout is customised. It only navigates to existing
 * routes, so hiding a section or shortcut never makes a feature unreachable.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WorkspacePremium
import com.invatech.pockit.ui.common.design.PockitListDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.invatech.pockit.domain.layout.LayoutShortcut
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitGroupLabel
import com.invatech.pockit.ui.common.design.PockitListGroup
import com.invatech.pockit.ui.common.design.PockitListRow
import com.invatech.pockit.ui.theme.PockitSpacing

private data class Tool(val title: String, val description: String, val icon: ImageVector, val route: String)

private fun Tool(shortcut: LayoutShortcut, description: String) = Tool(shortcut.title, description, shortcut.icon, shortcut.route)

private val toolGroups: List<Pair<String, List<Tool>>> = listOf(
    "Track" to listOf(
        Tool("Transactions", "Every expense and income", Icons.Outlined.SwapHoriz, "all_transactions"),
        Tool(LayoutShortcut.INSIGHTS, "Where your money goes"),
        Tool(LayoutShortcut.UPI_REVIEW, "Detected UPI payments to review"),
        Tool(LayoutShortcut.REPORTS, "Advanced reports and CSV export")
    ),
    "Plan" to listOf(
        Tool("Money", "Safe-to-spend and money tools", Icons.Outlined.AccountBalanceWallet, "money_tools"),
        Tool(LayoutShortcut.BUDGETS, "Monthly and category limits"),
        Tool(LayoutShortcut.GOALS, "Save for something big"),
        Tool(LayoutShortcut.PLANNER, "Plan this month's money"),
        Tool(LayoutShortcut.BILLS, "Recurring bills and reminders"),
        Tool(LayoutShortcut.DEBT, "Loans, EMIs and due dates"),
        Tool(LayoutShortcut.WEALTH, "Accounts and net worth")
    ),
    "Share" to listOf(
        Tool(LayoutShortcut.GROUPS, "Spaces for trips and flatmates"),
        Tool(LayoutShortcut.FRIENDS, "Udhaar with friends")
    ),
    "More" to listOf(
        Tool(LayoutShortcut.COACH, "All of Momo's tips"),
        Tool("Pockit Store", "Coins, daily spin and perks", Icons.Outlined.WorkspacePremium, "perks"),
        Tool("Colour themes", "Unlock and apply themes", Icons.Outlined.ColorLens, "themes"),
        Tool("Customize layout", "Choose your Home, shortcuts and tabs", Icons.Outlined.Dashboard, CUSTOMIZE_LAYOUT_ROUTE)
    )
)

@Composable
fun AllToolsScreen(onBack: () -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        PockitAppBar(title = "All tools", subtitle = "Everything in Pockit", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            toolGroups.forEach { (group, tools) ->
                item(key = group) {
                    Column {
                        PockitGroupLabel(group)
                        PockitListGroup {
                            tools.forEachIndexed { index, tool ->
                                PockitListRow(
                                    label = tool.title,
                                    description = tool.description,
                                    icon = tool.icon,
                                    onClick = { onOpen(tool.route) }
                                )
                                if (index < tools.lastIndex) PockitListDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
