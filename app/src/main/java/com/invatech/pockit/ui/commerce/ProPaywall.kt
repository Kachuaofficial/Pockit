package com.invatech.pockit.ui.commerce

/*
 * Pockit Pro paywall: full-screen dialog with Momo, the Pro benefits, a Yearly/Monthly plan picker
 * (prices come only from Google Play via ProSubscriptionManager) and one checkout button.
 * Opened from the Store's Pro banner, or by ProPaywallHost on Home when ProPaywallPolicy allows
 * (never on early opens, during the intro or after a deep link; cooldown and back-off after closes).
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.invatech.pockit.data.billing.ProBillingState
import com.invatech.pockit.data.billing.ProPaywallPolicy
import com.invatech.pockit.data.billing.ProPaywallStore
import com.invatech.pockit.data.billing.ProPlan
import com.invatech.pockit.data.billing.ProPlanOption
import com.invatech.pockit.data.billing.ProSubscriptionManager
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitListDivider
import com.invatech.pockit.ui.common.design.PockitListGroup
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.common.rememberOnline
import com.invatech.pockit.ui.theme.*
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

private data class ProBenefit(val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val detail: String)

private val proBenefits = listOf(
    ProBenefit(Icons.Outlined.Block, "No ads, anywhere", "No banners, no native ads, no videos to unlock things."),
    ProBenefit(Icons.Outlined.Analytics, "Advanced reports", "3, 6 and 12-month trends with category breakdowns."),
    ProBenefit(Icons.Outlined.FileDownload, "CSV export", "Download your records for any period."),
    ProBenefit(Icons.Outlined.DocumentScanner, "Receipt scanning", "Always on, with no 24-hour limit.")
)

/** Automatic pop-up on Home, gated by [ProPaywallPolicy]. Draw it after the Scaffold in PockitApp. */
@Composable
fun ProPaywallHost(onHome: Boolean, suppressed: Boolean, openedExternally: Boolean) {
    val context = LocalContext.current
    val store = remember(context) { ProPaywallStore(context) }
    val billing by ProSubscriptionManager.state.collectAsState()
    val online = rememberOnline()
    var visible by rememberSaveable { mutableStateOf(false) }
    // An intro or deep link this session means the user is busy: skip the pop-up until next time.
    var busySession by rememberSaveable { mutableStateOf(openedExternally) }
    LaunchedEffect(Unit) { store.countOpen() }
    LaunchedEffect(suppressed) { if (suppressed) busySession = true }
    val plansReady = billing.monthly != null || billing.yearly != null
    LaunchedEffect(onHome, suppressed, busySession, billing.isPro, plansReady, online) {
        if (!onHome || suppressed || busySession || visible) return@LaunchedEffect
        delay(ProPaywallPolicy.HOME_DWELL_MILLIS)
        val current = ProSubscriptionManager.state.value
        if (ProPaywallPolicy.shouldShow(
                record = store.record(),
                now = System.currentTimeMillis(),
                isPro = current.isPro,
                plansReady = current.monthly != null || current.yearly != null,
                online = online,
                shownThisSession = store.shownThisSessionFlag
            )
        ) {
            store.markShown()
            visible = true
        }
    }
    if (visible) ProPaywallDialog(onDismiss = { purchased ->
        if (!purchased) store.markDismissed()
        visible = false
    })
}

/** Full-screen paywall. [onDismiss] reports whether Pro is active when it closes. */
@Composable
fun ProPaywallDialog(onDismiss: (purchased: Boolean) -> Unit) {
    val state by ProSubscriptionManager.state.collectAsState()
    val close = { onDismiss(state.isPro == true) }
    // Purchase just went through (known free when opened, Pro now): close and play the full-screen Momo moment.
    val openedFree = remember { state.isPro == false }
    LaunchedEffect(state.isPro) {
        if (openedFree && state.isPro == true) {
            com.invatech.pockit.ui.common.mascot.MomoMoments.show("Welcome to Pockit Pro", "No ads, every tool unlocked. Thanks for backing Pockit!", suzu = com.invatech.pockit.ui.common.mascot.SuzuMood.CELEBRATING)
            onDismiss(true)
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = PockitColors.background) {
            Box(Modifier.safeDrawingPadding()) { ProPaywallContent(state = state, onClose = close) }
        }
    }
}

@Composable
private fun ProPaywallContent(state: ProBillingState, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val motion by MotionSettings.enabled.collectAsState()
    var selected by rememberSaveable { mutableStateOf(ProPlan.YEARLY) }
    val plans = listOfNotNull(state.yearly?.let { ProPlan.YEARLY to it }, state.monthly?.let { ProPlan.MONTHLY to it })
    LaunchedEffect(plans.map { it.first }) {
        if (plans.isNotEmpty() && plans.none { it.first == selected }) selected = plans.first().first
    }
    LaunchedEffect(Unit) { ProSubscriptionManager.initialize(context) }
    val isPro = state.isPro == true

    // Entrance: content rises and fades in once; a plain cut when animations are off.
    val enter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { if (motion) enter.animateTo(1f, tween(420)) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = PockitSpacing.sm, vertical = PockitSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isPro) TextButton(onClick = ProSubscriptionManager::refresh, enabled = !state.busy, colors = pockitTextButtonColors()) {
                Text("Restore")
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = PockitColors.text) }
        }
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PockitSpacing.screen)
                .graphicsLayer {
                    alpha = enter.value
                    translationY = (1f - enter.value) * 32.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.lg)
        ) {
            ProHeader(isPro)
            PockitListGroup {
                proBenefits.forEachIndexed { index, benefit ->
                    if (index > 0) PockitListDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
                    ) {
                        PockitIconTile(benefit.icon, size = 40.dp, container = PockitColors.primarySoft, tint = PockitColors.onPrimarySoft)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(benefit.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PockitColors.text)
                            Text(benefit.detail, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                        }
                    }
                }
            }
            if (!isPro) {
                when {
                    plans.isNotEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                        val savings = yearlySavingsPercent(state.yearly, state.monthly)
                        plans.forEach { (plan, option) ->
                            PlanOptionCard(
                                plan = plan,
                                option = option,
                                selected = plan == selected,
                                savingsPercent = if (plan == ProPlan.YEARLY) savings else null,
                                onSelect = { selected = plan }
                            )
                        }
                    }
                    state.checking || state.error == null -> Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                    ) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = PockitColors.primary, trackColor = PockitColors.elevated)
                        Text("Loading plans from Google Play…", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                    }
                    else -> Unit
                }
            }
            state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = PockitColors.success, textAlign = TextAlign.Center) }
            state.error?.let {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = PockitColors.danger, textAlign = TextAlign.Center)
                    if ((plans.isEmpty() || state.canRetry) && !isPro) TextButton(onClick = ProSubscriptionManager::refresh, enabled = !state.busy, colors = pockitTextButtonColors()) { Text("Try again") }
                }
            }
            Spacer(Modifier.height(PockitSpacing.xs))
        }
        // Pinned bottom action.
        Column(
            Modifier.fillMaxWidth().padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)
        ) {
            if (isPro) {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = PockitRadius.pillShape) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            } else {
                val option = plans.firstOrNull { it.first == selected }?.second
                Button(
                    onClick = { activity?.let { ProSubscriptionManager.buy(it, selected) } },
                    enabled = option != null && activity != null && !state.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = PockitRadius.pillShape
                ) {
                    if (state.busy) CircularProgressIndicator(Modifier.size(PockitIconSize.md), strokeWidth = 2.dp, color = PockitColors.onPrimary)
                    else Text(
                        when {
                            option == null -> "Continue"
                            selected == ProPlan.MONTHLY && option.introPeriod != null -> "Start for ${option.displayPrice}"
                            else -> "Continue with ${if (selected == ProPlan.YEARLY) "Yearly" else "Monthly"}"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "Cancel anytime in Google Play. Renews automatically at the price shown until canceled.",
                    style = MaterialTheme.typography.labelSmall,
                    color = PockitColors.textSubtle,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onClose, colors = pockitTextButtonColors()) { Text("Not now") }
            }
        }
    }
}

@Composable
private fun ProHeader(isPro: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(148.dp).background(PockitColors.primarySoft, CircleShape))
            Momo(
                Modifier.size(124.dp),
                mood = if (isPro) MomoMood.EXCITED else MomoMood.HAPPY,
                celebrateKey = isPro,
                contentDescription = "Momo"
            )
        }
        Surface(shape = PockitRadius.pillShape, color = PockitColors.hero, contentColor = PockitColors.onHero) {
            Row(
                Modifier.padding(horizontal = PockitSpacing.md, vertical = PockitSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs)
            ) {
                Icon(Icons.Outlined.WorkspacePremium, null, Modifier.size(PockitIconSize.sm), tint = PockitColors.primary)
                Text("POCKIT PRO", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            if (isPro) "You're on Pockit Pro" else "Your money, minus the noise",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = PockitColors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            if (isPro) "Thanks for backing Pockit. Everything below is unlocked on this account."
            else "Go ad-free and unlock every report and tool, on every device you sign in to.",
            style = MaterialTheme.typography.bodyMedium,
            color = PockitColors.textMuted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlanOptionCard(plan: ProPlan, option: ProPlanOption, selected: Boolean, savingsPercent: Int?, onSelect: () -> Unit) {
    val yearly = plan == ProPlan.YEARLY
    Surface(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) PockitColors.primary else PockitColors.border)
    ) {
        Row(
            Modifier.padding(PockitSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = PockitColors.brandText, unselectedColor = PockitColors.textMuted)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    Text(if (yearly) "Yearly" else "Monthly", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.text)
                    if (yearly && savingsPercent != null) StatusBadge("Save $savingsPercent%", PockitColors.primary, PockitColors.onPrimary)
                }
                val detail = when {
                    yearly -> perMonthPrice(option)?.let { "Just $it a month, billed yearly" } ?: "Billed once a year"
                    option.introPeriod != null && option.renewalPrice.isNotBlank() ->
                        "${option.displayPrice} for ${option.introPeriod}, then ${option.renewalPrice}/month"
                    else -> "Billed every month"
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    option.renewalPrice.ifBlank { option.displayPrice },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PockitColors.text
                )
                Text(if (yearly) "/year" else "/month", style = MaterialTheme.typography.labelSmall, color = PockitColors.textMuted)
            }
        }
    }
}

/** Whole-percent saving of the yearly plan against twelve monthly renewals, or null when unknown or none. */
internal fun yearlySavingsPercent(yearly: ProPlanOption?, monthly: ProPlanOption?): Int? {
    if (yearly == null || monthly == null) return null
    if (yearly.renewalMicros <= 0 || monthly.renewalMicros <= 0 || yearly.currencyCode != monthly.currencyCode) return null
    val fullYear = monthly.renewalMicros * 12
    val percent = ((fullYear - yearly.renewalMicros) * 100 / fullYear).toInt()
    return percent.takeIf { it in 5..90 }
}

private fun perMonthPrice(option: ProPlanOption): String? {
    if (option.renewalMicros <= 0 || option.currencyCode.isBlank()) return null
    return runCatching {
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")).apply {
            currency = Currency.getInstance(option.currencyCode)
            maximumFractionDigits = 0
        }.format(option.renewalMicros / 12 / 1_000_000.0)
    }.getOrNull()
}
