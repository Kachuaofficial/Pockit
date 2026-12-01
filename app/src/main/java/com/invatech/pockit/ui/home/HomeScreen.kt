package com.invatech.pockit.ui.home

/*
 * Wallet dashboard and coordinator for transaction entry, edit, balance adjustment and deletion dialogs.
 * Transforms wallet state into monthly/daily summaries; repository operations remain outside the layout.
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Savings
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
import com.invatech.pockit.ui.home.components.AddWalletTransactionSheet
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

/**
 * Renders the shared HomeViewModel state and owns the open/closed state of entry and confirmation
 * dialogs. Computes display summaries from the supplied transaction history; callbacks delegate
 * monetary mutations to the ViewModel/repository.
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
    openAddSheetOnLaunch: Boolean = false,
    onAddSheetLaunched: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    onViewAllTransactions: () -> Unit = {},
    onCoinShopClick: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onSettings: () -> Unit = {},
    onSpaces: () -> Unit = {},
    onGoals: () -> Unit = {},
    onReview: () -> Unit = {},
    onPlanner: () -> Unit = {},
    onSettlements: () -> Unit = {},
    onMoneyTools: () -> Unit = {},
    onReports: () -> Unit = {},
    onFriends: () -> Unit = {}
) {
    var txnSaving by remember { mutableStateOf(false) }
    var editBalance by remember { mutableStateOf(false) }
    var balanceInput by remember { mutableStateOf("") }
    var editingTransaction by remember { mutableStateOf<HomeTransactionUi?>(null) }
    var deletingTransaction by remember { mutableStateOf<HomeTransactionUi?>(null) }
    val state by homeViewModel.uiState.collectAsState()
    val gamificationState by gamificationViewModel.uiState.collectAsState()
    val festival = LocalFestivalTheme.current
    val online = com.invatech.pockit.ui.common.rememberOnline()
    LaunchedEffect(txnSaving, state.isLoading) {
        if (txnSaving && !state.isLoading) {
            txnSaving = false; if (state.errorMessage == null) editingTransaction = null
        }
    }

    val finance: FinanceViewModel = viewModel()
    val pending by finance.pending.collectAsState()
    val financeError by finance.error.collectAsState()
    val budgetRepo = remember { BudgetRepository() }
    val budgetSyncError by budgetRepo.syncError.collectAsState()
    val budgets by remember { budgetRepo.observeBudgetProgress() }.collectAsState(emptyList())
    var add by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(WalletTransactionType.EXPENSE) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(openAddSheetOnLaunch) {
        if (openAddSheetOnLaunch) {
            add = true; onAddSheetLaunched()
        }
    }
    LaunchedEffect(state.isLoading, saving) {
        if (saving && !state.isLoading) {
            saving = false; if (state.errorMessage == null) add = false
        }
    }
    val overallBudget = budgets.firstOrNull { it.category == "Overall" }
    val today = Calendar.getInstance()
    val daysRemaining = (today.getActualMaximum(Calendar.DAY_OF_MONTH) -
        today.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
    val availableBalance = state.balancePaise.coerceAtLeast(0L)
    val safePool = overallBudget?.remainingPaise?.coerceAtLeast(0L)
        ?.let { minOf(availableBalance, it) } ?: availableBalance
    val safeToSpendToday = safePool / daysRemaining
    val adListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val nativeSlotNearViewport by remember {
        derivedStateOf {
            val info = adListState.layoutInfo
            info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index
                ?: -1) >= info.totalItemsCount - 3
        }
    }
    if (nativeSlotNearViewport && state.transactions.size >= 3) com.invatech.pockit.ui.common.ads.PreloadPockitNativeAd("home.native")
    LazyColumn(
        modifier.fillMaxSize(), state = adListState, contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                FreshDashboardGreeting(
                    userName = userName,
                    unread = unreadNotificationCount,
                    onNotifications = onNotificationClick,
                    onSettings = onSettings,
                    onRewards = onCoinShopClick,
                    userId = userId
                )
                ChristmasPullRope(
                    Modifier.align(Alignment.TopCenter).offset(y = 44.dp)
                )
            }
        }
        if (festival.isChristmas) item { ChristmasHomeBanner() }
        item {
            HomeActionOverview(
                balancePaise = state.balancePaise,
                safeToSpendPaise = safeToSpendToday,
                daysRemaining = daysRemaining,
                budgetSpentPaise = overallBudget?.spentPaise,
                budgetLimitPaise = overallBudget?.limitPaise,
                budgetProgress = overallBudget?.let { it.percentageUsed / 100f },
                pendingUpiCount = pending.size,
                pendingSettlementCount = settlementPendingCount,
                onEditBalance = {
                    homeViewModel.clearError()
                    balanceInput = Money.decimal(state.balancePaise)
                    editBalance = true
                },
                onBudget = onNavigateToBudgets,
                onReviewUpi = onReview,
                onSettlements = onSettlements,
                onAddExpense = {
                    homeViewModel.clearError()
                    type = WalletTransactionType.EXPENSE
                    add = true
                },
                onAddIncome = {
                    homeViewModel.clearError()
                    type = WalletTransactionType.INCOME
                    add = true
                }
            )
        }
        if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        item {
            ErrorNotice(state.errorMessage); ErrorNotice(budgetSyncError); ErrorNotice(financeError)
            if (online && financeError != null) TextButton(onClick = finance::retrySync) { Text("Retry account sync") }
        }
        if (online && state.errorMessage != null) item {
            TextButton(onClick = homeViewModel::loadWallet) {
                Text(
                    "Retry sync"
                )
            }
        }
        item {
            MoneyToolsGrid(onMoneyTools, onGoals, onNavigateToBudgets, onSpaces)
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Recent activity", style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold
                    ), color = com.invatech.pockit.ui.theme.CocoaEspresso
                )
                TextButton(onClick = onViewAllTransactions) {
                    Text(
                        "View all",
                        color = PockitOrange,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (state.transactions.isEmpty() && !state.isLoading) item {
            FinanceCard {
                Text("Start with your first entry"); Text(
                "Add income or an expense to build your money picture.",
                style = MaterialTheme.typography.bodyMedium
            )
            }
        }
        items(state.transactions.take(5), key = { it.id }) { tx ->
            ExpressiveWalletTransactionCard(
                transaction = tx,
                onEdit = { homeViewModel.clearError(); editingTransaction = tx },
                onDelete = { deletingTransaction = tx },
                modifier = Modifier.animateItem()
            )
        }
        if (state.transactions.size >= 3) item {
            com.invatech.pockit.ui.common.ads.PockitNativeAdCard(placementKey = "home.native")
        }
        item {
            GamificationDashboard(
                state = gamificationState,
                onLogExpense = {
                    homeViewModel.clearError()
                    type = WalletTransactionType.EXPENSE
                    add = true
                },
                onMoneyCheckIn = gamificationViewModel::completeMoneyCheckIn,
                onSaveToGoal = onGoals
            )
        }
        item {
            com.invatech.pockit.ui.common.ads.PockitNativeAdCard(
                placementKey = "home.toolkit.native", modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
    com.invatech.pockit.ui.finance.AccountCompletionPrompt(onSaved = homeViewModel::loadWallet)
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
            }) { Text(if (state.isLoading) "Saving…" else "Save balance") }
        },
        dismissButton = {
            TextButton(
                onClick = { editBalance = false }, enabled = !state.isLoading
            ) { Text("Cancel") }
        })
    editingTransaction?.let { tx ->
        AddWalletTransactionSheet(
            initialType = tx.type,
            initialTitle = tx.title,
            initialAmountPaise = tx.amountPaise,
            initialCategory = com.invatech.pockit.ui.home.model.Category.entries.firstOrNull {
                it.name.equals(
                    tx.category, true
                )
            } ?: com.invatech.pockit.ui.home.model.Category.Other,
            isEditing = true,
            isLoading = state.isLoading,
            errorMessage = state.errorMessage,
            onDismiss = { editingTransaction = null },
            onSave = { title, amount, selectedType, category ->
                txnSaving = true
                homeViewModel.updateTransaction(tx.id, title, amount, selectedType, category)
            })
    }
    deletingTransaction?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTransaction = null },
            title = { Text("Delete transaction?") },
            text = { Text("${tx.title} · ${Money.format(tx.amountPaise)}. Your recorded balance will be recalculated.") },
            confirmButton = {
                TextButton(onClick = {
                    homeViewModel.deleteTransaction(tx.id); deletingTransaction = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = {
                    deletingTransaction = null
                }) { Text("Cancel") }
            })
    }
    if (add) AddWalletTransactionSheet(
        initialType = type,
        isLoading = saving,
        canSave = !state.isLoading,
        errorMessage = state.errorMessage,
        onDismiss = { if (!saving) add = false },
        onSave = { title, amount, selectedType, category ->
            saving = true
            if (selectedType == WalletTransactionType.INCOME) homeViewModel.addIncome(
                title, amount, category
            ) else homeViewModel.addExpense(title, amount, category)
        })
}

@Composable
private fun HomeActionOverview(
    balancePaise: Long,
    safeToSpendPaise: Long,
    daysRemaining: Int,
    budgetSpentPaise: Long?,
    budgetLimitPaise: Long?,
    budgetProgress: Float?,
    pendingUpiCount: Int,
    pendingSettlementCount: Int,
    onEditBalance: () -> Unit,
    onBudget: () -> Unit,
    onReviewUpi: () -> Unit,
    onSettlements: () -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit
) {
    val budgetFraction = (budgetProgress ?: 0f).coerceIn(0f, 1f)
    val festival = LocalFestivalTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                color = Color.Transparent,
                shadowElevation = 9.dp
            ) {
                Box(
                    Modifier.background(
                        Brush.linearGradient(
                            if (festival.isChristmas) {
                                listOf(Color(0xFF084C39), Color(0xFF0D6248), Color(0xFF257A5D))
                            } else {
                                listOf(Color(0xFFF15F8B), Color(0xFFFF73A0), Color(0xFFFF91B1))
                            }
                        )
                    )
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Color.White.copy(alpha = .10f), size.width * .30f, Offset(size.width * .90f, size.height * .08f))
                        drawCircle(Color.White.copy(alpha = .08f), size.width * .22f, Offset(size.width * .72f, size.height * .74f))
                    }
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = if (festival.isChristmas) 40.dp else 28.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("Your Balance", color = Color.White.copy(alpha = .94f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                Text(Money.format(balancePaise), color = Color.White, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            }
                            Surface(onClick = onEditBalance, color = Color.White.copy(alpha = .76f), shape = RoundedCornerShape(50)) {
                                Row(Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val editTint = if (festival.isChristmas) festival.palette.primary else Color(0xFF9F2851)
                                    Icon(Icons.Rounded.Edit, null, Modifier.size(17.dp), tint = editTint)
                                    Spacer(Modifier.size(5.dp)); Text("Edit", color = editTint, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(onClick = onAddIncome, modifier = Modifier.weight(1f), color = Color(0xFFDCF7EC), shape = RoundedCornerShape(50), shadowElevation = 4.dp) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 15.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Text("↑", color = Color(0xFF08966E), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.size(8.dp)); Text("Add Income", fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(onClick = onAddExpense, modifier = Modifier.weight(1f), color = Color(0xFFFFE0E8), shape = RoundedCornerShape(50), shadowElevation = 4.dp) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 15.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Text("↓", color = Color(0xFFB82E59), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.size(8.dp)); Text("Add Expense", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    ChristmasCardDecor()
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                modifier = Modifier.weight(1f).height(150.dp), shape = RoundedCornerShape(27.dp),
                color = Color(0xFFDCF8EF), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB3E9D8)), shadowElevation = 4.dp
            ) {
                Box(Modifier.fillMaxSize()) {
                Column(Modifier.padding(15.dp).fillMaxWidth(.78f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Shield, null, Modifier.size(18.dp), tint = Color(0xFF087D61))
                        Text("Safe to Spend", fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, fontWeight = FontWeight.Bold, color = Color(0xFF087D61))
                    }
                    Text(Money.format(safeToSpendPaise), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("For the next $daysRemaining ${if (daysRemaining == 1) "day" else "days"}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF57505A))
                }
                Image(
                    painter = painterResource(R.drawable.pockit_safe_spend_reference_v2),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 5.dp).size(width = 110.dp, height = 90.dp)
                )
                }
            }
            Surface(
                onClick = onBudget, modifier = Modifier.weight(1f).height(150.dp), shape = RoundedCornerShape(27.dp),
                color = Color(0xFFFFF5EF), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF1DDD5)), shadowElevation = 4.dp
            ) {
                Box(Modifier.fillMaxSize()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.TrackChanges, null, Modifier.size(18.dp), tint = Color(0xFFD73F70))
                        Text("Monthly\nBudget", fontSize = 13.sp, lineHeight = 15.sp, maxLines = 2, fontWeight = FontWeight.Bold, color = Color(0xFFD73F70))
                    }
                    Text(
                        if (budgetLimitPaise == null) "Set your limit" else "${Money.format(budgetSpentPaise ?: 0)} of ${Money.format(budgetLimitPaise)}",
                        style = MaterialTheme.typography.bodySmall, lineHeight = 15.sp, maxLines = 2,
                        modifier = Modifier.fillMaxWidth(.68f)
                    )
                    LinearProgressIndicator(
                        progress = { budgetFraction },
                        modifier = Modifier.fillMaxWidth(.68f).height(8.dp).clip(CircleShape),
                        color = Color(0xFFFF5F8F), trackColor = Color(0xFFF2E8EB)
                    )
                }
                Image(
                    painter = painterResource(R.drawable.pockit_budget_reference_v2),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = 13.dp).size(74.dp)
                )
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(11.dp),
                    color = Color(0xFFFFDDE7), shape = RoundedCornerShape(50)
                ) {
                    Text("${(budgetFraction * 100).toInt()}%", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Color(0xFFC82C5F), fontWeight = FontWeight.Bold)
                }
                }
            }
        }

        if (pendingUpiCount > 0 || pendingSettlementCount > 0) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pendingUpiCount > 0) PendingActionCard(pendingUpiCount, "UPI payment${if (pendingUpiCount == 1) "" else "s"}", onReviewUpi)
                if (pendingSettlementCount > 0) PendingActionCard(pendingSettlementCount, "Settlement${if (pendingSettlementCount == 1) "" else "s"}", onSettlements)
            }
        }
    }
}

@Composable
internal fun WeeklyBarChart(rows: List<HomeTransactionUi>, modifier: Modifier = Modifier) {
    val palette = LocalFestivalTheme.current.palette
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val max = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            val slot = size.width / 7f
            val width = slot * .48f
            values.forEachIndexed { index, value ->
                val fraction = (value.toFloat() / max).coerceIn(.08f, 1f)
                val barHeight = size.height * fraction
                drawRoundRect(
                    color = if (index == 6) Color(0xFFFF5F8F) else Color(0xFFFFA3BD),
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
private fun LegacyHomeActionOverview(
    balancePaise: Long,
    safeToSpendPaise: Long,
    daysRemaining: Int,
    budgetSpentPaise: Long?,
    budgetLimitPaise: Long?,
    budgetProgress: Float?,
    pendingUpiCount: Int,
    pendingSettlementCount: Int,
    onEditBalance: () -> Unit,
    onBudget: () -> Unit,
    onReviewUpi: () -> Unit,
    onSettlements: () -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit
) {
    val palette = LocalFestivalTheme.current.palette
    CinematicCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("AVAILABLE BALANCE", style = MaterialTheme.typography.labelSmall, color = PockitSecondaryText)
                Text(
                    Money.format(balancePaise),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = CocoaEspresso
                )
            }
            TextButton(onClick = onEditBalance) { Text("Edit") }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.primarySoft,
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(15.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Safe to spend today", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Based on $daysRemaining days left this month", style = MaterialTheme.typography.bodySmall, color = PockitSecondaryText)
                }
                Text(Money.format(safeToSpendPaise), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = palette.primary)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Monthly budget", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (budgetLimitPaise == null) "Set a limit to improve safe-to-spend"
                        else "${Money.format(budgetSpentPaise ?: 0L)} of ${Money.format(budgetLimitPaise)} used",
                        style = MaterialTheme.typography.bodySmall,
                        color = PockitSecondaryText
                    )
                }
                TextButton(onClick = onBudget) { Text(if (budgetLimitPaise == null) "Set budget" else "View") }
            }
            LinearProgressIndicator(
                progress = { (budgetProgress ?: 0f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)),
                color = if ((budgetProgress ?: 0f) >= 1f) ExpenseRed else palette.accent,
                trackColor = palette.elevated
            )
        }

        if (pendingUpiCount > 0 || pendingSettlementCount > 0) {
            Text("Needs your attention", style = MaterialTheme.typography.labelMedium, color = PockitSecondaryText)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pendingUpiCount > 0) {
                    PendingActionCard(
                        count = pendingUpiCount,
                        label = "UPI payment${if (pendingUpiCount == 1) "" else "s"}",
                        onClick = onReviewUpi,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pendingSettlementCount > 0) {
                    PendingActionCard(
                        count = pendingSettlementCount,
                        label = "Settlement${if (pendingSettlementCount == 1) "" else "s"}",
                        onClick = onSettlements,
                        modifier = Modifier.weight(1f)
                    )
                }
              }
            }

        Button(
            onClick = onAddExpense,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
        ) {
            Text("＋  Quick Add Expense", modifier = Modifier.padding(vertical = 5.dp), fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onAddIncome, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Add income instead", color = PockitSecondaryText)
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
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(112.dp),
        shape = RoundedCornerShape(27.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE5FF)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth(.62f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$count $label", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFF7251B5))
            Text("Review →", style = MaterialTheme.typography.titleMedium, color = Color(0xFF7251B5))
        }
        Image(
            painter = painterResource(R.drawable.pockit_settlement_reference_v2),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp).size(width = 170.dp, height = 100.dp)
        )
        }
    }
}

@Composable
private fun CompactHomeTransactionCard(
    transaction: HomeTransactionUi,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expense = transaction.type == WalletTransactionType.EXPENSE
    val amountColor = if (expense) Color(0xFFD84A71) else Color(0xFF07966C)
    val date = transaction.createdAt?.toDate()?.let {
        java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.getDefault()).format(it)
    } ?: "Just now"
    Surface(
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(13.dp), color = if (expense) Color(0xFFFFE8EE) else Color(0xFFE0F7EE)) {
                Icon(
                    if (expense) Icons.Rounded.AccountBalanceWallet else Icons.Rounded.Savings,
                    contentDescription = null,
                    tint = amountColor,
                    modifier = Modifier.padding(9.dp).size(22.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(transaction.title.ifBlank { transaction.category }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(date, style = MaterialTheme.typography.bodySmall, color = PockitSecondaryText)
            }
            Text(
                "${if (expense) "−" else "+"} ${Money.format(transaction.amountPaise)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = amountColor
            )
        }
    }
}

@Composable
private fun ChristmasHomeBanner() {
    val palette = LocalFestivalTheme.current.palette
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.secondary,
        contentColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 5.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Surface(shape = CircleShape, color = Color.White.copy(alpha = .16f)) {
                Text("🎁", modifier = Modifier.padding(9.dp), fontSize = 24.sp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Christmas money check-in", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Celebrate freely, while your December plan stays on track.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .82f))
            }
        }
    }
}

@Composable
private fun MoneyToolsGrid(
    onEmi: () -> Unit,
    onGoals: () -> Unit,
    onBudget: () -> Unit,
    onSplitBills: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 3.dp
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("🧰  Money Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MoneyToolTile("EMI Manager", "Track & plan EMIs", Icons.Rounded.AccountBalanceWallet, Color(0xFFFFE4EC), Color(0xFFE64F7B), Modifier.weight(1f), onEmi)
                MoneyToolTile("Savings Goals", "Save for what matters", Icons.Rounded.Savings, Color(0xFFE1F7EF), Color(0xFF0B9A70), Modifier.weight(1f), onGoals)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MoneyToolTile("Monthly Budget", "Set & track limits", Icons.AutoMirrored.Rounded.EventNote, Color(0xFFF1E9FF), Color(0xFF8D62D1), Modifier.weight(1f), onBudget)
                MoneyToolTile("Split Bills", "Share expenses easily", Icons.Rounded.Groups, Color(0xFFFFEFE1), Color(0xFFF08A4B), Modifier.weight(1f), onSplitBills)
            }
        }
    }
}

@Composable
private fun MoneyToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    background: Color,
    tint: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp), color = background) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = PockitSecondaryText, maxLines = 1)
            }
            Text("›", color = tint, fontSize = 22.sp)
        }
    }
}

@Composable
private fun LegacyHomeTool(
    title: String, subtitle: String, color: Color, modifier: Modifier, onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "↗",
                modifier = Modifier
                    .align(Alignment.End)
                    .background(PockitElevated, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.titleLarge
            )
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HomeTool(
    title: String, subtitle: String, color: Color, modifier: Modifier, onClick: () -> Unit
) {
    val festival = LocalFestivalTheme.current
    val style = when (title) {
        "Money tools" -> HomeToolStyle(Icons.Rounded.AccountBalanceWallet, Color(0xFF8051C3), Color(0xFFF2E9FF), Color(0xFFD7C0FA))
        "Savings goals" -> HomeToolStyle(Icons.Rounded.Savings, Color(0xFF8051C3), Color(0xFFF2E9FF), Color(0xFFD7C0FA))
        "Budgets" -> HomeToolStyle(Icons.AutoMirrored.Rounded.EventNote, Color(0xFFE95073), Color(0xFFFFF5CD), Color(0xFFFFD7A8))
        "Friends & Udhar" -> HomeToolStyle(Icons.Rounded.People, Color(0xFF07956C), Color(0xFFE8FAF2), Color(0xFFBDECD9))
        "Group expenses" -> HomeToolStyle(Icons.Rounded.Groups, Color(0xFFF04478), Color(0xFFFFECF3), Color(0xFFFFC6DB))
        "UPI inbox" -> HomeToolStyle(Icons.Rounded.Inbox, Color(0xFF4779C4), Color(0xFFEBF4FF), Color(0xFFC9DDF8))
        "Pocket planner" -> HomeToolStyle(Icons.Rounded.CalendarMonth, Color(0xFF7950B5), Color(0xFFF4EDFF), Color(0xFFDCC8F4))
        else -> HomeToolStyle(Icons.Rounded.AccountBalanceWallet, Color(0xFF8051C3), color.copy(alpha = .55f), Color(0xFFD9C7E9))
    }
    Card(
        onClick = onClick,
        modifier = modifier.height(126.dp).shadow(3.dp, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .96f), style.background)))
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val back = Path().apply {
                    moveTo(0f, size.height)
                    cubicTo(size.width * .27f, size.height * .84f, size.width * .55f, size.height * 1.02f, size.width, size.height * .73f)
                    lineTo(size.width, size.height)
                    close()
                }
                val front = Path().apply {
                    moveTo(size.width * .22f, size.height)
                    cubicTo(size.width * .50f, size.height * .89f, size.width * .72f, size.height * 1.04f, size.width, size.height * .84f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(back, style.wave.copy(alpha = .62f))
                drawPath(front, style.wave.copy(alpha = .82f))
                drawLine(style.accent.copy(alpha = .76f), Offset(size.width * .37f, 17.dp.toPx()), Offset(size.width * .42f, 8.dp.toPx()), 2.dp.toPx())
                drawLine(style.accent.copy(alpha = .76f), Offset(size.width * .40f, 24.dp.toPx()), Offset(size.width * .48f, 21.dp.toPx()), 2.dp.toPx())
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = .94f),
                shadowElevation = 2.dp,
                modifier = Modifier.align(Alignment.TopStart).padding(11.dp).size(40.dp)
            ) {
                Icon(style.icon, null, tint = style.accent, modifier = Modifier.padding(8.dp))
            }
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = .96f),
                shadowElevation = 2.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(11.dp).size(30.dp)
            ) {
                Icon(Icons.Rounded.ArrowOutward, null, tint = Color(0xFF4B3D52), modifier = Modifier.padding(7.dp))
            }
            Column(
                Modifier.align(Alignment.TopStart).padding(start = 13.dp, end = 8.dp, top = 60.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(title, fontSize = 15.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFF2D2035), maxLines = 2)
                Text(subtitle, fontSize = 10.5.sp, lineHeight = 13.sp, color = Color(0xFF655A6A), maxLines = 1)
            }
            ChristmasCardDecor()
        }
    }
}

private data class HomeToolStyle(
    val icon: ImageVector,
    val accent: Color,
    val background: Color,
    val wave: Color
)

private fun parseBalance(text: String): Long? = Money.parseBalance(text)
