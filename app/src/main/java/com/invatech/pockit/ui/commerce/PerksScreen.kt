package com.invatech.pockit.ui.commerce

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.ads.*
import com.invatech.pockit.ui.common.rememberOnline
import com.invatech.pockit.ui.finance.PageHeading
import com.invatech.pockit.ui.home.GamificationViewModel
import com.invatech.pockit.ui.home.components.CinematicCard
import com.invatech.pockit.ui.theme.*
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PerksScreen(
    onBack: () -> Unit,
    focus: RewardedFeature? = null,
    gamificationViewModel: GamificationViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val controller = remember { RewardedFeatureController() }
    val coinController = remember { RewardedCoinController() }
    val ad by controller.state.collectAsState()
    val coinAd by coinController.state.collectAsState()
    val adsReady by AdManager.adsReady.collectAsState()
    val online = rememberOnline()
    val accessVersion by RewardedFeatureAccess.updates.collectAsState()
    val gamification by gamificationViewModel.uiState.collectAsState()

    DisposableEffect(controller, coinController) { onDispose { controller.close(); coinController.close() } }
    LaunchedEffect(adsReady, online) { if (adsReady && online) { controller.load(); coinController.load() } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            PageHeading("Pockit Store", "Your rewards and optional feature access, together.", onBack)
        }
        item {
            PockitCoinBalance(
                coins = gamification.progress.coins,
                loading = gamification.loading
            )
        }
        item {
            CoinEarningCard(
                busy = gamification.actionInProgress,
                adState = coinAd,
                adsReady = adsReady,
                online = online,
                rewardMessage = gamification.rewardMessage,
                spinReward = gamification.lastSpinReward,
                onSpin = gamificationViewModel::spinWheel,
                onWatchAd = {
                    if (coinAd.ready && activity != null) {
                        gamificationViewModel.prepareCoinAd { sessionId ->
                            coinController.show(activity) { gamificationViewModel.claimCoinAd(sessionId) }
                        }
                    } else coinController.load()
                }
            )
        }
        gamification.errorMessage?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
        item {
            Surface(
                color = PastelLilac,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, PockitPurple.copy(alpha = .2f))
            ) {
                Row(
                    Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(color = PastelYellow, shape = RoundedCornerShape(18.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, Modifier.padding(12.dp).size(28.dp), tint = PockitPurple)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Ad-supported access", style = MaterialTheme.typography.titleLarge)
                        Text("No subscription is required. Access begins after the rewarded ad is completed.", color = PockitSecondaryText)
                    }
                }
            }
        }
        if (!online) item {
            CinematicCard {
                Text("You’re offline", style = MaterialTheme.typography.titleLarge)
                Text("An internet connection is required to load ads. Core tracking and saved records remain available offline.", color = PockitSecondaryText)
            }
        }
        items(RewardedFeature.entries.sortedBy { if (it == focus) 0 else 1 }, key = { it.name }) { feature ->
            val expiry = remember(accessVersion, feature) { RewardedFeatureAccess.expiresAt(feature) }
            val unlocked = remember(accessVersion, feature) { RewardedFeatureAccess.isUnlocked(feature) }
            CinematicCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.PlayCircle,
                        null,
                        Modifier.size(28.dp),
                        tint = if (unlocked) PockitGreen else PockitOrangeDeep
                    )
                    Column(Modifier.weight(1f)) {
                        Text(feature.title, style = MaterialTheme.typography.titleLarge)
                        Text(if (unlocked) "Active until ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(expiry))}" else "Access duration: 24 hours", color = if (unlocked) PockitGreen else PockitPurple)
                    }
                }
                Text(feature.description, color = PockitSecondaryText)
                Button(
                    onClick = {
                        if (ad.ready && activity != null) controller.show(activity, feature) else controller.load()
                    },
                    enabled = online && adsReady && !ad.loading && !ad.showing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(when {
                        ad.showing -> "Ad in progress…"
                        ad.loading -> "Loading ad…"
                        ad.ready -> if (unlocked) "Watch ad · extend by 24 hours" else "Watch ad · unlock for 24 hours"
                        !adsReady -> "Rewarded ads unavailable"
                        else -> "Load rewarded ad"
                    })
                }
            }
        }
        ad.error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
        ad.message?.let { message -> item { Text(message, color = PockitGreen, style = MaterialTheme.typography.titleMedium) } }
        item {
            Text(
                "Rewarded ads are optional. Closing an ad before completion does not unlock access. Banner and native ads support the free app.",
                color = PockitMutedText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun PockitCoinBalance(coins: Long, loading: Boolean) {
    val palette = LocalFestivalTheme.current.palette
    Surface(
        color = palette.primary,
        contentColor = Color.White,
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 3.dp
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = palette.accent,
                contentColor = palette.text,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(
                    Icons.Rounded.MonetizationOn,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp).size(30.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Your Pockit Coins", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = .82f))
                if (loading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(.52f).padding(top = 8.dp),
                        color = palette.accent,
                        trackColor = Color.White.copy(alpha = .18f)
                    )
                } else {
                    Text(coins.toString(), style = MaterialTheme.typography.headlineLarge)
                }
                Text("Synced with your rewards", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .74f))
            }
        }
    }
}

@Composable
private fun CoinEarningCard(
    busy: Boolean,
    adState: RewardedUnlockState,
    adsReady: Boolean,
    online: Boolean,
    rewardMessage: String?,
    spinReward: Int?,
    onSpin: () -> Unit,
    onWatchAd: () -> Unit
) {
    val palette = LocalFestivalTheme.current.palette
    var spinRequest by remember { mutableIntStateOf(0) }
    val rotation = remember { Animatable(0f) }
    var landedReward by remember { mutableStateOf<Int?>(null) }
    val wheelPrizes = remember { listOf(20, 35, 50, 100, 200, 50, 35, 100) }
    LaunchedEffect(spinRequest, busy, spinReward) {
        if (spinRequest == 0) return@LaunchedEffect
        if (busy && spinReward == null) {
            while (true) {
                rotation.animateTo(rotation.value + 360f, tween(650, easing = LinearEasing))
            }
        } else if (spinReward != null) {
            val index = wheelPrizes.indexOf(spinReward).coerceAtLeast(0)
            val segment = 360f / wheelPrizes.size
            val desired = ((-(index * segment + segment / 2f)) % 360f + 360f) % 360f
            val current = ((rotation.value % 360f) + 360f) % 360f
            val delta = (desired - current + 360f) % 360f
            rotation.animateTo(
                targetValue = rotation.value + 1_080f + delta,
                animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing)
            )
            landedReward = spinReward
        }
    }
    Surface(
        color = palette.secondarySoft,
        shape = RoundedCornerShape(30.dp),
        border = BorderStroke(1.dp, palette.secondary.copy(alpha = .18f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Casino, null, tint = palette.secondary, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Daily Lucky Spin", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
                    Text("One free spin every day · win up to 200 coins", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                }
            }

            DailyCoinWheel(rotation = rotation.value)

            Button(
                onClick = { landedReward = null; spinRequest++; onSpin() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Rounded.Casino, null)
                Spacer(Modifier.width(8.dp))
                Text(if (busy) "Wheel spinning…" else "SPIN NOW", fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
            }

            val visibleReward = landedReward?.let { "You won $it Pockit Coins!" }
                ?: rewardMessage?.takeIf { spinReward == null }
            visibleReward?.let {
                Surface(color = PockitGreen.copy(alpha = .12f), shape = RoundedCornerShape(16.dp)) {
                    Text(it, Modifier.fillMaxWidth().padding(12.dp), color = PockitGreen, style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }

            HorizontalDivider(color = palette.secondary.copy(alpha = .14f))
            Text("Need exactly 200 coins?", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text("Complete one rewarded ad and get 200 coins.", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            OutlinedButton(
                onClick = onWatchAd,
                enabled = online && adsReady && !busy && !adState.loading && !adState.showing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.PlayCircle, null)
                Spacer(Modifier.width(8.dp))
                Text(when {
                    adState.showing -> "Ad playing…"
                    adState.loading -> "Loading reward…"
                    adState.ready -> "Watch ad · get 200 coins"
                    else -> "Load rewarded ad"
                })
            }
            Text("Up to 5 ad rewards daily · Coins have no cash value", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        }
    }
}

@Composable
private fun DailyCoinWheel(rotation: Float) {
    val prizes = listOf("20", "35", "50", "100", "200", "50", "35", "100")
    val colors = listOf(PockitPurple, PockitOrangeDeep, PockitGreen, Color(0xFF2F80ED), Color(0xFFFFC857), Color(0xFFE76F8A), Color(0xFF5C6BC0), Color(0xFF00A896))
    Box(Modifier.size(262.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .size(238.dp)
                .shadow(12.dp, androidx.compose.foundation.shape.CircleShape)
                .graphicsLayer { rotationZ = rotation }
        ) {
            val sweep = 360f / prizes.size
            prizes.forEachIndexed { index, prize ->
                drawArc(colors[index], startAngle = -90f + index * sweep, sweepAngle = sweep, useCenter = true)
                val angle = Math.toRadians((-90.0 + index * sweep + sweep / 2).toDouble())
                val x = center.x + cos(angle).toFloat() * size.minDimension * .34f
                val y = center.y + sin(angle).toFloat() * size.minDimension * .34f
                drawContext.canvas.nativeCanvas.drawText(
                    prize,
                    x,
                    y + 5.sp.toPx(),
                    android.graphics.Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 15.sp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        setShadowLayer(2f, 0f, 1f, android.graphics.Color.argb(80, 0, 0, 0))
                    }
                )
            }
            drawCircle(Color.White, radius = size.minDimension * .16f)
            drawCircle(PockitPurple, radius = size.minDimension * .105f)
        }
        Surface(color = Color.White, shape = androidx.compose.foundation.shape.CircleShape, shadowElevation = 6.dp) {
            Text("🪙", Modifier.padding(12.dp), fontSize = 25.sp)
        }
        Canvas(Modifier.align(Alignment.TopCenter).size(36.dp, 34.dp)) {
            drawPath(Path().apply {
                moveTo(size.width / 2, size.height)
                lineTo(2f, 2f)
                lineTo(size.width - 2f, 2f)
                close()
            }, color = Color(0xFF1F2030))
        }
    }
}

@Composable
fun RewardedFeatureDialog(feature: RewardedFeature, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
            Box(Modifier.safeDrawingPadding()) { PerksScreen(onBack = onDismiss, focus = feature) }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
