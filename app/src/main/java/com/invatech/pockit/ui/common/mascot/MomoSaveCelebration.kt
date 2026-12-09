package com.invatech.pockit.ui.common.mascot

/*
 * Short Momo moment after a new wallet entry is saved. The form fires [SaveCelebrations.play] and
 * pops immediately; [MomoSaveCelebrationHost] (drawn above the app Scaffold) plays a ~1.2 s,
 * touch-transparent overlay on the screen underneath:
 *  - Expense: a coin drops, Momo stretches up, catches it with a squash-and-stretch and pockets it.
 *  - Income: coins rain into Momo, who jumps and waves (Momo's own celebrate reaction).
 *  - Goal top-up: the expense catch with a "+₹X saved" pill; goal reached: coin rain plus confetti.
 *  - Settled up / group created: Momo jumps and waves inside a confetti burst.
 * Other screens fire it through [SaveCelebrations.play] the same way (see PROJECT_CONTEXT.md).
 * All per-frame motion is read in draw/graphicsLayer, so it never recomposes per frame.
 * Nothing plays when animations are off (the form keeps its plain "Saved" card instead).
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.intro.CoinColors
import com.invatech.pockit.ui.intro.drawCoin
import com.invatech.pockit.ui.theme.MomoColors
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SaveCelebrationKind { EXPENSE, INCOME, GOAL_SAVED, GOAL_REACHED, SETTLED, GROUP_CREATED }

private enum class CelebrationStyle { CATCH, RAIN, CHEER }

private val SaveCelebrationKind.style
    get() = when (this) {
        SaveCelebrationKind.EXPENSE, SaveCelebrationKind.GOAL_SAVED -> CelebrationStyle.CATCH
        SaveCelebrationKind.INCOME, SaveCelebrationKind.GOAL_REACHED -> CelebrationStyle.RAIN
        SaveCelebrationKind.SETTLED, SaveCelebrationKind.GROUP_CREATED -> CelebrationStyle.CHEER
    }

private val SaveCelebrationKind.confetti
    get() = this == SaveCelebrationKind.GOAL_REACHED || style == CelebrationStyle.CHEER

/** One pending celebration; [id] keys the overlay so a new save restarts it. */
class SaveCelebrationEvent(val id: Long, val kind: SaveCelebrationKind, val amountPaise: Long, val label: String? = null)

/** App-wide hand-off from a form that just saved to the overlay host. */
object SaveCelebrations {
    private val state = MutableStateFlow<SaveCelebrationEvent?>(null)
    val current = state.asStateFlow()
    private var nextId = 0L

    /** [label] replaces the amount pill text (e.g. "Settled up"); [amountPaise] is still announced when > 0. */
    fun play(kind: SaveCelebrationKind, amountPaise: Long, label: String? = null) {
        if (!MotionSettings.enabled.value) return
        state.value = SaveCelebrationEvent(++nextId, kind, amountPaise, label)
    }

    fun finished(id: Long) {
        if (state.value?.id == id) state.value = null
    }
}

/** Draw after the app Scaffold so the overlay sits above every route. Pass [suppressed] while the Momo intro plays. */
@Composable
fun MomoSaveCelebrationHost(suppressed: Boolean = false) {
    val event by SaveCelebrations.current.collectAsState()
    val motion by MotionSettings.enabled.collectAsState()
    val active = event ?: return
    if (suppressed || !motion) {
        LaunchedEffect(active.id) { SaveCelebrations.finished(active.id) }
        return
    }
    key(active.id) { MomoSaveCelebration(active) { SaveCelebrations.finished(active.id) } }
}

private const val TOTAL_MS = 1_200
private const val EXIT_START_MS = 960
private const val CATCH_MS = 520f
private const val RAIN_COINS = 7
private const val RAIN_START_MS = 90f
private const val RAIN_STAGGER_MS = 55f
private const val RAIN_FALL_MS = 330f
private val RAIN_X = floatArrayOf(-0.55f, 0.4f, -0.15f, 0.7f, -0.8f, 0.15f, 0.55f)
private const val CONFETTI_START_MS = 180f
private const val CONFETTI_LIFE_MS = 780f
private const val CONFETTI_PIECES = 18

@Composable
private fun MomoSaveCelebration(event: SaveCelebrationEvent, onDone: () -> Unit) {
    val style = event.kind.style
    val jumps = style != CelebrationStyle.CATCH      // rain + cheer: jump/wave instead of a catch
    val positive = event.kind != SaveCelebrationKind.EXPENSE
    val haptics = LocalHapticFeedback.current
    val clock = remember { Animatable(0f) }          // 0..TOTAL_MS, linear, read in draw only
    val appear = remember { Animatable(0f) }         // spring pop-in
    val exit = remember { Animatable(0f) }
    val squashY = remember { Animatable(1f) }        // Momo body scaleY; scaleX keeps volume
    var celebrate by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f)) }
        launch { clock.animateTo(TOTAL_MS.toFloat(), tween(TOTAL_MS, easing = LinearEasing)) }
        if (jumps) {
            launch {
                delay(200)
                celebrate = event.id
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else launch {
            delay(CATCH_MS.toLong() - 150)
            squashY.animateTo(1.08f, tween(130))                     // anticipation: reach up
            squashY.animateTo(0.76f, tween(70))                      // catch: squash
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            squashY.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 520f)) // jelly stretch back
        }
        delay(EXIT_START_MS.toLong())
        exit.animateTo(1f, tween(TOTAL_MS - EXIT_START_MS))
        onDone()
    }

    val glow = PockitColors.primary
    val ring = PockitColors.primarySoft
    val amountColor = when {
        event.kind == SaveCelebrationKind.GOAL_REACHED || event.kind == SaveCelebrationKind.GROUP_CREATED -> PockitColors.brandText
        positive -> PockitColors.success
        else -> PockitColors.danger
    }
    val confetti = if (event.kind.confetti) {
        val a = PockitColors.primary; val b = PockitColors.secondary; val c = PockitColors.success; val d = MomoColors.blush
        remember(a, b, c, d) { arrayOf(a, b, c, d) }
    } else null
    val pillColor = PockitColors.surface
    val coin = remember { CoinColors(MomoColors.bodyDeep, MomoColors.outline, MomoColors.shine) }
    val spark = MomoColors.shade
    val amountText = (if (positive) "+" else "−") + Money.format(event.amountPaise)
    val label = event.label ?: when (event.kind) {
        SaveCelebrationKind.GOAL_SAVED -> "$amountText saved"
        else -> amountText
    }
    val announce = when (event.kind) {
        SaveCelebrationKind.EXPENSE -> "Expense saved, ${Money.format(event.amountPaise)}"
        SaveCelebrationKind.INCOME -> "Income saved, ${Money.format(event.amountPaise)}"
        else -> label
    }

    Box(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics {
                contentDescription = announce
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(220.dp)
                .offset(y = 40.dp)
                .graphicsLayer {
                    val s = 0.6f + 0.4f * appear.value - 0.12f * exit.value
                    scaleX = s; scaleY = s
                    alpha = (appear.value * 1.6f).coerceAtMost(1f) * (1f - exit.value)
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val ms = clock.value
                val dp = density
                val momoTop = size.height - 120f * dp
                val catchPoint = Offset(size.width / 2f, momoTop + 34f * dp)
                drawLiquidBlob(Offset(size.width / 2f, size.height - 58f * dp), 82f * dp, ms, glow, ring)
                when (style) {
                    CelebrationStyle.CATCH -> drawCatch(ms, catchPoint, dp, coin, spark)
                    CelebrationStyle.RAIN -> drawCoinRain(ms, catchPoint, dp, coin, spark)
                    CelebrationStyle.CHEER -> drawSparkle(ms - CONFETTI_START_MS, catchPoint, dp, spark)
                }
                if (confetti != null) drawConfetti(ms - CONFETTI_START_MS, catchPoint, dp, confetti)
            }
            val mascotModifier = Modifier
                .padding(bottom = 6.dp)
                .graphicsLayer {
                    val y = squashY.value
                    scaleY = y
                    scaleX = 1f + (1f - y) * 0.7f
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
            // Social moments (settle-ups, new groups) belong to Suzu; money moments to Momo.
            if (event.kind == SaveCelebrationKind.SETTLED || event.kind == SaveCelebrationKind.GROUP_CREATED) Suzu(
                modifier = mascotModifier.size(126.dp),
                mood = SuzuMood.HAPPY,
                celebrateKey = celebrate,
                interactive = false,
                contentDescription = ""
            ) else Momo(
                modifier = mascotModifier.size(112.dp),
                mood = MomoMood.HAPPY,
                celebrateKey = celebrate,
                interactive = false,
                contentDescription = ""
            )
            Surface(
                shape = PockitRadius.pillShape,
                color = pillColor,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        val start = if (jumps) 260f else CATCH_MS + 40f
                        val p = ((clock.value - start) / 360f).coerceIn(0f, 1f)
                        val ease = 1f - (1f - p) * (1f - p) * (1f - p)
                        translationY = (1f - ease) * 28f * density
                        alpha = ease
                        scaleX = 0.8f + 0.2f * ease; scaleY = scaleX
                    }
            ) {
                Text(
                    label,
                    color = amountColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/** Soft wobbling blob behind Momo; the outline breathes like liquid. */
internal fun DrawScope.drawLiquidBlob(center: Offset, radius: Float, ms: Float, fill: Color, rim: Color) {
    val t = ms / 1000f
    val path = Path()
    val points = 28
    for (i in 0..points) {
        val a = (i % points) * (2f * PI.toFloat() / points)
        val wobble = 1f + 0.05f * sin(3f * a + t * 7f) + 0.03f * sin(5f * a - t * 9f)
        val x = center.x + cos(a) * radius * wobble
        val y = center.y + sin(a) * radius * wobble * 0.92f
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, rim, alpha = 0.55f)
    drawPath(path, fill, alpha = 0.22f)
}

/** Expense: one coin arcs down into Momo's head, then shrinks into Momo with a sparkle ring. */
private fun DrawScope.drawCatch(ms: Float, target: Offset, dp: Float, coin: CoinColors, spark: Color) {
    val fallStart = 110f
    if (ms in fallStart..CATCH_MS) {
        val p = (ms - fallStart) / (CATCH_MS - fallStart)
        val x = target.x + (1f - p) * 46f * dp
        val y = -10f * dp + (target.y + 10f * dp) * p * p                // gravity: ease-in
        drawCoin(Offset(x, y), 15f * dp, p * 9f, 1f, coin)
    } else if (ms > CATCH_MS && ms < CATCH_MS + 200f) {
        val p = (ms - CATCH_MS) / 200f
        drawCoin(Offset(target.x, target.y + p * 26f * dp), 15f * dp * (1f - p), 9f + p * 4f, 1f - p, coin)
    }
    drawSparkle(ms - CATCH_MS, target, dp, spark)
}

/** Income: coins fall from staggered spots and are absorbed into Momo. */
internal fun DrawScope.drawCoinRain(ms: Float, target: Offset, dp: Float, coin: CoinColors, spark: Color) {
    val spread = size.width * 0.42f
    for (i in 0 until RAIN_COINS) {
        val start = RAIN_START_MS + i * RAIN_STAGGER_MS
        val p = (ms - start) / RAIN_FALL_MS
        if (p < 0f || p > 1f) continue
        val fall = (p / 0.8f).coerceAtMost(1f)
        val absorb = ((p - 0.8f) / 0.2f).coerceIn(0f, 1f)
        val x = target.x + RAIN_X[i] * spread * (1f - fall)
        val y = -14f * dp + (target.y + 14f * dp) * fall * fall
        drawCoin(Offset(x, y + absorb * 20f * dp), (11f + (i % 3) * 2f) * dp * (1f - absorb), p * 10f + i, 1f - absorb, coin)
    }
    drawSparkle(ms - (RAIN_START_MS + RAIN_FALL_MS * 0.8f), target, dp, spark)
    drawSparkle(ms - (RAIN_START_MS + (RAIN_COINS - 1) * RAIN_STAGGER_MS + RAIN_FALL_MS * 0.8f), target, dp, spark)
}

/** Burst of small spinning paper bits from Momo that arc up, then fall with gravity and fade. */
internal fun DrawScope.drawConfetti(age: Float, from: Offset, dp: Float, colors: Array<Color>) {
    if (age < 0f || age > CONFETTI_LIFE_MS) return
    val t = age / 1000f
    val fade = 1f - ((age - CONFETTI_LIFE_MS * 0.6f) / (CONFETTI_LIFE_MS * 0.4f)).coerceIn(0f, 1f)
    for (i in 0 until CONFETTI_PIECES) {
        val a = -PI.toFloat() * (0.1f + 0.8f * i / (CONFETTI_PIECES - 1))      // upper half fan
        val speed = (230f + (i * 37 % 5) * 28f) * dp
        val x = from.x + cos(a) * speed * t
        val y = from.y + sin(a) * speed * t + 0.5f * 900f * dp * t * t           // gravity
        val spin = t * (8f + i % 4) + i
        val w = (5f + i % 3) * dp
        val h = w * (0.35f + 0.65f * kotlin.math.abs(cos(spin)))                // flip in 3D
        drawRect(
            colors[i % colors.size],
            topLeft = Offset(x - w / 2f, y - h / 2f),
            size = androidx.compose.ui.geometry.Size(w, h),
            alpha = fade
        )
    }
}

/** Expanding ring plus six short rays, [age] ms after the hit. */
internal fun DrawScope.drawSparkle(age: Float, at: Offset, dp: Float, color: Color) {
    if (age < 0f || age > 380f) return
    val p = age / 380f
    val alpha = 1f - p
    drawCircle(color, (10f + 34f * p) * dp, at, alpha = alpha * 0.8f, style = Stroke((3f * (1f - p) + 0.5f) * dp))
    val inner = (14f + 22f * p) * dp
    val outer = inner + 8f * dp * (1f - p)
    for (k in 0 until 6) {
        val a = k * (PI.toFloat() / 3f) + 0.3f
        val c = cos(a); val s = sin(a)
        drawLine(color, Offset(at.x + c * inner, at.y + s * inner), Offset(at.x + c * outer, at.y + s * outer), 2.5f * dp, alpha = alpha)
    }
}
