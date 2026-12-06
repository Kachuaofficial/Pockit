package com.invatech.pockit.ui.home

/*
 * Wallet dashboard (mockup layout): greeting, charcoal balance card, Add expense / Add income,
 * attention items, experience, recent transactions and budget health.
 * Owns only the balance-correction and delete dialogs; entry/edit flows are separate full-page routes.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.invatech.pockit.ui.common.motion.pockitIconMotion
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.R
import com.invatech.pockit.data.repository.BudgetRepository
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.ads.PockitBannerAd
import com.invatech.pockit.ui.finance.AmountField
import com.invatech.pockit.ui.finance.ErrorNotice
import com.invatech.pockit.ui.finance.FinanceCard
import com.invatech.pockit.ui.finance.FinanceViewModel
import com.invatech.pockit.ui.home.components.ExpressiveWalletTransactionCard
import com.invatech.pockit.ui.home.components.MonthlyPlanCard
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.theme.PockitCharcoal
import com.invatech.pockit.ui.theme.PockitCoral
import com.invatech.pockit.ui.theme.PockitLavender
import com.invatech.pockit.ui.theme.PockitTeal
import com.invatech.pockit.ui.theme.PockitYellow
import java.util.Calendar
import com.invatech.pockit.ui.home.components.*
import com.invatech.pockit.ui.theme.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.animation.togetherWith
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.invatech.pockit.ui.common.design.EmptyState
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.LoadingState
import com.invatech.pockit.ui.common.design.QuickActionButton
import com.invatech.pockit.ui.common.design.SectionHeader
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.VerifiedUser

/**
 * Renders the shared HomeViewModel state in a clear hierarchy: balance, four quick actions, items
 * needing attention, then recent activity and tools. Entry, edit and insights flows are separate
 * routes; this screen only owns the balance-correction and delete confirmations.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    userId: String? = null,
    userName: String = "there",
    homeViewModel: HomeViewModel = viewModel(),
    gamificationViewModel: GamificationViewModel = viewModel(),
    unreadNotificationCount: Int = 0,
    settlementPendingCount: Int = 0,
    onAddExpense: () -> Unit = {},
    onAddIncome: () -> Unit = {},
    onEditTransaction: (String) -> Unit = {},
    onNotificationClick: () -> Unit = {},
    onViewAllTransactions: () -> Unit = {},
    onCoinShopClick: () -> Unit = {},
    onExperienceClick: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onSettings: () -> Unit = {},
    onSpaces: () -> Unit = {},
    onGoals: () -> Unit = {},
    onReview: () -> Unit = {},
    onPlanner: () -> Unit = {},
    onSettlements: () -> Unit = {},
    onMoneyTools: () -> Unit = {},
    onReports: () -> Unit = {},
    onFriends: () -> Unit = {},
    onOpenCoach: () -> Unit = {},
    onCoachAction: (com.invatech.pockit.domain.coach.CoachAction) -> Unit = {},
    onOpenFeature: (String) -> Unit = {},
    billsState: com.invatech.pockit.ui.bills.BillsUiState = com.invatech.pockit.ui.bills.BillsUiState(),
    onBills: () -> Unit = {}
) {
    var editBalance by remember { mutableStateOf(false) }
    var balanceInput by remember { mutableStateOf("") }
    var deletingTransaction by remember { mutableStateOf<HomeTransactionUi?>(null) }
    val state by homeViewModel.uiState.collectAsState()
    val gamificationState by gamificationViewModel.uiState.collectAsState()
    val online = com.invatech.pockit.ui.common.rememberOnline()

    val finance: FinanceViewModel = viewModel()
    val pending by finance.pending.collectAsState()
    val financeError by finance.error.collectAsState()
    val budgetRepo = remember { BudgetRepository() }
    val budgetSyncError by budgetRepo.syncError.collectAsState()
    val budgets by remember { budgetRepo.observeBudgetProgress() }.collectAsState(emptyList())
    val overallBudget = budgets.firstOrNull { it.category == "Overall" }
    val today = Calendar.getInstance()
    val daysRemaining = (today.getActualMaximum(Calendar.DAY_OF_MONTH) -
        today.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
    val availableBalance = state.balancePaise.coerceAtLeast(0L)
    val safePool = overallBudget?.remainingPaise?.coerceAtLeast(0L)
        ?.let { minOf(availableBalance, it) } ?: availableBalance
    val safeToSpendToday = safePool / daysRemaining
    val monthStart = remember(today.get(Calendar.MONTH)) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val monthRows = remember(state.transactions, monthStart) {
        state.transactions.filter { (it.createdAt?.toDate()?.time ?: System.currentTimeMillis()) >= monthStart }
    }
    val monthIncome = remember(monthRows) { Money.sum(monthRows.filter { it.type == WalletTransactionType.INCOME }.map { it.amountPaise }) }
    val monthSpent = remember(monthRows) { Money.sum(monthRows.filter { it.type == WalletTransactionType.EXPENSE }.map { it.amountPaise }) }
    val coach: com.invatech.pockit.ui.coach.CoachViewModel = viewModel(key = "coach_$userId")
    val coachState by coach.state.collectAsState()
    // Re-run the local coach rules whenever wallet or budget data changes.
    LaunchedEffect(state.transactions, state.balancePaise, budgets) { coach.refresh() }
    // Feature discovery: Momo may introduce one unexplored feature per app open.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) coach.checkDiscovery()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val adListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val nativeSlotNearViewport by remember {
        derivedStateOf {
            val info = adListState.layoutInfo
            info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index
                ?: -1) >= info.totalItemsCount - 3
        }
    }
    if (nativeSlotNearViewport) com.invatech.pockit.ui.common.ads.PreloadPockitNativeAd("home.toolkit.native")
    androidx.compose.foundation.layout.Box(modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize(), state = adListState,
        contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PockitSpacing.section)
    ) {
        item {
            FreshDashboardGreeting(
                userName = userName,
                unread = unreadNotificationCount,
                onNotifications = onNotificationClick,
                onSettings = onSettings,
                onRewards = onCoinShopClick,
                userId = userId
            )
        }
        item {
            BalanceHeroCard(
                balancePaise = state.balancePaise,
                incomePaise = monthIncome,
                spentPaise = monthSpent,
                loading = state.isInitialLoad && state.isLoading,
                onEditBalance = {
                    homeViewModel.clearError()
                    balanceInput = Money.decimal(state.balancePaise)
                    editBalance = true
                }
            )
        }
        item {
            HomeQuickActions(onAddExpense = onAddExpense, onAddIncome = onAddIncome)
        }
        coachState.top?.let { tip ->
            item(key = "coach") {
                com.invatech.pockit.ui.coach.CoachHomeCard(
                    tip = tip,
                    moreCount = coachState.tips.size - 1,
                    onOpenCoach = onOpenCoach,
                    onAction = onCoachAction,
                    onDismiss = { coach.dismiss(tip) }
                )
            }
        }
        val syncErrors = listOfNotNull(state.errorMessage, budgetSyncError, financeError).distinct()
        if (syncErrors.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                syncErrors.forEach { message ->
                    ErrorState(
                        message = message,
                        onRetry = if (!online) null else when (message) {
                            state.errorMessage -> homeViewModel::loadWallet
                            financeError -> finance::retrySync
                            else -> null
                        }
                    )
                }
            }
        }
        if (pending.isNotEmpty() || settlementPendingCount > 0) item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pending.isNotEmpty()) PendingActionCard(pending.size, "UPI payment${if (pending.size == 1) "" else "s"} to review", onReview)
                if (settlementPendingCount > 0) PendingActionCard(settlementPendingCount, "settlement${if (settlementPendingCount == 1) "" else "s"} pending", onSettlements)
            }
        }
        if (billsState.next?.let { it.daysUntil <= 7 } == true) item(key = "next_bill") {
            com.invatech.pockit.ui.bills.NextBillHomeCard(billsState, onBills, Modifier.animateItem())
        }
        item {
            com.invatech.pockit.ui.home.components.ExperienceSummaryCard(
                state = gamificationState,
                onClick = onExperienceClick
            )
        }
        item {
            SectionHeader(
                title = "Recent transactions",
                actionLabel = if (state.transactions.isNotEmpty()) "See all" else null,
                onAction = onViewAllTransactions
            )
        }
        if (state.isInitialLoad && state.isLoading) item {
            LoadingState(label = "Loading your activity")
        } else if (state.transactions.isEmpty()) item {
            EmptyState(
                icon = Icons.Outlined.AccountBalanceWallet,
                mascot = com.invatech.pockit.ui.common.mascot.MomoMood.HAPPY,
                title = "No activity yet",
                message = "Add your first expense or income to start seeing where your money goes.",
                actionLabel = "Add expense",
                onAction = onAddExpense
            )
        }
        val recent = state.transactions.take(4)
        itemsIndexed(recent, key = { _, tx -> tx.id }) { index, tx ->
            ExpressiveWalletTransactionCard(
                transaction = tx,
                showDivider = index < recent.lastIndex,
                onEdit = { homeViewModel.clearError(); onEditTransaction(tx.id) },
                onDelete = { deletingTransaction = tx },
                onClick = { homeViewModel.clearError(); onEditTransaction(tx.id) },
                modifier = Modifier.animateItem()
            )
        }
        item {
            BudgetStatusBanner(
                spentPaise = overallBudget?.spentPaise,
                limitPaise = overallBudget?.limitPaise,
                remainingPaise = overallBudget?.remainingPaise,
                onBudget = onNavigateToBudgets,
                onInsights = onReports
            )
        }
        item {
            com.invatech.pockit.ui.common.ads.PockitNativeAdCard(
                placementKey = "home.toolkit.native", modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
    var discoveryShown by remember { mutableStateOf<com.invatech.pockit.domain.coach.AppFeature?>(null) }
    coachState.discovery?.let { discoveryShown = it }
    androidx.compose.animation.AnimatedVisibility(
        visible = coachState.discovery != null,
        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
        enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut()
    ) {
        discoveryShown?.let { feature ->
            com.invatech.pockit.ui.coach.MomoDiscoveryBubble(
                feature = feature,
                onOpen = { coach.discoveryOpened(); onOpenFeature(feature.route) },
                onGotIt = coach::discoveryGotIt,
                onClose = coach::closeDiscovery
            )
        }
    }
    }
    // Held back while Momo's intro covers Home; it appears right after.
    if (!com.invatech.pockit.ui.intro.LocalMomoIntroActive.current) {
        com.invatech.pockit.ui.finance.AccountCompletionPrompt(onSaved = homeViewModel::loadWallet)
    }
    if (editBalance) AlertDialog(
        onDismissRequest = { if (!state.isLoading) editBalance = false },
        title = { Text("Edit recorded balance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("This corrects your recorded balance. It doesn't add income or spending.")
                AmountField(balanceInput, { balanceInput = it })
                ErrorNotice(state.errorMessage)
            }
        },
        confirmButton = {
            TextButton(enabled = !state.isLoading && parseBalance(balanceInput) != null, onClick = {
                val value = parseBalance(balanceInput)!!
                homeViewModel.editBalance(value) { editBalance = false }
            }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text(if (state.isLoading) "Saving…" else "Save balance") }
        },
        dismissButton = {
            TextButton(
                onClick = { editBalance = false }, enabled = !state.isLoading, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()
            ) { Text("Cancel") }
        })
    deletingTransaction?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTransaction = null },
            title = { Text("Delete transaction?") },
            text = { Text("${tx.title} · ${Money.format(tx.amountPaise)}. Your recorded balance will be recalculated.") },
            confirmButton = {
                TextButton(onClick = {
                    homeViewModel.deleteTransaction(tx.id); deletingTransaction = null
                }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = {
                    deletingTransaction = null
                }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Cancel") }
            })
    }
}

/**
 * Charcoal balance card from the mockup: total balance (paise shown smaller), a tap-to-correct
 * hint, and this month's income and spending with yellow direction arrows.
 */
@Composable
private fun BalanceHeroCard(
    balancePaise: Long,
    incomePaise: Long,
    spentPaise: Long,
    loading: Boolean,
    onEditBalance: () -> Unit
) {
    val onHero = PockitColors.onHero
    val muted = PockitColors.onHeroMuted
    val accent = PockitColors.primary
    com.invatech.pockit.ui.common.design.PockitHeroCard(
        onClick = onEditBalance
    ) {
        Text("TOTAL AVAILABLE BALANCE", color = onHero, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, letterSpacing = .6.sp)
        androidx.compose.animation.AnimatedContent(
            targetState = if (loading) null else balancePaise,
            transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() },
            label = "balance_value"
        ) { value ->
            val formatted = value?.let(Money::format) ?: "₹—"
            val whole = formatted.substringBefore('.')
            val fraction = if (value != null) "." + (formatted.substringAfter('.', "00").padEnd(2, '0')) else ""
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.semantics {
                    contentDescription = if (value == null) "Balance loading" else "Total balance ${Money.format(value)}"
                }
            ) {
                Text(whole, color = onHero, fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(fraction, color = muted, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Recorded in Pockit · Tap to correct", color = muted, style = MaterialTheme.typography.bodySmall)
            Icon(Icons.Outlined.Edit, null, Modifier.size(14.dp), tint = muted)
        }
        Row(Modifier.fillMaxWidth().padding(top = PockitSpacing.xs)) {
            HeroStat(Icons.Outlined.ArrowDownward, "Income", Money.format(incomePaise), accent, onHero, muted, Modifier.weight(1f))
            HeroStat(Icons.Outlined.ArrowUpward, "Spent this month", Money.format(spentPaise), accent, onHero, muted, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeroStat(icon: ImageVector, label: String, value: String, accent: Color, onHero: Color, muted: Color, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = accent)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = muted, style = MaterialTheme.typography.bodySmall)
            Text(value, color = onHero, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** The two primary actions under the balance: yellow Add expense and white Add income. */
@Composable
private fun HomeQuickActions(onAddExpense: () -> Unit, onAddIncome: () -> Unit) {
    val expenseSource = remember { MutableInteractionSource() }
    val incomeSource = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
        Button(
            onClick = onAddExpense,
            modifier = Modifier.weight(1f).height(56.dp),
            shape = PockitRadius.cardShape,
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary),
            interactionSource = expenseSource
        ) {
            Icon(Icons.Outlined.Add, null, Modifier.size(20.dp).pockitIconMotion(expenseSource))
            Spacer(Modifier.size(6.dp))
            Text("Add expense", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        Button(
            onClick = onAddIncome,
            modifier = Modifier.weight(1f).height(56.dp),
            shape = PockitRadius.cardShape,
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PockitColors.surface, contentColor = PockitColors.text),
            interactionSource = incomeSource
        ) {
            Icon(Icons.Outlined.ArrowDownward, null, Modifier.size(20.dp).pockitIconMotion(incomeSource))
            Spacer(Modifier.size(6.dp))
            Text("Add income", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Budget health line under recent activity: green when within the Overall budget, amber near the
 * limit, red once crossed, or a prompt to set one. Opens Budgets;
 * long text links to Insights.
 */
@Composable
private fun BudgetStatusBanner(spentPaise: Long?, limitPaise: Long?, remainingPaise: Long?, onBudget: () -> Unit, onInsights: () -> Unit) {
    if (limitPaise == null || spentPaise == null || remainingPaise == null) {
        com.invatech.pockit.ui.common.design.PockitStatusBanner(
            icon = Icons.Outlined.Insights,
            title = "See where your money goes",
            message = "Open Insights or set a monthly budget for a smarter safe-to-spend.",
            onClick = onInsights
        )
        return
    }
    val pct = if (limitPaise > 0) (spentPaise * 100 / limitPaise) else 0
    when {
        remainingPaise < 0 -> Surface(onClick = onBudget, modifier = Modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = PockitColors.dangerSoft) {
            Row(Modifier.padding(PockitSpacing.lg), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                Icon(Icons.Outlined.Warning, contentDescription = null, modifier = Modifier.size(PockitIconSize.tile), tint = PockitColors.danger)
                Column(Modifier.weight(1f)) {
                    Text("Over budget this month", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PockitColors.danger)
                    Text("You're ${Money.format(-remainingPaise)} over your ${Money.format(limitPaise)} budget.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                }
            }
        }
        pct >= 80 -> com.invatech.pockit.ui.common.design.PockitStatusBanner(
            icon = Icons.Outlined.Insights,
            title = "$pct% of your budget used",
            message = "${Money.format(remainingPaise)} left this month. Go easy for a few days.",
            tone = com.invatech.pockit.ui.common.design.PockitTone.Warning,
            onClick = onBudget
        )
        else -> com.invatech.pockit.ui.common.design.PockitStatusBanner(
            icon = Icons.Outlined.VerifiedUser,
            title = "Looking good this month",
            message = "You're ${Money.format(remainingPaise)} within your budget.",
            tone = com.invatech.pockit.ui.common.design.PockitTone.Success,
            onClick = onBudget
        )
    }
}

@Composable
internal fun WeeklyBarChart(rows: List<HomeTransactionUi>, modifier: Modifier = Modifier) {
    val palette = PockitColors
    val values = remember(rows) {
        (6 downTo 0).map { offset ->
            val calendar = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -offset)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val start = calendar.timeInMillis
            val end = start + 86_400_000L
            Money.sum(rows.filter { (it.createdAt?.toDate()?.time ?: 0L) in start until end }.map { it.amountPaise })
        }
    }
    val labels = remember {
        (6 downTo 0).map { offset ->
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                .getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, java.util.Locale.getDefault())?.take(3).orEmpty()
        }
    }
    val barColor = PockitColors.primary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val max = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            val slot = size.width / 7f
            val width = slot * .48f
            values.forEachIndexed { index, value ->
                val fraction = (value.toFloat() / max).coerceIn(.08f, 1f)
                val barHeight = size.height * fraction
                drawRoundRect(
                    color = if (index == 6) barColor else barColor.copy(alpha = .35f),
                    topLeft = Offset(index * slot + (slot - width) / 2f, size.height - barHeight),
                    size = androidx.compose.ui.geometry.Size(width, barHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(width / 2f, width / 2f)
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { label -> Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = palette.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

@Composable
private fun PendingActionCard(
    count: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = PockitRadius.cardShape,
        color = PockitColors.primarySoft
    ) {
        Row(
            Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            Surface(shape = CircleShape, color = PockitColors.primary, modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(if (count > 99) "99+" else "$count", color = PockitColors.onPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            Text(label.replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = PockitColors.onPrimarySoft)
            Text("Review", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = PockitColors.brandText)
            Icon(Icons.Outlined.ChevronRight, null, tint = PockitColors.brandText)
        }
    }
}

private fun parseBalance(text: String): Long? = Money.parseBalance(text)
