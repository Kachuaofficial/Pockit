package com.invatech.pockit.ui.splash

/*
 * Animated launch presentation (~1.5 s): Momo drops in asleep, squashes on landing and opens its
 * eyes, a coin pops and spins above its head, then the "Pockit" wordmark and tagline rise in.
 * It finishes as soon as both the brand beat and the auth check are done (deep-link launches skip
 * the beat), so it never holds the app longer than needed. With animations off the same frame
 * fades in once. Per-frame values are read only in graphicsLayer/draw lambdas.
 * It selects no account permissions; MainActivity decides the next screen.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.common.loading.ExpressiveLoadingIndicator
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.common.mascot.Suzu
import com.invatech.pockit.ui.common.mascot.SuzuMood
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.intro.CoinColors
import com.invatech.pockit.ui.intro.drawCoin
import com.invatech.pockit.ui.theme.MomoColors
import com.invatech.pockit.ui.theme.PockitColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val WORDMARK = "Pockit"
private const val LETTER_STAGGER_MS = 45L
private val FallEasing = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)

/** Plays the fade at normal speed even when the app's duration scale is 0 (animations off). */
private object FixedMotionScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

/**
 * [isCheckingAuth] holds the splash until the auth state is known. [skipIntro] (widget/notification
 * launches) finishes as soon as auth is ready instead of waiting for the brand beat.
 */
@Composable
fun AnimatedSplashScreen(
    isCheckingAuth: Boolean,
    onSplashFinished: () -> Unit,
    skipIntro: Boolean = false
) {
    // Decided once so a mid-splash settings refresh cannot leave the scene half-built.
    val animate = remember { MotionSettings.enabled.value }
    val finish by rememberUpdatedState(onSplashFinished)

    val drop = remember { Animatable(if (animate) -1f else 0f) }
    val squash = remember { Animatable(1f) }
    val coin = remember { Animatable(if (animate) 0f else 1f) }
    val pop = remember { Animatable(if (animate) 0f else 1f) }
    val suzuIn = remember { Animatable(if (animate) 0f else 1f) } // Suzu hops in beside Momo
    val letters = remember { List(WORDMARK.length) { Animatable(if (animate) 0f else 1f) } }
    val tagline = remember { Animatable(if (animate) 0f else 1f) }
    val fadeIn = remember { Animatable(if (animate) 1f else 0f) }
    var mood by remember { mutableStateOf(if (animate) MomoMood.SLEEPY else MomoMood.HAPPY) }
    var celebrate by remember { mutableIntStateOf(0) }
    var beatDone by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!animate) {
            withContext(FixedMotionScale) { fadeIn.animateTo(1f, tween(220)) }
            beatDone = true
            return@LaunchedEffect
        }
        drop.animateTo(0f, tween(420, easing = FallEasing))
        mood = MomoMood.HAPPY // eyes open on landing
        launch {
            squash.animateTo(0.8f, tween(80))
            squash.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 600f))
        }
        delay(120)
        launch {
            coin.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            celebrate++ // Momo jumps and waves as the coin peaks
            pop.animateTo(1f, tween(320))
        }
        launch {
            delay(160)
            suzuIn.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 320f))
        }
        delay(250)
        letters.forEachIndexed { i, letter ->
            launch {
                delay(i * LETTER_STAGGER_MS)
                letter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f))
            }
        }
        delay(letters.size * LETTER_STAGGER_MS + 150)
        tagline.animateTo(1f, tween(260))
        beatDone = true
    }

    LaunchedEffect(isCheckingAuth, beatDone) {
        if (!isCheckingAuth && (beatDone || skipIntro)) finish()
    }

    val density = LocalDensity.current
    val dropPx = with(density) { 260.dp.toPx() }
    val riseLetterPx = with(density) { 18.dp.toPx() }
    val textColor = PockitColors.text
    val mutedColor = PockitColors.textMuted
    val coinColors = remember { CoinColors(MomoColors.bodyDeep, MomoColors.outline, MomoColors.shine) }
    val sparkColor = MomoColors.shade

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fadeIn.value },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.size(width = 180.dp, height = 228.dp), contentAlignment = Alignment.BottomCenter) {
                // Coin pops from behind Momo's head, spins and sparkles at its peak.
                Canvas(Modifier.fillMaxSize().offset(x = MOMO_SHIFT)) {
                    val p = coin.value
                    if (p <= 0f) return@Canvas
                    val r = 17.dp.toPx()
                    val startY = size.height - 96.dp.toPx()
                    val peakY = 26.dp.toPx()
                    val center = Offset(size.width / 2f, startY + (peakY - startY) * p)
                    val burst = pop.value
                    val swell = 1f + 0.22f * sin(burst * PI.toFloat())
                    if (burst in 0.01f..0.99f) {
                        val inner = r * 1.35f + burst * 10.dp.toPx()
                        val outer = inner + 9.dp.toPx() * (1f - burst)
                        repeat(8) { i ->
                            val a = i * (PI / 4).toFloat()
                            drawLine(
                                sparkColor,
                                Offset(center.x + cos(a) * inner, center.y + sin(a) * inner),
                                Offset(center.x + cos(a) * outer, center.y + sin(a) * outer),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                alpha = 1f - burst
                            )
                        }
                    }
                    drawCoin(center, r * swell, p * 4f * PI.toFloat(), (p * 4f).coerceAtMost(1f), coinColors)
                }
                Momo(
                    modifier = Modifier
                        .offset(x = MOMO_SHIFT)
                        .size(150.dp)
                        .graphicsLayer {
                            translationY = drop.value * dropPx
                            alpha = ((drop.value + 1f) * 4f).coerceIn(0f, 1f)
                            scaleY = squash.value
                            scaleX = 2f - squash.value
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                    mood = mood,
                    celebrateKey = celebrate.takeIf { it > 0 },
                    interactive = false
                )
                Suzu(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 46.dp)
                        .size(104.dp)
                        .graphicsLayer {
                            val p = suzuIn.value
                            alpha = (p * 2f).coerceIn(0f, 1f)
                            translationX = (1f - p) * 70.dp.toPx()
                            translationY = -sin(p.coerceIn(0f, 1f) * PI.toFloat()) * 26.dp.toPx()
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                    mood = SuzuMood.WELCOME,
                    celebrateKey = celebrate.takeIf { it > 0 },
                    interactive = false,
                    contentDescription = "Suzu"
                )
            }

            Spacer(Modifier.height(18.dp))

            Row(Modifier.clearAndSetSemantics { contentDescription = WORDMARK }) {
                WORDMARK.forEachIndexed { i, ch ->
                    Text(
                        text = ch.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor,
                        modifier = Modifier.graphicsLayer {
                            val v = letters[i].value
                            alpha = v.coerceIn(0f, 1f)
                            translationY = (1f - v) * riseLetterPx
                        }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = "A clearer picture of your money",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = mutedColor,
                modifier = Modifier.graphicsLayer {
                    alpha = tagline.value
                    translationY = (1f - tagline.value) * riseLetterPx / 2f
                }
            )

            // Fixed slot so the layout never jumps; the spinner shows only if auth outlasts the beat.
            Box(Modifier.height(64.dp), contentAlignment = Alignment.Center) {
                if (beatDone && isCheckingAuth) ExpressiveLoadingIndicator(size = 32.dp)
            }
        }
    }
}

/** Momo stands a little left so Suzu fits beside him. */
private val MOMO_SHIFT = (-24).dp
