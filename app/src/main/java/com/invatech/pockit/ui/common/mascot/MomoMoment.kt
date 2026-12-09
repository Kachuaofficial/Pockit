package com.invatech.pockit.ui.common.mascot

/*
 * Full-screen Momo moment for big wins (Pro purchase, theme unlock). Any screen fires
 * [MomoMoments.show]; [MomoMomentHost] (drawn after the app Scaffold) covers the app with the cream
 * canvas, a liquid blob, Momo springing in with a squash, coin rain and confetti, and a title that
 * rises in. It dismisses itself after ~2 s; a tap or Back skips it, so the user is never trapped.
 * Animations off = a still frame for ~0.9 s with plain cuts. Per-frame motion is read in
 * draw/graphicsLayer only. Colours: PockitColors + MomoColors.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.intro.CoinColors
import com.invatech.pockit.ui.theme.MomoColors
import com.invatech.pockit.ui.theme.PockitColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One pending full-screen moment; [id] keys the screen so a new one restarts it. */
class MomoMomentEvent(
    val id: Long,
    val title: String,
    val subtitle: String?,
    val mood: MomoMood,
    val coins: Boolean,
    val suzu: SuzuMood? = null
)

/** App-wide trigger: `MomoMoments.show("Welcome to Pockit Pro", "Ads are gone for good")`. */
object MomoMoments {
    private val state = MutableStateFlow<MomoMomentEvent?>(null)
    val current = state.asStateFlow()
    private var nextId = 0L

    /** [coins] adds the coin rain (money wins); confetti always plays. [suzu] brings Suzu along. */
    fun show(title: String, subtitle: String? = null, mood: MomoMood = MomoMood.EXCITED, coins: Boolean = true, suzu: SuzuMood? = null) {
        state.value = MomoMomentEvent(++nextId, title, subtitle, mood, coins, suzu)
    }

    fun finished(id: Long) {
        if (state.value?.id == id) state.value = null
    }
}

/** Draw after the app Scaffold so it covers every route. Pass [suppressed] while the Momo intro plays. */
@Composable
fun MomoMomentHost(suppressed: Boolean = false) {
    val event by MomoMoments.current.collectAsState()
    val active = event ?: return
    if (suppressed) {
        LaunchedEffect(active.id) { MomoMoments.finished(active.id) }
        return
    }
    key(active.id) {
        MomoMomentScreen(
            title = active.title,
            subtitle = active.subtitle,
            mood = active.mood,
            coins = active.coins,
            suzu = active.suzu,
            onFinished = { MomoMoments.finished(active.id) }
        )
    }
}

private const val MOMENT_MS = 2_000
private const val MOMENT_EXIT_MS = 320
private const val STILL_MS = 900L

/**
 * Reusable full-screen Momo screen. Plays once and calls [onFinished] by itself (tap/Back skip).
 * Use it directly inside a Dialog or route, or fire [MomoMoments.show] to go through the host.
 */
@Composable
fun MomoMomentScreen(
    title: String,
    subtitle: String? = null,
    mood: MomoMood = MomoMood.EXCITED,
    coins: Boolean = true,
    suzu: SuzuMood? = null,
    onFinished: () -> Unit
) {
    val motion by MotionSettings.enabled.collectAsState()
    val haptics = LocalHapticFeedback.current
    val done by rememberUpdatedState(onFinished)
    val start = if (motion) 0f else 1f
    val clock = remember { Animatable(if (motion) 0f else MOMENT_MS.toFloat()) } // linear ms, read in draw only
    val backdrop = remember { Animatable(start) }
    val drop = remember { Animatable(start) }        // Momo falls in on a spring
    val squashY = remember { Animatable(1f) }
    val text = remember { Animatable(start) }
    val exit = remember { Animatable(0f) }
    var celebrate by remember { mutableStateOf<Long?>(null) }
    var closing by remember { mutableStateOf(false) }

    suspend fun close() {
        if (closing) return
        closing = true
        if (motion) exit.animateTo(1f, tween(MOMENT_EXIT_MS))
        done()
    }

    LaunchedEffect(Unit) {
        if (!motion) {
            delay(STILL_MS)
            close()
            return@LaunchedEffect
        }
        launch { backdrop.animateTo(1f, tween(220)) }
        launch { clock.animateTo(MOMENT_MS.toFloat(), tween(MOMENT_MS, easing = LinearEasing)) }
        launch {
            delay(120)
            drop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f))
        }
        launch {
            delay(330)                                                      // landing
            squashY.animateTo(0.78f, tween(80))
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            squashY.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 480f))
            celebrate = 1L
        }
        launch {
            delay(420)
            text.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 260f))
        }
        delay((MOMENT_MS - MOMENT_EXIT_MS).toLong())
        close()
    }

    // Skip: tap anywhere or Back. Runs close() on the screen's own effect scope via a flag.
    var skip by remember { mutableStateOf(false) }
    LaunchedEffect(skip) { if (skip) close() }
    BackHandler { skip = true }

    val bg = PockitColors.background
    val glow = PockitColors.primary
    val ring = PockitColors.primarySoft
    val titleColor = PockitColors.text
    val subtitleColor = PockitColors.textMuted
    val coin = remember { CoinColors(MomoColors.bodyDeep, MomoColors.outline, MomoColors.shine) }
    val spark = MomoColors.shade
    val a = PockitColors.primary; val b = PockitColors.secondary; val c = PockitColors.success; val d = MomoColors.blush
    val confetti = remember(a, b, c, d) { arrayOf(a, b, c, d) }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = backdrop.value * (1f - exit.value) }
            .background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { skip = true }
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(title, subtitle).joinToString(". ")
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    val s = 1f - 0.08f * exit.value
                    scaleX = s; scaleY = s
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.size(300.dp), contentAlignment = Alignment.BottomCenter) {
                Canvas(Modifier.fillMaxSize()) {
                    val ms = clock.value
                    val dp = density
                    val center = Offset(size.width / 2f, size.height - 92f * dp)
                    val blobIn = (ms / 420f).coerceIn(0f, 1f)
                    drawLiquidBlob(center, (70f + 52f * blobIn) * dp, ms, glow, ring)
                    if (!motion) return@Canvas
                    val head = Offset(size.width / 2f, size.height - 170f * dp)
                    if (coins) drawCoinRain(ms - 300f, head, dp, coin, spark)
                    drawConfetti(ms - 360f, head, dp, confetti)
                    drawConfetti(ms - 900f, head, dp, confetti)
                }
                val landing = Modifier
                        .padding(bottom = 16.dp)
                        .graphicsLayer {
                            val p = drop.value
                            translationY = -(1f - p) * 260f * density
                            alpha = (p * 3f).coerceAtMost(1f)
                            val y = squashY.value
                            scaleY = y
                            scaleX = 1f + (1f - y) * 0.7f
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                if (suzu == null) {
                    Momo(landing.size(168.dp), mood = mood, celebrateKey = celebrate, interactive = false, contentDescription = "")
                } else Row(landing, verticalAlignment = Alignment.Bottom) {
                    Momo(Modifier.size(136.dp), mood = mood, celebrateKey = celebrate, interactive = false, contentDescription = "")
                    Suzu(Modifier.size(152.dp), mood = suzu, celebrateKey = celebrate, interactive = false, contentDescription = "")
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                title,
                color = titleColor,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val p = text.value
                    alpha = p.coerceIn(0f, 1f)
                    translationY = (1f - p) * 24f * density
                }
            )
            if (subtitle != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    subtitle,
                    color = subtitleColor,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        val p = ((text.value - 0.3f) / 0.7f).coerceIn(0f, 1f)
                        alpha = p
                        translationY = (1f - p) * 16f * density
                    }
                )
            }
        }
    }
}
