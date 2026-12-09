package com.invatech.pockit.ui.space.detail

/*
 * Full-page detail for one member of a group: who they are, where they stand in this group,
 * what is between them and you, and their expense / settlement history in this group only.
 * Settling reuses SpaceViewModel.settle (pending until the receiver confirms); no other data is shown.
 */

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.common.design.EmptyState
import com.invatech.pockit.ui.common.design.LoadingState
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.SectionHeader
import com.invatech.pockit.ui.common.motion.SharedKeys
import com.invatech.pockit.ui.common.motion.pockitSharedElement
import com.invatech.pockit.ui.space.SpaceViewModel
import com.invatech.pockit.ui.space.components.MemberAvatar
import com.invatech.pockit.ui.space.components.SpaceExpenseItem
import com.invatech.pockit.ui.space.model.CurrentUserId
import com.invatech.pockit.ui.space.model.SpaceExpense
import com.invatech.pockit.ui.space.util.BalanceCalculator
import com.invatech.pockit.ui.space.util.formatMoney
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing

private enum class MemberHistoryFilter(val label: String) { ALL("All"), EXPENSES("Expenses"), SETTLEMENTS("Settlements") }

/**
 * Shows [memberId] within [spaceId]. Back always returns to the group detail it was opened from.
 */
@Composable
fun GroupMemberDetailScreen(
    spaceId: String,
    memberId: String,
    viewModel: SpaceViewModel,
    onBack: () -> Unit
) {
    val accountAsk = com.invatech.pockit.ui.accounts.rememberAccountAsk()
    val context = LocalContext.current
    val spaces by viewModel.spaces.collectAsState()
    val loading by viewModel.isLoading.collectAsState()
    val space = spaces.firstOrNull { it.id == spaceId }
    val member = space?.members?.firstOrNull { it.id == memberId }

    if (space == null || member == null) {
        Column(Modifier.fillMaxSize()) {
            PockitAppBar(title = "Member", onBack = onBack)
            Box(Modifier.padding(PockitSpacing.screen)) {
                if (loading) LoadingState(label = "Loading member")
                else EmptyState(
                    icon = Icons.Outlined.PersonOff,
                    title = "Member not in this group",
                    message = "They may have left or been removed from the group.",
                    actionLabel = "Back to group",
                    onAction = onBack,
                    suzu = com.invatech.pockit.ui.common.mascot.SuzuMood.SAD
                )
            }
        }
        return
    }

    val membersById = remember(space) { space.members.associateBy { it.id } }
    val balances = remember(space) { runCatching { BalanceCalculator.netBalances(space) }.getOrDefault(emptyMap()) }
    val settlements = remember(balances) { runCatching { BalanceCalculator.settlements(balances) }.getOrDefault(emptyList()) }
    val pendingKeys = remember(space.expenses) {
        space.expenses.filter { it.isSettlement && !it.isConfirmed }
            .map { "${it.paidById}_${it.shares.keys.firstOrNull().orEmpty()}" }.toSet()
    }
    val memberNet = balances[member.id] ?: 0.0
    val youOweThem = settlements.firstOrNull { it.fromId == CurrentUserId && it.toId == member.id }
    val theyOweYou = settlements.firstOrNull { it.fromId == member.id && it.toId == CurrentUserId }
    val history = remember(space.expenses, member.id) {
        space.expenses.filter { it.paidById == member.id || it.shares.containsKey(member.id) }
    }
    var filter by rememberSaveable { mutableStateOf(MemberHistoryFilter.ALL) }
    val visibleHistory = remember(history, filter) {
        when (filter) {
            MemberHistoryFilter.ALL -> history
            MemberHistoryFilter.EXPENSES -> history.filter { !it.isSettlement }
            MemberHistoryFilter.SETTLEMENTS -> history.filter { it.isSettlement }
        }
    }
    val paidTotal = remember(history) { history.filter { !it.isSettlement && it.isConfirmed && it.paidById == member.id }.sumOf { it.amount } }
    val shareTotal = remember(history) { history.filter { !it.isSettlement && it.isConfirmed }.sumOf { it.shares[member.id] ?: 0.0 } }

    Column(Modifier.fillMaxSize()) {
        PockitAppBar(title = member.displayName, subtitle = "${space.emoji} ${space.name}", onBack = onBack)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, top = PockitSpacing.sm, bottom = PockitSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.section)
        ) {
            item {
                Surface(shape = PockitRadius.heroShape, color = space.accent, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(PockitSpacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                    ) {
                        MemberAvatar(
                            member = member,
                            size = 76.dp,
                            modifier = Modifier.pockitSharedElement(SharedKeys.memberAvatar(space.id, member.id))
                        )
                        Text(
                            member.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = PockitColors.text,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            when {
                                space.isHousehold -> "Household partner"
                                memberNet > 0.5 -> "Gets back ${formatMoney(memberNet)} in this group"
                                memberNet < -0.5 -> "Owes ${formatMoney(-memberNet)} in this group"
                                else -> "All settled in this group"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PockitColors.text.copy(alpha = .75f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    StatTile("Paid", formatMoney(paidTotal), Modifier.weight(1f))
                    StatTile("Their share", formatMoney(shareTotal), Modifier.weight(1f))
                }
            }

            if (!space.isHousehold && !member.isYou) item {
                BetweenYouCard(
                    memberName = member.name,
                    youOweAmount = youOweThem?.amount,
                    theyOweAmount = theyOweYou?.amount,
                    pending = youOweThem != null && "${CurrentUserId}_${member.id}" in pendingKeys,
                    onSettle = {
                        youOweThem?.let { settlement ->
                            accountAsk.ask("You're paying ${member.name}. From which account?", incoming = false, onPick = { accountId ->
                                viewModel.settle(space.id, settlement, accountId) { result ->
                                    result.onSuccess { Toast.makeText(context, "Marked as paid. ${member.name} will confirm.", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, it.message ?: "Payment request could not be saved.", Toast.LENGTH_SHORT).show() }
                                }
                            })
                        }
                    }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    SectionHeader("History in ${space.name}")
                    Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                        MemberHistoryFilter.entries.forEach { option ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = { Text(option.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PockitColors.primarySoft,
                                    selectedLabelColor = PockitColors.onPrimarySoft
                                )
                            )
                        }
                    }
                }
            }

            if (visibleHistory.isEmpty()) item {
                EmptyState(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    title = if (filter == MemberHistoryFilter.SETTLEMENTS) "No settlements yet" else "No shared expenses yet",
                    message = "Anything ${member.sentenceName} paid for or shared in this group will show up here.",
                    suzu = com.invatech.pockit.ui.common.mascot.SuzuMood.SLEEPY
                )
            } else itemsIndexed(visibleHistory, key = { _, expense -> expense.id }) { index, expense ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SpaceExpenseItem(expense = expense, members = membersById, modifier = Modifier.animateItem())
                    if (index < visibleHistory.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 1.5.dp,
                            color = PockitColors.textMuted.copy(alpha = .55f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        border = BorderStroke(1.dp, PockitColors.border)
    ) {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = PockitColors.textMuted)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun BetweenYouCard(
    memberName: String,
    youOweAmount: Double?,
    theyOweAmount: Double?,
    pending: Boolean,
    onSettle: () -> Unit
) {
    val (container, accent) = when {
        youOweAmount != null -> PockitColors.dangerSoft to PockitColors.danger
        theyOweAmount != null -> PockitColors.successSoft to PockitColors.success
        else -> PockitColors.elevated to PockitColors.textMuted
    }
    Surface(shape = PockitRadius.cardShape, color = container, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            Text("Between you and $memberName", style = MaterialTheme.typography.labelLarge, color = PockitColors.textMuted)
            AnimatedContent(
                targetState = Triple(youOweAmount, theyOweAmount, pending),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "between_you"
            ) { (youOwe, theyOwe, isPending) ->
                Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                    Text(
                        when {
                            youOwe != null -> "You owe ${formatMoney(youOwe)}"
                            theyOwe != null -> "$memberName owes you ${formatMoney(theyOwe)}"
                            else -> "You're all square"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    when {
                        youOwe != null && isPending -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                        ) {
                            Icon(Icons.Outlined.HourglassTop, null, tint = PockitColors.textMuted)
                            Text("Payment marked. Waiting for $memberName to confirm.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                        }
                        youOwe != null -> Button(
                            onClick = onSettle,
                            modifier = Modifier.fillMaxWidth(),
                            shape = PockitRadius.pillShape,
                            colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
                        ) { Text("Settle up · mark ${formatMoney(youOwe)} paid", fontWeight = FontWeight.Bold) }
                        theyOwe != null -> Text(
                            "They can settle from their side. You'll confirm once you receive it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PockitColors.textMuted
                        )
                    }
                }
            }
        }
    }
}
