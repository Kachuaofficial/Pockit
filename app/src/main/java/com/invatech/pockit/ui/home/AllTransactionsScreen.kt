package com.invatech.pockit.ui.home

/*
 * Full personal transaction history with filtering and record actions.
 * Shares HomeViewModel with the dashboard so edits and deletion use the same wallet operations.
 */

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.ads.PockitNativeAdCard
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.finance.ErrorNotice
import com.invatech.pockit.ui.finance.FinanceCard
import com.invatech.pockit.ui.finance.PageHeading
import com.invatech.pockit.ui.home.components.ExpressiveWalletTransactionCard
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.theme.PockitColors
import kotlinx.coroutines.CancellationException
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
private fun TransactionSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = com.invatech.pockit.ui.theme.PockitColors
    Surface(
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = com.invatech.pockit.ui.theme.PockitRadius.pillShape,
        color = palette.surface
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.text),
            cursorBrush = SolidColor(palette.brandText),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Search transactions" },
            decorationBox = { input ->
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(22.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isBlank()) Text("Search by title or category", style = MaterialTheme.typography.bodyLarge, color = palette.textSubtle)
                        input()
                    }
                    if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = palette.textMuted)
                    }
                }
            }
        )
    }
}

/** Beige month card from the mockup: month label, total spent and (when present) money in. */
@Composable
private fun MonthlyTransactionSummary(
    incomePaise: Long,
    expensePaise: Long,
    monthLabel: String
) {
    val palette = com.invatech.pockit.ui.theme.PockitColors
    Surface(modifier = Modifier.fillMaxWidth(), shape = com.invatech.pockit.ui.theme.PockitRadius.cardShape, color = palette.elevated) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(monthLabel.uppercase(), style = MaterialTheme.typography.labelMedium, letterSpacing = .6.sp, color = palette.textMuted)
                Text(
                    "${Money.format(expensePaise)} spent",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (incomePaise > 0) Text("${Money.format(incomePaise)} received", style = MaterialTheme.typography.bodySmall, color = palette.success)
            }
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = palette.text, modifier = Modifier.size(24.dp))
        }
    }
}

private data class TransactionDateSection(
    val dayKey: Long,
    val label: String,
    val transactions: List<HomeTransactionUi>,
    val startIndex: Int
)

private fun normalizedDay(date: Date?): Long {
    return Calendar.getInstance().apply {
        if (date != null) time = date
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun buildDateSections(
    transactions: List<HomeTransactionUi>,
    locale: Locale
): List<TransactionDateSection> {
    val today = normalizedDay(Date())
    val yesterday = Calendar.getInstance().apply {
        timeInMillis = today
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis
    val formatter = SimpleDateFormat("d MMM yyyy", locale)
    var startIndex = 0
    return transactions
        .groupBy { normalizedDay(it.createdAt?.toDate()) }
        .toSortedMap(compareByDescending { it })
        .map { (dayKey, dayTransactions) ->
            val label = when (dayKey) {
                today -> "Today"
                yesterday -> "Yesterday"
                else -> formatter.format(Date(dayKey))
            }
            TransactionDateSection(dayKey, label, dayTransactions, startIndex).also {
                startIndex += dayTransactions.size
            }
        }
}

@Composable
private fun TransactionDateHeader(section: TransactionDateSection) {
    val palette = com.invatech.pockit.ui.theme.PockitColors
    val net = remember(section.transactions) {
        Money.sum(section.transactions.map { if (it.type == WalletTransactionType.INCOME) it.amountPaise else -it.amountPaise })
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(section.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.text)
        Text(
            (if (net >= 0) "+" else "−") + Money.format(kotlin.math.abs(net)),
            style = MaterialTheme.typography.labelLarge,
            color = if (net >= 0) palette.success else palette.textMuted
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AllTransactionsScreen(
    homeViewModel: HomeViewModel, onBack: () -> Unit, modifier: Modifier = Modifier,
    onEditTransaction: (String) -> Unit = {}
) {
    val state by homeViewModel.uiState.collectAsState()
    val animations by MotionSettings.enabled.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryMenu by remember { mutableStateOf(false) }
    val categories = remember(state.transactions) { state.transactions.map { it.category }.filter { it.isNotBlank() }.distinct().sorted() }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<HomeTransactionUi?>(null) }
    val currentMonthTransactions = remember(state.transactions) {
        val now = Calendar.getInstance()
        state.transactions.filter { transaction ->
            transaction.createdAt?.toDate()?.let { date ->
                val calendar = Calendar.getInstance().apply { time = date }
                calendar.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    calendar.get(Calendar.MONTH) == now.get(Calendar.MONTH)
            } ?: true
        }
    }
    val monthlyIncome = remember(currentMonthTransactions) {
        Money.sum(currentMonthTransactions.filter { it.type == WalletTransactionType.INCOME }.map { it.amountPaise })
    }
    val monthlyExpense = remember(currentMonthTransactions) {
        Money.sum(currentMonthTransactions.filter { it.type == WalletTransactionType.EXPENSE }.map { it.amountPaise })
    }
    val monthLabel = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()) }
    val rows = remember(state.transactions, query, filter, category) {
        state.transactions.filter {
            (filter == "All" || it.type.name == filter) &&
                (category == null || it.category == category) &&
                (it.title.contains(query, true) || it.category.contains(query, true))
        }
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val transactionSections = remember(rows, locale) { buildDateSections(rows, locale) }
    PredictiveBackHandler(enabled = selected != null) { progress ->
        try {
            progress.collect { /* tracking */ }
            selected = null
        } catch (_: CancellationException) {
        }
    }
    SharedTransitionLayout(modifier) {
        AnimatedContent(selected, transitionSpec = {
            if (animations) {
                (slideInHorizontally(
                    spring(
                        dampingRatio = 0.8f, stiffness = Spring.StiffnessLow
                    )
                ) { if (targetState != null) (it * 0.3f).toInt() else (-it * 0.3f).toInt() } + fadeIn() + scaleIn(
                    initialScale = 0.95f
                )) togetherWith (slideOutHorizontally(
                    spring(
                        dampingRatio = 0.85f, stiffness = Spring.StiffnessLow
                    )
                ) { if (targetState != null) (-it * 0.2f).toInt() else (it * 0.2f).toInt() } + fadeOut() + scaleOut(
                    targetScale = 0.96f
                ))
            } else EnterTransition.None togetherWith ExitTransition.None
        }, label = "transaction_detail") { id ->
            val detail = state.transactions.firstOrNull { it.id == id }
            LazyColumn(
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    if (detail == null) {
                        com.invatech.pockit.ui.common.design.PockitTabHeader(
                            title = "Transactions",
                            eyebrow = "Your money, at a glance"
                        ) {
                            com.invatech.pockit.ui.common.design.PockitCircleButton(
                                if (searchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
                                if (searchOpen) "Close search" else "Search transactions",
                                onClick = { if (searchOpen) query = ""; searchOpen = !searchOpen }
                            )
                        }
                    } else {
                        PageHeading("Transaction", onBack = { selected = null })
                    }
                }
                item { ErrorNotice(state.errorMessage) }
                if (detail == null) {
                    if (searchOpen || query.isNotEmpty()) item {
                        TransactionSearchBar(
                            query = query,
                            onQueryChange = { query = it }
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf("All" to "All", "EXPENSE" to "Expenses", "INCOME" to "Income").forEach { (key, label) ->
                                com.invatech.pockit.ui.common.design.PockitFilterPill(label, filter == key, { filter = key })
                            }
                            Box {
                                com.invatech.pockit.ui.common.design.PockitCircleButton(
                                    Icons.Outlined.Tune,
                                    if (category == null) "Filter by category" else "Category: $category",
                                    onClick = { categoryMenu = true },
                                    size = 44.dp,
                                    badgeCount = if (category == null) 0 else 1
                                )
                                DropdownMenu(categoryMenu, { categoryMenu = false }) {
                                    DropdownMenuItem(text = { Text("All categories") }, onClick = { category = null; categoryMenu = false })
                                    categories.forEach { name ->
                                        DropdownMenuItem(text = { Text(name) }, onClick = { category = name; categoryMenu = false })
                                    }
                                }
                            }
                        }
                    }
                    item {
                        MonthlyTransactionSummary(
                            incomePaise = monthlyIncome,
                            expensePaise = monthlyExpense,
                            monthLabel = monthLabel
                        )
                    }
                    if (state.isInitialLoad && state.isLoading) item {
                        com.invatech.pockit.ui.common.design.LoadingState(label = "Loading transactions")
                    } else if (rows.isEmpty()) item {
                        val filtered = query.isNotBlank() || filter != "All" || category != null
                        com.invatech.pockit.ui.common.design.EmptyState(
                            icon = Icons.Outlined.Search,
                            mascot = if (filtered) null else com.invatech.pockit.ui.common.mascot.MomoMood.HAPPY,
                            title = if (filtered) "No matching transactions" else "No transactions yet",
                            message = if (filtered) "Try another search or clear the filters." else "Your saved expenses and income appear here.",
                            actionLabel = if (filtered) "Clear filters" else null,
                            onAction = if (filtered) ({ query = ""; filter = "All"; category = null }) else null
                        )
                    }
                    // Never-used Transactions (no entry at all, nothing loading): offer the Momo explainer.
                    if (!state.isLoading && state.transactions.isEmpty()) item {
                        com.invatech.pockit.ui.common.explainer.FeatureExplainerLink(
                            com.invatech.pockit.ui.common.explainer.ExplainerTopic.TRACKING,
                            Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally)
                        )
                    }
                    transactionSections.forEach { section ->
                        item(key = "date_${section.dayKey}") {
                            TransactionDateHeader(section)
                        }
                        itemsIndexed(section.transactions, key = { _, tx -> tx.id }) { localIndex, tx ->
                            val absoluteIndex = section.startIndex + localIndex
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveWalletTransactionCard(
                                    transaction = tx,
                                    onEdit = { homeViewModel.clearError(); onEditTransaction(tx.id) },
                                    onDelete = { deleting = tx },
                                    onClick = { selected = tx.id },
                                    showDay = false,
                                    showDivider = localIndex < section.transactions.lastIndex,
                                    modifier = if (animations) Modifier
                                        .animateItem()
                                        .sharedBounds(
                                            rememberSharedContentState("card_${tx.id}"),
                                            this@AnimatedContent
                                        ) else Modifier,
                                    titleModifier = if (animations) Modifier.sharedElement(
                                        rememberSharedContentState("tx_${tx.id}"), this@AnimatedContent
                                    ) else Modifier,
                                    amountModifier = if (animations) Modifier.sharedElement(
                                        rememberSharedContentState("amount_${tx.id}"),
                                        this@AnimatedContent
                                    ) else Modifier
                                )
                                if (com.invatech.pockit.ui.common.ads.NativePlacementPolicy.afterRow(absoluteIndex, rows.size)) {
                                    PockitNativeAdCard(
                                        placementKey = "AllTransactionsScreen.native.$absoluteIndex",
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                } else {
                    item {
                        Surface(
                            modifier = if (animations) Modifier
                                .fillMaxWidth()
                                .sharedBounds(
                                    rememberSharedContentState("card_${detail.id}"),
                                    this@AnimatedContent
                                ) else Modifier.fillMaxWidth(),
                            shape = com.invatech.pockit.ui.theme.PockitRadius.cardShape,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                Modifier.padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Text(
                                    if (detail.type == WalletTransactionType.EXPENSE) "EXPENSE" else "INCOME",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    detail.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    modifier = if (animations) Modifier.sharedElement(
                                        rememberSharedContentState("tx_${detail.id}"),
                                        this@AnimatedContent
                                    ) else Modifier
                                )
                                Text(
                                    (if (detail.type == WalletTransactionType.EXPENSE) "− " else "+ ") + Money.format(
                                        detail.amountPaise
                                    ),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (detail.type == WalletTransactionType.EXPENSE) com.invatech.pockit.ui.theme.PockitColors.text else com.invatech.pockit.ui.theme.PockitColors.success,
                                    modifier = if (animations) Modifier.sharedElement(
                                        rememberSharedContentState("amount_${detail.id}"),
                                        this@AnimatedContent
                                    ) else Modifier
                                )
                                HorizontalDivider()
                                Text(detail.category, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    detail.createdAt?.toDate()
                                    ?.let { DateFormat.getDateTimeInstance().format(it) }
                                    ?: "Just now", style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(onClick = {
                                        homeViewModel.clearError(); onEditTransaction(detail.id)
                                    }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(
                                        containerColor = com.invatech.pockit.ui.theme.PockitColors.primary,
                                        contentColor = com.invatech.pockit.ui.theme.PockitColors.onPrimary
                                    )) { Text("Edit entry") }
                                    OutlinedButton(
                                        onClick = { deleting = detail },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) { Text("Delete") }
                                }
                            }
                        }
                    }

                }
            }
        }
    }

    deleting?.let { tx ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete transaction?") },
            text = { Text("${tx.title} · ${Money.format(tx.amountPaise)}. Your recorded balance will be recalculated.") },
            confirmButton = {
                TextButton(onClick = {
                    homeViewModel.deleteTransaction(tx.id); deleting = null; selected = null
                }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Cancel") } })
    }
}
