package com.invatech.pockit.ui.commerce

/*
 * Pockit Store (redesigned 2026-12-06): charcoal coin/XP hero, plum Pockit Pro banner (opens
 * ProPaywallDialog), then grouped white lists: Play and personalise (spin, themes), Earn coins and
 * Free unlocks with compact pill actions. A focused feature/widget keeps its full card on top.
 * Coin and XP balance, entry points to the daily spin wheel and the Themes screen,
 * the +200 coin rewarded ad, the one-time home-screen widget unlock, and features unlocked for 24
 * hours by watching a rewarded ad. Coins, spins, themes and the widget unlock are server-owned
 * (GamificationViewModel, WIDGET_UNLOCK placement); 24-hour feature access is local
 * (RewardedFeatureAccess).
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.ads.*
import com.invatech.pockit.data.gamification.RewardPlacement
import com.invatech.pockit.data.gamification.StoreTheme
import com.invatech.pockit.data.billing.ProSubscriptionManager
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.PockitPushedScreen
import com.invatech.pockit.ui.common.design.PockitGroupLabel
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.PockitListDivider
import com.invatech.pockit.ui.common.design.PockitListGroup
import com.invatech.pockit.ui.common.design.PockitListRow
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.common.rememberOnline
import com.invatech.pockit.ui.home.GamificationViewModel
import com.invatech.pockit.ui.theme.*
import java.text.DateFormat
import kotlinx.coroutines.launch
import java.util.Date

/**
 * Store screen. [onOpenSpin] / [onOpenThemes] are null when shown as the focused feature dialog,
 * which hides those entry cards. [focusWidget] (opened from a locked home-screen widget) moves the
 * widget unlock card to the top and highlights it.
 */
@Composable
fun PerksScreen(
    onBack: () -> Unit,
    focus: RewardedFeature? = null,
    onOpenSpin: (() -> Unit)? = null,
    onOpenThemes: (() -> Unit)? = null,
    focusWidget: Boolean = false,
    gamificationViewModel: GamificationViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val controller = remember { RewardedFeatureController() }
    val coinController = remember { RewardedCoinController() }
    // The widget unlock uses its own plain rewarded video, never the +200 coin ad.
    val widgetController = remember { RewardedFeatureController(availableToPro = true) }
    val ad by controller.state.collectAsState()
    val coinAd by coinController.state.collectAsState()
    val widgetAd by widgetController.state.collectAsState()
    val adsReady by AdManager.adsReady.collectAsState()
    val online = rememberOnline()
    val accessVersion by RewardedFeatureAccess.updates.collectAsState()
    val gamification by gamificationViewModel.uiState.collectAsState()
    val activeTheme by ThemeSettings.storeTheme.collectAsState()
    val proState by ProSubscriptionManager.state.collectAsState()

    DisposableEffect(controller, coinController, widgetController) {
        onDispose { controller.close(); coinController.close(); widgetController.close() }
    }
    LaunchedEffect(adsReady, online, proState.isPro) {
        if (adsReady && online) {
            if (proState.isPro != true) controller.load()
            coinController.load()
        }
    }
    LaunchedEffect(Unit) { ProSubscriptionManager.initialize(context) }
    val scope = rememberCoroutineScope()
    val pinSupported = remember(context) {
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            android.appwidget.AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
    }
    val widgetUnlocked = gamification.progress.widgetUnlocked
    LaunchedEffect(adsReady, online, widgetUnlocked, gamification.progress.synced) {
        if (adsReady && online && gamification.progress.synced && !widgetUnlocked) widgetController.load()
    }
    val onWatchWidget: () -> Unit = {
        if (widgetAd.ready && activity != null) {
            gamificationViewModel.prepareAd(RewardPlacement.WIDGET_UNLOCK) { sessionId ->
                widgetController.show(activity) { gamificationViewModel.claimCoinAd(sessionId) }
            }
        } else widgetController.load()
    }
    val onPinWidget: () -> Unit = {
        scope.launch {
            runCatching {
                androidx.glance.appwidget.GlanceAppWidgetManager(context)
                    .requestPinGlanceAppWidget(com.invatech.pockit.glance.PockitWidgetReceiver::class.java)
            }
        }
    }
    val widgetCard: @Composable (Boolean) -> Unit = { highlighted ->
        WidgetUnlockCard(
            unlocked = widgetUnlocked,
            checking = gamification.loading || !gamification.progress.synced,
            highlighted = highlighted,
            adState = widgetAd,
            enabled = online && adsReady && !gamification.actionInProgress && !widgetAd.loading && !widgetAd.showing,
            pinSupported = pinSupported,
            onWatch = onWatchWidget,
            onPin = onPinWidget
        )
    }
    LaunchedEffect(coinAd.showing, widgetAd.showing) {
        if (!coinAd.showing && !widgetAd.showing && !gamification.actionInProgress && gamification.pendingAdSessionId != null) gamificationViewModel.cancelPendingAd()
    }

    var showPaywall by rememberSaveable { mutableStateOf(false) }
    val isPro = proState.isPro == true
    val adBusy = ad.loading || ad.showing
    val featureEnabled = online && adsReady && !adBusy

    PockitPushedScreen(title = "Store", subtitle = "Coins, themes and free unlocks", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, bottom = PockitSpacing.xxxl, top = PockitSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            item(key = "balance") {
                StoreBalanceHeader(
                    coins = gamification.progress.coins,
                    xp = gamification.progress.xp,
                    loading = gamification.loading
                )
            }
            if (!online) item(key = "offline") {
                ErrorState("You're offline. Coins, spins and ads need an internet connection; your saved records still work.")
            }
            gamification.errorMessage?.let { message ->
                item(key = "error") { ErrorState(message, onRetry = if (gamification.progress.synced) null else gamificationViewModel::retry) }
            }
            gamification.rewardMessage?.let { message -> item(key = "reward") { RewardBanner(message) } }
            ad.error?.let { message -> item(key = "ad-error") { ErrorState(message, onRetry = controller::load) } }
            ad.message?.let { message -> item(key = "ad-message") { RewardBanner(message) } }

            // Opened for one feature (locked widget or feature dialog): its full card comes first.
            if (focusWidget) item(key = "focus-widget") { widgetCard(true) }
            focus?.let { feature ->
                item(key = "focus-${feature.name}") {
                    val expiry = remember(accessVersion, feature) { RewardedFeatureAccess.expiresAt(feature) }
                    val unlocked = remember(accessVersion, feature) { RewardedFeatureAccess.isUnlocked(feature) }
                    FeatureUnlockCard(
                        feature = feature, unlocked = unlocked, expiry = expiry, highlighted = true, adState = ad,
                        enabled = featureEnabled,
                        onWatch = { if (ad.ready && activity != null) controller.show(activity, feature) else controller.load() }
                    )
                }
            }

            item(key = "pockit-pro") { ProBanner(proState, onClick = { showPaywall = true }) }

            if (onOpenSpin != null || onOpenThemes != null) {
                item(key = "play-label") { PockitGroupLabel("Play and personalise") }
                item(key = "play") {
                    PockitListGroup {
                        if (onOpenSpin != null) {
                            val remaining = rememberServerCountdown(gamification.progress.spinNextAtMillis)
                            val ready = !gamification.loading && remaining == 0L
                            PockitListRow(
                                label = "Daily Lucky Spin",
                                description = when {
                                    gamification.loading -> "Checking your spin…"
                                    remaining > 0 -> "Next free spin in ${formatCountdown(remaining)}"
                                    else -> "Win up to 250 coins"
                                },
                                icon = Icons.Outlined.Casino,
                                onClick = onOpenSpin,
                                trailing = { StoreRowChevron(badge = if (ready) "Ready" else null) }
                            )
                        }
                        if (onOpenSpin != null && onOpenThemes != null) PockitListDivider()
                        if (onOpenThemes != null) {
                            val owned = gamification.progress.unlockedThemes.count { it != StoreTheme.SUNSHINE.name } + 1
                            PockitListRow(
                                label = "Themes",
                                description = "${StoreTheme.fromId(activeTheme).title} active · $owned of ${StoreTheme.entries.size} unlocked",
                                icon = Icons.Outlined.ColorLens,
                                onClick = onOpenThemes,
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                                        ThemeSwatchRow(limit = 4)
                                        StoreRowChevron(badge = null)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item(key = "earn-label") { PockitGroupLabel("Earn coins") }
            item(key = "earn") {
                PockitListGroup {
                    StoreActionRow(
                        icon = Icons.Outlined.PlayCircle,
                        title = "Watch an ad, get 200 coins",
                        detail = coinAd.error ?: "Up to 5 times a day",
                        detailColor = if (coinAd.error != null) PockitColors.danger else PockitColors.textMuted,
                        highlightIcon = true
                    ) {
                        StoreActionPill(
                            label = when {
                                coinAd.showing -> "Playing"
                                coinAd.loading -> "Loading"
                                else -> "+200"
                            },
                            enabled = online && adsReady && !gamification.actionInProgress && !coinAd.loading && !coinAd.showing,
                            onClick = {
                                if (coinAd.ready && activity != null) {
                                    gamificationViewModel.prepareCoinAd { sessionId ->
                                        coinController.show(activity) { gamificationViewModel.claimCoinAd(sessionId) }
                                    }
                                } else coinController.load()
                            }
                        )
                    }
                }
            }

            val listFeatures = RewardedFeature.entries.filter { it != focus }
            val listWidget = !focusWidget && onOpenSpin != null
            if (listWidget || listFeatures.isNotEmpty()) {
                item(key = "unlock-label") { PockitGroupLabel(if (isPro) "Unlocks" else "Free unlocks") }
                item(key = "unlocks") {
                    PockitListGroup {
                        if (listWidget) {
                            val checking = gamification.loading || !gamification.progress.synced
                            StoreActionRow(
                                icon = Icons.Outlined.Widgets,
                                title = "Home-screen widget",
                                detail = when {
                                    checking -> "Checking…"
                                    widgetUnlocked -> "Unlocked · balance and quick add on your home screen"
                                    else -> "Watch one ad · unlock forever"
                                },
                                detailColor = if (widgetUnlocked && !checking) PockitColors.success else PockitColors.textMuted
                            ) {
                                when {
                                    checking -> Unit
                                    widgetUnlocked && pinSupported -> StoreActionPill("Add", enabled = true, filled = false, onClick = onPinWidget)
                                    widgetUnlocked -> Icon(Icons.Outlined.CheckCircle, "Unlocked", tint = PockitColors.success)
                                    else -> StoreActionPill(
                                        label = if (widgetAd.loading || widgetAd.showing) "Loading" else "Unlock",
                                        enabled = online && adsReady && !gamification.actionInProgress && !widgetAd.loading && !widgetAd.showing,
                                        onClick = onWatchWidget
                                    )
                                }
                            }
                        }
                        listFeatures.forEachIndexed { index, feature ->
                            if (listWidget || index > 0) PockitListDivider()
                            val expiry = remember(accessVersion, feature) { RewardedFeatureAccess.expiresAt(feature) }
                            val unlocked = remember(accessVersion, feature) { RewardedFeatureAccess.isUnlocked(feature) }
                            StoreActionRow(
                                icon = when (feature) {
                                    RewardedFeature.RECEIPT_SCAN -> Icons.Outlined.DocumentScanner
                                    RewardedFeature.ADVANCED_REPORTS -> Icons.Outlined.Analytics
                                },
                                title = feature.title,
                                detail = when {
                                    isPro -> "Included with Pro"
                                    unlocked -> "Active till ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(expiry))}"
                                    else -> "Watch an ad · 24 hours"
                                },
                                detailColor = if (isPro || unlocked) PockitColors.success else PockitColors.textMuted
                            ) {
                                if (isPro) Icon(Icons.Outlined.CheckCircle, "Included", tint = PockitColors.success)
                                else StoreActionPill(
                                    label = if (adBusy) "Loading" else if (unlocked) "Extend" else "Unlock",
                                    enabled = featureEnabled,
                                    filled = !unlocked,
                                    onClick = { if (ad.ready && activity != null) controller.show(activity, feature) else controller.load() }
                                )
                            }
                        }
                    }
                }
            }
            item(key = "footnote") {
                Text(
                    "Rewarded ads are optional and closing one early gives no reward. Coins have no cash value.",
                    color = PockitColors.textSubtle,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = PockitSpacing.sm)
                )
            }
        }
    }
    if (showPaywall) ProPaywallDialog(onDismiss = { showPaywall = false })
}

/** Compact Pockit Pro entry on a plum card; opens the paywall. */
@Composable
private fun ProBanner(state: com.invatech.pockit.data.billing.ProBillingState, onClick: () -> Unit) {
    val isPro = state.isPro == true
    Surface(onClick = onClick, shape = PockitRadius.cardShape, color = PockitColors.plum, contentColor = PockitColors.onPlum) {
        Row(
            Modifier.fillMaxWidth().padding(start = PockitSpacing.md, end = PockitSpacing.lg, top = PockitSpacing.md, bottom = PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            Momo(Modifier.size(56.dp), mood = if (isPro) MomoMood.EXCITED else MomoMood.HAPPY, interactive = false, contentDescription = "Momo")
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (isPro) "Pockit Pro is active" else "Pockit Pro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.onPlum)
                Text(
                    when {
                        isPro -> "No ads. Every report and tool unlocked."
                        state.checking -> "Checking your plan…"
                        else -> "No ads · advanced reports · CSV export"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = PockitColors.onPlumMuted
                )
            }
            if (isPro) Icon(Icons.Outlined.CheckCircle, null, tint = PockitColors.primary)
            else Surface(shape = PockitRadius.pillShape, color = PockitColors.primary, contentColor = PockitColors.onPrimary) {
                Text(
                    "See plans",
                    Modifier.padding(horizontal = PockitSpacing.md, vertical = PockitSpacing.sm),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** One row inside a Store [PockitListGroup]: icon tile, title, one line of detail and a compact action. */
@Composable
private fun StoreActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
    detailColor: androidx.compose.ui.graphics.Color,
    highlightIcon: Boolean = false,
    action: @Composable () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
    ) {
        if (highlightIcon) PockitIconTile(icon, size = 40.dp, container = PockitColors.primary, tint = PockitColors.onPrimary)
        else PockitIconTile(icon, size = 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PockitColors.text)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = detailColor)
        }
        action()
    }
}

/** Small pill button for Store rows (yellow when [filled], outlined otherwise). */
@Composable
private fun StoreActionPill(label: String, enabled: Boolean, onClick: () -> Unit, filled: Boolean = true) {
    val padding = PaddingValues(horizontal = PockitSpacing.lg, vertical = PockitSpacing.xs)
    if (filled) Button(onClick = onClick, enabled = enabled, contentPadding = padding, modifier = Modifier.heightIn(min = 36.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    } else OutlinedButton(onClick = onClick, enabled = enabled, contentPadding = padding, modifier = Modifier.heightIn(min = 36.dp), colors = pockitOutlinedButtonColors()) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StoreRowChevron(badge: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
        if (badge != null) StatusBadge(badge, PockitColors.primary, PockitColors.onPrimary)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = PockitColors.textMuted)
    }
}

@Composable
private fun RewardBanner(message: String) {
    Surface(shape = PockitRadius.cardShape, color = PockitColors.successSoft) {
        Row(Modifier.fillMaxWidth().padding(PockitSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CheckCircle, null, tint = PockitColors.success)
            Spacer(Modifier.width(PockitSpacing.md))
            Text(message, style = MaterialTheme.typography.titleSmall, color = PockitColors.text)
        }
    }
}

/** Mini swatches of every Store theme's primary colour. */
@Composable
private fun ThemeSwatchRow(limit: Int = StoreTheme.entries.size) {
    val dark = PockitColors.isDark
    val border = PockitColors.surface
    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
        StoreTheme.entries.take(limit).forEach { theme ->
            val color = pockitThemeSwatch(theme.name, dark)
            Box(
                Modifier.size(20.dp)
                    .background(border, CircleShape)
                    .padding(2.dp)
                    .background(color, CircleShape)
            )
        }
    }
}

/** One-time, server-recorded unlock of the home-screen widget, then a shortcut to place it. */
@Composable
private fun WidgetUnlockCard(
    unlocked: Boolean,
    checking: Boolean,
    highlighted: Boolean,
    adState: RewardedUnlockState,
    enabled: Boolean,
    pinSupported: Boolean,
    onWatch: () -> Unit,
    onPin: () -> Unit
) {
    Surface(
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) PockitColors.primary else PockitColors.border)
    ) {
        Column(Modifier.fillMaxWidth().padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                StoreIconTile(
                    Icons.Outlined.Widgets,
                    if (unlocked) PockitColors.successSoft else PockitColors.primarySoft,
                    if (unlocked) PockitColors.success else PockitColors.onPrimarySoft
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PockitSpacing.xxs)) {
                    Text("Home-screen widget", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    when {
                        checking -> Text("Checking…", style = MaterialTheme.typography.labelMedium, color = PockitColors.textMuted)
                        unlocked -> StatusBadge("Unlocked", PockitColors.successSoft, PockitColors.success, Icons.Outlined.LockOpen)
                        else -> StatusBadge("Locked", PockitColors.elevated, PockitColors.textMuted, Icons.Outlined.Lock)
                    }
                }
            }
            Text(
                if (unlocked) "Your balance, safe-to-spend today and one-tap Add expense or income, right on your home screen."
                else "Balance, safe-to-spend today and one-tap Add expense or income on your home screen. Watch one ad to unlock it for good.",
                style = MaterialTheme.typography.bodyMedium,
                color = PockitColors.textMuted
            )
            when {
                checking -> Unit
                unlocked && pinSupported -> OutlinedButton(
                    onClick = onPin,
                    modifier = Modifier.fillMaxWidth().heightIn(min = PockitIconSize.touchTarget),
                    colors = pockitOutlinedButtonColors()
                ) { Text("Add to home screen", fontWeight = FontWeight.Bold) }
                unlocked -> Text(
                    "Long-press your home screen, tap Widgets and pick Pockit.",
                    style = MaterialTheme.typography.labelMedium,
                    color = PockitColors.success
                )
                else -> {
                    Button(onClick = onWatch, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = PockitIconSize.touchTarget)) {
                        Icon(Icons.Outlined.PlayCircle, null, Modifier.size(PockitIconSize.md))
                        Spacer(Modifier.width(PockitSpacing.sm))
                        Text(
                            when {
                                adState.showing -> "Ad playing…"
                                adState.loading -> "Loading ad…"
                                adState.ready -> "Watch ad · unlock forever"
                                else -> "Load rewarded ad"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (adState.error != null) Text(
                        "No ad is available right now, so nothing was unlocked. Tap the button to try again in a moment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PockitColors.danger
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureUnlockCard(
    feature: RewardedFeature,
    unlocked: Boolean,
    expiry: Long,
    highlighted: Boolean,
    adState: RewardedUnlockState,
    enabled: Boolean,
    onWatch: () -> Unit
) {
    val icon = when (feature) {
        RewardedFeature.RECEIPT_SCAN -> Icons.Outlined.DocumentScanner
        RewardedFeature.ADVANCED_REPORTS -> Icons.Outlined.Analytics
    }
    Surface(
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) PockitColors.primary else PockitColors.border)
    ) {
        Column(Modifier.fillMaxWidth().padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                StoreIconTile(
                    icon,
                    if (unlocked) PockitColors.successSoft else PockitColors.primarySoft,
                    if (unlocked) PockitColors.success else PockitColors.onPrimarySoft
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PockitSpacing.xxs)) {
                    Text(feature.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (unlocked) {
                        StatusBadge("Unlocked", PockitColors.successSoft, PockitColors.success, Icons.Outlined.LockOpen)
                    } else {
                        StatusBadge("Locked", PockitColors.elevated, PockitColors.textMuted, Icons.Outlined.Lock)
                    }
                }
            }
            Text(feature.description, style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
            if (unlocked) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, null, Modifier.size(PockitIconSize.sm), tint = PockitColors.success)
                Spacer(Modifier.width(PockitSpacing.xs))
                Text(
                    "Active until ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(expiry))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = PockitColors.success
                )
            }
            val label = when {
                adState.showing -> "Ad in progress…"
                adState.loading -> "Loading ad…"
                adState.ready -> if (unlocked) "Watch ad · extend 24 hours" else "Watch ad · unlock for 24 hours"
                else -> "Load rewarded ad"
            }
            if (unlocked) {
                OutlinedButton(onClick = onWatch, enabled = enabled, modifier = Modifier.fillMaxWidth(), colors = pockitOutlinedButtonColors()) {
                    Text(label)
                }
            } else {
                Button(onClick = onWatch, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.PlayCircle, null, Modifier.size(PockitIconSize.md))
                    Spacer(Modifier.width(PockitSpacing.sm))
                    Text(label, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun RewardedFeatureDialog(feature: RewardedFeature, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = PockitColors.background) {
            Box(Modifier.safeDrawingPadding()) { PerksScreen(onBack = onDismiss, focus = feature) }
        }
    }
}
