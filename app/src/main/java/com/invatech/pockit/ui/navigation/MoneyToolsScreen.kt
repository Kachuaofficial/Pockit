package com.invatech.pockit.ui.navigation

/*
 * Money tab (mockup "Money tools"): plum safe-to-spend card, a budget tip, the pink Accounts & Net
 * Worth card, the Bills & subscriptions card and four tool tiles (EMIs, goals, budgets, planner). Every figure is live: wallet
 * history, category budgets, loans, goals and wealth accounts. Nothing here writes data.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.repository.BudgetRepository
import com.invatech.pockit.data.repository.CategoryBudgetProgress
import com.invatech.pockit.data.repository.LoanRepository
import com.invatech.pockit.data.wealth.wealthSummary
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.PockitCircleButton
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitProgressBar
import com.invatech.pockit.ui.common.design.PockitStatusBanner
import com.invatech.pockit.ui.common.design.PockitTabHeader
import com.invatech.pockit.ui.common.design.PockitTone
import com.invatech.pockit.ui.common.design.pockitCategoryIcon
import com.invatech.pockit.ui.debt.DebtUiState
import com.invatech.pockit.ui.finance.FinanceViewModel
import com.invatech.pockit.ui.home.HomeTransactionUi
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.wealth.WealthViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Live figures for the Money tab, derived by [moneyToolsSummary]. */
data class MoneyToolsSummary(
    val daysLeftInMonth: Int,
    val spentThisMonthPaise: Long,
    val budgetLimitPaise: Long?,
    val budgetRemainingPaise: Long?,
    val safeToSpendTodayPaise: Long,
    /** Days the current balance lasts at this month's average daily spend; null without spending. */
    val balanceLastsDays: Int?
)

/**
 * Safe-to-spend uses the Overall budget's remaining amount (capped by the balance) when one is set,
 * otherwise the balance, spread over the days left in the month. Pure for unit tests.
 */
fun moneyToolsSummary(
    balancePaise: Long,
    transactions: List<HomeTransactionUi>,
    overall: CategoryBudgetProgress?,
    now: Calendar = Calendar.getInstance()
): MoneyToolsSummary {
    val daysLeft = (now.getActualMaximum(Calendar.DAY_OF_MONTH) - now.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
    val monthStart = (now.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val spent = Money.sum(
        transactions.filter { it.type == WalletTransactionType.EXPENSE && (it.createdAt?.toDate()?.time ?: now.timeInMillis) >= monthStart }
            .map { it.amountPaise }
    )
    val available = balancePaise.coerceAtLeast(0L)
    val pool = overall?.remainingPaise?.coerceAtLeast(0L)?.let { minOf(available, it) } ?: available
    val dayOfMonth = now.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val dailySpend = spent / dayOfMonth
    return MoneyToolsSummary(
        daysLeftInMonth = daysLeft,
        spentThisMonthPaise = spent,
        budgetLimitPaise = overall?.limitPaise,
        budgetRemainingPaise = overall?.remainingPaise,
        safeToSpendTodayPaise = pool / daysLeft,
        balanceLastsDays = if (dailySpend > 0) (available / dailySpend).coerceAtMost(999L).toInt() else null
    )
}

@Composable
fun MoneyToolsScreen(
    balancePaise: Long,
    transactions: List<HomeTransactionUi>,
    debt: DebtUiState,
    socialNetPaise: Long,
    socialPayablesPaise: Long,
    onAccounts: () -> Unit,
    onDebt: () -> Unit,
    onGoals: () -> Unit,
    onBudgets: () -> Unit,
    onPlanner: () -> Unit,
    onInsights: () -> Unit,
    onReports: () -> Unit,
    bills: com.invatech.pockit.ui.bills.BillsUiState = com.invatech.pockit.ui.bills.BillsUiState(),
    onBills: () -> Unit = {},
    finance: FinanceViewModel = viewModel(),
    wealth: WealthViewModel = viewModel()
) {
    val palette = PockitColors
    val budgetRepo = remember { BudgetRepository() }
    val loanRepo = remember { LoanRepository() }
    val budgets by remember { budgetRepo.observeBudgetProgress() }.collectAsState(emptyList())
    val goals by finance.goals.collectAsState()
    val wealthState by wealth.state.collectAsState()
    val overall = budgets.firstOrNull { it.category == "Overall" }
    val summary = remember(balancePaise, transactions, overall) { moneyToolsSummary(balancePaise, transactions, overall) }
    val net = remember(wealthState.accounts, socialNetPaise, socialPayablesPaise) {
        wealthSummary(wealthState.accounts, socialNetPaise, socialPayablesPaise)
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val month = remember(locale) { SimpleDateFormat("MMM", locale).format(Date()) }
    val hotCategory = remember(budgets) {
        budgets.filter { it.category != "Overall" && it.limitPaise > 0 && it.percentageUsed >= 80 }.maxByOrNull { it.percentageUsed }
    }
    val activeLoans = remember(debt.loans) { debt.loans.filter { it.status == "ACTIVE" } }
    val nextEmiDays = remember(activeLoans) {
        activeLoans.minOfOrNull { loanRepo.nextDueMillis(it) }?.let { due ->
            ((due - System.currentTimeMillis()) / 86_400_000L).toInt()
        }
    }
    val topGoal = remember(goals) {
        goals.filter { (it.direction.toLongOrNull() ?: 0L) < it.amountPaise }.maxByOrNull { (it.direction.toLongOrNull() ?: 0L) * 100 / it.amountPaise.coerceAtLeast(1) }
            ?: goals.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
    ) {
        item {
            PockitTabHeader(title = "Money tools", eyebrow = "$month · your plan", subtitle = "Plan, protect and grow your money.") {
                PockitCircleButton(Icons.Outlined.Insights, "Insights", onInsights, size = 44.dp)
                PockitCircleButton(Icons.Outlined.Download, "Reports and export", onReports, size = 44.dp)
            }
        }
        item { SafeToSpendCard(summary, onBudgets) }
        val overallOver = overall != null && overall.limitPaise > 0 && overall.remainingPaise < 0
        when {
            overallOver -> item {
                PockitStatusBanner(
                    icon = Icons.Outlined.WarningAmber,
                    title = "Over your monthly budget",
                    message = "${Money.format(-(overall?.remainingPaise ?: 0L))} above ${Money.format(overall?.limitPaise ?: 0L)}. Review your limits.",
                    tone = PockitTone.Danger,
                    onClick = onBudgets
                )
            }
            hotCategory != null -> item {
                PockitStatusBanner(
                    icon = pockitCategoryIcon(hotCategory.category).takeIf { hotCategory.category.isNotBlank() } ?: Icons.Outlined.Restaurant,
                    title = "${hotCategory.category} budget is ${hotCategory.percentageUsed}% used",
                    message = "${summary.daysLeftInMonth} day${if (summary.daysLeftInMonth == 1) "" else "s"} to go. Ease off on ${hotCategory.category.lowercase()} for a bit.",
                    tone = if (hotCategory.percentageUsed >= 100) PockitTone.Danger else PockitTone.Warning,
                    onClick = onBudgets
                )
            }
            debt.summary.overdueAmountPaise > 0 -> item {
                PockitStatusBanner(
                    icon = Icons.Outlined.WarningAmber,
                    title = "EMI overdue",
                    message = "${Money.format(debt.summary.overdueAmountPaise)} is past its due date.",
                    tone = PockitTone.Danger,
                    onClick = onDebt
                )
            }
        }
        item { Text("Your tools", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = palette.text, modifier = Modifier.padding(top = PockitSpacing.xs)) }
        item {
            Surface(onClick = onAccounts, color = palette.primarySoft, shape = PockitRadius.cardShape, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(PockitSpacing.xl), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                        PockitIconTile(Icons.Outlined.AccountBalanceWallet, container = palette.surface)
                        Column(Modifier.weight(1f)) {
                            Text("Accounts & Net Worth", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onPrimarySoft)
                            Text(
                                if (wealthState.accounts.isEmpty()) "Your complete money picture"
                                else "${wealthState.accounts.size} account${if (wealthState.accounts.size == 1) "" else "s"} · Safe ${Money.compact(net.safeToSpendPaise)}",
                                style = MaterialTheme.typography.bodySmall, color = palette.textMuted
                            )
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = palette.text)
                    }
                    if (wealthState.accounts.isEmpty() && !wealthState.loading) {
                        Text("Add bank, cash, cards and loans to see your net worth.", style = MaterialTheme.typography.bodyMedium, color = palette.text)
                    } else {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("Net worth ", style = MaterialTheme.typography.bodySmall, color = palette.textMuted, modifier = Modifier.padding(bottom = 6.dp))
                            Text(if (wealthState.loading) "₹—" else Money.format(net.netWorthPaise), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = palette.onPrimarySoft, maxLines = 1)
                        }
                        val total = (net.assetsPaise + net.liabilitiesPaise).coerceAtLeast(1L)
                        PockitProgressBar(net.assetsPaise.toFloat() / total, color = palette.secondary, track = palette.surface)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Assets ${Money.compact(net.assetsPaise)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("Dues ${Money.compact(net.liabilitiesPaise + net.socialPayablesPaise)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item { com.invatech.pockit.ui.bills.BillsToolCard(bills, onBills) }
        item {
            val goalSaved = topGoal?.direction?.toLongOrNull() ?: 0L
            Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                    ToolTile(
                        Icons.Outlined.Calculate,
                        value = if (activeLoans.isEmpty()) "No EMIs" else Money.compact(debt.summary.monthlyEmiPaise),
                        meta = when {
                            activeLoans.isEmpty() -> "Track loans & EMIs"
                            nextEmiDays == null -> "Monthly EMI"
                            nextEmiDays < 0 -> "EMI overdue"
                            nextEmiDays == 0 -> "Next EMI today"
                            else -> "Next EMI in $nextEmiDays day${if (nextEmiDays == 1) "" else "s"}"
                        },
                        label = "Debt & EMIs",
                        progress = if (activeLoans.isEmpty()) null else debt.summary.repaidFraction,
                        progressColor = palette.success,
                        containerColor = palette.tintWarm,
                        onClick = onDebt,
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        Icons.Outlined.TrackChanges,
                        value = topGoal?.let { "${(goalSaved * 100 / it.amountPaise.coerceAtLeast(1)).coerceIn(0, 100)}%" } ?: "Start",
                        meta = topGoal?.name ?: "Save for what matters",
                        label = "Savings goals",
                        aside = topGoal?.let { Money.compact(goalSaved) },
                        progress = topGoal?.let { goalSaved.toFloat() / it.amountPaise.coerceAtLeast(1) },
                        containerColor = palette.tintFresh,
                        onClick = onGoals,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                    ToolTile(
                        Icons.Outlined.PieChart,
                        value = Money.compact(summary.spentThisMonthPaise),
                        meta = summary.budgetLimitPaise?.let { "of ${Money.compact(it)} this month" } ?: "spent · set a budget",
                        label = "Budgets",
                        progress = summary.budgetLimitPaise?.takeIf { it > 0 }?.let { summary.spentThisMonthPaise.toFloat() / it },
                        progressColor = if ((summary.budgetRemainingPaise ?: 0L) < 0) palette.danger else palette.primary,
                        containerColor = palette.secondarySoft,
                        onClick = onBudgets,
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        Icons.Outlined.CalendarMonth,
                        value = summary.balanceLastsDays?.let { "$it day${if (it == 1) "" else "s"}" } ?: "Plan",
                        meta = summary.balanceLastsDays?.let { days ->
                            val till = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }
                            "Lasts till ${SimpleDateFormat("d MMM", locale).format(till.time)}"
                        } ?: "Pocket-money planner",
                        label = "Planner",
                        containerColor = palette.tintCool,
                        onClick = onPlanner,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Brand hero: today's safe-to-spend, month progress against the Overall budget and a CTA. */
@Composable
private fun SafeToSpendCard(summary: MoneyToolsSummary, onBudgets: () -> Unit) {
    val palette = PockitColors
    val onPlum = palette.onHero
    val muted = palette.onHeroMuted
    Surface(color = palette.hero, shape = PockitRadius.heroShape, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(PockitSpacing.xl), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            Text("Safe to spend today", color = onPlum, style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Money.format(summary.safeToSpendTodayPaise), color = onPlum, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(" /day", color = muted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
            }
            val limit = summary.budgetLimitPaise
            if (limit != null && limit > 0) {
                val over = (summary.budgetRemainingPaise ?: 0L) < 0
                PockitProgressBar(summary.spentThisMonthPaise.toFloat() / limit, color = if (over) palette.danger else palette.primary, track = muted.copy(alpha = .35f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Spent ${Money.format(summary.spentThisMonthPaise)}", color = muted, style = MaterialTheme.typography.labelMedium)
                    val left = summary.budgetRemainingPaise ?: 0L
                    Text(
                        if (left >= 0) "${Money.format(left)} left of ${Money.format(limit)}" else "${Money.format(-left)} over ${Money.format(limit)}",
                        color = if (left < 0) palette.primary else muted, fontWeight = if (left < 0) FontWeight.Bold else null, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    "Spent ${Money.format(summary.spentThisMonthPaise)} this month · ${summary.daysLeftInMonth} days left",
                    color = muted, style = MaterialTheme.typography.labelMedium
                )
            }
            Button(
                onClick = onBudgets,
                modifier = Modifier.fillMaxWidth().padding(top = PockitSpacing.xs).heightIn(min = 48.dp),
                shape = PockitRadius.tileShape,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary)
            ) {
                Text(if (limit == null) "Set a monthly budget" else "Plan my month", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(8.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp))
            }
        }
    }
}

/** White tool tile: outlined icon, large live value (optional green aside), meta line. */
@Composable
private fun ToolTile(
    icon: ImageVector,
    value: String,
    meta: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aside: String? = null,
    progress: Float? = null,
    progressColor: Color = PockitColors.primary,
    containerColor: Color = PockitColors.surface
) {
    val palette = PockitColors
    Surface(onClick = onClick, modifier = modifier, color = containerColor, shape = PockitRadius.cardShape) {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PockitIconTile(icon, size = 36.dp)
                Spacer(Modifier.size(PockitSpacing.sm))
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (aside != null) Text(aside, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = palette.success, modifier = Modifier.padding(bottom = 4.dp))
            }
            if (progress != null) PockitProgressBar(progress, color = progressColor, height = 4.dp)
            Text(meta, style = MaterialTheme.typography.bodySmall, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
