package com.invatech.pockit.ui.budget

/*
 * Category-budget editor and spending-progress view.
 * Uses BudgetRepository and wallet history; budget limits are stored in paise, not display rupees.
 * Layout: charcoal month hero with a usage ring, alert banner, per-category cards with tone-coloured
 * progress, and spending categories that still have no limit.
 */

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.local.entity.CategoryBudgetEntity
import com.invatech.pockit.data.repository.BudgetRepository
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.ads.NativePlacementPolicy
import com.invatech.pockit.ui.common.ads.PockitNativeAdCard
import com.invatech.pockit.ui.common.design.EmptyState
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitCircleButton
import com.invatech.pockit.ui.common.design.PockitFilterPill
import com.invatech.pockit.ui.common.design.PockitHeroCard
import com.invatech.pockit.ui.common.design.PockitHeroStat
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitListDivider
import com.invatech.pockit.ui.common.design.PockitListGroup
import com.invatech.pockit.ui.common.design.PockitListRow
import com.invatech.pockit.ui.common.design.PockitProgressBar
import com.invatech.pockit.ui.common.design.PockitProgressRing
import com.invatech.pockit.ui.common.design.PockitStatusBanner
import com.invatech.pockit.ui.common.design.PockitSurfaceCard
import com.invatech.pockit.ui.common.design.PockitTone
import com.invatech.pockit.ui.common.design.PockitToneChip
import com.invatech.pockit.ui.common.design.SectionHeader
import com.invatech.pockit.ui.common.design.pockitCategoryIcon
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.finance.AmountField
import com.invatech.pockit.ui.finance.ErrorNotice
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitTextButtonColors
import com.invatech.pockit.ui.theme.pockitTextFieldColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar

private val BudgetPresets = listOf("Overall", "Food", "Groceries", "Travel", "Shopping", "Bills", "Entertainment", "Other")

/** One budget's usage for the shown month. */
private data class BudgetUsage(val budget: CategoryBudgetEntity, val usedPaise: Long) {
    val limit get() = budget.monthlyLimitPaise.coerceAtLeast(1)
    val remaining get() = budget.monthlyLimitPaise - usedPaise
    val percent get() = (usedPaise * 100 / limit).toInt()
    val tone get() = when {
        remaining < 0 -> PockitTone.Danger
        percent >= budget.warningThresholdPercent -> PockitTone.Warning
        else -> PockitTone.Success
    }
}

@Composable
fun BudgetScreen(onBack: () -> Unit) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val repo = remember { BudgetRepository() }
    val syncError by repo.syncError.collectAsState()
    val budgets by remember { repo.observeBudgets() }.collectAsState(emptyList())
    val transactions by remember { PockitApplication.instance.database.walletDao().observeTransactions() }.collectAsState(emptyList())
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0); add(Calendar.MONTH, offset) }
    val start = month.timeInMillis
    val end = (month.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.timeInMillis
    val spent = remember(transactions, start, end) { transactions.filter { it.type == WalletTransactionType.EXPENSE && it.createdAtMillis >= start && it.createdAtMillis < end } }
    val totalSpent = remember(spent) { Money.sum(spent.map { it.amountPaise }) }
    val usages = remember(budgets, spent) {
        budgets.map { budget ->
            BudgetUsage(budget, Money.sum(spent.filter { budget.category == "Overall" || it.category.equals(budget.category, true) }.map { it.amountPaise }))
        }.sortedWith(compareBy<BudgetUsage> { it.budget.category != "Overall" }.thenByDescending { it.percent })
    }
    val overall = usages.firstOrNull { it.budget.category == "Overall" }
    val categoryUsages = usages.filter { it.budget.category != "Overall" }
    val unbudgeted = remember(spent, budgets) {
        val covered = budgets.map { it.category.lowercase() }.toSet()
        spent.groupBy { it.category.trim().ifBlank { "Other" } }
            .filterKeys { it.lowercase() !in covered }
            .map { (category, rows) -> category to Money.sum(rows.map { it.amountPaise }) }
            .sortedByDescending { it.second }
            .take(4)
    }
    val today = Calendar.getInstance()
    val daysLeft = if (offset == 0) (today.getActualMaximum(Calendar.DAY_OF_MONTH) - today.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1) else 0
    val monthLabel = SimpleDateFormat("MMMM yyyy", locale).format(month.time)

    Column(Modifier.fillMaxSize()) {
        PockitAppBar(title = "Budgets", subtitle = "Plan your month with confidence", onBack = onBack) {
            PockitCircleButton(Icons.Outlined.Add, "Add budget", { error = null; editing = "" }, size = 44.dp)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, top = PockitSpacing.sm, bottom = PockitSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PockitCircleButton(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous month", { offset-- }, size = 40.dp)
                    Text(monthLabel, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = PockitColors.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    if (offset < 0) PockitCircleButton(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next month", { offset++ }, size = 40.dp)
                    else androidx.compose.foundation.layout.Spacer(Modifier.padding(20.dp))
                }
            }
            item { BudgetHero(totalSpent, overall, daysLeft, offset == 0, usages) { error = null; editing = "Overall" } }
            val alert = usages.firstOrNull { it.tone == PockitTone.Danger } ?: usages.firstOrNull { it.tone == PockitTone.Warning }
            if (alert != null) item {
                val over = alert.remaining < 0
                PockitStatusBanner(
                    icon = Icons.Outlined.WarningAmber,
                    title = if (over) "${alert.budget.category} is over budget" else "${alert.budget.category} is ${alert.percent}% used",
                    message = if (over) "${Money.format(-alert.remaining)} above the ${Money.format(alert.budget.monthlyLimitPaise)} limit. Tap to adjust it."
                    else "${Money.format(alert.remaining)} left${if (daysLeft > 0) " for $daysLeft day${if (daysLeft == 1) "" else "s"}" else ""}.",
                    tone = if (over) PockitTone.Danger else PockitTone.Warning,
                    onClick = { error = null; editing = alert.budget.category },
                    mascot = if (over) MomoMood.WORRIED else MomoMood.NEUTRAL
                )
            }
            item { if (error != null) ErrorState(error!!, onRetry = { error = null }) }
            item { ErrorNotice(syncError) }
            if (budgets.isEmpty()) item {
                EmptyState(
                    icon = Icons.Outlined.PieChart,
                    title = "No budgets yet",
                    message = "Set a monthly limit for everything, or for the categories you overspend on. Pockit warns you at 80%.",
                    actionLabel = "Set your first budget",
                    onAction = { error = null; editing = "Overall" },
                    mascot = MomoMood.HAPPY,
                    suzu = com.invatech.pockit.ui.common.mascot.SuzuMood.STUDYING
                )
            }
            // First run only (no budget ever set): offer the animated Momo explainer.
            if (budgets.isEmpty()) item {
                com.invatech.pockit.ui.common.explainer.FeatureExplainerLink(
                    com.invatech.pockit.ui.common.explainer.ExplainerTopic.BUDGET,
                    Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally)
                )
            } else if (categoryUsages.isNotEmpty()) item { SectionHeader("Categories", Modifier.padding(top = PockitSpacing.xs)) }
            itemsIndexed(categoryUsages, key = { _, it -> it.budget.category }) { index, usage ->
                Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                    BudgetCard(usage, daysLeft) { error = null; editing = usage.budget.category }
                    if (NativePlacementPolicy.afterRow(index, categoryUsages.size)) PockitNativeAdCard(placementKey = "budgets.native.$index")
                }
            }
            if (unbudgeted.isNotEmpty()) {
                item { SectionHeader("No limit yet", Modifier.padding(top = PockitSpacing.xs)) }
                item {
                    PockitListGroup {
                        unbudgeted.forEachIndexed { i, (category, paise) ->
                            PockitListRow(
                                label = category,
                                description = "Spent ${Money.format(paise)} in ${SimpleDateFormat("MMM", locale).format(month.time)}",
                                icon = pockitCategoryIcon(category),
                                onClick = { error = null; editing = category },
                                trailing = { Text("Set limit", style = MaterialTheme.typography.labelLarge, color = PockitColors.brandText, fontWeight = FontWeight.SemiBold) }
                            )
                            if (i < unbudgeted.lastIndex) PockitListDivider()
                        }
                    }
                }
            }
            if (budgets.size in 1..5) item { PockitNativeAdCard(placementKey = "BudgetScreen.native.1", modifier = Modifier.padding(vertical = 4.dp)) }
            item {
                Text(
                    if (offset == 0) "Limits repeat each month. Transfers and udhar are tracked separately."
                    else "Past spending compared with your current monthly limits.",
                    style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, modifier = Modifier.padding(horizontal = PockitSpacing.xs)
                )
            }
        }
    }

    editing?.let { selected ->
        var category by remember(selected) { mutableStateOf(selected) }
        var amount by remember(selected) { mutableStateOf(budgets.firstOrNull { it.category == selected }?.let { Money.decimal(it.monthlyLimitPaise) }.orEmpty()) }
        AlertDialog(
            onDismissRequest = { if (!busy) editing = null },
            containerColor = PockitColors.surface,
            shape = PockitRadius.cardShape,
            icon = { PockitIconTile(if (category.isBlank()) Icons.Outlined.PieChart else pockitCategoryIcon(category)) },
            title = { Text(if (budgets.any { it.category == selected }) "Edit budget" else "Monthly budget", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                        BudgetPresets.forEach { item -> PockitFilterPill(item, category == item, { category = item }) }
                    }
                    OutlinedTextField(category, { category = it }, label = { Text("Category (Overall for all expenses)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = pockitTextFieldColors())
                    AmountField(amount, { amount = it }, "Monthly limit (₹)")
                    Text("You'll get a warning at 80% and when the limit is reached.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                    ErrorNotice(error)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && Money.parse(amount) != null && category.isNotBlank(), onClick = {
                    busy = true
                    scope.launch { try { repo.setBudget(category.trim(), Money.parse(amount)!!); editing = null } catch (e: Exception) { error = e.message } finally { busy = false } }
                }, colors = pockitTextButtonColors()) { Text(if (busy) "Saving…" else "Save budget", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editing = null }, enabled = !busy, colors = pockitTextButtonColors()) { Text("Cancel") } }
        )
    }
}

/** Charcoal month summary: total spent, Overall ring, daily room and category health counts. */
@Composable
private fun BudgetHero(totalSpent: Long, overall: BudgetUsage?, daysLeft: Int, current: Boolean, categories: List<BudgetUsage>, onEditOverall: () -> Unit) {
    PockitHeroCard(onClick = onEditOverall) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.lg)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                Text(if (current) "Spent this month" else "Spent that month", style = MaterialTheme.typography.titleSmall, color = PockitColors.onHeroMuted)
                Text(Money.format(totalSpent), fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, color = PockitColors.onHero, maxLines = 1)
                Text(
                    when {
                        overall == null -> "No overall limit set"
                        overall.remaining >= 0 -> "${Money.format(overall.remaining)} left of ${Money.format(overall.budget.monthlyLimitPaise)}"
                        else -> "${Money.format(-overall.remaining)} over ${Money.format(overall.budget.monthlyLimitPaise)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (overall != null && overall.remaining < 0) PockitColors.primary else PockitColors.onHeroMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (overall != null) {
                PockitProgressRing(
                    fraction = overall.usedPaise.toFloat() / overall.limit,
                    size = 84.dp, stroke = 9.dp,
                    color = if (overall.remaining < 0) PockitColors.danger else PockitColors.primary,
                    track = PockitColors.onHeroMuted.copy(alpha = .25f)
                ) {
                    Text("${overall.percent.coerceAtMost(999)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.onHero)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = PockitSpacing.xs), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            val room = overall?.remaining?.takeIf { current && it > 0 }?.div(daysLeft.coerceAtLeast(1))?.let { it / 100 * 100 }
            PockitHeroStat("Daily room", room?.let { Money.format(it) } ?: "—", Modifier.weight(1f))
            PockitHeroStat("On track", "${categories.count { it.tone == PockitTone.Success }}", Modifier.weight(1f))
            PockitHeroStat("Over / near", "${categories.count { it.tone != PockitTone.Success }}", Modifier.weight(1f))
        }
    }
}

/** White category card: icon, status chip, used vs limit, tone bar and remaining line. */
@Composable
private fun BudgetCard(usage: BudgetUsage, daysLeft: Int, onEdit: () -> Unit) {
    val toneColor = when (usage.tone) {
        PockitTone.Danger -> PockitColors.danger
        PockitTone.Warning -> PockitColors.warning
        else -> PockitColors.success
    }
    PockitSurfaceCard(onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitIconTile(pockitCategoryIcon(usage.budget.category), size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(usage.budget.category, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = PockitColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${Money.format(usage.usedPaise)} of ${Money.format(usage.budget.monthlyLimitPaise)}", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            PockitToneChip(
                when (usage.tone) { PockitTone.Danger -> "Over"; PockitTone.Warning -> "${usage.percent}%"; else -> "On track" },
                usage.tone,
                icon = if (usage.tone == PockitTone.Success) Icons.Outlined.CheckCircle else null
            )
            IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, "Edit ${usage.budget.category} limit", tint = PockitColors.textMuted) }
        }
        PockitProgressBar(usage.usedPaise.toFloat() / usage.limit, color = toneColor)
        Text(
            if (usage.remaining >= 0) "${Money.format(usage.remaining)} left" + (if (daysLeft > 0 && usage.remaining > 0) " · ${Money.format(usage.remaining / daysLeft / 100 * 100)}/day" else "")
            else "${Money.format(-usage.remaining)} over budget",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (usage.remaining < 0) PockitColors.danger else PockitColors.text
        )
    }
}
