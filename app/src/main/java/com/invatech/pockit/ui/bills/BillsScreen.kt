package com.invatech.pockit.ui.bills

/*
 * Bills & subscriptions (route `bills`, opened from the Money tab and the Home "next bill" card).
 * Plum hero with a count-up monthly commitment and a Momo who reacts (worried when something is
 * overdue, jumps when a bill is paid), an overdue banner, then active bills grouped Overdue / Due
 * soon / Upcoming plus Paused. Rows enter with a short stagger and re-sort with a spring when a
 * bill is paid; swipe left deletes after a confirmation. Every animation is skipped when the
 * animations setting is off. Colours come from PockitColors, money from domain/Money.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.invatech.pockit.ui.common.ads.NativePlacementPolicy
import com.invatech.pockit.ui.common.ads.PockitNativeAdCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.domain.BillStatus
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.EmptyState
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.LoadingState
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitCircleButton
import com.invatech.pockit.ui.common.design.PockitFilterPill
import com.invatech.pockit.ui.common.design.PockitHeroCard
import com.invatech.pockit.ui.common.design.PockitHeroStat
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitStatusBanner
import com.invatech.pockit.ui.common.design.PockitTone
import com.invatech.pockit.ui.common.design.SectionHeader
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.common.mascot.SaveCelebrationKind
import com.invatech.pockit.ui.common.mascot.SaveCelebrations
import com.invatech.pockit.ui.common.motion.EmphasizedDecelerate
import com.invatech.pockit.ui.common.motion.M3Spring
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.common.motion.expressiveBounceClickable
import com.invatech.pockit.ui.common.swipe.SwipeToDeleteContainer
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitTextButtonColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Bill categories offered by the form; the first six match the values the backend already used. */
internal val BillCategories = listOf("Entertainment", "Utilities", "Housing / EMI", "Phone & internet", "Insurance", "Fitness", "Investment / SIP", "Education", "Other")

/** Quick-start chips on the empty state: title to category. */
private val BillPresets = listOf("Netflix" to "Entertainment", "Rent" to "Housing / EMI", "Wi-Fi" to "Phone & internet", "Mobile recharge" to "Phone & internet", "Electricity" to "Utilities", "Gym" to "Fitness")

/** Outlined line icon for a bill category. */
internal fun billIcon(category: String): ImageVector = when (category.lowercase()) {
    "entertainment" -> Icons.Outlined.Movie
    "utilities" -> Icons.Outlined.Bolt
    "housing / emi" -> Icons.Outlined.Home
    "phone & internet" -> Icons.Outlined.Wifi
    "insurance" -> Icons.Outlined.Shield
    "fitness" -> Icons.Outlined.FitnessCenter
    "investment / sip" -> Icons.AutoMirrored.Outlined.TrendingUp
    "education" -> Icons.Outlined.School
    else -> Icons.AutoMirrored.Outlined.ReceiptLong
}

/** "Overdue by 2 days", "Due today", "Due tomorrow", "In 5 days". */
internal fun billDueLabel(daysUntil: Int): String = when {
    daysUntil < -1 -> "Overdue by ${-daysUntil} days"
    daysUntil == -1 -> "Overdue by 1 day"
    daysUntil == 0 -> "Due today"
    daysUntil == 1 -> "Due tomorrow"
    else -> "In $daysUntil days"
}

@Composable
fun BillsScreen(
    viewModel: BillsViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val motion by MotionSettings.enabled.collectAsState()
    var paying by remember { mutableStateOf<BillUi?>(null) }
    var deleting by remember { mutableStateOf<BillUi?>(null) }
    var celebrate by remember { mutableIntStateOf(0) }
    // Stagger only the first rows shown on open; rows composed later (scroll, new bills) appear plainly.
    var entranceOpen by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(900); entranceOpen = false }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { SimpleDateFormat("d MMM", locale) }

    val overdue = state.bills.filter { it.status == BillStatus.OVERDUE }
    val soon = state.bills.filter { it.status == BillStatus.DUE_TODAY || it.status == BillStatus.DUE_SOON }
    val upcoming = state.bills.filter { it.status == BillStatus.UPCOMING }

    Column(Modifier.fillMaxSize()) {
        PockitAppBar(title = "Bills & subscriptions", subtitle = "Never miss a due date", onBack = onBack) {
            PockitCircleButton(Icons.Outlined.Add, "Add a bill", { viewModel.clearMessage(); onAdd() }, size = 44.dp)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, top = PockitSpacing.sm, bottom = PockitSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            state.message?.let { msg ->
                item(key = "error") { ErrorState(msg, onRetry = { viewModel.clearMessage(); viewModel.retrySync() }) }
            }
            when {
                state.loading -> item(key = "loading") { LoadingState(label = "Loading your bills") }
                state.isEmpty -> item(key = "empty") {
                    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                        EmptyState(
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                            mascot = MomoMood.HAPPY,
                            title = "No bills yet",
                            message = "Add rent, Wi-Fi, OTT or your phone plan. I'll remind you before each due date.",
                            actionLabel = "Add a bill",
                            onAction = { viewModel.clearMessage(); onAdd() }
                        )
                        PresetChips { title, category -> viewModel.preset = title to category; onAdd() }
                    }
                }
                else -> {
                    item(key = "hero") { BillsHero(state, celebrate, Modifier.billEntrance(0, entranceOpen && motion)) }
                    if (state.overdueCount > 0) item(key = "overdue_banner") {
                        PockitStatusBanner(
                            icon = Icons.Outlined.WarningAmber,
                            title = "${state.overdueCount} bill${if (state.overdueCount == 1) "" else "s"} overdue",
                            message = "${Money.format(state.overduePaise)} past its due date. Pay it, then tap the tick.",
                            tone = PockitTone.Danger,
                            mascot = MomoMood.WORRIED,
                            modifier = Modifier.billEntrance(1, entranceOpen && motion)
                        )
                    }
                    var index = 2
                    listOf("Overdue" to overdue, "Due soon" to soon, "Upcoming" to upcoming).forEach { (label, rows) ->
                        if (rows.isEmpty()) return@forEach
                        val headerIndex = index; index += rows.size + 1
                        item(key = "h_$label") { SectionHeader(label, Modifier.padding(top = PockitSpacing.xs).billEntrance(headerIndex, entranceOpen && motion).then(billItemMotion(motion))) }
                        itemsIndexed(rows, key = { _, bill -> bill.id }) { row, bill ->
                            val rowIndex = headerIndex + 1 + row
                            SwipeToDeleteContainer(
                                itemKey = bill.id,
                                onDelete = { deleting = bill },
                                requireConfirmation = true,
                                shape = PockitRadius.cardShape,
                                enabled = state.busyId == null,
                                modifier = billItemMotion(motion).billEntrance(rowIndex, entranceOpen && motion)
                            ) {
                                BillRow(
                                    bill = bill,
                                    dateText = dateFormat.format(Date(bill.dueMillis)),
                                    busy = state.busyId == bill.id,
                                    onClick = { viewModel.clearMessage(); onEdit(bill.id) },
                                    onPay = { viewModel.clearMessage(); paying = bill }
                                )
                            }
                            if (NativePlacementPolicy.afterRow(row, rows.size)) {
                                PockitNativeAdCard(
                                    placementKey = "bills.$label.native.$row",
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                    if (state.paused.isNotEmpty()) {
                        item(key = "h_paused") { SectionHeader("Paused", Modifier.padding(top = PockitSpacing.xs).then(billItemMotion(motion))) }
                        items(state.paused, key = { it.id }) { bill ->
                            SwipeToDeleteContainer(
                                itemKey = bill.id,
                                onDelete = { deleting = bill },
                                requireConfirmation = true,
                                shape = PockitRadius.cardShape,
                                enabled = state.busyId == null,
                                modifier = billItemMotion(motion)
                            ) {
                                PausedBillRow(bill, onClick = { viewModel.clearMessage(); onEdit(bill.id) }, onResume = { viewModel.setActive(bill, true) })
                            }
                        }
                    }
                    item(key = "footnote") {
                        Text(
                            "Pockit only reminds you. It never pays a bill or moves money. Swipe a bill left to delete it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PockitColors.textMuted,
                            modifier = Modifier.padding(horizontal = PockitSpacing.xs).then(billItemMotion(motion))
                        )
                    }
                }
            }
        }
    }

    paying?.let { bill ->
        var logExpense by remember(bill.id) { mutableStateOf(true) }
        val busy = state.busyId == bill.id
        AlertDialog(
            onDismissRequest = { if (!busy) paying = null },
            containerColor = PockitColors.surface,
            shape = PockitRadius.cardShape,
            icon = { PockitIconTile(billIcon(bill.entity.category), container = PockitColors.primarySoft, tint = PockitColors.onPrimarySoft) },
            title = { Text("Mark ${bill.entity.title} paid?", fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    Text(
                        "${Money.format(bill.entity.amountPaise)} for ${dateFormat.format(Date(bill.dueMillis))}. The next due date moves one ${bill.cycle.label.lowercase()} cycle ahead.",
                        style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted
                    )
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).expressiveBounceClickable { logExpense = !logExpense },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = logExpense,
                            onCheckedChange = { logExpense = it },
                            colors = CheckboxDefaults.colors(checkedColor = PockitColors.primary, checkmarkColor = PockitColors.onPrimary)
                        )
                        Text("Also add it to my expenses", style = MaterialTheme.typography.bodyMedium, color = PockitColors.text)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, colors = pockitTextButtonColors(), onClick = {
                    viewModel.markPaid(bill, logExpense) {
                        paying = null
                        celebrate++
                        SaveCelebrations.play(SaveCelebrationKind.SETTLED, bill.entity.amountPaise, label = "${bill.entity.title} paid")
                    }
                }) { Text(if (busy) "Saving…" else "Mark paid", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { paying = null }, enabled = !busy, colors = pockitTextButtonColors()) { Text("Cancel") } }
        )
    }

    deleting?.let { bill ->
        val busy = state.busyId == bill.id
        AlertDialog(
            onDismissRequest = { if (!busy) deleting = null },
            containerColor = PockitColors.surface,
            shape = PockitRadius.cardShape,
            title = { Text("Delete ${bill.entity.title}?", fontWeight = FontWeight.Bold) },
            text = { Text("Its reminders stop too. Expenses you already logged stay in your wallet.", color = PockitColors.textMuted) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { viewModel.delete(bill.id) { deleting = null } }) {
                    Text(if (busy) "Deleting…" else "Delete", color = PockitColors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }, enabled = !busy, colors = pockitTextButtonColors()) { Text("Cancel") } }
        )
    }
}

/** Spring re-sorting for list rows; plain cuts when motion is off. */
private fun LazyItemScope.billItemMotion(motion: Boolean): Modifier =
    if (motion) Modifier.animateItem(placementSpec = M3Spring.itemPlacement()) else Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)

/**
 * One-shot entrance: fades in, rises 40dp and settles with a spring after an index-based delay
 * (capped so long lists never wait). Driven in graphicsLayer, so no relayout per frame.
 */
@Composable
internal fun Modifier.billEntrance(index: Int, enabled: Boolean): Modifier {
    val animate = remember { enabled }
    if (!animate) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index.coerceAtMost(8) * 55L)
        progress.animateTo(1f, M3Spring.defaultSpatial())
    }
    val rise = with(LocalDensity.current) { 40.dp.toPx() }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * rise
        val s = .94f + .06f * p
        scaleX = s; scaleY = s
    }
}

/** Paise value that counts up to [target] (whole rupees while moving); snaps when motion is off. */
@Composable
internal fun rememberCountUpPaise(target: Long): Long {
    val motion by MotionSettings.enabled.collectAsState()
    val anim = remember { Animatable(if (motion) 0f else target.toFloat()) }
    LaunchedEffect(target, motion) {
        if (motion) anim.animateTo(target.toFloat(), tween(durationMillis = 900, easing = EmphasizedDecelerate)) else anim.snapTo(target.toFloat())
    }
    return if (anim.isRunning) (anim.value.toLong() / 100L) * 100L else target
}

/** Plum hero: count-up monthly commitment, Momo reacting to the bills' state, three quick stats. */
@Composable
private fun BillsHero(state: BillsUiState, celebrateKey: Int, modifier: Modifier = Modifier) {
    val shown = rememberCountUpPaise(state.monthlyTotalPaise)
    val next = state.next
    val mood = when {
        state.overdueCount > 0 -> MomoMood.WORRIED
        celebrateKey > 0 -> MomoMood.EXCITED
        else -> MomoMood.HAPPY
    }
    val yearly = Money.sum(state.bills.map { it.monthlyPaise }) * 12
    PockitHeroCard(modifier, color = PockitColors.plum) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                Text("Committed every month", style = MaterialTheme.typography.titleSmall, color = PockitColors.onPlumMuted)
                Text(
                    Money.format(shown),
                    fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, color = PockitColors.onPlum, maxLines = 1,
                    modifier = Modifier.semantics { contentDescription = "Committed every month ${Money.format(state.monthlyTotalPaise)}" }
                )
                Text(
                    next?.let { "Next: ${it.entity.title} · ${billDueLabel(it.daysUntil).lowercase()}" } ?: "Everything is paused",
                    style = MaterialTheme.typography.bodyMedium, color = PockitColors.onPlumMuted, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Momo(Modifier.size(76.dp), mood = mood, celebrateKey = celebrateKey.takeIf { it > 0 }, contentDescription = "Momo")
        }
        Row(Modifier.fillMaxWidth().padding(top = PockitSpacing.xs), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            PockitHeroStat("Due this week", Money.compact(state.dueThisWeekPaise), Modifier.weight(1f), valueColor = PockitColors.onPlum, labelColor = PockitColors.onPlumMuted)
            PockitHeroStat("Active", "${state.bills.size}", Modifier.weight(1f), valueColor = PockitColors.onPlum, labelColor = PockitColors.onPlumMuted)
            PockitHeroStat("Per year", Money.compact(yearly), Modifier.weight(1f), valueColor = PockitColors.onPlum, labelColor = PockitColors.onPlumMuted)
        }
    }
}

/** Tone colours (container, accent) for a bill status. */
@Composable
internal fun billToneColors(status: BillStatus): Pair<Color, Color> = when (status) {
    BillStatus.OVERDUE -> PockitColors.dangerSoft to PockitColors.danger
    BillStatus.DUE_TODAY, BillStatus.DUE_SOON -> PockitColors.warningSoft to PockitColors.warning
    BillStatus.UPCOMING -> PockitColors.elevated to PockitColors.textMuted
}

/** Active bill card: category tile, name, cycle + date, amount, status pill and a round "paid" tick. */
@Composable
private fun BillRow(bill: BillUi, dateText: String, busy: Boolean, onClick: () -> Unit, onPay: () -> Unit) {
    val (soft, accent) = billToneColors(bill.status)
    Surface(onClick = onClick, shape = PockitRadius.cardShape, color = PockitColors.surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            PockitIconTile(
                billIcon(bill.entity.category), size = 44.dp,
                container = if (bill.status == BillStatus.UPCOMING) PockitColors.elevated else soft,
                tint = if (bill.status == BillStatus.UPCOMING) PockitColors.text else accent
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(bill.entity.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = PockitColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${bill.cycle.label} · $dateText", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, maxLines = 1)
                Surface(shape = PockitRadius.pillShape, color = soft, modifier = Modifier.padding(top = 2.dp)) {
                    Text(
                        billDueLabel(bill.daysUntil),
                        Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        color = if (bill.status == BillStatus.UPCOMING) PockitColors.textMuted else accent
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.format(bill.entity.amountPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.text, maxLines = 1)
                Text(bill.cycle.shortLabel, style = MaterialTheme.typography.labelSmall, color = PockitColors.textMuted)
            }
            PayTick(busy = busy, highlighted = bill.status != BillStatus.UPCOMING, onClick = onPay)
        }
    }
}

/** Round "mark paid" button: yellow when the bill is due, beige otherwise; pulses while saving. */
@Composable
private fun PayTick(busy: Boolean, highlighted: Boolean, onClick: () -> Unit) {
    val motion by MotionSettings.enabled.collectAsState()
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(busy, motion) {
        if (busy && motion) while (true) {
            pulse.animateTo(.86f, tween(260)); pulse.animateTo(1f, M3Spring.bouncy())
        } else pulse.snapTo(1f)
    }
    Surface(
        onClick = { if (!busy) onClick() },
        shape = CircleShape,
        color = if (highlighted) PockitColors.primary else PockitColors.elevated,
        contentColor = if (highlighted) PockitColors.onPrimary else PockitColors.text,
        modifier = Modifier.size(44.dp).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
            .semantics { contentDescription = "Mark paid" }
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, null, Modifier.size(22.dp)) }
    }
}

/** Paused bill: muted row with a Resume action. */
@Composable
private fun PausedBillRow(bill: BillUi, onClick: () -> Unit, onResume: () -> Unit) {
    Surface(onClick = onClick, shape = PockitRadius.cardShape, color = PockitColors.surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            PockitIconTile(Icons.Outlined.PauseCircle, size = 44.dp, tint = PockitColors.textMuted)
            Column(Modifier.weight(1f)) {
                Text(bill.entity.title, style = MaterialTheme.typography.titleMedium, color = PockitColors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${Money.format(bill.entity.amountPaise)} ${bill.cycle.shortLabel} · no reminders", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            TextButton(onClick = onResume, colors = pockitTextButtonColors()) { Text("Resume", fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Quick-start chips under the empty state. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetChips(onPick: (String, String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
        Text("Popular to start with", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = PockitColors.textMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            BillPresets.forEachIndexed { i, (title, category) ->
                PockitFilterPill(title, selected = false, onClick = { onPick(title, category) }, modifier = Modifier.billEntrance(i + 1, true))
            }
        }
    }
}

/**
 * Money-tab card: monthly commitment and the next due bill, or an invitation to add one.
 * Tone follows the most urgent bill.
 */
@Composable
fun BillsToolCard(state: BillsUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val next = state.next
    val (soft, accent) = next?.let { billToneColors(it.status) } ?: (PockitColors.elevated to PockitColors.textMuted)
    val shown = rememberCountUpPaise(state.monthlyTotalPaise)
    Surface(onClick = onClick, color = PockitColors.surface, shape = PockitRadius.cardShape, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(PockitSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            PockitIconTile(Icons.AutoMirrored.Outlined.ReceiptLong, container = if (next == null || next.status == BillStatus.UPCOMING) PockitColors.elevated else soft, tint = if (next == null || next.status == BillStatus.UPCOMING) PockitColors.text else accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Bills & subscriptions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = PockitColors.textMuted)
                if (state.isEmpty) {
                    Text("Never miss a due date", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.text)
                    Text("Add rent, Wi-Fi, OTT and more", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Money.format(shown), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = PockitColors.text, maxLines = 1)
                        Text(" /month", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Text(
                        next?.let { "${it.entity.title} · ${billDueLabel(it.daysUntil).lowercase()}" } ?: "All bills paused",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (next != null && next.status != BillStatus.UPCOMING) accent else PockitColors.textMuted,
                        fontWeight = if (next != null && next.status != BillStatus.UPCOMING) FontWeight.SemiBold else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = PockitColors.textMuted)
        }
    }
}

/** Home attention card for the next bill; shown only when one is overdue or due within a week. */
@Composable
fun NextBillHomeCard(state: BillsUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val next = state.next?.takeIf { it.daysUntil <= 7 } ?: return
    val more = state.bills.count { it.daysUntil <= 7 } - 1
    PockitStatusBanner(
        icon = billIcon(next.entity.category),
        title = "${next.entity.title} ${Money.format(next.entity.amountPaise)} · ${billDueLabel(next.daysUntil).lowercase()}",
        message = if (more > 0) "+$more more bill${if (more == 1) "" else "s"} this week. Tap to review." else "Tap to mark it paid or see all bills.",
        tone = when (next.status) {
            BillStatus.OVERDUE -> PockitTone.Danger
            BillStatus.DUE_TODAY, BillStatus.DUE_SOON -> PockitTone.Warning
            BillStatus.UPCOMING -> PockitTone.Neutral
        },
        onClick = onClick,
        modifier = modifier
    )
}

/** Day label for the form ("Thu, 12 Dec"). */
internal fun billDateLabel(millis: Long, locale: Locale): String = SimpleDateFormat("EEE, d MMM yyyy", locale).format(Date(millis))
