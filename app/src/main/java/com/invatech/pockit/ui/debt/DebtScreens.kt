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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.R
import com.invatech.pockit.data.local.entity.LoanEntity
import com.invatech.pockit.data.local.entity.LoanPaymentEntity
import com.invatech.pockit.data.repository.LoanRepository
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.window.Dialog
import com.invatech.pockit.ui.theme.PockitBackground
import com.invatech.pockit.ui.theme.PockitBorder
import com.invatech.pockit.ui.theme.PockitGreen
import com.invatech.pockit.ui.theme.PockitOrange
import com.invatech.pockit.ui.theme.PockitPurple
import com.invatech.pockit.ui.theme.PockitText
import com.invatech.pockit.ui.theme.PastelLilac

private val Purple = PockitPurple
private val DeepInk = PockitText
private val Mint = PockitGreen
private val SoftPurple = PastelLilac
private val Border = PockitBorder
private val rupees = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")).apply { maximumFractionDigits = 0 }
private fun money(paise: Long) = rupees.format(paise / 100.0)
private fun date(millis: Long, pattern: String = "d MMM yyyy") = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))

@Composable
fun DebtDashboardScreen(
    viewModel: DebtViewModel,
    onAddLoan: () -> Unit,
    onOpenLoan: (String) -> Unit,
    onOpenCalendar: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val active = state.loans.filter { it.status == "ACTIVE" }
    val drafts = state.loans.filter { it.status == "DRAFT" }
    val upcoming = active.sortedBy { viewModel.nextDue(it) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(20.dp, 18.dp, 20.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { DebtHero(state.summary.repaidFraction) }
        if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Purple) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Total outstanding", money(state.summary.totalOutstandingPaise), Icons.Rounded.MonetizationOn, SoftPurple, Modifier.weight(1f))
                MetricCard("Monthly EMI burden", money(state.summary.monthlyEmiPaise), Icons.Rounded.CalendarMonth, Color(0xFFE5F8F3), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Active loans", state.summary.activeLoans.toString(), Icons.Rounded.Layers, Color(0xFFEAF0FF), Modifier.weight(1f))
                MetricCard("Upcoming EMI", upcoming.firstOrNull()?.let { money(it.monthlyEmiPaise) } ?: money(0), Icons.Rounded.Event, SoftPurple, Modifier.weight(1f))
            }
        }
        item { ProgressSummary(state.summary.repaidFraction, state.summary.principalRepaidPaise, state.summary.interestRemainingPaise, state.summary.overdueAmountPaise, state.summary.debtFreeDateMillis) }
        if (state.summary.overdueAmountPaise > 0) item { OverdueSupportBanner(state.summary.overdueAmountPaise) }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Upcoming payments", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = DeepInk, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenCalendar) { Text("View calendar", color = Purple); Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Purple) }
            }
        }
        if (upcoming.isEmpty()) item { EmptyDebtCard(onAddLoan) }
        else items(upcoming.take(5), key = { it.id }) { loan -> LoanRow(loan, viewModel.nextDue(loan)) { onOpenLoan(loan.id) } }
        if (drafts.isNotEmpty()) {
            item { Text("Draft loans", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepInk) }
            items(drafts, key = { "draft_${it.id}" }) { loan -> DraftLoanRow(loan) { onOpenLoan(loan.id) } }
        }
        item {
            Button(
                onClick = onAddLoan,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(8.dp)); Text("Add new loan / EMI", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
    }
}

@Composable private fun DraftLoanRow(loan: LoanEntity, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(20.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, PockitBorder)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFFF1F5)) { Icon(Icons.Rounded.EditNote, null, Modifier.padding(10.dp).size(24.dp), tint = PockitOrange) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(loan.name.ifBlank { "Untitled loan" }, fontWeight = FontWeight.Bold, color = DeepInk)
                Text("Incomplete details • Tap to continue", fontSize = 12.sp, color = Color(0xFF756574))
            }
            Text("Draft", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PockitOrange, modifier = Modifier.background(Color(0xFFFFE3EC), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp))
        }
    }
}

@Composable private fun DebtHero(progress: Float) {
    Box(
        Modifier.fillMaxWidth().height(172.dp).clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFFE3EC), PastelLilac, Color(0xFFDDF5E9))))
    ) {
        Column(Modifier.padding(22.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color.White.copy(.7f)) { Icon(Icons.Rounded.AccountBalanceWallet, null, Modifier.padding(10.dp).size(28.dp), tint = Purple) }
                Spacer(Modifier.width(12.dp)); Column { Text("Debt Space", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk); Text("EMI Manager", color = Color(0xFF625879), fontWeight = FontWeight.Medium) }
            }
            Spacer(Modifier.height(15.dp)); Text("Track your EMIs. Take control.\nLive debt-free. 💜", color = DeepInk, lineHeight = 22.sp)
        }
        androidx.compose.foundation.Image(painterResource(R.drawable.pockit_debt_dashboard_panda), "Pockit panda holding a rupee wallet", Modifier.align(Alignment.BottomEnd).size(148.dp), contentScale = ContentScale.Fit)
        Surface(Modifier.align(Alignment.TopEnd).padding(12.dp), shape = CircleShape, color = Color.White.copy(.85f)) { Text("${(progress * 100).roundToInt()}%", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = Purple, fontWeight = FontWeight.Bold) }
    }
}

@Composable private fun MetricCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(22.dp), color = tint, border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(13.dp), color = Color.White.copy(.65f)) { Icon(icon, null, Modifier.padding(9.dp).size(23.dp), tint = Purple) }
            Spacer(Modifier.width(10.dp)); Column { Text(label, fontSize = 12.sp, color = Color(0xFF5B526D), maxLines = 1, overflow = TextOverflow.Ellipsis); Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk, maxLines = 1) }
        }
    }
}

@Composable private fun ProgressSummary(progress: Float, repaid: Long, interest: Long, overdue: Long, debtFree: Long?) {
    Surface(shape = RoundedCornerShape(24.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border), shadowElevation = 2.dp) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(Color(0xFFE9E5F1), -90f, 360f, false, style = Stroke(13.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(Mint, -90f, progress * 360f, false, style = Stroke(13.dp.toPx(), cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${(progress * 100).roundToInt()}%", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk); Text("repaid", fontSize = 12.sp) }
            }
            Spacer(Modifier.width(18.dp)); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryLine("Principal repaid", money(repaid))
                HorizontalDivider(color = Border)
                SummaryLine("Interest remaining", money(interest))
                if (overdue > 0) {
                    HorizontalDivider(color = Border)
                    SummaryLine("Overdue amount", money(overdue))
                }
                HorizontalDivider(color = Border)
                Text("Estimated debt-free date", fontSize = 12.sp, color = Color.Gray)
                Text(debtFree?.let { date(it, "MMMM yyyy") } ?: "Add a loan to begin", color = Purple, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
    }
}

@Composable private fun SummaryLine(label: String, value: String) = Row(Modifier.fillMaxWidth()) { Text(label, Modifier.weight(1f), fontSize = 13.sp); Text(value, fontWeight = FontWeight.Bold, color = DeepInk) }

@Composable private fun LoanRow(loan: LoanEntity, due: Long, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(20.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = SoftPurple) { Icon(categoryIcon(loan.category), null, Modifier.padding(10.dp).size(24.dp), tint = Purple) }
            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(loan.name, fontWeight = FontWeight.Bold, color = DeepInk); Text("Due ${date(due, "d MMM")} • ${loan.lenderName}", fontSize = 12.sp, color = Color.Gray) }
            val overdue = due < System.currentTimeMillis()
            Column(horizontalAlignment = Alignment.End) { Text(money(loan.monthlyEmiPaise), fontWeight = FontWeight.ExtraBold, color = DeepInk); Text(if (overdue) "Overdue" else "Upcoming", fontSize = 11.sp, color = if (overdue) Color(0xFFB3261E) else Color(0xFFA36800), modifier = Modifier.background(if (overdue) Color(0xFFFFDAD6) else Color(0xFFFFF0C8), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 3.dp)) }
        }
    }
}

@Composable private fun EmptyDebtCard(onAdd: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = SoftPurple) { Row(Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(18.dp), verticalAlignment = Alignment.CenterVertically) { androidx.compose.foundation.Image(painterResource(R.drawable.pockit_debt_add_loan_panda), "Pockit panda ready to add a loan", Modifier.size(122.dp), contentScale = ContentScale.Fit); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Your debt-free journey starts here", fontWeight = FontWeight.Bold, color = DeepInk); Text("Add an existing loan without entering every past EMI.", color = Color.Gray, fontSize = 13.sp); TextButton(onClick = onAdd, contentPadding = PaddingValues(0.dp)) { Text("Add your first loan", color = PockitOrange, fontWeight = FontWeight.Bold) } } } }
}

@Composable private fun OverdueSupportBanner(overdue: Long) {
    Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFFFFF1F5), border = androidx.compose.foundation.BorderStroke(1.dp, PockitBorder)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 138.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(painterResource(R.drawable.pockit_debt_overdue_support_panda), "Supportive Pockit panda", Modifier.size(122.dp), contentScale = ContentScale.Fit)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("One step at a time 💛", fontWeight = FontWeight.ExtraBold, color = DeepInk, fontSize = 17.sp)
                Text("${money(overdue)} needs attention. Record it whenever you’ve paid—no pressure, no judgement.", color = Color(0xFF756574), fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}

private fun categoryIcon(category: String) = when (category) {
    "Mobile EMI" -> Icons.Rounded.PhoneAndroid; "Vehicle loan" -> Icons.Rounded.DirectionsCar
    "Home loan" -> Icons.Rounded.Home; "Education loan" -> Icons.Rounded.School
    "Credit card EMI" -> Icons.Rounded.CreditCard; "Electronics EMI" -> Icons.Rounded.Laptop
    else -> Icons.Rounded.AccountBalance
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
                }) { Text("Select", color = PockitOrange, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { datePickerTarget = null }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState, title = { Text(if (target == "start") "Select loan start date" else "Select first EMI date", Modifier.padding(24.dp)) }) }
    }

    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(title = { Text(if (editLoan == null) "Add loan / EMI" else "Edit loan", fontWeight = FontWeight.Bold) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .94f))) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).background(Color.Transparent), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { AddLoanMascotHeader(editLoan != null) }
            item { FormSection("Loan identity") }
            item { DebtField(name, { name = it }, "Loan name", Icons.Rounded.Edit) }
            item { DebtField(lender, { lender = it }, "Lender name", Icons.Rounded.AccountBalance) }
            item { Text("Loan category", fontWeight = FontWeight.SemiBold); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) { categories.forEach { FilterChip(selected = category == it, onClick = { category = it }, label = { Text(it, fontSize = 12.sp) }) } } }
            item { FormSection("Amounts") }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DebtField(original, { value -> val previous = original; original = value; if (!outstandingTouched || outstanding == previous) outstanding = value }, "Total loan amount", Icons.Rounded.CurrencyRupee, Modifier.weight(1f), true); DebtField(outstanding, { outstanding = it; outstandingTouched = true }, "Current outstanding", Icons.Rounded.Savings, Modifier.weight(1f), true) } }
            item { DebtField(fees, { fees = it }, "Processing fees (not included in EMI)", Icons.Rounded.Receipt, number = true) }
            item { FormSection("Repayment terms") }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DebtField(rate, { rate = it }, "Annual interest %", Icons.Rounded.Percent, Modifier.weight(1f), true); DebtField(tenure, { tenure = it }, "Total number of EMIs", Icons.Rounded.Timelapse, Modifier.weight(1f), true) } }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DebtField(dueDay, { dueDay = it }, "Monthly due day", Icons.Rounded.Event, Modifier.weight(1f), true); DebtField(paid, { paid = it }, "EMIs already paid", Icons.Rounded.CheckCircle, Modifier.weight(1f), true) } }
            item { Text("Interest type", fontWeight = FontWeight.SemiBold); Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { listOf("REDUCING", "FLAT", "INTEREST_FREE").forEach { FilterChip(selected = interestType == it, onClick = { interestType = it }, label = { Text(it.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), fontSize = 11.sp) }) } } }
            item { CalculatedEmiCard(calculatedEmiPaise, original.isNotBlank() && tenure.isNotBlank()) }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { DateSelectionField("Loan start date", startDateMillis, Icons.Rounded.DateRange, Modifier.weight(1f)) { datePickerTarget = "start" }; DateSelectionField("First EMI date", firstEmiDateMillis, Icons.Rounded.EventAvailable, Modifier.weight(1f)) { datePickerTarget = "first" } } }
            item { DebtField(reminders, { reminders = it }, "Reminder days before due (e.g. 7,3,1,0)", Icons.Rounded.NotificationsActive) }
            item { Surface(shape = RoundedCornerShape(18.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Sync, null, tint = Purple); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("Auto-debit enabled", fontWeight = FontWeight.SemiBold); Text("Used for reminders only; Pockit never debits funds.", fontSize = 11.sp, color = Color.Gray) }; Switch(autoDebit, { autoDebit = it }) } } }
            item { FormSection("Documents & notes") }
            item { OutlinedButton(onClick = { documentPicker.launch(arrayOf("application/pdf", "image/*")) }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Rounded.AttachFile, null); Spacer(Modifier.width(8.dp)); Text(if (agreement.isBlank()) "Attach loan agreement" else "Agreement attached ✓") } }
            item { DebtField(notes, { notes = it }, "Additional notes", Icons.AutoMirrored.Rounded.Notes) }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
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
                    }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, PockitOrange)) {
                        Icon(Icons.Rounded.BookmarkAdd, null)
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
                    }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitOrange)) { Text(if (editLoan?.status == "DRAFT") "Complete & activate loan" else "Save loan", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable private fun AddLoanMascotHeader(editing: Boolean) {
    Surface(shape = RoundedCornerShape(24.dp), color = SoftPurple) {
        Row(Modifier.fillMaxWidth().height(154.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (editing) "Let’s keep it accurate" else "Let’s map this EMI", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk)
                Text(if (editing) "Update the details and Pockit will recalculate your journey." else "Existing loan? Add the paid EMI count and skip the old entries.", fontSize = 12.sp, color = Color(0xFF756574), lineHeight = 17.sp)
            }
            androidx.compose.foundation.Image(painterResource(R.drawable.pockit_debt_add_loan_panda), "Pockit panda with a loan clipboard", Modifier.size(130.dp), contentScale = ContentScale.Fit)
        }
    }
}

@Composable private fun FormSection(title: String) { Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk, modifier = Modifier.padding(top = 8.dp)) }

@Composable private fun CalculatedEmiCard(emiPaise: Long, inputsReady: Boolean) {
    Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFFFF1F5), border = androidx.compose.foundation.BorderStroke(1.dp, PockitBorder)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = Color.White) { Icon(Icons.Rounded.AutoAwesome, null, Modifier.padding(10.dp).size(24.dp), tint = PockitOrange) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Auto-calculated monthly EMI", fontSize = 12.sp, color = Color(0xFF756574))
                Text(if (emiPaise > 0) money(emiPaise) else "Enter amount and total EMIs", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk)
                if (inputsReady) Text("Updates automatically with interest rate and interest type.", fontSize = 10.sp, color = Color(0xFF9B8997))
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
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Border)
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Purple, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 10.sp, color = Color(0xFF756574), maxLines = 1)
                Text(date(selectedMillis, "dd MMM yyyy"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = DeepInk, maxLines = 1)
            }
            Icon(Icons.Rounded.ArrowDropDown, null, tint = Color(0xFF9B8997), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable private fun DebtField(value: String, onValue: (String) -> Unit, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier.fillMaxWidth(), number: Boolean = false) {
    OutlinedTextField(value, onValue, modifier, label = { Text(label) }, leadingIcon = { Icon(icon, null, tint = Purple) }, shape = RoundedCornerShape(16.dp), singleLine = label != "Additional notes", keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Purple, unfocusedBorderColor = Border))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(viewModel: DebtViewModel, loanId: String, onBack: () -> Unit, onEdit: (LoanEntity) -> Unit) {
    val loan by viewModel.loan(loanId).collectAsState(initial = null)
    val payments by viewModel.payments(loanId).collectAsState()
    var record by remember { mutableStateOf(false) }; var tab by remember { mutableIntStateOf(0) }; var showSuccess by remember { mutableStateOf(false) }
    val item = loan
    if (item == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Purple) }; return }
    if (record) RecordPaymentSheet(item, viewModel, onDismiss = { record = false }, onSaved = { record = false; showSuccess = true })
    if (showSuccess) PaymentSuccessDialog(item, onDismiss = { showSuccess = false })
    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(title = { Column { Text("Loan details", fontWeight = FontWeight.Bold); Text("Debt Space", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) } }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } }, actions = { IconButton(onClick = { onEdit(item) }) { Icon(Icons.Rounded.Edit, null) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .94f))) }, bottomBar = {
        if (item.status == "DRAFT") {
            Surface(color = Color.White) {
                Button(onClick = { onEdit(item) }, modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp).height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitOrange)) {
                    Icon(Icons.Rounded.Edit, null); Spacer(Modifier.width(8.dp)); Text("Continue adding details", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedButton({ record = true }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Record payment") }; Button({ record = true }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitOrange)) { Text("Pay EMI ${money(item.monthlyEmiPaise)}") } }
        }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).background(Color.Transparent), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { LoanIdentity(item) }
            item { LoanStats(item, viewModel.nextDue(item)) }
            item { RepaymentProgress(item) }
            item { SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) { listOf("Overview", "Payments", "Schedule").forEachIndexed { i, text -> SegmentedButton(selected = tab == i, onClick = { tab = i }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(text, fontSize = 12.sp) } } } }
            when (tab) {
                0 -> { item { InterestBreakdown(item, payments, viewModel.remainingInterest(item)) }; item { UpcomingInstallments(item, viewModel.nextDue(item)) } }
                1 -> if (payments.isEmpty()) item { EmptyHistory() } else items(payments, key = { it.id }) { PaymentRow(it) }
                else -> items((item.emisPaid until item.tenureMonths).take(24).toList()) { installment -> ScheduleRow(item, installment) }
            }
        }
    }
}

@Composable private fun LoanIdentity(loan: LoanEntity) { Surface(shape = RoundedCornerShape(26.dp), color = SoftPurple) { Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) { Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(.65f)) { Icon(categoryIcon(loan.category), null, Modifier.padding(16.dp).size(34.dp), tint = Purple) }; Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Text(loan.name, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk); Text("Lender: ${loan.lenderName}", color = Color.Gray); Text(loan.category, color = Purple, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)) }; val statusLabel = when (loan.status) { "ACTIVE" -> "● Active"; "DRAFT" -> "✎ Draft"; else -> "✓ Closed" }; Text(statusLabel, color = when (loan.status) { "ACTIVE" -> Mint; "DRAFT" -> PockitOrange; else -> Purple }, fontWeight = FontWeight.Bold) } } }
@Composable private fun LoanStats(loan: LoanEntity, nextDue: Long) { Surface(shape = RoundedCornerShape(24.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Column { Row { Stat("Original amount", money(loan.originalAmountPaise), Modifier.weight(1f)); Stat("Principal repaid", money(loan.originalAmountPaise - loan.outstandingAmountPaise), Modifier.weight(1f)); Stat("Outstanding", money(loan.outstandingAmountPaise), Modifier.weight(1f)) }; HorizontalDivider(color = Border); Row { Stat("Monthly EMI", money(loan.monthlyEmiPaise), Modifier.weight(1f)); Stat("EMIs completed", "${loan.emisPaid} / ${loan.tenureMonths}", Modifier.weight(1f)); Stat("Next due", date(nextDue, "d MMM"), Modifier.weight(1f)) } } } }
@Composable private fun Stat(label: String, value: String, modifier: Modifier) { Column(modifier.padding(12.dp)) { Text(label, fontSize = 11.sp, color = Color.Gray); Spacer(Modifier.height(5.dp)); Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk) } }
@Composable private fun RepaymentProgress(loan: LoanEntity) { val progress = if (loan.originalAmountPaise == 0L) 0f else (1f - loan.outstandingAmountPaise.toFloat() / loan.originalAmountPaise).coerceIn(0f, 1f); Surface(shape = RoundedCornerShape(22.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Column(Modifier.padding(17.dp)) { Row { Text("Repayment progress", Modifier.weight(1f), fontWeight = FontWeight.Bold); Text("${(progress * 100).roundToInt()}% completed") }; Spacer(Modifier.height(10.dp)); LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().height(12.dp).clip(CircleShape), color = Mint, trackColor = Color(0xFFE6E4EC)); Spacer(Modifier.height(7.dp)); Row { Text("${money(loan.originalAmountPaise - loan.outstandingAmountPaise)} repaid", Modifier.weight(1f), fontSize = 12.sp); Text("${money(loan.outstandingAmountPaise)} remaining", fontSize = 12.sp) } } } }
@Composable private fun InterestBreakdown(loan: LoanEntity, payments: List<LoanPaymentEntity>, remaining: Long) { Surface(shape = RoundedCornerShape(22.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { Text("Interest breakdown", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp); SummaryLine("Interest paid", money(payments.sumOf { it.interestPaise })); SummaryLine("Interest remaining", money(remaining)); SummaryLine("Rate & type", "${loan.annualInterestRate}% • ${loan.interestType.replace('_', ' ').lowercase()}") } } }
@Composable private fun UpcomingInstallments(loan: LoanEntity, firstDue: Long) { Surface(shape = RoundedCornerShape(22.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Upcoming installments", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp); repeat(3) { i -> val c = Calendar.getInstance().apply { timeInMillis = firstDue; add(Calendar.MONTH, i) }; SummaryLine(date(c.timeInMillis), money(loan.monthlyEmiPaise)); if (i < 2) HorizontalDivider(color = Border) } } } }
@Composable private fun EmptyHistory() { Surface(shape = RoundedCornerShape(22.dp), color = SoftPurple) { Text("No payments recorded yet.", Modifier.fillMaxWidth().padding(28.dp), color = Color.Gray) } }
@Composable private fun PaymentRow(p: LoanPaymentEntity) { Surface(shape = RoundedCornerShape(18.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle, null, tint = Mint); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(p.paymentType.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), fontWeight = FontWeight.Bold); Text(date(p.paidAtMillis), fontSize = 12.sp, color = Color.Gray) }; Column(horizontalAlignment = Alignment.End) { Text(money(p.amountPaise), fontWeight = FontWeight.ExtraBold); Text("Principal ${money(p.principalPaise)}", fontSize = 10.sp, color = Color.Gray) } } } }
@Composable private fun ScheduleRow(loan: LoanEntity, installment: Int) { val c = Calendar.getInstance().apply { timeInMillis = loan.firstEmiDateMillis; add(Calendar.MONTH, installment) }; Surface(shape = RoundedCornerShape(16.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Row(Modifier.padding(14.dp)) { Text("EMI ${installment + 1}", Modifier.weight(1f), fontWeight = FontWeight.Bold); Text(date(c.timeInMillis), Modifier.weight(1f), color = Color.Gray); Text(money(loan.monthlyEmiPaise), fontWeight = FontWeight.Bold) } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun RecordPaymentSheet(loan: LoanEntity, viewModel: DebtViewModel, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var amount by remember { mutableStateOf((loan.monthlyEmiPaise / 100).toString()) }; var type by remember { mutableStateOf("FULL") }; var notes by remember { mutableStateOf("") }; var addExpense by remember { mutableStateOf(true) }; var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) { Column(Modifier.fillMaxWidth().padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("Record payment", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); DebtField(amount, { amount = it }, "Amount", Icons.Rounded.CurrencyRupee, number = true); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) { listOf("FULL", "PARTIAL", "ADVANCE", "EXTRA_PRINCIPAL", "LATE", "FORECLOSURE").forEach { FilterChip(selected = type == it, onClick = { type = it }, label = { Text(it.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), fontSize = 11.sp) }) } }; DebtField(notes, { notes = it }, "Notes (optional)", Icons.AutoMirrored.Rounded.Notes); Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(addExpense, { addExpense = it }); Column { Text("Also add to expense tracker", fontWeight = FontWeight.SemiBold); Text("Creates a linked ‘Loan repayment’ expense and prevents duplicates.", fontSize = 11.sp, color = Color.Gray) } }; error?.let { Text(it, color = MaterialTheme.colorScheme.error) }; Button(onClick = { val paise = amount.toLongOrNull()?.times(100); if (paise == null || paise <= 0) error = "Enter a valid amount." else viewModel.recordPayment(loan, paise, type, notes, addExpense, onSaved) }, Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary), shape = RoundedCornerShape(17.dp)) { Text("Save payment", fontWeight = FontWeight.Bold) } } }
}

@Composable private fun PaymentSuccessDialog(loan: LoanEntity, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.foundation.Image(painterResource(R.drawable.pockit_debt_payment_success_panda), "Pockit panda celebrating an EMI payment", Modifier.size(210.dp), contentScale = ContentScale.Fit)
                Text("EMI recorded! 🎉", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = DeepInk)
                Text("Great work—${loan.name} is one step closer to being debt-free.", color = Color(0xFF756574), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = PockitOrange)) { Text("Keep going", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun EmiCalendarScreen(viewModel: DebtViewModel, onBack: () -> Unit, onOpenLoan: (String) -> Unit) {
    val state by viewModel.uiState.collectAsState(); var monthOffset by remember { mutableIntStateOf(0) }; var yearly by remember { mutableStateOf(false) }
    val month = Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset) }
    val dueLoans = state.loans.filter { it.status == "ACTIVE" }.map { it to dueInMonth(it, month) }.filter { yearly || Calendar.getInstance().apply { timeInMillis = it.second }.get(Calendar.MONTH) == month.get(Calendar.MONTH) }
    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(title = { Text("EMI calendar", fontWeight = FontWeight.Bold) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .94f))) }) { padding -> LazyColumn(Modifier.fillMaxSize().padding(padding).background(Color.Transparent), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { item { Row(verticalAlignment = Alignment.CenterVertically) { IconButton({ monthOffset-- }) { Icon(Icons.Rounded.ChevronLeft, null) }; Text(if (yearly) month.get(Calendar.YEAR).toString() else date(month.timeInMillis, "MMMM yyyy"), Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold); IconButton({ monthOffset++ }) { Icon(Icons.Rounded.ChevronRight, null) } }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(!yearly, { yearly = false }, { Text("Monthly") }); FilterChip(yearly, { yearly = true }, { Text("Yearly") }) } }; item { CalendarLegend() }; if (dueLoans.isEmpty()) item { EmptyHistory() } else items(dueLoans.sortedBy { it.second }) { (loan, due) -> LoanRow(loan, due) { onOpenLoan(loan.id) } } } }
}
private fun dueInMonth(loan: LoanEntity, month: Calendar): Long = (month.clone() as Calendar).apply {
    set(Calendar.DAY_OF_MONTH, loan.dueDayOfMonth.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
    set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis.coerceAtLeast(loan.firstEmiDateMillis)
@Composable private fun CalendarLegend() { Surface(shape = RoundedCornerShape(18.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) { Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceAround) { LegendDot(Mint, "Paid"); LegendDot(Color(0xFFFFBF3F), "Upcoming"); LegendDot(Color(0xFFEF5350), "Overdue"); LegendDot(Purple, "Partial") } } }
@Composable private fun LegendDot(color: Color, label: String) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).background(color, CircleShape)); Spacer(Modifier.width(5.dp)); Text(label, fontSize = 11.sp) } }
