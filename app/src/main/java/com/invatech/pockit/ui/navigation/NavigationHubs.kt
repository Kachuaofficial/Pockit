package com.invatech.pockit.ui.navigation

/*
 * Groups tab hub (mockup): friend and Space balances with entry points to both.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.PockitCircleButton
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitStatusBanner
import com.invatech.pockit.ui.common.design.PockitTabHeader
import com.invatech.pockit.ui.common.design.PockitTone
import com.invatech.pockit.ui.friends.model.FriendWithBalance
import com.invatech.pockit.ui.space.model.Space
import com.invatech.pockit.ui.space.util.CrossSpaceSettlement
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing

/**
 * Groups tab (mockup): what you'll get back vs owe across friends and Spaces, the Friends & Udhaar
 * card, the Shared Spaces card, plus pending settlements and cross-space smart settlement hints.
 */
@Composable
fun GroupsHubScreen(
    receivablePaise: Long,
    payablePaise: Long,
    friends: List<FriendWithBalance>,
    spaces: List<Space>,
    userId: String,
    pendingSettlements: Int,
    smartSettlements: List<CrossSpaceSettlement>,
    onFriends: () -> Unit,
    onSpaces: () -> Unit,
    onOpenSpace: (String) -> Unit
) {
    val palette = PockitColors
    var addMenu by remember { mutableStateOf(false) }
    val owingFriends = remember(friends) { friends.filter { it.netBalance > 0.005 }.sortedByDescending { it.netBalance } }
    val openFriends = remember(friends) { friends.count { kotlin.math.abs(it.netBalance) > 0.005 } }
    val toCollect = remember(owingFriends) { owingFriends.sumOf { Money.legacyPaise(it.netBalance) } }
    val topSpace = remember(spaces) { spaces.maxByOrNull { it.expenses.size } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PockitSpacing.lg)
    ) {
        item {
            PockitTabHeader(title = "Groups", eyebrow = "Better, together") {
                Box {
                    PockitCircleButton(Icons.Outlined.Add, "Add friend or space", { addMenu = true })
                    DropdownMenu(addMenu, { addMenu = false }) {
                        DropdownMenuItem(text = { Text("Add a friend") }, leadingIcon = { Icon(Icons.Outlined.PersonAdd, null) }, onClick = { addMenu = false; onFriends() })
                        DropdownMenuItem(text = { Text("New shared space") }, leadingIcon = { Icon(Icons.Outlined.Home, null) }, onClick = { addMenu = false; onSpaces() })
                    }
                }
            }
        }
        item {
            Surface(color = palette.elevated, shape = PockitRadius.cardShape, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(PockitSpacing.xl)) {
                    BalanceColumn("You'll get back", receivablePaise, palette.success, Modifier.weight(1f))
                    BalanceColumn("You owe", payablePaise, palette.danger, Modifier.weight(1f))
                }
            }
        }
        if (pendingSettlements > 0) item {
            PockitStatusBanner(
                icon = Icons.Outlined.HourglassTop,
                title = if (pendingSettlements == 1) "1 settlement needs attention" else "$pendingSettlements settlements need attention",
                message = "Confirm repayments so balances stay right.",
                tone = PockitTone.Warning,
                onClick = onFriends
            )
        }
        if (smartSettlements.isNotEmpty()) item {
            val top = smartSettlements.first()
            PockitStatusBanner(
                icon = Icons.Outlined.AutoAwesome,
                title = "Smart settlement",
                message = (if (top.netPaise > 0) "${top.friendName} can pay you ${Money.format(top.netPaise)}"
                else "You can pay ${top.friendName} ${Money.format(-top.netPaise)}") +
                    " instead of settling ${top.sourceCount} balances separately." +
                    if (smartSettlements.size > 1) " +${smartSettlements.size - 1} more." else ""
            )
        }
        item {
            GroupsFeatureCard(
                icon = Icons.Outlined.Group,
                iconContainer = palette.primary,
                iconTint = palette.onPrimary,
                title = "Friends & Udhaar",
                tagline = "Small loans. Clear friendships.",
                actionLabel = if (friends.isEmpty()) "Add your first friend" else "View friends",
                onClick = onFriends
            ) {
                Text(
                    if (toCollect > 0) "${Money.format(toCollect)} to collect" else if (friends.isEmpty()) "No friends yet" else "All settled up",
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = palette.text
                )
                Text(
                    when {
                        friends.isEmpty() -> "Connect a friend to track who owes whom."
                        openFriends == 0 -> "${friends.size} friend${if (friends.size == 1) "" else "s"}, no open balances."
                        else -> "$openFriends friend${if (openFriends == 1) " has" else "s have"} an open balance"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = palette.textMuted
                )
                owingFriends.firstOrNull()?.let { top ->
                    Text(
                        "${top.friend.name.substringBefore(' ')} owes you ${Money.format(Money.legacyPaise(top.netBalance))}",
                        style = MaterialTheme.typography.bodyMedium, color = palette.success, modifier = Modifier.padding(top = PockitSpacing.sm)
                    )
                }
            }
        }
        item {
            GroupsFeatureCard(
                icon = Icons.Outlined.Home,
                iconContainer = palette.elevated,
                iconTint = palette.text,
                title = "Shared Spaces",
                tagline = "Split the moments, not the fun.",
                actionLabel = if (spaces.isEmpty()) "Create a space" else "Explore ${spaces.size} space${if (spaces.size == 1) "" else "s"}",
                onClick = onSpaces
            ) {
                if (topSpace == null) {
                    Text("Trips, flats, parties", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = palette.text)
                    Text("Create a space and split expenses with your people.", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                } else {
                    Text(topSpace.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1)
                    Text(
                        "${topSpace.members.size} ${if (topSpace.members.size == 1) "person" else "people"} · ${Money.format(Money.legacyPaise(topSpace.totalSpent))} in shared expenses",
                        style = MaterialTheme.typography.bodyMedium, color = palette.textMuted
                    )
                    Row(Modifier.padding(top = PockitSpacing.sm), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                        spaces.take(3).forEach { space ->
                            Surface(onClick = { onOpenSpace(space.id) }, color = palette.elevated, shape = PockitRadius.tileShape) {
                                Text(space.name, Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceColumn(label: String, amountPaise: Long, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
        Text(Money.format(amountPaise), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

/** White feature card used on Groups: icon tile + title/tagline, a body slot and a trailing action row. */
@Composable
private fun GroupsFeatureCard(
    icon: ImageVector,
    iconContainer: Color,
    iconTint: Color,
    title: String,
    tagline: String,
    actionLabel: String,
    onClick: () -> Unit,
    body: @Composable ColumnScope.() -> Unit
) {
    Surface(onClick = onClick, color = PockitColors.surface, shape = PockitRadius.cardShape, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(PockitSpacing.xl), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                PockitIconTile(icon, container = iconContainer, tint = iconTint, size = 52.dp)
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(tagline, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                }
            }
            Spacer(Modifier.height(PockitSpacing.md))
            body()
            Row(Modifier.fillMaxWidth().padding(top = PockitSpacing.md), verticalAlignment = Alignment.CenterVertically) {
                Text(actionLabel, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = PockitColors.text)
            }
        }
    }
}
