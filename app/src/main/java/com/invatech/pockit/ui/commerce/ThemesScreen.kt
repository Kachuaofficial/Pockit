package com.invatech.pockit.ui.commerce

/*
 * Themes: every Store theme with its state (active, owned, unlockable, level-locked), a live preview
 * rendered with the theme's real palette, and apply / unlock actions. Unlocks are server-validated
 * (coins via unlockTheme, or a THEME_UNLOCK rewarded ad) and stored on the gamification profile; the
 * selected theme is a synced account preference (ThemeSettings.storeTheme).
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.ads.AdManager
import com.invatech.pockit.data.ads.RewardedCoinController
import com.invatech.pockit.data.gamification.RewardPlacement
import com.invatech.pockit.data.gamification.StoreTheme
import com.invatech.pockit.data.gamification.ThemeAvailability
import com.invatech.pockit.data.gamification.availability
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.LoadingState
import com.invatech.pockit.ui.common.design.PockitPushedScreen
import com.invatech.pockit.ui.common.rememberOnline
import com.invatech.pockit.ui.home.GamificationViewModel
import com.invatech.pockit.ui.theme.*

@Composable
fun ThemesScreen(
    onBack: () -> Unit,
    gamificationViewModel: GamificationViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val state by gamificationViewModel.uiState.collectAsState()
    val activeId by ThemeSettings.storeTheme.collectAsState()
    val active = StoreTheme.fromId(activeId)
    val online = rememberOnline()
    val adsReady by AdManager.adsReady.collectAsState()
    val adController = remember { RewardedCoinController() }
    val adState by adController.state.collectAsState()
    var previewId by rememberSaveable { mutableStateOf(activeId) }
    var confirmPurchase by remember { mutableStateOf<StoreTheme?>(null) }
    val preview = StoreTheme.fromId(previewId)
    val owned = state.progress.unlockedThemes
    val xp = state.progress.xp

    DisposableEffect(adController) { onDispose { adController.close() } }
    LaunchedEffect(adsReady, online) { if (adsReady && online) adController.load() }
    LaunchedEffect(adState.showing) {
        if (!adState.showing && !state.actionInProgress && state.pendingAdSessionId != null) gamificationViewModel.cancelPendingAd()
    }

    // The theme the user is unlocking; once it shows up as owned, Momo celebrates full-screen.
    var unlocking by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(owned, unlocking) {
        val id = unlocking ?: return@LaunchedEffect
        if (id in owned) {
            unlocking = null
            com.invatech.pockit.ui.common.mascot.MomoMoments.show(
                "${StoreTheme.fromId(id).title} unlocked!", "It's yours to keep on this account.", coins = false,
                suzu = com.invatech.pockit.ui.common.mascot.SuzuMood.CELEBRATING
            )
        }
    }

    fun apply(theme: StoreTheme) = ThemeSettings.setStoreTheme(context, theme.name)
    fun watchAd(theme: StoreTheme) {
        unlocking = theme.name
        if (adState.ready && activity != null) {
            gamificationViewModel.prepareAd(RewardPlacement.THEME_UNLOCK, theme) { sessionId ->
                adController.show(activity) { gamificationViewModel.claimCoinAd(sessionId) }
            }
        } else adController.load()
    }

    PockitPushedScreen(
        title = "Themes",
        subtitle = "${owned.count { it != StoreTheme.SUNSHINE.name } + 1} of ${StoreTheme.entries.size} unlocked",
        onBack = onBack,
        actions = { CoinPill(state.progress.coins) }
    ) {
        if (state.loading) {
            LoadingState(label = "Loading themes…")
            return@PockitPushedScreen
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = PockitSpacing.screen, end = PockitSpacing.screen, top = PockitSpacing.sm, bottom = PockitSpacing.xxxl),
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            item(key = "preview", span = { GridItemSpan(maxLineSpan) }) {
                val availability = preview.availability(active, owned, xp)
                ThemePreview(
                    theme = preview,
                    availability = availability,
                    busy = state.unlockingTheme == preview,
                    canAfford = state.progress.coins >= preview.coins,
                    adAvailable = preview.adUnlock && online && adsReady && !adState.loading && !adState.showing,
                    online = online,
                    actionsEnabled = !state.actionInProgress,
                    onApply = { apply(preview) },
                    onBuy = { confirmPurchase = preview },
                    onWatchAd = { watchAd(preview) }
                )
            }
            if (!state.progress.synced && state.errorMessage != null) {
                item(key = "sync-error", span = { GridItemSpan(maxLineSpan) }) {
                    ErrorState(state.errorMessage!!, onRetry = gamificationViewModel::retry)
                }
            } else {
                state.errorMessage?.let { item(key = "error", span = { GridItemSpan(maxLineSpan) }) { ErrorState(it) } }
            }
            state.rewardMessage?.let { message ->
                item(key = "reward", span = { GridItemSpan(maxLineSpan) }) {
                    Text(message, color = PockitColors.success, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            if (!online) item(key = "offline", span = { GridItemSpan(maxLineSpan) }) {
                ErrorState("You're offline. Owned themes still apply; unlocking needs a connection.")
            }
            items(StoreTheme.entries, key = { it.name }) { theme ->
                ThemeTile(
                    theme = theme,
                    availability = theme.availability(active, owned, xp),
                    selected = theme == preview,
                    onClick = { previewId = theme.name }
                )
            }
        }
    }

    confirmPurchase?.let { theme ->
        AlertDialog(
            onDismissRequest = { confirmPurchase = null },
            icon = { Icon(Icons.Outlined.MonetizationOn, null, tint = PockitColors.brandText) },
            title = { Text("Unlock ${theme.title}?") },
            text = { Text("This spends ${formatCount(theme.coins.toLong())} of your ${formatCount(state.progress.coins)} coins. The theme stays unlocked on this account.") },
            confirmButton = {
                Button(onClick = { confirmPurchase = null; unlocking = theme.name; gamificationViewModel.unlockThemeWithCoins(theme) }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { confirmPurchase = null }, colors = pockitTextButtonColors()) { Text("Cancel") } }
        )
    }
}

/** Large preview drawn with the theme's own palette, plus the main action for its state. */
@Composable
private fun ThemePreview(
    theme: StoreTheme,
    availability: ThemeAvailability,
    busy: Boolean,
    canAfford: Boolean,
    adAvailable: Boolean,
    online: Boolean,
    actionsEnabled: Boolean,
    onApply: () -> Unit,
    onBuy: () -> Unit,
    onWatchAd: () -> Unit
) {
    val palette = pockitPaletteFor(theme.name, PockitColors.isDark)
    Surface(shape = PockitRadius.heroShape, color = PockitColors.surface, border = BorderStroke(1.dp, PockitColors.border)) {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(theme.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(theme.tagline, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                }
                AvailabilityBadge(theme, availability)
            }
            // Mini Home mock rendered with the previewed palette.
            CompositionLocalProvider(
                LocalPockitPalette provides palette,
                com.invatech.pockit.ui.theme.LocalMascotSkin provides remember(theme) { com.invatech.pockit.ui.theme.MascotSkins.forTheme(theme.name) }
            ) {
                MiniHomePreview()
            }
            when (availability) {
                ThemeAvailability.ACTIVE -> OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(PockitIconSize.md))
                    Spacer(Modifier.width(PockitSpacing.sm))
                    Text("Currently applied")
                }
                ThemeAvailability.OWNED -> Button(onClick = onApply, modifier = Modifier.fillMaxWidth().heightIn(min = PockitIconSize.touchTarget)) {
                    Text("Apply theme", fontWeight = FontWeight.Bold)
                }
                ThemeAvailability.LEVEL_LOCKED -> OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Lock, null, Modifier.size(PockitIconSize.md))
                    Spacer(Modifier.width(PockitSpacing.sm))
                    Text("Reach Level ${theme.minLevel} to unlock")
                }
                ThemeAvailability.UNLOCKABLE -> Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    Button(
                        onClick = onBuy,
                        enabled = online && canAfford && actionsEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = PockitIconSize.touchTarget)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = PockitColors.onPrimary)
                        } else {
                            Icon(Icons.Outlined.MonetizationOn, null, Modifier.size(PockitIconSize.md))
                            Spacer(Modifier.width(PockitSpacing.sm))
                            Text(if (canAfford) "Unlock for ${formatCount(theme.coins.toLong())} coins" else "Need ${formatCount(theme.coins.toLong())} coins", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (theme.adUnlock) OutlinedButton(
                        onClick = onWatchAd,
                        enabled = adAvailable && actionsEnabled,
                        modifier = Modifier.fillMaxWidth(),
                        colors = pockitOutlinedButtonColors()
                    ) {
                        Icon(Icons.Outlined.PlayCircle, null, Modifier.size(PockitIconSize.md))
                        Spacer(Modifier.width(PockitSpacing.sm))
                        Text("Or watch an ad to unlock")
                    }
                }
            }
        }
    }
}

/** Small balance card + quick actions + list row, all from the previewed palette. */
@Composable
private fun MiniHomePreview() {
    val p = LocalPockitPalette.current
    Column(
        Modifier.fillMaxWidth().background(p.background, PockitRadius.cardShape).padding(PockitSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
    ) {
        Row(
            Modifier.fillMaxWidth().background(p.hero, PockitRadius.cardShape).padding(PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Total balance", style = MaterialTheme.typography.labelMedium, color = p.onHeroMuted)
                Text(Money.format(4_520_000L), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = p.onHero)
            }
            // Momo and Suzu in this theme's colours.
            com.invatech.pockit.ui.common.mascot.Momo(Modifier.size(44.dp), interactive = false, contentDescription = "")
            com.invatech.pockit.ui.common.mascot.Suzu(Modifier.size(50.dp), mood = com.invatech.pockit.ui.common.mascot.SuzuMood.WELCOME, interactive = false, contentDescription = "")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            PreviewChip(Icons.Outlined.Remove, "Expense", p.primarySoft, p.onPrimarySoft, Modifier.weight(1f))
            PreviewChip(Icons.Outlined.Add, "Income", p.primary, p.onPrimary, Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth().background(p.surface, PockitRadius.tileShape).padding(PockitSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(28.dp).background(p.elevated, CircleShape))
            Spacer(Modifier.width(PockitSpacing.sm))
            Text("Groceries", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = p.text)
            Text("View", style = MaterialTheme.typography.labelLarge, color = p.brandText, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PreviewChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, container: Color, content: Color, modifier: Modifier) {
    Row(
        modifier.background(container, PockitRadius.pillShape).padding(vertical = PockitSpacing.sm),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(PockitIconSize.sm), tint = content)
        Spacer(Modifier.width(PockitSpacing.xs))
        Text(label, style = MaterialTheme.typography.labelMedium, color = content, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AvailabilityBadge(theme: StoreTheme, availability: ThemeAvailability) {
    when (availability) {
        ThemeAvailability.ACTIVE -> StatusBadge("Active", PockitColors.successSoft, PockitColors.success, Icons.Outlined.CheckCircle)
        ThemeAvailability.OWNED -> StatusBadge("Owned", PockitColors.primarySoft, PockitColors.onPrimarySoft)
        ThemeAvailability.UNLOCKABLE -> StatusBadge("${formatCount(theme.coins.toLong())} coins", PockitColors.elevated, PockitColors.text, Icons.Outlined.MonetizationOn)
        ThemeAvailability.LEVEL_LOCKED -> StatusBadge("Level ${theme.minLevel}", PockitColors.elevated, PockitColors.textMuted, Icons.Outlined.Lock)
    }
}

@Composable
private fun ThemeTile(theme: StoreTheme, availability: ThemeAvailability, selected: Boolean, onClick: () -> Unit) {
    val dark = PockitColors.isDark
    val palette = remember(theme, dark) { pockitPaletteFor(theme.name, dark) }
    val locked = availability == ThemeAvailability.LEVEL_LOCKED
    Surface(
        onClick = onClick,
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) PockitColors.brandText else PockitColors.border),
        modifier = Modifier.semantics {
            this.selected = selected
            contentDescription = "${theme.title}, ${availability.name.lowercase().replace('_', ' ')}"
        }
    ) {
        Column(Modifier.padding(PockitSpacing.md), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            Box(
                Modifier.fillMaxWidth().height(64.dp)
                    .background(Brush.linearGradient(palette.heroGradient), PockitRadius.tileShape),
                contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                    listOf(palette.primary, palette.primarySoft, palette.brandText).forEach { swatch ->
                        Box(Modifier.size(18.dp).background(palette.surface, CircleShape).padding(2.dp).background(swatch, CircleShape))
                    }
                }
                if (locked) Box(
                    Modifier.matchParentSize().background(PockitColors.scrim.copy(alpha = .35f), PockitRadius.tileShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(32.dp).background(PockitColors.surface, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Lock, null, Modifier.size(PockitIconSize.sm), tint = PockitColors.text)
                    }
                }
            }
            Text(theme.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            AvailabilityBadge(theme, availability)
        }
    }
}
