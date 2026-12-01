package com.invatech.pockit.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.finance.PageHeading
import com.invatech.pockit.ui.theme.PockitBlue
import com.invatech.pockit.ui.theme.PockitCoral
import com.invatech.pockit.ui.theme.PockitGreen
import com.invatech.pockit.ui.theme.PockitLavender
import com.invatech.pockit.ui.theme.PockitOrange
import com.invatech.pockit.ui.theme.PockitPurple
import com.invatech.pockit.ui.theme.PockitSecondaryText
import com.invatech.pockit.ui.theme.PockitSurface
import com.invatech.pockit.ui.theme.PockitTeal
import com.invatech.pockit.ui.theme.PockitYellow
import com.invatech.pockit.ui.theme.LocalFestivalTheme
import com.invatech.pockit.ui.theme.ChristmasCardDecor
import com.invatech.pockit.ui.space.util.CrossSpaceSettlement
import com.invatech.pockit.domain.Money
import androidx.compose.material.icons.rounded.AutoAwesome

@Composable
fun GroupsHubScreen(
    friendCount: Int,
    spaceCount: Int,
    pendingSettlements: Int,
    smartSettlements: List<CrossSpaceSettlement>,
    onFriends: () -> Unit,
    onSpaces: () -> Unit
) {
    val palette = LocalFestivalTheme.current.palette
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { PageHeading("Groups", "Friends, shared expenses and settlements in one place.") }
        if (pendingSettlements > 0) {
            item {
                Surface(
                    color = palette.secondarySoft,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "$pendingSettlements settlement${if (pendingSettlements == 1) "" else "s"} need attention",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (smartSettlements.isNotEmpty()) {
            item {
                val top = smartSettlements.first()
                Surface(
                    color = palette.primarySoft,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = palette.primary)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Cross-Space Smart Settlement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (top.netPaise > 0) "${top.friendName} can pay you ${Money.format(top.netPaise)} instead of settling ${top.sourceCount} balances separately."
                                else "You can pay ${top.friendName} ${Money.format(-top.netPaise)} instead of settling ${top.sourceCount} balances separately.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            if (smartSettlements.size > 1) Text("+${smartSettlements.size - 1} more smart suggestion(s)", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        }
                    }
                }
            }
        }
        item {
            HubCard(
                title = "Friends & Udhar",
                subtitle = "Track personal balances and confirm repayments",
                meta = "$friendCount connected",
                icon = Icons.Rounded.People,
                tint = palette.primary,
                background = palette.primarySoft,
                onClick = onFriends
            )
        }
        item {
            HubCard(
                title = "Shared Spaces",
                subtitle = "Split trips, homes and group expenses",
                meta = "$spaceCount active",
                icon = Icons.Rounded.Groups,
                tint = palette.secondary,
                background = palette.secondarySoft,
                onClick = onSpaces
            )
        }
    }
}

@Composable
fun MoneyToolsScreen(
    onBack: () -> Unit,
    onAccounts: () -> Unit,
    onDebt: () -> Unit,
    onGoals: () -> Unit,
    onBudgets: () -> Unit,
    onPlanner: () -> Unit
) {
    val palette = LocalFestivalTheme.current.palette
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { PageHeading("Money tools", "Plan, protect and grow your money.", onBack) }
        item { HubCard("Accounts & Net Worth", "See real wealth and what is safe to spend", "Assets, dues and reserves", Icons.Rounded.AccountBalanceWallet, palette.primary, palette.primarySoft, onAccounts) }
        item { HubCard("Debt & EMI", "Loans, repayments and upcoming dues", "Stay on schedule", Icons.Rounded.AccountBalanceWallet, palette.secondary, palette.secondarySoft, onDebt) }
        item { HubCard("Savings goals", "Build funds for the things that matter", "Track progress", Icons.Rounded.Savings, palette.primary, palette.primarySoft, onGoals) }
        item { HubCard("Budgets", "Set monthly and category spending limits", "Control spending", Icons.Rounded.PieChart, palette.accent, palette.elevated, onBudgets) }
        item { HubCard("Pocket planner", "Plan how long your available balance can last", "Plan ahead", Icons.Rounded.Today, palette.primary, palette.surface, onPlanner) }
    }
}

@Composable
private fun HubCard(
    title: String,
    subtitle: String,
    meta: String,
    icon: ImageVector,
    tint: Color,
    background: Color,
    onClick: () -> Unit
) {
    Box(Modifier.fillMaxWidth()) {
      Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = if (LocalFestivalTheme.current.isChristmas) 28.dp else 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = .82f)) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(12.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PockitSecondaryText)
                Text(meta, style = MaterialTheme.typography.labelMedium, color = tint)
            }
            Icon(Icons.Rounded.ArrowForward, contentDescription = "Open $title", tint = tint)
        }
      }
      ChristmasCardDecor()
    }
}
