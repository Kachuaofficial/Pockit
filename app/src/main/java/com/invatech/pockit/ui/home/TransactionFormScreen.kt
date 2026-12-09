package com.invatech.pockit.ui.home

/*
 * Full-page Add Expense / Add Income / Edit entry flow for the personal wallet.
 * Collects amount, description, category, date and (for new expenses) an optional hand-off to a
 * group split. Validation and parsing stay here; saving is delegated to HomeViewModel unchanged.
 */

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.invatech.pockit.data.ml.ReceiptScannerManager
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.EmptyState
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.loading.ExpressiveLoadingIndicator
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.home.model.Category
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.space.components.AmountCard
import com.invatech.pockit.ui.space.components.PockitPrimaryButton
import com.invatech.pockit.ui.space.components.SoftTextField
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitIconSize
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Lightweight group reference for the "split with a group" hand-off. */
data class SplitGroupOption(val id: String, val name: String, val emoji: String)

/**
 * Add or edit a wallet entry on its own page. When [editTransactionId] is set the matching entry
 * is loaded from [homeViewModel]; otherwise a new entry of [initialType] is created. The screen
 * pops itself after the ViewModel reports a successful save.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormScreen(
    homeViewModel: HomeViewModel,
    initialType: WalletTransactionType,
    onBack: () -> Unit,
    editTransactionId: String? = null,
    groups: List<SplitGroupOption> = emptyList(),
    onSplitWithGroup: (String) -> Unit = {}
) {
    val state by homeViewModel.uiState.collectAsState()
    val motion by MotionSettings.enabled.collectAsState()
    val isEditing = editTransactionId != null
    val editing = remember(editTransactionId, state.transactions) {
        editTransactionId?.let { id -> state.transactions.firstOrNull { it.id == id } }
    }

    if (isEditing && editing == null) {
        Column(Modifier.fillMaxSize()) {
            PockitAppBar(title = "Edit entry", onBack = onBack)
            Box(Modifier.padding(PockitSpacing.screen)) {
                EmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = if (state.isLoading) "Loading entry…" else "Entry not found",
                    message = if (state.isLoading) "Hang on while your wallet syncs." else "This entry may have been deleted on another device.",
                    actionLabel = if (state.isLoading) null else "Go back",
                    onAction = if (state.isLoading) null else onBack
                )
            }
        }
        return
    }

    var selectedType by rememberSaveable { mutableStateOf(editing?.type ?: initialType) }
    var title by rememberSaveable { mutableStateOf(editing?.title.orEmpty()) }
    var amountText by rememberSaveable {
        mutableStateOf(editing?.amountPaise?.takeIf { it > 0 }?.let(Money::decimal).orEmpty())
    }
    var categoryName by rememberSaveable {
        mutableStateOf(
            editing?.category?.let { saved -> Category.entries.firstOrNull { it.name.equals(saved, true) }?.name }
                ?: if (initialType == WalletTransactionType.INCOME) Category.Salary.name else Category.Food.name
        )
    }
    val selectedCategory = Category.entries.firstOrNull { it.name == categoryName } ?: Category.Other
    // Fixed once per form so a retried save keeps the same idempotency fingerprint.
    var dateMillis by rememberSaveable {
        mutableStateOf(editing?.createdAt?.toDate()?.time ?: System.currentTimeMillis())
    }
    // Money account: "" means not chosen yet (filled with the default once accounts load).
    val accountsVm: com.invatech.pockit.ui.accounts.MoneyAccountsViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val accountsState by accountsVm.state.collectAsState()
    val amountsHidden by com.invatech.pockit.data.accounts.AmountPrivacy.hidden.collectAsState()
    var accountChoice by rememberSaveable { mutableStateOf<String?>(if (isEditing) editing?.accountId else "") }
    LaunchedEffect(accountsState.snapshot) {
        if (accountChoice == "" && accountsState.snapshot != null) accountChoice = com.invatech.pockit.ui.accounts.defaultAccountId(
            accountsState.spending, com.invatech.pockit.data.repository.MoneyAccountRepository.lastUsed(selectedType)
        )
    }
    val selectedAccountId = accountChoice?.takeIf { it.isNotEmpty() }
    var showDatePicker by remember { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isScanning by remember { mutableStateOf(false) }
    val rewardVersion by com.invatech.pockit.data.ads.RewardedFeatureAccess.updates.collectAsState()
    val proState by com.invatech.pockit.data.billing.ProSubscriptionManager.state.collectAsState()
    val receiptExpiry = com.invatech.pockit.data.ads.RewardedFeatureAccess.expiresAt(com.invatech.pockit.data.ads.RewardedFeature.RECEIPT_SCAN)
    LaunchedEffect(receiptExpiry) {
        val wait = receiptExpiry - System.currentTimeMillis()
        if (wait > 0) kotlinx.coroutines.delay(wait)
        com.invatech.pockit.data.ads.RewardedFeatureAccess.refresh()
    }
    val receiptUnlocked = remember(rewardVersion, proState.isPro, receiptExpiry) {
        com.invatech.pockit.data.ads.RewardedFeatureAccess.isUnlocked(com.invatech.pockit.data.ads.RewardedFeature.RECEIPT_SCAN)
    }
    var showScanUnlock by remember { mutableStateOf(false) }
    val receiptLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && com.invatech.pockit.data.ads.RewardedFeatureAccess.isUnlocked(com.invatech.pockit.data.ads.RewardedFeature.RECEIPT_SCAN)) {
            scope.launch {
                isScanning = true
                com.invatech.pockit.data.coach.CoachStore.markExplored(context, listOf(com.invatech.pockit.domain.coach.AppFeature.RECEIPT_SCAN.id))
                val result = ReceiptScannerManager.scanReceipt(context, uri).getOrNull()
                isScanning = false
                result?.amount?.let { amt ->
                    amountText = if (amt % 1.0 == 0.0) amt.toLong().toString() else String.format(Locale.ROOT, "%.2f", amt)
                }
                result?.merchantName?.let { title = it.take(40) }
                result?.category?.let { categoryName = it.name }
            }
        }
    }

    val amountPaise = Money.parse(amountText) ?: 0L
    val amountError = if (attempted && amountPaise <= 0L) "Enter an amount greater than ₹0" else null
    val titleError = if (attempted && title.isBlank()) "Add a short description" else null
    val canSave = !saving && !saved && !(state.isLoading && !saving)
    val shake = remember { Animatable(0f) }

    LaunchedEffect(homeViewModel) { homeViewModel.clearError() }
    LaunchedEffect(saving, state.isLoading) {
        if (saving && !state.isLoading) {
            saving = false
            if (state.errorMessage == null) {
                saved = true
                if (motion && !isEditing) {
                    // Momo plays over the screen underneath, so the form leaves straight away.
                    com.invatech.pockit.ui.common.mascot.SaveCelebrations.play(
                        if (selectedType == WalletTransactionType.INCOME) com.invatech.pockit.ui.common.mascot.SaveCelebrationKind.INCOME
                        else com.invatech.pockit.ui.common.mascot.SaveCelebrationKind.EXPENSE,
                        amountPaise
                    )
                } else delay(if (motion) 650 else 150)
                onBack()
            }
        }
    }

    val isExpense = selectedType == WalletTransactionType.EXPENSE
    val screenTitle = when {
        isEditing -> if (isExpense) "Edit expense" else "Edit income"
        isExpense -> "Add expense"
        else -> "Add income"
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PockitAppBar(title = screenTitle, onBack = { if (!saving) onBack() })
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PockitSpacing.screen)
                    .padding(bottom = PockitSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(PockitSpacing.section)
            ) {
                TypeSegmentedToggle(
                    selected = selectedType,
                    onSelect = { type ->
                        selectedType = type
                        if (type == WalletTransactionType.INCOME && selectedCategory != Category.Salary && selectedCategory != Category.Income) {
                            categoryName = Category.Salary.name
                        } else if (type == WalletTransactionType.EXPENSE && selectedCategory == Category.Salary) {
                            categoryName = Category.Food.name
                        }
                    }
                )

                Column(
                    Modifier.offset { IntOffset(shake.value.toInt(), 0) },
                    verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)
                ) {
                    AmountCard(
                        amountText = amountText,
                        onAmountChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("""^\d{0,9}(\.\d{0,2})?$"""))) amountText = input
                        }
                    )
                    FieldError(amountError)
                }

                // Editing an entry on an archived account keeps it listed so the choice stays visible.
                val pickable = accountsState.spending + accountsState.snapshot?.accounts.orEmpty()
                    .filter { it.archived && it.id == selectedAccountId }
                if (pickable.isNotEmpty()) {
                    com.invatech.pockit.ui.accounts.AccountChipsRow(
                        label = if (isExpense) "Paid from" else "Received in",
                        accounts = pickable,
                        selectedId = selectedAccountId,
                        hidden = amountsHidden,
                        onSelect = { accountChoice = it }
                    )
                    val chosen = pickable.firstOrNull { it.id == selectedAccountId }
                    val previous = if (editing != null && editing.accountId == chosen?.id)
                        com.invatech.pockit.domain.accounts.AccountLedger.signed(editing.type, editing.amountPaise) else 0L
                    if (isExpense && chosen != null && amountPaise > 0 && chosen.balancePaise - previous - amountPaise < 0 && !amountsHidden) Text(
                        "This takes ${chosen.name} below ₹0. You can still save it.",
                        style = MaterialTheme.typography.bodySmall, color = PockitColors.warning
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                    FieldLabel(if (isExpense) "What was it for?" else "Where did it come from?")
                    SoftTextField(
                        value = title,
                        onValueChange = { if (it.length <= 40) title = it },
                        placeholder = if (isExpense) "e.g. Groceries, Movie night" else "e.g. Salary, Freelance"
                    )
                    FieldError(titleError)
                }

                Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    FieldLabel("Category")
                    FlowRow(
                        Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                    ) {
                        categoriesFor(selectedType).forEach { cat ->
                            CategoryChip(cat, selected = cat == selectedCategory) { categoryName = cat.name }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    FieldLabel("Date")
                    FormRow(
                        icon = Icons.Outlined.CalendarMonth,
                        title = formatFormDate(dateMillis),
                        subtitle = if (isEditing) "Date can't be changed after saving" else "Tap to change",
                        enabled = !isEditing,
                        onClick = { showDatePicker = true }
                    )
                }

                if (isExpense) {
                    FormRow(
                        icon = Icons.Outlined.DocumentScanner,
                        title = if (isScanning) "Reading receipt…" else "Scan a bill or receipt",
                        subtitle = "Fills in the total, store and category",
                        trailingLoading = isScanning,
                        enabled = !isScanning,
                        onClick = { if (receiptUnlocked) receiptLauncher.launch("image/*") else showScanUnlock = true }
                    )
                }

                if (isExpense && !isEditing && groups.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                        FieldLabel("Split with a group instead")
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                        ) {
                            groups.forEach { group ->
                                Surface(
                                    onClick = { onSplitWithGroup(group.id) },
                                    shape = PockitRadius.pillShape,
                                    color = PockitColors.surface,
                                    border = BorderStroke(1.dp, PockitColors.border)
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = PockitSpacing.md, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                                    ) {
                                        Text(group.emoji.ifBlank { "👥" })
                                        Text(group.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.errorMessage != null && !saving,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    com.invatech.pockit.ui.common.design.ErrorState(state.errorMessage.orEmpty())
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .background(PockitColors.background)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md)
            ) {
                PockitPrimaryButton(
                    text = when {
                        saving -> "Saving…"
                        isEditing -> "Save changes"
                        isExpense -> "Save expense"
                        else -> "Save income"
                    },
                    enabled = canSave,
                    onClick = {
                        attempted = true
                        if (amountPaise <= 0L || title.isBlank()) {
                            if (motion) scope.launch {
                                for (dx in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(dx, tween(45))
                            }
                            return@PockitPrimaryButton
                        }
                        homeViewModel.clearError()
                        saving = true
                        val trimmed = title.trim()
                        when {
                            editing != null -> homeViewModel.updateTransaction(editing.id, trimmed, amountPaise, selectedType, selectedCategory.name, selectedAccountId)
                            isExpense -> homeViewModel.addExpense(trimmed, amountPaise, selectedCategory.name, dateMillis, selectedAccountId)
                            else -> homeViewModel.addIncome(trimmed, amountPaise, selectedCategory.name, dateMillis, selectedAccountId)
                        }
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = saved && (isEditing || !motion),
            enter = fadeIn() + scaleIn(initialScale = .85f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = PockitRadius.heroShape,
                color = PockitColors.surface,
                shadowElevation = 8.dp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Column(
                    Modifier.padding(horizontal = PockitSpacing.xxxl, vertical = PockitSpacing.xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                ) {
                    Icon(Icons.Outlined.CheckCircle, null, tint = PockitColors.success, modifier = Modifier.size(52.dp))
                    Text("Saved", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val todayEnd = remember { endOfTodayUtc() }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = localToUtcDate(dateMillis),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayEnd
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { dateMillis = utcDateToLocal(it, dateMillis) }
                    showDatePicker = false
                }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }
    if (showScanUnlock) com.invatech.pockit.ui.commerce.RewardedFeatureDialog(
        com.invatech.pockit.data.ads.RewardedFeature.RECEIPT_SCAN, { showScanUnlock = false }
    )
}

private val IncomeCategories = listOf(Category.Salary, Category.Income, Category.Other)

private fun categoriesFor(type: WalletTransactionType): List<Category> =
    if (type == WalletTransactionType.INCOME) IncomeCategories
    else Category.entries.filter { it != Category.Salary && it != Category.Income }

@Composable
private fun TypeSegmentedToggle(selected: WalletTransactionType, onSelect: (WalletTransactionType) -> Unit) {
    Surface(shape = PockitRadius.pillShape, color = PockitColors.elevated, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(PockitSpacing.xs).selectableGroup()) {
            listOf(WalletTransactionType.EXPENSE to "Expense", WalletTransactionType.INCOME to "Income").forEach { (type, label) ->
                val isSelected = type == selected
                val container by animateColorAsState(if (isSelected) PockitColors.surface else Color.Transparent, label = "type_toggle")
                Box(
                    Modifier
                        .weight(1f)
                        .height(PockitIconSize.touchTarget)
                        .background(container, PockitRadius.pillShape)
                        .selectable(isSelected, role = Role.Tab, onClick = { onSelect(type) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            !isSelected -> PockitColors.textMuted
                            type == WalletTransactionType.EXPENSE -> PockitColors.danger
                            else -> PockitColors.success
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(category: Category, selected: Boolean, onClick: () -> Unit) {
    val container by animateColorAsState(if (selected) PockitColors.primarySoft else PockitColors.surface, label = "category_chip")
    Surface(
        shape = PockitRadius.pillShape,
        color = container,
        border = BorderStroke(1.dp, if (selected) PockitColors.primary else PockitColors.border),
        modifier = Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            Box(Modifier.size(24.dp).background(category.tint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(category.icon, null, tint = PockitColors.text, modifier = Modifier.size(14.dp))
            }
            Text(
                category.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PockitColors.onPrimarySoft else PockitColors.text
            )
        }
    }
}

@Composable
private fun FormRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    trailingLoading: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        border = BorderStroke(1.dp, PockitColors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            Surface(shape = PockitRadius.tileShape, color = PockitColors.primarySoft, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    if (trailingLoading) ExpressiveLoadingIndicator(size = 20.dp, showHalo = false)
                    else Icon(icon, null, tint = PockitColors.brandText, modifier = Modifier.size(PockitIconSize.md))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            if (enabled) Icon(Icons.Outlined.ChevronRight, null, tint = PockitColors.textSubtle)
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = PockitColors.textMuted)
}

@Composable
private fun FieldError(message: String?) {
    AnimatedContent(
        targetState = message,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "field_error"
    ) { text ->
        if (text != null) Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = PockitColors.danger,
            modifier = Modifier.padding(start = PockitSpacing.xs).semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "Error: $text"
            }
        )
    }
}

private fun formatFormDate(millis: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    fun Calendar.sameDay(other: Calendar) = get(Calendar.YEAR) == other.get(Calendar.YEAR) && get(Calendar.DAY_OF_YEAR) == other.get(Calendar.DAY_OF_YEAR)
    val label = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(millis))
    return when {
        day.sameDay(today) -> "Today · $label"
        day.sameDay(yesterday) -> "Yesterday · $label"
        else -> label
    }
}

/** DatePicker works in UTC midnight; convert a local instant to that day's UTC midnight. */
private fun localToUtcDate(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/** Picks the chosen calendar day, keeping the previous local time of day (now for today). */
private fun utcDateToLocal(utcMidnight: Long, previousLocal: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMidnight }
    val previous = Calendar.getInstance().apply { timeInMillis = previousLocal }
    val result = Calendar.getInstance().apply {
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH),
            previous.get(Calendar.HOUR_OF_DAY), previous.get(Calendar.MINUTE), previous.get(Calendar.SECOND))
    }
    return minOf(result.timeInMillis, System.currentTimeMillis())
}

private fun endOfTodayUtc(): Long = localToUtcDate(System.currentTimeMillis()) + 86_399_999L
