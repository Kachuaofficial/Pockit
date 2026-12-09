package com.invatech.pockit.ui.finance

/*
 * Savings-goal list, target entry and contribution forms.
 * FinanceViewModel saves records; contributions are tracked amounts, not transfers into a bank account.
 * Layout: charcoal total-saved hero with a ring, goal cards with progress, start date, amount left
 * and a quick "Add money" action, reached goals collapsed below.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.local.database.FinanceRecord
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.ads.NativePlacementPolicy
import com.invatech.pockit.ui.common.ads.PockitNativeAdCard
import com.invatech.pockit.ui.common.design.EmptyState
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.PockitAmountPills
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitChip
import com.invatech.pockit.ui.common.design.PockitCircleButton
import com.invatech.pockit.ui.common.design.PockitHeroCard
import com.invatech.pockit.ui.common.design.PockitHeroStat
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitProgressBar
import com.invatech.pockit.ui.common.design.PockitProgressRing
import com.invatech.pockit.ui.common.design.PockitSurfaceCard
import com.invatech.pockit.ui.common.design.PockitTone
import com.invatech.pockit.ui.common.design.PockitToneChip
import com.invatech.pockit.ui.common.design.SectionHeader
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitTextButtonColors
import com.invatech.pockit.ui.theme.pockitTextFieldColors
import java.text.SimpleDateFormat
import java.util.Date

private fun FinanceRecord.savedPaise() = direction.toLongOrNull() ?: 0L

@Composable
fun GoalsScreen(onBack: () -> Unit, vm: FinanceViewModel = viewModel()) {
    val goals by vm.goals.collectAsState()
    val error by vm.error.collectAsState()
    val busy by vm.busy.collectAsState()
    var add by remember { mutableStateOf(false) }
    var contribute by remember { mutableStateOf<FinanceRecord?>(null) }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val active = remember(goals) { goals.filter { it.savedPaise() < it.amountPaise }.sortedByDescending { it.savedPaise() * 100 / it.amountPaise.coerceAtLeast(1) } }
    val reached = remember(goals) { goals.filter { it.savedPaise() >= it.amountPaise } }
    val totalSaved = remember(goals) { Money.sum(goals.map { it.savedPaise().coerceAtMost(it.amountPaise) }) }
    val totalTarget = remember(goals) { Money.sum(goals.map { it.amountPaise }) }
    val openAdd = { vm.clearError(); add = true }

    Column(Modifier.fillMaxSize()) {
        PockitAppBar(title = "Savings goals", subtitle = "A little progress, every month", onBack = onBack) {
            PockitCircleButton(Icons.Outlined.Add, "New goal", openAdd, size = 44.dp)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, top = PockitSpacing.sm, bottom = PockitSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            if (error != null && !add && contribute == null) item { ErrorState(error!!, onRetry = { vm.retrySync() }) }
            if (goals.isEmpty()) item {
                EmptyState(
                    icon = Icons.Outlined.TrackChanges,
                    title = "What are you saving for?",
                    message = "A laptop, a trip or your next course. Set a target and add money as you save.",
                    actionLabel = "Create a goal",
                    onAction = openAdd,
                    mascot = MomoMood.HAPPY,
                    suzu = com.invatech.pockit.ui.common.mascot.SuzuMood.HAPPY
                )
            } else {
                item { GoalsHero(totalSaved, totalTarget, active.size, reached.size) }
                if (active.isNotEmpty()) item { SectionHeader("In progress", Modifier.padding(top = PockitSpacing.xs)) }
                itemsIndexed(active, key = { _, it -> it.id }) { index, goal ->
                    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                        GoalCard(goal, locale) { vm.clearError(); contribute = goal }
                        if (NativePlacementPolicy.afterRow(index, active.size)) PockitNativeAdCard(placementKey = "goals.native.$index")
                    }
                }
                if (reached.isNotEmpty()) {
                    item { SectionHeader("Reached", Modifier.padding(top = PockitSpacing.xs)) }
                    itemsIndexed(reached, key = { _, it -> it.id }) { _, goal -> ReachedGoalRow(goal) }
                }
                if (goals.size in 1..5) item { PockitNativeAdCard(placementKey = "goals.footer.native") }
            }
            item {
                Text(
                    "Goals track money you've set aside. Adding savings here does not move money or change your wallet.",
                    style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, modifier = Modifier.padding(horizontal = PockitSpacing.xs)
                )
            }
        }
    }

    if (add || contribute != null) {
        var name by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        val target = contribute
        AlertDialog(
            onDismissRequest = { if (!busy) { add = false; contribute = null } },
            containerColor = PockitColors.surface,
            shape = PockitRadius.cardShape,
            icon = { PockitIconTile(if (add) Icons.Outlined.TrackChanges else Icons.Outlined.Savings) },
            title = { Text(if (add) "Create a goal" else "Add to ${target?.name.orEmpty()}", fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                    if (add) OutlinedTextField(name, { name = it }, label = { Text("Goal name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = pockitTextFieldColors())
                    AmountField(amount, { amount = it }, if (add) "Target (₹)" else "Amount saved (₹)")
                    if (target != null) {
                        val left = (target.amountPaise - target.savedPaise()).coerceAtLeast(0)
                        PockitAmountPills(
                            listOf(Money.format(50_000) to "500", Money.format(100_000) to "1000", "All ${Money.compact(left)}" to Money.decimal(left)),
                            onPick = { amount = it }
                        )
                        Text("${Money.format(left)} to go", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                    }
                    ErrorNotice(error)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && Money.parse(amount) != null && (!add || name.isNotBlank()), onClick = {
                    if (add) vm.addGoal(name, Money.parse(amount)!!) { add = false }
                    else contribute?.let { goal ->
                        val added = Money.parse(amount)!!
                        vm.contribute(goal, added) {
                            contribute = null
                            val reached = goal.savedPaise() + added >= goal.amountPaise
                            com.invatech.pockit.ui.common.mascot.SaveCelebrations.play(
                                if (reached) com.invatech.pockit.ui.common.mascot.SaveCelebrationKind.GOAL_REACHED else com.invatech.pockit.ui.common.mascot.SaveCelebrationKind.GOAL_SAVED,
                                added,
                                label = if (reached) "Goal reached!" else null
                            )
                        }
                    }
                }, colors = pockitTextButtonColors()) { Text(if (busy) "Saving…" else "Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { add = false; contribute = null }, enabled = !busy, colors = pockitTextButtonColors()) { Text("Cancel") } }
        )
    }
}

/** Charcoal summary of all goals: saved vs target ring plus active/reached counts. */
@Composable
private fun GoalsHero(saved: Long, target: Long, active: Int, reached: Int) {
    val fraction = saved.toFloat() / target.coerceAtLeast(1)
    PockitHeroCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.lg)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                Text("Total saved", style = MaterialTheme.typography.titleSmall, color = PockitColors.onHeroMuted)
                Text(Money.format(saved), fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, color = PockitColors.onHero, maxLines = 1)
                Text("of ${Money.format(target)} across all goals", style = MaterialTheme.typography.bodyMedium, color = PockitColors.onHeroMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PockitProgressRing(fraction, size = 84.dp, stroke = 9.dp, track = PockitColors.onHeroMuted.copy(alpha = .25f)) {
                Text("${(fraction * 100).toInt().coerceIn(0, 100)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.onHero)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = PockitSpacing.xs), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitHeroStat("In progress", "$active", Modifier.weight(1f))
            PockitHeroStat("Reached", "$reached", Modifier.weight(1f))
            PockitHeroStat("Still to save", Money.compact((target - saved).coerceAtLeast(0)), Modifier.weight(1f))
        }
    }
}

/** Active goal: icon, name, start date chip, progress bar, saved/left and an Add money button. */
@Composable
private fun GoalCard(goal: FinanceRecord, locale: java.util.Locale, onAdd: () -> Unit) {
    val saved = goal.savedPaise()
    val fraction = saved.toFloat() / goal.amountPaise.coerceAtLeast(1)
    val percent = (fraction * 100).toInt().coerceIn(0, 100)
    PockitSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitIconTile(Icons.Outlined.TrackChanges, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = PockitColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Target ${Money.format(goal.amountPaise)}", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            PockitToneChip("$percent%", if (percent >= 50) PockitTone.Success else PockitTone.Neutral)
        }
        PockitProgressBar(fraction)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Money.format(saved), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PockitColors.text)
                Text("${Money.format((goal.amountPaise - saved).coerceAtLeast(0))} to go", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            Button(
                onClick = onAdd,
                modifier = Modifier.heightIn(min = 44.dp),
                shape = PockitRadius.pillShape,
                colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.size(PockitSpacing.xs))
                Text("Add money", fontWeight = FontWeight.SemiBold)
            }
        }
        PockitChip(
            "Started ${SimpleDateFormat("d MMM yyyy", locale).format(Date(goal.occurredAt))}",
            icon = Icons.Outlined.CalendarMonth,
            content = PockitColors.textMuted
        )
    }
}

/** Compact row for a reached goal. */
@Composable
private fun ReachedGoalRow(goal: FinanceRecord) {
    PockitSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitIconTile(Icons.Outlined.EmojiEvents, size = 44.dp, container = PockitColors.successSoft, tint = PockitColors.success)
            Column(Modifier.weight(1f)) {
                Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = PockitColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${Money.format(goal.amountPaise)} saved", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            PockitToneChip("Reached", PockitTone.Success, icon = Icons.Outlined.CheckCircle)
        }
    }
}
