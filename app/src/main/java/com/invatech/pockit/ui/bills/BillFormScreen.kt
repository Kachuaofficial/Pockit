package com.invatech.pockit.ui.bills

/*
 * Full-page add / edit form for a bill or subscription (routes `bills/new`, `bills/edit/{billId}`).
 * Amount, name, billing cycle, next due date (date picker), category, reminder lead time, payment
 * method and, when editing, active/paused and delete. Shows the monthly-equivalent cost as you type.
 * Saving goes through BillsViewModel; the reminder worker picks the bill up on its next run.
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.invatech.pockit.data.local.entity.SubscriptionEntity
import com.invatech.pockit.domain.BillCycle
import com.invatech.pockit.domain.BillSchedule
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitCircleButton
import com.invatech.pockit.ui.common.design.PockitFilterPill
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitListGroup
import com.invatech.pockit.ui.common.design.PockitListRow
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.space.components.PockitPrimaryButton
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitTextButtonColors
import com.invatech.pockit.ui.theme.pockitTextFieldColors
import java.util.Calendar
import java.util.TimeZone

private val ReminderOptions = listOf(0 to "On the day", 1 to "1 day before", 3 to "3 days before", 7 to "1 week before")
private val PaymentOptions = listOf("Auto-debit / UPI", "Card", "Manual")

/** Material date pickers use UTC midnight; convert to and from the device's local midnight. */
private fun localToPickerUtc(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

private fun pickerUtcToLocal(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        clear(); set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/** Plain rupee text for an editable field: "199" or "199.50". */
private fun editableRupees(paise: Long): String = Money.decimal(paise).removeSuffix(".00")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BillFormScreen(viewModel: BillsViewModel, existing: SubscriptionEntity?, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val motion by MotionSettings.enabled.collectAsState()
    val preset = remember { if (existing == null) viewModel.preset.also { viewModel.preset = null } else null }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    var title by rememberSaveable { mutableStateOf(existing?.title ?: preset?.first.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(existing?.let { editableRupees(it.amountPaise) }.orEmpty()) }
    var cycle by rememberSaveable { mutableStateOf(BillCycle.of(existing?.billingCycle)) }
    var dueMillis by rememberSaveable {
        mutableLongStateOf(
            existing?.let { BillSchedule.dueMillis(it.nextDueMillis, BillCycle.of(it.billingCycle), it.dueDayOfMonth) }
                ?: BillSchedule.startOfDay(System.currentTimeMillis())
        )
    }
    var category by rememberSaveable { mutableStateOf(existing?.category ?: preset?.second ?: BillCategories.first()) }
    var reminder by rememberSaveable { mutableStateOf(existing?.reminderDaysBefore ?: 1) }
    var payment by rememberSaveable { mutableStateOf(existing?.paymentMethod ?: PaymentOptions.first()) }
    var active by rememberSaveable { mutableStateOf(existing?.isActive ?: true) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }

    val parsed = Money.parse(amount)
    val busy = state.busyId == (existing?.id ?: BillsViewModel.NEW_ID)
    val titleError = tried && title.isBlank()
    val amountError = tried && parsed == null
    val daysUntil = BillSchedule.daysUntil(dueMillis)

    if (picking) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = localToPickerUtc(dueMillis))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { dueMillis = pickerUtcToLocal(it) }
                    picking = false
                }, colors = pockitTextButtonColors()) { Text("Select", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { picking = false }, colors = pockitTextButtonColors()) { Text("Cancel") } }
        ) { DatePicker(state = pickerState, title = { Text("Next due date", Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        PockitAppBar(title = if (existing == null) "Add a bill" else "Edit bill", subtitle = if (existing == null) "Rent, Wi-Fi, OTT, phone…" else existing.title, onBack = onBack) {
            if (existing != null) PockitCircleButton(Icons.Outlined.DeleteOutline, "Delete bill", { confirmDelete = true }, size = 44.dp)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            item {
                Surface(shape = PockitRadius.cardShape, color = PockitColors.surface, modifier = Modifier.fillMaxWidth().billEntrance(0, motion)) {
                    Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' }.take(12) },
                            label = { Text("Amount") },
                            prefix = { Text("₹ ") },
                            singleLine = true,
                            isError = amountError,
                            supportingText = if (amountError) ({ Text("Enter an amount above zero") }) else null,
                            textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = pockitTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(60) },
                            label = { Text("Name") },
                            placeholder = { Text("e.g. Netflix, Rent, Jio") },
                            singleLine = true,
                            isError = titleError,
                            supportingText = if (titleError) ({ Text("Give the bill a name") }) else null,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            colors = pockitTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        AnimatedContent(
                            targetState = parsed?.let { BillSchedule.monthlyPaise(it, cycle) },
                            transitionSpec = { if (motion) fadeIn() togetherWith fadeOut() else fadeIn(snapSpec()) togetherWith fadeOut(snapSpec()) },
                            label = "bill_monthly"
                        ) { monthly ->
                            Text(
                                when {
                                    monthly == null -> "Monthly cost shows here"
                                    cycle == BillCycle.MONTHLY -> "${Money.format(monthly)} every month"
                                    else -> "About ${Money.format(monthly)} a month"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (monthly == null) PockitColors.textMuted else PockitColors.brandText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            item { FormLabel("Repeats") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    BillCycle.entries.forEach { c -> PockitFilterPill(c.label, cycle == c, { cycle = c }) }
                }
            }
            item {
                PockitListGroup {
                    PockitListRow(
                        label = "Next due date",
                        description = "${billDateLabel(dueMillis, locale)} · ${billDueLabel(daysUntil).lowercase()}",
                        icon = Icons.Outlined.CalendarMonth,
                        onClick = { picking = true }
                    )
                }
            }
            item { FormLabel("Category") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    BillCategories.forEach { c -> PockitFilterPill(c, category == c, { category = c }) }
                }
            }
            item { FormLabel("Remind me") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    ReminderOptions.forEach { (days, label) -> PockitFilterPill(label, reminder == days, { reminder = days }) }
                }
            }
            item { FormLabel("Paid by") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    PaymentOptions.forEach { p -> PockitFilterPill(p, payment == p, { payment = p }) }
                }
            }
            if (existing != null) item {
                PockitListGroup {
                    PockitListRow(
                        label = "Active",
                        description = if (active) "Reminders are on" else "Paused: no reminders, not counted in totals",
                        trailing = {
                            Switch(
                                checked = active, onCheckedChange = { active = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = PockitColors.primary, checkedThumbColor = PockitColors.onPrimary)
                            )
                        }
                    )
                }
            }
            state.message?.let { msg ->
                item { Text(msg, style = MaterialTheme.typography.bodySmall, color = PockitColors.danger, modifier = Modifier.padding(horizontal = PockitSpacing.xs)) }
            }
        }
        PockitPrimaryButton(
            text = if (busy) "Saving…" else if (existing == null) "Save bill" else "Save changes",
            enabled = !busy,
            onClick = {
                tried = true
                val paise = parsed ?: return@PockitPrimaryButton
                if (title.isBlank()) return@PockitPrimaryButton
                viewModel.save(existing, title, paise, cycle, dueMillis, category, reminder, payment, active, onSaved = onBack)
            },
            modifier = Modifier.padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md).navigationBarsPadding()
        )
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            containerColor = PockitColors.surface,
            shape = PockitRadius.cardShape,
            icon = { PockitIconTile(Icons.Outlined.DeleteOutline, container = PockitColors.dangerSoft, tint = PockitColors.danger) },
            title = { Text("Delete ${existing.title}?", fontWeight = FontWeight.Bold) },
            text = { Text("Its reminders stop too. Expenses you already logged stay in your wallet.", color = PockitColors.textMuted) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { viewModel.delete(existing.id) { confirmDelete = false; onBack() } }) {
                    Text("Delete", color = PockitColors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }, colors = pockitTextButtonColors()) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FormLabel(text: String) {
    Row(Modifier.padding(top = PockitSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = PockitColors.textMuted)
    }
}

private fun <T> snapSpec() = androidx.compose.animation.core.snap<T>()
