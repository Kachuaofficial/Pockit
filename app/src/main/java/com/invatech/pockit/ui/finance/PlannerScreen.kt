package com.invatech.pockit.ui.finance

/*
 * Pocket-money planning interface based on the supplied recorded balance and planning inputs.
 * It presents an estimate; it does not obtain a live bank balance.
 */

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WarningAmber
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitHeroCard
import com.invatech.pockit.ui.common.design.PockitHeroStat
import com.invatech.pockit.ui.common.design.PockitListDivider
import com.invatech.pockit.ui.common.design.PockitListGroup
import com.invatech.pockit.ui.common.design.PockitListRow
import com.invatech.pockit.ui.common.design.PockitProgressBar
import com.invatech.pockit.ui.common.design.PockitStatusBanner
import com.invatech.pockit.ui.common.design.PockitSurfaceCard
import com.invatech.pockit.ui.common.design.PockitTone
import com.invatech.pockit.ui.common.design.SectionHeader
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.google.firebase.auth.FirebaseAuth
import com.invatech.pockit.domain.Money
import java.util.Calendar
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun PlannerScreen(balancePaise: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val online = com.invatech.pockit.ui.common.rememberOnline()
    val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val prefs = remember(uid) { context.getSharedPreferences("planner_$uid", 0) }
    var allowance by remember { mutableStateOf(prefs.getString("allowance", "").orEmpty()) }
    var day by remember { mutableStateOf(prefs.getInt("day", 1).toString()) }
    var reserved by remember { mutableStateOf(prefs.getString("reserved", "").orEmpty()) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(uid.isNotBlank()) }
    var saving by remember { mutableStateOf(false) }
    val ref = remember(uid) { if (uid.isBlank()) null else com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("users").document(uid).collection("settings").document("planner") }
    LaunchedEffect(uid, online) {
        if (!online) { loading = false; return@LaunchedEffect }
        try {
            val snapshot = ref?.get()?.await()
            if (snapshot?.exists() == true) {
                allowance = snapshot.getString("allowance").orEmpty()
                day = (snapshot.getLong("day") ?: 1).toString()
                reserved = snapshot.getString("reserved").orEmpty()
            } else if (ref != null && allowance.isNotBlank()) {
                ref.set(mapOf("allowance" to allowance, "day" to (day.toIntOrNull() ?: 1), "reserved" to reserved)).await()
            }
        } catch (e: Exception) { message = "Could not sync your plan: ${e.message}" }
        finally { loading = false }
    }
    val nextDay = day.toIntOrNull()
    val now = Calendar.getInstance()
    val next = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        set(Calendar.DAY_OF_MONTH, (nextDay ?: 1).coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
        if (timeInMillis <= now.timeInMillis) { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, 1); set(Calendar.DAY_OF_MONTH, (nextDay ?: 1).coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH))) }
    }
    val days = kotlin.math.ceil((next.timeInMillis - now.timeInMillis) / 86400000.0).toLong().coerceAtLeast(1)
    val reserve = if (reserved.isBlank() || reserved == "0") 0L else Money.parse(reserved)
    val available = (balancePaise - (reserve ?: 0L)).coerceAtLeast(0)
    val ready = nextDay in 1..31 && reserve != null
    val daily = if (ready) (available / days) / 100 * 100 else 0L // whole rupees
    val allowancePaise = Money.parse(allowance)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val nextLabel = remember(next.timeInMillis, locale) { java.text.SimpleDateFormat("EEE, d MMM", locale).format(next.time) }
    val canSave = online && !loading && !saving && ref != null && allowancePaise != null && nextDay in 1..31 && reserve != null
    Column(Modifier.fillMaxSize()) {
        PockitAppBar(title = "Money planner", subtitle = if (loading) "Syncing your plan…" else "Give your allowance a plan", onBack = onBack)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, top = PockitSpacing.sm, bottom = PockitSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            item {
                PockitHeroCard(color = PockitColors.plum) {
                    Text("You can spend", style = MaterialTheme.typography.titleSmall, color = PockitColors.onPlum)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(if (ready) Money.format(daily) else "—", fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, color = PockitColors.onPlum, maxLines = 1)
                        Text(" /day", style = MaterialTheme.typography.titleMedium, color = PockitColors.onPlumMuted, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Text(
                        if (ready) "for the next $days day${if (days == 1L) "" else "s"}, until your allowance on $nextLabel" else "Fill in your plan below to see your daily room",
                        style = MaterialTheme.typography.bodyMedium, color = PockitColors.onPlumMuted
                    )
                    val cycle = next.getActualMaximum(Calendar.DAY_OF_MONTH).toFloat()
                    PockitProgressBar(1f - (days / cycle).coerceIn(0f, 1f), color = PockitColors.primary, track = PockitColors.onPlumMuted.copy(alpha = .3f))
                    Row(Modifier.fillMaxWidth().padding(top = PockitSpacing.xs), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                        PockitHeroStat("Balance", Money.compact(balancePaise.coerceAtLeast(0)), Modifier.weight(1f), PockitColors.onPlum, PockitColors.onPlumMuted)
                        PockitHeroStat("Reserved", Money.compact(reserve ?: 0L), Modifier.weight(1f), PockitColors.onPlum, PockitColors.onPlumMuted)
                        PockitHeroStat("Days left", "$days", Modifier.weight(1f), PockitColors.onPlum, PockitColors.onPlumMuted)
                    }
                }
            }
            if (ready && available == 0L) item {
                PockitStatusBanner(Icons.Outlined.WarningAmber, "Nothing left to plan with", "Your reserve covers your whole recorded balance. Lower the reserve or add income.", tone = PockitTone.Warning)
            }
            item { SectionHeader("Monthly breakdown", Modifier.padding(top = PockitSpacing.xs)) }
            item {
                PockitListGroup {
                    PockitListRow("Recorded balance", icon = Icons.Outlined.AccountBalanceWallet, trailing = { BreakdownValue(Money.format(balancePaise)) })
                    PockitListDivider()
                    PockitListRow("Reserved for bills / savings", icon = Icons.Outlined.Lock, trailing = { BreakdownValue("−" + Money.format(reserve ?: 0L)) })
                    PockitListDivider()
                    PockitListRow("Free to spend", description = "Balance minus reserve", icon = Icons.Outlined.Savings, trailing = { BreakdownValue(Money.format(available), PockitColors.success) })
                    PockitListDivider()
                    PockitListRow("Weekly room", description = "Daily room × 7", icon = Icons.Outlined.DateRange, trailing = { BreakdownValue(if (ready) Money.format(daily * 7) else "—") })
                    PockitListDivider()
                    PockitListRow("Next allowance", description = if (nextDay in 1..31) nextLabel else "Set a day", icon = Icons.Outlined.Event, trailing = { BreakdownValue(allowancePaise?.let { "+" + Money.format(it) } ?: "—") })
                }
            }
            item { SectionHeader("Your plan", Modifier.padding(top = PockitSpacing.xs)) }
            item {
                PockitSurfaceCard {
                    AmountField(allowance, { allowance = it; message = null }, "Expected monthly allowance (₹)")
                    OutlinedTextField(day, { day = it; message = null }, label = { Text("Allowance day each month (1–31)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), colors = com.invatech.pockit.ui.theme.pockitTextFieldColors())
                    AmountField(reserved, { reserved = it; message = null }, "Reserve for bills / savings (₹)")
                    Text("Expected allowance is a plan only. Add it as income when it actually arrives.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                    Button(
                        enabled = canSave,
                        onClick = {
                            saving = true
                            scope.launch {
                                try {
                                    ref!!.set(mapOf("allowance" to allowance, "day" to nextDay!!, "reserved" to reserved)).await()
                                    prefs.edit().putString("allowance", allowance).putInt("day", nextDay!!).putString("reserved", reserved).apply()
                                    message = "Plan synced to your account"
                                } catch (e: Exception) { message = "Plan not saved: ${e.message}" }
                                finally { saving = false }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = PockitRadius.tileShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
                    ) { Text(if (!online) "Connect to save plan" else if (saving) "Saving…" else if (loading) "Syncing…" else "Save plan", fontWeight = FontWeight.SemiBold) }
                    if (!online) Text("The calculator works offline. Connect to save your plan to your account.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                }
            }
            message?.let { text ->
                item {
                    val ok = text.startsWith("Plan synced")
                    PockitStatusBanner(
                        if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.CloudOff,
                        if (ok) "Saved" else "Not saved",
                        text,
                        tone = if (ok) PockitTone.Success else PockitTone.Danger
                    )
                }
            }
            item {
                Text("This is an estimate based on your recorded balance, not your live bank balance.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, modifier = Modifier.padding(horizontal = PockitSpacing.xs))
            }
        }
    }
}

@Composable
private fun BreakdownValue(text: String, color: androidx.compose.ui.graphics.Color = PockitColors.text) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
}
