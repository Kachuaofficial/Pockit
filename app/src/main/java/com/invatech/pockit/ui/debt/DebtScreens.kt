package com.invatech.pockit.ui.debt

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.data.local.entity.LoanEntity
import com.invatech.pockit.data.local.entity.LoanPaymentEntity
import com.invatech.pockit.data.repository.LoanRepository
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.window.Dialog
import com.invatech.pockit.ui.common.design.EmptyState
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.LoadingState
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitChip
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
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing

// Screen-local aliases for semantic palette roles (see PockitPalette.kt).
private val Purple: Color @Composable @ReadOnlyComposable get() = PockitColors.brandText
private val DeepInk: Color @Composable @ReadOnlyComposable get() = PockitColors.text
private val Mint: Color @Composable @ReadOnlyComposable get() = PockitColors.success
private val SoftPurple: Color @Composable @ReadOnlyComposable get() = PockitColors.elevated
private val Border: Color @Composable @ReadOnlyComposable get() = PockitColors.divider
private fun money(paise: Long) = com.invatech.pockit.domain.Money.format(paise)
private fun date(millis: Long, pattern: String = "d MMM yyyy") = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))

@Composable
fun DebtDashboardScreen(
    viewModel: DebtViewModel,
    onAddLoan: () -> Unit,
    onOpenLoan: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()
    val active = state.loans.filter { it.status == "ACTIVE" }
    val drafts = state.loans.filter { it.status == "DRAFT" }
    val upcoming = active.sortedBy { viewModel.nextDue(it) }
    val next = upcoming.firstOrNull()

    Column(Modifier.fillMaxSize()) {
        if (onBack != null) PockitAppBar(title = "Loans & EMIs", subtitle = "Track every EMI, live debt-free", onBack = onBack) {
            PockitCircleButton(Icons.Outlined.CalendarMonth, "EMI calendar", onOpenCalendar, size = 44.dp)
            PockitCircleButton(Icons.Outlined.Add, "Add loan", onAddLoan, size = 44.dp)
        }
        Text(
            "Loan details and payment history are stored on this device only. They won't appear on another device or return after reinstall.",
            Modifier.fillMaxWidth().padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.xs),
            style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, top = PockitSpacing.sm, bottom = PockitSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            if (state.loading) { item { LoadingState(label = "Loading your loans") }; return@LazyColumn }
            state.message?.let { msg -> item { ErrorState(msg, onRetry = { viewModel.clearMessage() }) } }
            if (active.isEmpty() && drafts.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.AccountBalance,
                        title = "Your debt-free journey starts here",
                        message = "Add an existing loan or EMI. Already paid a few? Enter the count and skip the old entries.",
                        actionLabel = "Add your first loan",
                        onAction = onAddLoan,
                        mascot = MomoMood.HAPPY
                    )
                }
                return@LazyColumn
            }
            item { DebtHero(state.summary) }
            if (state.summary.overdueAmountPaise > 0) item {
                PockitStatusBanner(
                    icon = Icons.Outlined.WarningAmber,
                    title = "${money(state.summary.overdueAmountPaise)} needs attention",
                    message = "Record it whenever you've paid. One step at a time, no judgement.",
                    tone = PockitTone.Danger,
                    onClick = next?.let { { onOpenLoan(it.id) } }
                )
            }
            if (next != null) item { NextEmiCard(next, viewModel.nextDue(next)) { onOpenLoan(next.id) } }
            item { ProgressSummary(state.summary) }
            if (upcoming.isNotEmpty()) {
                item { SectionHeader("Upcoming payments", Modifier.padding(top = PockitSpacing.xs), actionLabel = "Calendar", onAction = onOpenCalendar) }
                item {
                    PockitListGroup {
                        upcoming.take(5).forEachIndexed { i, loan ->
                            LoanRow(loan, viewModel.nextDue(loan)) { onOpenLoan(loan.id) }
                            if (i < minOf(upcoming.size, 5) - 1) PockitListDivider()
                        }
                    }
                }
            }
            if (drafts.isNotEmpty()) {
                item { SectionHeader("Drafts", Modifier.padding(top = PockitSpacing.xs)) }
                item {
                    PockitListGroup {
                        drafts.forEachIndexed { i, loan ->
                            PockitListRow(
                                label = loan.name.ifBlank { "Untitled loan" },
                                description = "Incomplete details · tap to continue",
                                icon = Icons.Outlined.EditNote,
                                onClick = { onOpenLoan(loan.id) },
                                trailing = { PockitChip("Draft", container = PockitColors.primarySoft, content = PockitColors.onPrimarySoft) }
                            )
                            if (i < drafts.lastIndex) PockitListDivider()
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = onAddLoan,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = PockitRadius.tileShape,
                    colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
                ) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(8.dp)); Text("Add loan / EMI", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

/** Due-date chip: overdue (danger), today / within 3 days (warning), later (neutral). */
@Composable private fun DueChip(due: Long) {
    val days = Math.floorDiv(due - startOfToday(), 86_400_000L).toInt()
    when {
        days < 0 -> PockitToneChip("Overdue", PockitTone.Danger)
        days == 0 -> PockitToneChip("Due today", PockitTone.Warning)
        days <= 3 -> PockitToneChip("In $days day${if (days == 1) "" else "s"}", PockitTone.Warning)
        else -> PockitToneChip(date(due, "d MMM"), PockitTone.Neutral)
    }
}

private fun startOfToday() = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

private fun repaidFraction(loan: LoanEntity) =
    if (loan.originalAmountPaise <= 0L) 0f else (1f - loan.outstandingAmountPaise.toFloat() / loan.originalAmountPaise).coerceIn(0f, 1f)

/** Charcoal hero: outstanding total, repaid ring, monthly EMI, loans and debt-free date. */
@Composable private fun DebtHero(summary: com.invatech.pockit.data.repository.LoanSummary) {
    PockitHeroCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.lg)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                Text("Total outstanding", style = MaterialTheme.typography.titleSmall, color = PockitColors.onHeroMuted)
                Text(money(summary.totalOutstandingPaise), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = PockitColors.onHero, maxLines = 1)
                Text("${money(summary.principalRepaidPaise)} principal repaid", style = MaterialTheme.typography.bodyMedium, color = PockitColors.onHeroMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PockitProgressRing(summary.repaidFraction, size = 84.dp, stroke = 9.dp, color = PockitColors.primary, track = PockitColors.onHeroMuted.copy(alpha = .25f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${(summary.repaidFraction * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.onHero)
                    Text("repaid", style = MaterialTheme.typography.labelSmall, color = PockitColors.onHeroMuted)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = PockitSpacing.xs), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitHeroStat("Monthly EMI", money(summary.monthlyEmiPaise), Modifier.weight(1f))
            PockitHeroStat("Active loans", "${summary.activeLoans}", Modifier.weight(1f))
            PockitHeroStat("Debt-free by", summary.debtFreeDateMillis?.let { date(it, "MMM yyyy") } ?: "—", Modifier.weight(1f))
        }
    }
}

/** Highlight for the next EMI with its due chip and a pay action. */
@Composable private fun NextEmiCard(loan: LoanEntity, due: Long, onOpen: () -> Unit) {
    PockitSurfaceCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitIconTile(categoryIcon(loan.category), size = 44.dp, container = PockitColors.primarySoft, tint = PockitColors.onPrimarySoft)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("NEXT EMI", style = MaterialTheme.typography.labelMedium, letterSpacing = .6.sp, color = PockitColors.textMuted)
                Text(loan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = PockitColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DueChip(due)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(money(loan.monthlyEmiPaise), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = PockitColors.text)
                Text("Due ${date(due, "EEE, d MMM")} · ${loan.lenderName}", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = onOpen,
                modifier = Modifier.heightIn(min = 44.dp),
                shape = PockitRadius.pillShape,
                colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
            ) { Text("Pay EMI", fontWeight = FontWeight.SemiBold) }
        }
        PockitProgressBar(repaidFraction(loan), color = PockitColors.success)
        Text("${loan.emisPaid} of ${loan.tenureMonths} EMIs paid", style = MaterialTheme.typography.labelMedium, color = PockitColors.textMuted)
    }
}

/** Principal / interest / overdue breakdown rows. */
@Composable private fun ProgressSummary(summary: com.invatech.pockit.data.repository.LoanSummary) {
    PockitListGroup {
        PockitListRow("Principal repaid", icon = Icons.Outlined.CheckCircle, trailing = { SummaryValue(money(summary.principalRepaidPaise), PockitColors.success) })
        PockitListDivider()
        PockitListRow("Interest remaining", icon = Icons.Outlined.Percent, trailing = { SummaryValue(money(summary.interestRemainingPaise)) })
        if (summary.overdueAmountPaise > 0) {
            PockitListDivider()
            PockitListRow("Overdue amount", icon = Icons.Outlined.WarningAmber, trailing = { SummaryValue(money(summary.overdueAmountPaise), PockitColors.danger) })
        }
    }
}

@Composable private fun SummaryValue(text: String, color: Color = PockitColors.text) =
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color, maxLines = 1)

@Composable private fun SummaryLine(label: String, value: String) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
    Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PockitColors.text)
}

/** Loan row inside a list group: icon, name, lender, mini repayment bar, EMI and due chip. */
@Composable private fun LoanRow(loan: LoanEntity, due: Long, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(PockitRadius.tileShape).clickable(onClick = onClick).padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
    ) {
        PockitIconTile(categoryIcon(loan.category), size = 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(loan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = PockitColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(loan.lenderName, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PockitProgressBar(repaidFraction(loan), color = PockitColors.success, height = 4.dp)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(money(loan.monthlyEmiPaise), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PockitColors.text)
            DueChip(due)
        }
    }
}

private fun categoryIcon(category: String) = when (category) {
    "Mobile EMI" -> Icons.Outlined.PhoneAndroid; "Vehicle loan" -> Icons.Outlined.DirectionsCar
    "Home loan" -> Icons.Outlined.Home; "Education loan" -> Icons.Outlined.School
    "Credit card EMI" -> Icons.Outlined.CreditCard; "Electronics EMI" -> Icons.Outlined.Laptop
    else -> Icons.Outlined.AccountBalance
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddLoanScreen(viewModel: DebtViewModel, onBack: () -> Unit, editLoan: LoanEntity? = null) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(editLoan?.name.orEmpty()) }; var lender by remember { mutableStateOf(editLoan?.lenderName.orEmpty()) }
    var category by remember { mutableStateOf(editLoan?.category ?: "Personal loan") }; var original by remember { mutableStateOf(editLoan?.originalAmountPaise?.div(100)?.toString().orEmpty()) }
    var outstanding by remember { mutableStateOf(editLoan?.outstandingAmountPaise?.div(100)?.toString().orEmpty()) }; var rate by remember { mutableStateOf(editLoan?.annualInterestRate?.toString().orEmpty()) }
    var fees by remember { mutableStateOf(editLoan?.processingFeesPaise?.div(100)?.toString().orEmpty()) }
    var tenure by remember { mutableStateOf(editLoan?.tenureMonths?.toString().orEmpty()) }; var paid by remember { mutableStateOf(editLoan?.emisPaid?.toString() ?: "0") }
    var dueDay by remember { mutableStateOf(editLoan?.dueDayOfMonth?.toString() ?: "5") }; var interestType by remember { mutableStateOf(editLoan?.interestType ?: "REDUCING") }
    var autoDebit by remember { mutableStateOf(editLoan?.autoDebitEnabled ?: false) }; var notes by remember { mutableStateOf(editLoan?.notes.orEmpty()) }; var agreement by remember { mutableStateOf(editLoan?.agreementUri.orEmpty()) }
    var startDateMillis by remember { mutableLongStateOf(editLoan?.startDateMillis ?: System.currentTimeMillis()) }
    var firstEmiDateMillis by remember { mutableLongStateOf(editLoan?.firstEmiDateMillis ?: System.currentTimeMillis()) }
    var datePickerTarget by remember { mutableStateOf<String?>(null) }
    var outstandingTouched by remember { mutableStateOf(editLoan != null) }
    var reminders by remember { mutableStateOf(editLoan?.reminderDaysCsv ?: "7,3,1,0") }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            agreement = it.toString()
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    val categories = listOf("Personal loan", "Education loan", "Mobile EMI", "Electronics EMI", "Credit card EMI", "Buy Now Pay Later", "Vehicle loan", "Home loan", "Informal loan", "Other")
    val now = System.currentTimeMillis()
    val calculatedEmiPaise = remember(original, rate, tenure, interestType) {
        LoanRepository.calculateMonthlyEmi(
            principalPaise = (original.toLongOrNull() ?: 0L) * 100,
            annualRate = rate.toDoubleOrNull() ?: 0.0,
            months = tenure.toIntOrNull() ?: 0,
            interestType = interestType
        )
    }

    datePickerTarget?.let { target ->
        val initialDate = if (target == "start") startDateMillis else firstEmiDateMillis
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialDate)
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { selected ->
                        if (target == "start") startDateMillis = selected
                        else {
                            firstEmiDateMillis = selected
                            dueDay = Calendar.getInstance().apply { timeInMillis = selected }.get(Calendar.DAY_OF_MONTH).toString()
                        }
                    }
                    datePickerTarget = null
                }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Select", color = PockitColors.brandText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { datePickerTarget = null }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Cancel") } }
        ) { DatePicker(state = pickerState, title = { Text(if (target == "start") "Select loan start date" else "Select first EMI date", Modifier.padding(24.dp)) }) }
    }

    Scaffold(containerColor = Color.Transparent, topBar = { PockitAppBar(title = if (editLoan == null) "Add loan / EMI" else "Edit loan", onBack = onBack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { AddLoanHeader(editLoan != null) }
            item { FormSection("Loan identity") }
            item { DebtField(name, { name = it }, "Loan name", Icons.Outlined.Edit) }
            item { DebtField(lender, { lender = it }, "Lender name", Icons.Outlined.AccountBalance) }
            item { Text("Loan category", fontWeight = FontWeight.SemiBold); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { categories.forEach { PockitFilterPill(it, category == it, { category = it }) } } }
            item { FormSection("Amounts") }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DebtField(original, { value -> val previous = original; original = value; if (!outstandingTouched || outstanding == previous) outstanding = value }, "Total loan amount", Icons.Outlined.CurrencyRupee, Modifier.weight(1f), true); DebtField(outstanding, { outstanding = it; outstandingTouched = true }, "Current outstanding", Icons.Outlined.Savings, Modifier.weight(1f), true) } }
            item { DebtField(fees, { fees = it }, "Processing fees (not included in EMI)", Icons.Outlined.Receipt, number = true) }
            item { FormSection("Repayment terms") }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DebtField(rate, { rate = it }, "Annual interest %", Icons.Outlined.Percent, Modifier.weight(1f), true); DebtField(tenure, { tenure = it }, "Total number of EMIs", Icons.Outlined.Timelapse, Modifier.weight(1f), true) } }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DebtField(dueDay, { dueDay = it }, "Monthly due day", Icons.Outlined.Event, Modifier.weight(1f), true); DebtField(paid, { paid = it }, "EMIs already paid", Icons.Outlined.CheckCircle, Modifier.weight(1f), true) } }
            item { Text("Interest type", fontWeight = FontWeight.SemiBold); Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { listOf("REDUCING", "FLAT", "INTEREST_FREE").forEach { PockitFilterPill(it.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), interestType == it, { interestType = it }) } } }
            item { CalculatedEmiCard(calculatedEmiPaise, original.isNotBlank() && tenure.isNotBlank()) }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DateSelectionField("Loan start date", startDateMillis, Icons.Outlined.DateRange, Modifier.weight(1f)) { datePickerTarget = "start" }; DateSelectionField("First EMI date", firstEmiDateMillis, Icons.Outlined.EventAvailable, Modifier.weight(1f)) { datePickerTarget = "first" } } }
            item { DebtField(reminders, { reminders = it }, "Reminder days before due (e.g. 7,3,1,0)", Icons.Outlined.NotificationsActive) }
            item { Surface(shape = RoundedCornerShape(18.dp), color = PockitColors.surface) { Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Sync, null, tint = Purple); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("Auto-debit enabled", fontWeight = FontWeight.SemiBold); Text("Used for reminders only; Pockit never debits funds.", fontSize = 11.sp, color = PockitColors.textMuted) }; Switch(autoDebit, { autoDebit = it }, colors = SwitchDefaults.colors(checkedTrackColor = PockitColors.primary, checkedThumbColor = PockitColors.onPrimary)) } } }
            item { FormSection("Documents & notes") }
            item { OutlinedButton(onClick = { documentPicker.launch(arrayOf("application/pdf", "image/*")) }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), colors = com.invatech.pockit.ui.theme.pockitOutlinedButtonColors()) { Icon(Icons.Outlined.AttachFile, null); Spacer(Modifier.width(8.dp)); Text(if (agreement.isBlank()) "Attach loan agreement" else "Agreement attached ✓") } }
            item { DebtField(notes, { notes = it }, "Additional notes", Icons.AutoMirrored.Outlined.Notes) }
            error?.let { item { Text(it, color = PockitColors.danger) } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        val draftOriginalRupees = (original.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                        val draftOriginal = draftOriginalRupees * 100
                        val draftOutstanding = (outstanding.toLongOrNull() ?: 0L).coerceIn(0L, draftOriginalRupees) * 100
                        val draftTenure = (tenure.toIntOrNull() ?: 0).coerceAtLeast(0)
                        val draftPaid = (paid.toIntOrNull() ?: 0).coerceIn(0, draftTenure.coerceAtLeast(0))
                        val draftDueDay = (dueDay.toIntOrNull() ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)).coerceIn(1, 31)
                        val draftReminders = reminders.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 0..30 }.distinct().ifEmpty { listOf(7, 3, 1, 0) }
                        viewModel.saveLoan(
                            LoanEntity(
                                editLoan?.id ?: UUID.randomUUID().toString(),
                                name.trim().ifBlank { "Untitled loan" },
                                lender.trim().ifBlank { "Lender not added" },
                                category,
                                draftOriginal,
                                draftOutstanding,
                                rate.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                (fees.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 100,
                                calculatedEmiPaise.coerceAtLeast(0L),
                                startDateMillis,
                                draftTenure,
                                firstEmiDateMillis,
                                draftDueDay,
                                draftPaid,
                                interestType,
                                autoDebit,
                                agreement.trim(),
                                notes.trim(),
                                draftReminders.joinToString(","),
                                "DRAFT",
                                editLoan?.createdAtMillis ?: now
                            ),
                            onBack
                        )
                    }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, PockitColors.brandText), colors = com.invatech.pockit.ui.theme.pockitOutlinedButtonColors()) {
                        Icon(Icons.Outlined.BookmarkAdd, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save as draft", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = {
                    val originalPaise = original.toLongOrNull()?.times(100); val outstandingPaise = outstanding.toLongOrNull()?.times(100); val emiPaise = calculatedEmiPaise.takeIf { it > 0 }
                    val months = tenure.toIntOrNull(); val day = dueDay.toIntOrNull(); val alreadyPaid = paid.toIntOrNull() ?: 0
                    val validReminders = reminders.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 0..30 }.distinct()
                    if (name.isBlank() || lender.isBlank() || originalPaise == null || originalPaise <= 0 || outstandingPaise == null || outstandingPaise < 0 || outstandingPaise > originalPaise || emiPaise == null || months == null || months <= 0 || day !in 1..31 || alreadyPaid !in 0..months || firstEmiDateMillis < startDateMillis || validReminders.isEmpty()) {
                        error = "Check the required fields. First EMI must be on/after the start date, and outstanding cannot exceed the total amount."
                    } else viewModel.saveLoan(LoanEntity(editLoan?.id ?: UUID.randomUUID().toString(), name.trim(), lender.trim(), category, originalPaise, outstandingPaise, rate.toDoubleOrNull() ?: 0.0, (fees.toLongOrNull() ?: 0) * 100, emiPaise, startDateMillis, months, firstEmiDateMillis, day!!, alreadyPaid, interestType, autoDebit, agreement.trim(), notes.trim(), validReminders.joinToString(","), if (editLoan?.status == "CLOSED") "CLOSED" else "ACTIVE", editLoan?.createdAtMillis ?: now), onBack)
                    }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)) { Text(if (editLoan?.status == "DRAFT") "Complete & activate loan" else "Save loan", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable private fun AddLoanHeader(editing: Boolean) {
    Surface(shape = PockitRadius.cardShape, color = SoftPurple) {
        Row(Modifier.fillMaxWidth().height(154.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (editing) "Let’s keep it accurate" else "Let’s map this EMI", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DeepInk)
                Text(if (editing) "Update the details and Pockit will recalculate your journey." else "Existing loan? Add the paid EMI count and skip the old entries.", fontSize = 12.sp, color = PockitColors.textMuted, lineHeight = 17.sp)
            }
            Icon(Icons.Outlined.AccountBalanceWallet, null, Modifier.size(48.dp), tint = PockitColors.brandText)
        }
    }
}

@Composable private fun FormSection(title: String) { Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = DeepInk, modifier = Modifier.padding(top = 8.dp)) }

@Composable private fun CalculatedEmiCard(emiPaise: Long, inputsReady: Boolean) {
    Surface(shape = RoundedCornerShape(20.dp), color = PockitColors.secondarySoft) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = PockitColors.surface) { Icon(Icons.Outlined.AutoAwesome, null, Modifier.padding(10.dp).size(24.dp), tint = PockitColors.brandText) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Auto-calculated monthly EMI", fontSize = 12.sp, color = PockitColors.textMuted)
                Text(if (emiPaise > 0) money(emiPaise) else "Enter amount and total EMIs", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepInk)
                if (inputsReady) Text("Updates automatically with interest rate and interest type.", fontSize = 10.sp, color = PockitColors.textSubtle)
            }
        }
    }
}

@Composable private fun DateSelectionField(
    label: String,
    selectedMillis: Long,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = PockitColors.surface,
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Purple, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 10.sp, color = PockitColors.textMuted, maxLines = 1)
                Text(date(selectedMillis, "dd MMM yyyy"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = DeepInk, maxLines = 1)
            }
            Icon(Icons.Outlined.ArrowDropDown, null, tint = PockitColors.textSubtle, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable private fun DebtField(value: String, onValue: (String) -> Unit, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier.fillMaxWidth(), number: Boolean = false) {
    OutlinedTextField(value, onValue, modifier, label = { Text(label) }, leadingIcon = { Icon(icon, null, tint = Purple) }, shape = RoundedCornerShape(16.dp), singleLine = label != "Additional notes", keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text), colors = com.invatech.pockit.ui.theme.pockitTextFieldColors())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(viewModel: DebtViewModel, loanId: String, onBack: () -> Unit, onEdit: (LoanEntity) -> Unit) {
    val loan by viewModel.loan(loanId).collectAsState(initial = null)
    val payments by viewModel.payments(loanId).collectAsState()
    var record by remember { mutableStateOf(false) }; var tab by remember { mutableIntStateOf(0) }; var showSuccess by remember { mutableStateOf(false) }
    val item = loan
    if (item == null) { LoadingState(Modifier.fillMaxSize(), label = "Loading loan"); return }
    if (record) RecordPaymentSheet(item, viewModel, onDismiss = { record = false }, onSaved = { record = false; showSuccess = true })
    if (showSuccess) PaymentSuccessDialog(item, onDismiss = { showSuccess = false })
    Scaffold(containerColor = Color.Transparent, topBar = { PockitAppBar(title = "Loan details", subtitle = item.lenderName, onBack = onBack) { PockitCircleButton(Icons.Outlined.Edit, "Edit loan", { onEdit(item) }, size = 44.dp) } }, bottomBar = {
        if (item.status == "DRAFT") {
            Surface(color = PockitColors.surface) {
                Button(onClick = { onEdit(item) }, modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp).height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)) {
                    Icon(Icons.Outlined.Edit, null); Spacer(Modifier.width(8.dp)); Text("Continue adding details", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().background(PockitColors.surface).navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedButton({ record = true }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp), colors = com.invatech.pockit.ui.theme.pockitOutlinedButtonColors()) { Text("Record payment") }; Button({ record = true }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)) { Text("Pay EMI ${money(item.monthlyEmiPaise)}") } }
        }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { LoanIdentity(item) }
            item { LoanStats(item, viewModel.nextDue(item)) }
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Overview", "Payments", "Schedule").forEachIndexed { i, text -> PockitFilterPill(text, tab == i, { tab = i }, Modifier.weight(1f)) } } }
            when (tab) {
                0 -> { item { InterestBreakdown(item, payments, viewModel.remainingInterest(item)) }; item { UpcomingInstallments(item, viewModel.nextDue(item)) } }
                1 -> if (payments.isEmpty()) item { EmptyHistory() } else items(payments, key = { it.id }) { PaymentRow(it) }
                else -> items((item.emisPaid until item.tenureMonths).take(24).toList()) { installment -> ScheduleRow(item, installment) }
            }
        }
    }
}

@Composable private fun LoanIdentity(loan: LoanEntity) {
    PockitHeroCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitIconTile(categoryIcon(loan.category), size = 52.dp, container = PockitColors.onHeroMuted.copy(alpha = .18f), tint = PockitColors.onHero)
            Column(Modifier.weight(1f)) {
                Text(loan.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PockitColors.onHero, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${loan.category} · ${loan.lenderName}", style = MaterialTheme.typography.bodySmall, color = PockitColors.onHeroMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            when (loan.status) {
                "ACTIVE" -> PockitToneChip("Active", PockitTone.Success)
                "DRAFT" -> PockitChip("Draft", container = PockitColors.primarySoft, content = PockitColors.onPrimarySoft)
                else -> PockitToneChip("Closed", PockitTone.Neutral)
            }
        }
        val progress = repaidFraction(loan)
        Text(money(loan.outstandingAmountPaise), fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, color = PockitColors.onHero, maxLines = 1)
        Text("outstanding of ${money(loan.originalAmountPaise)}", style = MaterialTheme.typography.bodyMedium, color = PockitColors.onHeroMuted)
        PockitProgressBar(progress, color = PockitColors.primary, track = PockitColors.onHeroMuted.copy(alpha = .25f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitHeroStat("Monthly EMI", money(loan.monthlyEmiPaise), Modifier.weight(1f))
            PockitHeroStat("EMIs paid", "${loan.emisPaid} / ${loan.tenureMonths}", Modifier.weight(1f))
            PockitHeroStat("Repaid", "${(progress * 100).roundToInt()}%", Modifier.weight(1f))
        }
    }
}
@Composable private fun LoanStats(loan: LoanEntity, nextDue: Long) { Surface(shape = PockitRadius.cardShape, color = PockitColors.surface) { Column { Row { Stat("Original amount", money(loan.originalAmountPaise), Modifier.weight(1f)); Stat("Principal repaid", money(loan.originalAmountPaise - loan.outstandingAmountPaise), Modifier.weight(1f)); Stat("Outstanding", money(loan.outstandingAmountPaise), Modifier.weight(1f)) }; HorizontalDivider(color = Border); Row { Stat("Monthly EMI", money(loan.monthlyEmiPaise), Modifier.weight(1f)); Stat("EMIs completed", "${loan.emisPaid} / ${loan.tenureMonths}", Modifier.weight(1f)); Stat("Next due", date(nextDue, "d MMM"), Modifier.weight(1f)) } } } }
@Composable private fun Stat(label: String, value: String, modifier: Modifier) { Column(modifier.padding(12.dp)) { Text(label, fontSize = 11.sp, color = PockitColors.textMuted); Spacer(Modifier.height(5.dp)); Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DeepInk) } }
@Composable private fun RepaymentProgress(loan: LoanEntity) { val progress = if (loan.originalAmountPaise == 0L) 0f else (1f - loan.outstandingAmountPaise.toFloat() / loan.originalAmountPaise).coerceIn(0f, 1f); Surface(shape = PockitRadius.cardShape, color = PockitColors.surface) { Column(Modifier.padding(17.dp)) { Row { Text("Repayment progress", Modifier.weight(1f), fontWeight = FontWeight.Bold); Text("${(progress * 100).roundToInt()}% completed") }; Spacer(Modifier.height(10.dp)); PockitProgressBar(progress, color = Mint, height = 10.dp); Spacer(Modifier.height(7.dp)); Row { Text("${money(loan.originalAmountPaise - loan.outstandingAmountPaise)} repaid", Modifier.weight(1f), fontSize = 12.sp); Text("${money(loan.outstandingAmountPaise)} remaining", fontSize = 12.sp) } } } }
@Composable private fun InterestBreakdown(loan: LoanEntity, payments: List<LoanPaymentEntity>, remaining: Long) { Surface(shape = PockitRadius.cardShape, color = PockitColors.surface) { Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { Text("Interest breakdown", fontWeight = FontWeight.Bold, fontSize = 18.sp); SummaryLine("Interest paid", money(payments.sumOf { it.interestPaise })); SummaryLine("Interest remaining", money(remaining)); SummaryLine("Rate & type", "${loan.annualInterestRate}% • ${loan.interestType.replace('_', ' ').lowercase()}") } } }
@Composable private fun UpcomingInstallments(loan: LoanEntity, firstDue: Long) { Surface(shape = PockitRadius.cardShape, color = PockitColors.surface) { Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Upcoming installments", fontWeight = FontWeight.Bold, fontSize = 18.sp); repeat(3) { i -> val c = Calendar.getInstance().apply { timeInMillis = firstDue; add(Calendar.MONTH, i) }; SummaryLine(date(c.timeInMillis), money(loan.monthlyEmiPaise)); if (i < 2) HorizontalDivider(color = Border) } } } }
@Composable private fun EmptyHistory() { Surface(shape = PockitRadius.cardShape, color = SoftPurple) { Text("No payments recorded yet.", Modifier.fillMaxWidth().padding(28.dp), color = PockitColors.textMuted) } }
@Composable private fun PaymentRow(p: LoanPaymentEntity) { Surface(shape = RoundedCornerShape(18.dp), color = PockitColors.surface) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.CheckCircle, null, tint = Mint); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(p.paymentType.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), fontWeight = FontWeight.Bold); Text(date(p.paidAtMillis), fontSize = 12.sp, color = PockitColors.textMuted) }; Column(horizontalAlignment = Alignment.End) { Text(money(p.amountPaise), fontWeight = FontWeight.Bold); Text("Principal ${money(p.principalPaise)}", fontSize = 10.sp, color = PockitColors.textMuted) } } } }
@Composable private fun ScheduleRow(loan: LoanEntity, installment: Int) { val c = Calendar.getInstance().apply { timeInMillis = loan.firstEmiDateMillis; add(Calendar.MONTH, installment) }; Surface(shape = RoundedCornerShape(16.dp), color = PockitColors.surface) { Row(Modifier.padding(14.dp)) { Text("EMI ${installment + 1}", Modifier.weight(1f), fontWeight = FontWeight.Bold); Text(date(c.timeInMillis), Modifier.weight(1f), color = PockitColors.textMuted); Text(money(loan.monthlyEmiPaise), fontWeight = FontWeight.Bold) } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun RecordPaymentSheet(loan: LoanEntity, viewModel: DebtViewModel, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var amount by remember { mutableStateOf((loan.monthlyEmiPaise / 100).toString()) }; var type by remember { mutableStateOf("FULL") }; var notes by remember { mutableStateOf("") }; var addExpense by remember { mutableStateOf(true) }; var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PockitColors.surface) { Column(Modifier.fillMaxWidth().padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("Record payment", fontSize = 24.sp, fontWeight = FontWeight.Bold); DebtField(amount, { amount = it }, "Amount", Icons.Outlined.CurrencyRupee, number = true); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("FULL", "PARTIAL", "ADVANCE", "EXTRA_PRINCIPAL", "LATE", "FORECLOSURE").forEach { PockitFilterPill(it.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), type == it, { type = it }) } }; DebtField(notes, { notes = it }, "Notes (optional)", Icons.AutoMirrored.Outlined.Notes); Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(addExpense, { addExpense = it }, colors = CheckboxDefaults.colors(checkedColor = PockitColors.primary, checkmarkColor = PockitColors.onPrimary)); Column { Text("Also add to expense tracker", fontWeight = FontWeight.SemiBold); Text("Creates a linked ‘Loan repayment’ expense and prevents duplicates.", fontSize = 11.sp, color = PockitColors.textMuted) } }; error?.let { Text(it, color = PockitColors.danger) }; Button(onClick = { val paise = com.invatech.pockit.domain.Money.parse(amount); if (paise == null) error = "Enter a valid amount (up to two decimal places)." else viewModel.recordPayment(loan, paise, type, notes, addExpense, onSaved) }, Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary), shape = RoundedCornerShape(17.dp)) { Text("Save payment", fontWeight = FontWeight.Bold) } } }
}

@Composable private fun PaymentSuccessDialog(loan: LoanEntity, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = PockitRadius.heroShape, color = PockitColors.surface, shadowElevation = 12.dp) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                com.invatech.pockit.ui.common.mascot.Momo(Modifier.size(120.dp), mood = com.invatech.pockit.ui.common.mascot.MomoMood.EXCITED, celebrateKey = loan.id)
                Text("EMI recorded! 🎉", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = DeepInk)
                Text("Great work—${loan.name} is one step closer to being debt-free.", color = PockitColors.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)) { Text("Keep going", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun EmiCalendarScreen(viewModel: DebtViewModel, onBack: () -> Unit, onOpenLoan: (String) -> Unit) {
    val state by viewModel.uiState.collectAsState(); var monthOffset by remember { mutableIntStateOf(0) }; var yearly by remember { mutableStateOf(false) }
    val month = Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset) }
    val dueLoans = state.loans.filter { it.status == "ACTIVE" }.map { it to dueInMonth(it, month) }.filter { yearly || Calendar.getInstance().apply { timeInMillis = it.second }.get(Calendar.MONTH) == month.get(Calendar.MONTH) }
    Scaffold(containerColor = Color.Transparent, topBar = { PockitAppBar(title = "EMI calendar", subtitle = "Every due date at a glance", onBack = onBack) }) { padding -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { item { Row(verticalAlignment = Alignment.CenterVertically) { PockitCircleButton(Icons.Outlined.ChevronLeft, "Previous", { monthOffset-- }, size = 40.dp); Text(if (yearly) month.get(Calendar.YEAR).toString() else date(month.timeInMillis, "MMMM yyyy"), Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.Bold); PockitCircleButton(Icons.Outlined.ChevronRight, "Next", { monthOffset++ }, size = 40.dp) }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PockitFilterPill("Monthly", !yearly, { yearly = false }); PockitFilterPill("Yearly", yearly, { yearly = true }) } }; item { CalendarLegend() }; if (dueLoans.isEmpty()) item { EmptyHistory() } else items(dueLoans.sortedBy { it.second }) { (loan, due) -> LoanRow(loan, due) { onOpenLoan(loan.id) } } } }
}
private fun dueInMonth(loan: LoanEntity, month: Calendar): Long = (month.clone() as Calendar).apply {
    set(Calendar.DAY_OF_MONTH, loan.dueDayOfMonth.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
    set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis.coerceAtLeast(loan.firstEmiDateMillis)
@Composable private fun CalendarLegend() { Surface(shape = RoundedCornerShape(18.dp), color = PockitColors.surface) { Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceAround) { LegendDot(Mint, "Paid"); LegendDot(PockitColors.warning, "Upcoming"); LegendDot(PockitColors.danger, "Overdue"); LegendDot(Purple, "Partial") } } }
@Composable private fun LegendDot(color: Color, label: String) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).background(color, CircleShape)); Spacer(Modifier.width(5.dp)); Text(label, fontSize = 11.sp) } }
