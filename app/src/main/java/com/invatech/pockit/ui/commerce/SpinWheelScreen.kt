package com.invatech.pockit.ui.commerce

/*
 * Daily Lucky Spin: an 8-segment, coins-only wheel. The server picks the segment and owns the
 * rolling 24-hour cooldown (GamificationRepository.spinCoinWheel); this screen only animates to the
 * result. Extra spins come from an optional rewarded ad (BONUS_SPIN placement, daily capped).
 * Ticks use haptics; with animations off the wheel snaps to the result and confetti is skipped.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.ads.AdManager
import com.invatech.pockit.data.ads.RewardedCoinController
import com.invatech.pockit.data.gamification.RewardPlacement
import com.invatech.pockit.data.gamification.SpinWheel
import com.invatech.pockit.ui.common.design.ErrorState
import com.invatech.pockit.ui.common.design.LoadingState
import com.invatech.pockit.ui.common.design.PockitPushedScreen
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.common.rememberOnline
import com.invatech.pockit.ui.home.GamificationViewModel
import com.invatech.pockit.ui.home.SpinOutcome
import com.invatech.pockit.ui.theme.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private val SpinEaseOut = CubicBezierEasing(0.12f, 0.82f, 0.22f, 1f)
private const val SEGMENT_SWEEP = 360f / 8

@Composable
fun SpinWheelScreen(
    onBack: () -> Unit,
    gamificationViewModel: GamificationViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val state by gamificationViewModel.uiState.collectAsState()
    val motion by MotionSettings.enabled.collectAsState()
    val online = rememberOnline()
    val adsReady by AdManager.adsReady.collectAsState()
    val adController = remember { RewardedCoinController() }
    val adState by adController.state.collectAsState()
    val haptics = LocalHapticFeedback.current

    DisposableEffect(adController) { onDispose { adController.close() } }
    LaunchedEffect(adsReady, online) { if (adsReady && online) adController.load() }

    val rotation = remember { Animatable(0f) }
    var landedOutcomeId by rememberSaveable { mutableLongStateOf(0L) }
    var result by remember { mutableStateOf<SpinOutcome?>(null) }
    val outcome = state.spinOutcome
    val waiting = state.spinning && outcome == null

    // Free-wheel while the server decides.
    LaunchedEffect(waiting, motion) {
        if (!waiting || !motion) return@LaunchedEffect
        while (isActive) rotation.animateTo(rotation.value + 360f, tween(700, easing = LinearEasing))
    }
    // Land on the server-chosen segment with a long ease-out.
    LaunchedEffect(outcome?.id) {
        val target = outcome ?: return@LaunchedEffect
        if (target.id == landedOutcomeId) {
            gamificationViewModel.onSpinLanded()
            return@LaunchedEffect
        }
        val jitter = Random.nextFloat() * SEGMENT_SWEEP * 0.5f - SEGMENT_SWEEP * 0.25f
        // The pointer must show the awarded prize. A prize missing from this wheel (outdated backend)
        // stops on a divider rather than on a different number.
        val desired = target.segmentIndex
            ?.let { normalize(-(it * SEGMENT_SWEEP + SEGMENT_SWEEP / 2f) + jitter) }
            ?: normalize(-(Random.nextInt(SpinWheel.segments.size) * SEGMENT_SWEEP))
        val delta = normalize(desired - normalize(rotation.value))
        val end = rotation.value + delta + if (motion) 360f * 5 else 0f
        if (motion) rotation.animateTo(end, tween(4_200, easing = SpinEaseOut)) else rotation.snapTo(end)
        landedOutcomeId = target.id
        gamificationViewModel.onSpinLanded()
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        result = target
    }
    // A haptic tick each time a segment boundary passes the pointer.
    LaunchedEffect(Unit) {
        snapshotFlow { floor(rotation.value / SEGMENT_SWEEP).toInt() }
            .distinctUntilChanged()
            .drop(1)
            .collect { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }
    // Ad closed without a reward: nothing to claim.
    LaunchedEffect(adState.showing) {
        if (!adState.showing && !state.actionInProgress && state.pendingAdSessionId != null) gamificationViewModel.cancelPendingAd()
    }

    val remaining = rememberServerCountdown(state.progress.spinNextAtMillis)
    val busy = state.actionInProgress || (outcome != null && outcome.id != landedOutcomeId)
    val freeReady = remaining == 0L && state.progress.synced

    PockitPushedScreen(
        title = "Daily Lucky Spin",
        subtitle = "Coins only · one free spin every 24 hours",
        onBack = onBack,
        actions = { CoinPill(state.displayCoins) }
    ) {
        when {
            state.loading -> LoadingState(label = "Loading your spin…")
            !state.progress.synced && state.errorMessage != null -> Box(Modifier.padding(PockitSpacing.screen)) {
                ErrorState(state.errorMessage!!, onRetry = gamificationViewModel::retry)
            }
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PockitSpacing.xl)
            ) {
                Box {
                    CoinWheel(rotation = rotation.value, glowing = motion && (busy || freeReady))
                    // Momo and Suzu watch from the wheel's empty corners and cheer when it lands.
                    val cheer = result?.id
                    com.invatech.pockit.ui.common.mascot.Momo(
                        Modifier.align(Alignment.BottomStart).size(64.dp),
                        mood = when {
                            busy -> com.invatech.pockit.ui.common.mascot.MomoMood.EXCITED
                            else -> com.invatech.pockit.ui.common.mascot.MomoMood.HAPPY
                        },
                        celebrateKey = cheer
                    )
                    com.invatech.pockit.ui.common.mascot.Suzu(
                        Modifier.align(Alignment.BottomEnd).size(72.dp),
                        mood = when {
                            busy -> com.invatech.pockit.ui.common.mascot.SuzuMood.SURPRISED
                            cheer != null -> com.invatech.pockit.ui.common.mascot.SuzuMood.CELEBRATING
                            remaining > 0 -> com.invatech.pockit.ui.common.mascot.SuzuMood.SLEEPY
                            else -> com.invatech.pockit.ui.common.mascot.SuzuMood.WELCOME
                        },
                        celebrateKey = cheer
                    )
                }

                if (!online) ErrorState("You're offline. Connect to spin the wheel.")
                state.errorMessage?.let { ErrorState(it) }

                Button(
                    onClick = gamificationViewModel::spinWheel,
                    enabled = online && freeReady && !busy,
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                    shape = PockitRadius.pillShape,
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = PockitElevation.raised)
                ) {
                    when {
                        busy -> Text("Spinning…", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        remaining > 0 -> {
                            Icon(Icons.Outlined.Schedule, null)
                            Spacer(Modifier.width(PockitSpacing.sm))
                            Text(
                                "Next spin in ${formatCountdown(remaining)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                        else -> {
                            Icon(Icons.Outlined.Casino, null, Modifier.size(28.dp))
                            Spacer(Modifier.width(PockitSpacing.sm))
                            Text("SPIN", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                        }
                    }
                }

                if (remaining > 0 && adsReady) {
                    OutlinedButton(
                        onClick = {
                            if (adState.ready && activity != null) {
                                gamificationViewModel.prepareAd(RewardPlacement.BONUS_SPIN) { sessionId ->
                                    adController.show(activity) { gamificationViewModel.claimCoinAd(sessionId) }
                                }
                            } else adController.load()
                        },
                        enabled = online && !busy && !adState.loading && !adState.showing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = PockitIconSize.touchTarget),
                        colors = pockitOutlinedButtonColors()
                    ) {
                        Icon(Icons.Outlined.PlayCircle, null)
                        Spacer(Modifier.width(PockitSpacing.sm))
                        Text(when {
                            adState.showing -> "Ad playing…"
                            adState.loading -> "Loading ad…"
                            adState.ready -> "Watch an ad for a bonus spin"
                            else -> "Load bonus-spin ad"
                        })
                    }
                    adState.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = PockitColors.danger, textAlign = TextAlign.Center) }
                }

                PrizeTable()

                Text(
                    "Prizes are picked securely on our server. Up to ${SpinWheel.MAX_BONUS_SPINS_PER_DAY} bonus spins a day. Coins have no cash value.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PockitColors.textSubtle,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    result?.let { won ->
        SpinResultDialog(won, celebrate = motion) {
            result = null
            gamificationViewModel.consumeSpinOutcome()
        }
    }
}

private fun normalize(angle: Float): Float = ((angle % 360f) + 360f) % 360f

/** The wheel: glow, rim with bulbs, alternating yellow/cream segments, hub and pointer. */
@Composable
private fun CoinWheel(rotation: Float, glowing: Boolean) {
    val segmentA = PockitColors.primary
    val segmentB = PockitColors.primarySoft
    val labelA = PockitColors.onPrimary
    val labelB = PockitColors.onPrimarySoft
    val rim = PockitColors.brandText
    val bulbOn = PockitColors.accent
    val bulbOff = PockitColors.surface
    val divider = PockitColors.surface
    val hub = PockitColors.surface
    val pointer = PockitColors.text
    val density = LocalDensity.current
    val labelPaint = remember(density) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textSize = with(density) { 20.sp.toPx() }
        }
    }
    val captionPaint = remember(density) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = with(density) { 10.sp.toPx() }
        }
    }
    val twinkle = if (glowing) {
        rememberInfiniteTransition(label = "rim").animateFloat(0f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "bulbs").value
    } else 0f
    val prizes = SpinWheel.segments

    Box(
        Modifier.size(320.dp).semantics { contentDescription = "Prize wheel with ${prizes.joinToString()} coin segments" },
        contentAlignment = Alignment.Center
    ) {
        // Glow + rim + bulbs (static, does not rotate).
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(
                Brush.radialGradient(listOf(segmentA.copy(alpha = if (glowing) .55f else .3f), segmentA.copy(alpha = 0f)), center, radius),
                radius
            )
            val rimRadius = radius * .86f
            drawCircle(rim, rimRadius)
            drawCircle(segmentA.copy(alpha = .6f), rimRadius, style = Stroke(width = 3.dp.toPx()))
            val bulbs = 16
            repeat(bulbs) { index ->
                val angle = (index * 360f / bulbs - 90f) * PI.toFloat() / 180f
                val lit = (index % 2 == 0) xor (twinkle > .5f)
                val ring = rimRadius - 7.dp.toPx()
                drawCircle(
                    if (lit) bulbOn else bulbOff.copy(alpha = .7f),
                    radius = 3.5.dp.toPx(),
                    center = Offset(center.x + cos(angle) * ring, center.y + sin(angle) * ring)
                )
            }
        }
        // Rotating segments.
        Canvas(Modifier.size(244.dp).graphicsLayer { rotationZ = rotation }) {
            val radius = size.minDimension / 2f
            prizes.forEachIndexed { index, coins ->
                val start = -90f + index * SEGMENT_SWEEP
                val even = index % 2 == 0
                drawArc(if (even) segmentA else segmentB, start, SEGMENT_SWEEP, useCenter = true)
                rotate(start + SEGMENT_SWEEP / 2f + 90f, center) {
                    labelPaint.color = (if (even) labelA else labelB).toArgb()
                    captionPaint.color = (if (even) labelA else labelB).copy(alpha = .75f).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(coins.toString(), center.x, center.y - radius * .66f, labelPaint)
                    drawContext.canvas.nativeCanvas.drawText("COINS", center.x, center.y - radius * .66f + 12.sp.toPx(), captionPaint)
                }
            }
            repeat(prizes.size) { index ->
                val angle = (-90f + index * SEGMENT_SWEEP) * PI.toFloat() / 180f
                drawLine(divider.copy(alpha = .8f), center, Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius), 2.dp.toPx())
            }
        }
        // Hub.
        Surface(shape = CircleShape, color = hub, shadowElevation = PockitElevation.raised, border = BorderStroke(3.dp, rim)) {
            Icon(Icons.Outlined.MonetizationOn, null, Modifier.padding(PockitSpacing.md).size(30.dp), tint = rim)
        }
        // Pointer at 12 o'clock.
        Canvas(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).size(30.dp, 36.dp)) {
            val path = Path().apply {
                moveTo(size.width / 2f, size.height)
                lineTo(0f, 0f)
                lineTo(size.width, 0f)
                close()
            }
            drawPath(path, pointer)
            drawCircle(segmentA, radius = 4.dp.toPx(), center = Offset(size.width / 2f, size.height * .3f))
        }
    }
}

@Composable
private fun PrizeTable() {
    Surface(shape = PockitRadius.cardShape, color = PockitColors.elevated, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            Text("Prizes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs), modifier = Modifier.fillMaxWidth()) {
                SpinWheel.segments.sorted().forEach { coins ->
                    Surface(shape = PockitRadius.pillShape, color = PockitColors.surface, modifier = Modifier.weight(1f)) {
                        Text(
                            coins.toString(),
                            Modifier.padding(vertical = PockitSpacing.xs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = PockitColors.text
                        )
                    }
                }
            }
            Text("Smaller prizes are more common; 250 is the jackpot.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
        }
    }
}

@Composable
private fun SpinResultDialog(outcome: SpinOutcome, celebrate: Boolean, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Box(contentAlignment = Alignment.Center) {
            Surface(shape = PockitRadius.heroShape, color = PockitColors.surface, shadowElevation = PockitElevation.raised) {
                Column(
                    Modifier.padding(PockitSpacing.xxl).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
                ) {
                    Surface(shape = CircleShape, color = PockitColors.primary, modifier = Modifier.size(84.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.MonetizationOn, null, Modifier.size(48.dp), tint = PockitColors.onPrimary)
                        }
                    }
                    Text(if (outcome.bonus) "Bonus spin win!" else "You won!", style = MaterialTheme.typography.titleMedium, color = PockitColors.textMuted)
                    Text("+${outcome.reward} coins", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = PockitColors.text)
                    Text("Added to your balance.", style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
                    Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = PockitIconSize.touchTarget)) {
                        Text("Collect", fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (celebrate) Confetti(Modifier.matchParentSize())
        }
    }
}

private class ConfettiPiece(val x: Float, val delay: Float, val speed: Float, val drift: Float, val spin: Float, val size: Float, val color: Color)

/** One-shot confetti burst falling over the result card. */
@Composable
private fun Confetti(modifier: Modifier) {
    val colors = PockitColors.chart + PockitColors.primary + PockitColors.accent
    val pieces = remember(colors) {
        List(56) {
            ConfettiPiece(
                x = Random.nextFloat(), delay = Random.nextFloat() * .25f, speed = .7f + Random.nextFloat() * .6f,
                drift = Random.nextFloat() * 2f - 1f, spin = Random.nextFloat() * 720f - 360f,
                size = 5f + Random.nextFloat() * 6f, color = colors[it % colors.size]
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2_200, easing = LinearEasing)) }
    Canvas(modifier) {
        val t = progress.value
        pieces.forEach { piece ->
            val local = ((t - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val y = -20f + local * piece.speed * size.height * 1.1f
            val x = piece.x * size.width + sin(local * 6f + piece.drift * 3f) * 18.dp.toPx() * piece.drift
            val side = piece.size.dp.toPx()
            rotate(piece.spin * local, Offset(x, y)) {
                drawRect(piece.color.copy(alpha = 1f - local * .6f), Offset(x - side / 2f, y - side / 4f), androidx.compose.ui.geometry.Size(side, side / 2f))
            }
        }
    }
}
