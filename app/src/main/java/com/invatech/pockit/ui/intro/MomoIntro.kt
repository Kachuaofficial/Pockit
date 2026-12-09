package com.invatech.pockit.ui.intro

/*
 * Momo's one-time animated introduction (about 15 s), drawn over the app as a full-screen overlay.
 * Five scenes: drop-in and wake-up, hello with a typewriter bubble (Suzu pops in to say hi), Track/Split/Save cards with
 * coin bursts, a mini Home preview pointing at "Momo says", and a tap-to-pat finale with confetti
 * and a "Let's go" flight into the Home corner. There is no skip button by design: Back asks for a
 * second press and then closes it, "Let's go" appears on its own if Momo is never tapped, and a
 * hard safety timeout always closes it. All per-frame motion (glow, coin parallax, particles,
 * Momo's pose) is read in draw/graphicsLayer lambdas, so frames do not recompose. With animations
 * off the same copy is shown with plain cuts. Colours come from PockitColors/MomoColors only.
 */

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInQuad
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.invatech.pockit.data.intro.MomoIntroPolicy
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.navigation.EXIT_CONFIRM_WINDOW_MS
import com.invatech.pockit.ui.navigation.shouldExitOnBack
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.MomoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** True while Momo's intro covers the app, so screens underneath hold back their own dialogs. */
val LocalMomoIntroActive = compositionLocalOf { false }

private enum class IntroScene { ENTRY, HELLO, FEATURES, HOME_TIP, TAP }

/** Where Momo sits in a scene: centre as a fraction of the overlay, scale and tilt. */
private data class MomoPose(val x: Float, val y: Float, val scale: Float, val tilt: Float)

private fun poseFor(scene: IntroScene): MomoPose = when (scene) {
    IntroScene.ENTRY, IntroScene.HELLO -> MomoPose(0.5f, 0.34f, 1f, 0f)
    IntroScene.FEATURES -> MomoPose(0.5f, 0.22f, 0.7f, 0f)
    IntroScene.HOME_TIP -> MomoPose(0.22f, 0.19f, 0.56f, 10f)
    IntroScene.TAP -> MomoPose(0.5f, 0.43f, 1.05f, 0f)
}

private val MOMO_SIZE = 200.dp
private const val HELLO_TEXT = "Hi, I'm Momo! Your money buddy."
private const val SUZU_HELLO_TEXT = "And I'm Suzu! I keep splits with friends fair."
private const val TIP_TEXT = "I'll share tips, just tap to explore."
private const val BACK_HINT = "Press back again to leave Momo's hello"

private data class Feature(val icon: ImageVector, val title: String, val line: String, val mood: MomoMood)

private val FEATURES = listOf(
    Feature(Icons.Outlined.ReceiptLong, "Track", "Track every rupee you spend.", MomoMood.EXCITED),
    Feature(Icons.Outlined.Groups, "Split", "Split bills without the awkward maths.", MomoMood.WORRIED),
    Feature(Icons.Outlined.Savings, "Save", "Save up for the things you love.", MomoMood.HAPPY),
)

/**
 * Full-screen intro overlay. Nothing plays until the screen is actually in front (not behind the
 * lock screen or a permission dialog); then [onStarted] runs once (record the seen version there).
 * [onFinished] runs exactly once: after "Let's go", a confirmed Back, or the safety timeout.
 */
@Composable
fun MomoIntro(onStarted: () -> Unit, onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val motion by MotionSettings.enabled.collectAsState()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val finishCallback by rememberUpdatedState(onFinished)
    val startCallback by rememberUpdatedState(onStarted)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        started = true
        startCallback()
    }

    var finished by remember { mutableStateOf(false) }
    fun finish() {
        if (finished) return
        finished = true
        finishCallback()
    }

    var scene by remember { mutableStateOf(IntroScene.ENTRY) }
    var mood by remember { mutableStateOf(MomoMood.SLEEPY) }
    var celebrate by remember { mutableIntStateOf(0) }
    var featureIndex by remember { mutableIntStateOf(-1) }
    var tapped by remember { mutableStateOf(false) }
    var showLetsGo by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var lastBackAt by remember { mutableStateOf<Long?>(null) }

    val clock = remember { mutableLongStateOf(0L) }
    val particles = remember { Particles() }
    val cardCenters = remember { Array(FEATURES.size) { Offset.Unspecified } }
    val overlayOrigin = remember { arrayOf(Offset.Zero) }

    val glow = remember { Animatable(0f) }
    val dropY = remember { Animatable(0f) }
    val squashX = remember { Animatable(1f) }
    val squashY = remember { Animatable(1f) }
    val fly = remember { Animatable(0f) }
    // Hidden until the entry scene starts, so a paused start never shows Momo standing early.
    val momoAlpha = remember { Animatable(0f) }

    // Safety net: the intro can never hold the user, whatever else happens.
    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        delay(MomoIntroPolicy.SAFETY_TIMEOUT_MS)
        finish()
    }
    // Back never traps: the first press shows a hint, a second press within the window closes.
    BackHandler(enabled = !finished) {
        val now = SystemClock.elapsedRealtime()
        if (shouldExitOnBack(lastBackAt, now)) finish() else lastBackAt = now
    }
    LaunchedEffect(lastBackAt) {
        if (lastBackAt != null) {
            delay(EXIT_CONFIRM_WINDOW_MS)
            lastBackAt = null
        }
    }
    // One frame clock drives glow, coin parallax and particles in the draw phase only.
    LaunchedEffect(motion) {
        if (!motion) return@LaunchedEffect
        while (true) withFrameMillis { now ->
            clock.longValue = now
            particles.prune(now)
        }
    }

    // Static colours read once per composition, never inside draw lambdas.
    val backdrop = PockitColors.hero
    val glowColor = PockitColors.primary
    val ringColor = PockitColors.primary
    val coinColors = CoinColors(MomoColors.bodyDeep, MomoColors.outline, MomoColors.shine)
    val confettiColors = PockitColors.chart + PockitColors.primary

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin[0] = it.positionInRoot() }
            // Being a full-screen pointer target keeps touches from reaching the app underneath
            // (siblings don't share hits). Nothing is consumed, so Momo and the button still work.
            .pointerInput(Unit) {
                awaitEachGesture {
                    do { val event = awaitPointerEvent() } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val momoPx = with(density) { MOMO_SIZE.toPx() }
        val dp = density.density

        val pose = poseFor(scene)
        val poseSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 120f)
        val momoX by animateFloatAsState(pose.x * w, poseSpring, label = "momo_x")
        val momoY by animateFloatAsState(pose.y * h, poseSpring, label = "momo_y")
        val momoScale by animateFloatAsState(pose.scale, poseSpring, label = "momo_scale")
        val momoTilt by animateFloatAsState(pose.tilt, poseSpring, label = "momo_tilt")
        val parallax by animateFloatAsState(scene.ordinal.toFloat(), spring(dampingRatio = 0.8f, stiffness = 60f), label = "parallax")
        val ambient by animateFloatAsState(if (scene == IntroScene.ENTRY) 0f else 1f, tween(900), label = "ambient")
        val endX = w - 64f * dp
        val endY = h - 190f * dp

        fun momoCenter(): Offset = Offset(momoX, momoY + dropY.value)

        // Scene timeline. Every step is a plain delay from the start, so a slow frame never drifts it.
        LaunchedEffect(started) {
            if (!started) return@LaunchedEffect
            val start = SystemClock.uptimeMillis()
            suspend fun at(ms: Long) {
                val wait = start + ms - SystemClock.uptimeMillis()
                if (wait > 0) delay(wait)
            }
            val d = MomoIntroPolicy.SCENE_DURATIONS_MS
            // 1. Entry: glow blooms, Momo falls, squashes on landing and wakes up.
            if (motion) {
                launch { glow.animateTo(1f, tween(900)) }
                dropY.snapTo(-h * 0.62f)
                momoAlpha.snapTo(1f)
                at(250)
                dropY.animateTo(0f, tween(520, easing = EaseInQuad))
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                launch {
                    squashX.animateTo(1.2f, tween(80))
                    squashX.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 520f))
                }
                launch {
                    squashY.animateTo(0.78f, tween(80))
                    squashY.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 520f))
                }
                dropY.animateTo(-h * 0.05f, tween(170, easing = FastOutSlowInEasing))
                dropY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 500f))
            } else {
                glow.snapTo(1f)
                momoAlpha.snapTo(1f)
            }
            at(1_500); mood = MomoMood.NEUTRAL
            at(2_000); mood = MomoMood.HAPPY
            // 2. Hello: wave and typewriter bubble.
            at(d[0]); scene = IntroScene.HELLO; celebrate++
            // 3. Track / Split / Save cards pop one by one with coins; Momo reacts to each.
            val featuresAt = d[0] + d[1]
            at(featuresAt); scene = IntroScene.FEATURES
            FEATURES.forEachIndexed { i, feature ->
                at(featuresAt + 350L + i * 1_350L)
                featureIndex = i
                mood = feature.mood
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                delay(120)
                val c = cardCenters[i]
                if (motion && c != Offset.Unspecified) particles.coins(c, clock.longValue, dp, Random(i))
                if (motion && feature.mood == MomoMood.HAPPY) launch {
                    dropY.animateTo(-26f * dp, tween(160, easing = FastOutSlowInEasing))
                    dropY.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 420f))
                }
            }
            // 4. Mini Home preview: Momo points at the "Momo says" card.
            val homeAt = featuresAt + d[2]
            at(homeAt); scene = IntroScene.HOME_TIP; mood = MomoMood.HAPPY; celebrate++
            // 5. Tap me: "Let's go" appears on its own if Momo is never tapped.
            at(homeAt + d[3]); scene = IntroScene.TAP
            delay(MomoIntroPolicy.LETS_GO_FALLBACK_MS)
            showLetsGo = true
        }

        fun onMomoTap() {
            if (scene != IntroScene.TAP || leaving) return
            if (motion) particles.confetti(momoCenter(), clock.longValue, dp, confettiColors, Random(clock.longValue))
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            if (!tapped) {
                tapped = true
                scope.launch { delay(600); showLetsGo = true }
            }
        }

        fun letsGo() {
            if (leaving || finished) return
            leaving = true
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            scope.launch {
                if (motion) {
                    fly.animateTo(1f, tween(820, easing = FastOutSlowInEasing))
                    momoAlpha.animateTo(0f, tween(180))
                }
                finish()
            }
        }

        // Backdrop: charcoal scrim, golden glow behind Momo, parallax coins drifting up in 3 depths.
        Canvas(Modifier.fillMaxSize()) {
            val f = fly.value
            drawRect(backdrop, alpha = 1f - f)
            val t = clock.longValue / 1000f
            val center = momoCenter()
            val radius = size.width * 0.62f * (0.9f + 0.1f * momoScale)
            val pulse = if (motion) 0.06f * sin(t * 2.2f) else 0f
            drawCircle(
                Brush.radialGradient(listOf(glowColor.copy(alpha = 0.38f + pulse), glowColor.copy(alpha = 0f)), center, radius),
                radius, center, alpha = glow.value * (1f - f)
            )
            if (motion && ambient > 0f) drawAmbientCoins(t, parallax, ambient * (1f - f), dp, coinColors)
            if (scene == IntroScene.TAP && !tapped && !leaving) {
                val ring = momoPx * momoScale * 0.52f
                val p = if (motion) (t * 0.9f) % 1f else 0f
                drawCircle(ringColor, ring * (1f + p * 0.35f), center, alpha = 0.7f * (1f - p), style = Stroke(3f * dp))
            }
        }

        // Scene content (bubbles, cards, preview, button). Fades out quickly when Momo flies home.
        AnimatedContent(
            targetState = scene,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = (1f - fly.value * 2.2f).coerceIn(0f, 1f) },
            transitionSpec = {
                (fadeIn(tween(320, delayMillis = 140)) + scaleIn(tween(360, delayMillis = 140), initialScale = 0.94f)) togetherWith
                    fadeOut(tween(180))
            },
            label = "momo_intro_scene"
        ) { s ->
            Box(Modifier.fillMaxSize()) {
                when (s) {
                    IntroScene.ENTRY -> Unit
                    IntroScene.HELLO -> Column(
                        Modifier.fillMaxWidth().offset { IntOffset(0, (h * 0.55f).roundToInt()) }.padding(horizontal = PockitSpacing.screen),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SpeechBubble(HELLO_TEXT, motion, TailSide.TOP)
                        Spacer(Modifier.height(PockitSpacing.lg))
                        Text(
                            "I live in your pocket and keep an eye on your money.",
                            style = MaterialTheme.typography.bodyMedium, color = PockitColors.onHeroMuted, textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(PockitSpacing.lg))
                        // Suzu, Momo's friend, says hi too (friends and groups are her thing).
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.invatech.pockit.ui.common.mascot.MascotPopIn(
                                com.invatech.pockit.ui.common.mascot.MascotCharacter.SUZU,
                                com.invatech.pockit.ui.common.mascot.MascotMood.WELCOME,
                                Modifier.size(92.dp),
                                interactive = false,
                                delayMillis = if (motion) 1_100L else 0L
                            )
                            SpeechBubble(SUZU_HELLO_TEXT, motion, TailSide.START)
                        }
                    }
                    IntroScene.FEATURES -> Column(
                        Modifier.fillMaxWidth().offset { IntOffset(0, (h * 0.36f).roundToInt()) }.padding(horizontal = PockitSpacing.screen),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val line = FEATURES.getOrNull(featureIndex)?.line ?: FEATURES.first().line
                        AnimatedContent(line, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "feature_line") {
                            SpeechBubble(it, motion, TailSide.TOP)
                        }
                        Spacer(Modifier.height(PockitSpacing.xxl))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                            FEATURES.forEachIndexed { i, feature ->
                                FeatureCard(
                                    feature = feature,
                                    visible = featureIndex >= i,
                                    active = featureIndex == i,
                                    motion = motion,
                                    modifier = Modifier.weight(1f).onGloballyPositioned { c ->
                                        cardCenters[i] = c.positionInRoot() - overlayOrigin[0] +
                                            Offset(c.size.width / 2f, c.size.height * 0.3f)
                                    }
                                )
                            }
                        }
                    }
                    IntroScene.HOME_TIP -> Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.offset { IntOffset((w * 0.40f).roundToInt(), (h * 0.10f).roundToInt()) }
                                .widthIn(max = with(density) { (w * 0.56f).toDp() })
                        ) { SpeechBubble(TIP_TEXT, motion, TailSide.START) }
                        MiniHomePreview(
                            motion = motion,
                            modifier = Modifier.align(Alignment.TopCenter)
                                .offset { IntOffset(0, (h * 0.33f).roundToInt()) }
                                .fillMaxWidth(0.8f)
                        )
                    }
                    IntroScene.TAP -> Box(Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = !tapped,
                            modifier = Modifier.align(Alignment.TopCenter).offset { IntOffset(0, (h * 0.17f).roundToInt()) },
                            enter = fadeIn(), exit = fadeOut(tween(160))
                        ) { TapMePill(motion) }
                        AnimatedVisibility(
                            visible = tapped,
                            modifier = Modifier.align(Alignment.TopCenter).offset { IntOffset(0, (h * 0.64f).roundToInt()) }
                                .padding(horizontal = PockitSpacing.screen),
                            enter = fadeIn() + scaleIn(initialScale = 0.8f)
                        ) { SpeechBubble("Yay! Let's make money simple.", motion, TailSide.TOP) }
                        AnimatedVisibility(
                            visible = showLetsGo,
                            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                                .padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.xxl),
                            enter = fadeIn(tween(240)) + slideInVertically(spring(dampingRatio = 0.7f, stiffness = 300f)) { it }
                        ) {
                            Button(
                                onClick = ::letsGo,
                                enabled = !leaving,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                shape = PockitRadius.pillShape,
                                colors = ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
                            ) { Text("Let's go", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        // Momo himself: pose spring + drop/hop + landing squash, then an arc flight into the Home corner.
        Box(
            Modifier
                .size(MOMO_SIZE)
                .graphicsLayer {
                    val f = fly.value
                    val arc = sin(PI.toFloat() * f)
                    val cx = lerp(momoX, endX, f)
                    val cy = lerp(momoY + dropY.value, endY, f) - arc * h * 0.16f
                    translationX = cx - momoPx / 2f
                    translationY = cy - momoPx / 2f
                    val s = lerp(momoScale, 0.26f, f)
                    scaleX = s
                    scaleY = s
                    rotationZ = lerp(momoTilt, 0f, f) - arc * 18f
                    alpha = momoAlpha.value
                }
                .graphicsLayer {
                    scaleX = squashX.value
                    scaleY = squashY.value
                    transformOrigin = TransformOrigin(0.5f, 0.92f)
                }
        ) {
            Momo(
                modifier = Modifier.fillMaxSize(),
                mood = mood,
                celebrateKey = celebrate.takeIf { it > 0 },
                interactive = scene == IntroScene.TAP && !leaving,
                onTap = ::onMomoTap,
                contentDescription = if (scene == IntroScene.TAP) "Momo. Tap to give him a headpat" else "Momo, your Pockit buddy"
            )
        }

        // Coins and confetti fly above everything.
        if (motion) Canvas(Modifier.fillMaxSize()) {
            particles.draw(this, clock.longValue, coinColors, dp)
        }

        AnimatedVisibility(
            visible = lastBackAt != null,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 104.dp),
            enter = fadeIn(), exit = fadeOut()
        ) {
            Surface(shape = PockitRadius.pillShape, color = PockitColors.surface, contentColor = PockitColors.text) {
                Text(BACK_HINT, Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.sm), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

// ---------------------------------------------------------------------------------------------
// Pieces
// ---------------------------------------------------------------------------------------------

private enum class TailSide { TOP, START }

/** White speech bubble with a small tail and typewriter text; pops in with a spring. */
@Composable
private fun SpeechBubble(text: String, motion: Boolean, tail: TailSide) {
    val pop = remember { Animatable(if (motion) 0.6f else 1f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 420f)) }
    val bubble = PockitColors.surface
    val origin = if (tail == TailSide.TOP) TransformOrigin(0.5f, 0f) else TransformOrigin(0f, 0.5f)
    val body: @Composable () -> Unit = {
        Surface(shape = PockitRadius.cardShape, color = bubble, shadowElevation = 2.dp) {
            TypewriterText(text, motion, Modifier.padding(horizontal = PockitSpacing.xl, vertical = PockitSpacing.md))
        }
    }
    val tailShape: @Composable (Modifier) -> Unit = { m ->
        Canvas(m.size(16.dp)) {
            val path = Path().apply {
                if (tail == TailSide.TOP) {
                    moveTo(size.width / 2f, 0f); lineTo(size.width, size.height); lineTo(0f, size.height)
                } else {
                    moveTo(0f, size.height / 2f); lineTo(size.width, 0f); lineTo(size.width, size.height)
                }
                close()
            }
            drawPath(path, bubble)
        }
    }
    val layer = Modifier.graphicsLayer {
        scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
        transformOrigin = origin
    }
    if (tail == TailSide.TOP) {
        Column(layer, horizontalAlignment = Alignment.CenterHorizontally) {
            tailShape(Modifier.offset(y = 1.dp))
            body()
        }
    } else {
        Row(layer.padding(top = PockitSpacing.md), verticalAlignment = Alignment.Top) {
            tailShape(Modifier.padding(top = PockitSpacing.md).offset(x = 1.dp))
            body()
        }
    }
}

/** Reveals [text] letter by letter; the rest is laid out invisibly so the bubble never resizes. */
@Composable
private fun TypewriterText(text: String, motion: Boolean, modifier: Modifier = Modifier) {
    var shown by remember(text) { mutableIntStateOf(if (motion) 0 else text.length) }
    LaunchedEffect(text, motion) {
        if (!motion) { shown = text.length; return@LaunchedEffect }
        delay(160)
        for (i in 1..text.length) {
            shown = i
            delay(if (text[i - 1] in ",.!") 140L else 36L)
        }
    }
    Text(
        buildAnnotatedString {
            append(text.substring(0, shown))
            withStyle(SpanStyle(color = Color.Transparent)) { append(text.substring(shown)) }
        },
        modifier = modifier.clearAndSetSemantics {
            contentDescription = text
            liveRegion = LiveRegionMode.Polite
        },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = PockitColors.text,
        textAlign = TextAlign.Center
    )
}

/** Track / Split / Save card: pops with an overshooting spring and lifts while Momo talks about it. */
@Composable
private fun FeatureCard(feature: Feature, visible: Boolean, active: Boolean, motion: Boolean, modifier: Modifier = Modifier) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) pop.animateTo(1f, if (motion) spring(dampingRatio = 0.42f, stiffness = 380f) else tween(0))
    }
    val lift by animateFloatAsState(if (active) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 300f), label = "card_lift")
    val border = PockitColors.primary
    Surface(
        modifier = modifier.graphicsLayer {
            scaleX = pop.value; scaleY = pop.value
            alpha = pop.value.coerceIn(0f, 1f)
            rotationZ = (1f - pop.value) * -14f
            translationY = -lift * 8f * density
        },
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        border = BorderStroke(2.dp, border.copy(alpha = lift))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = PockitSpacing.lg, horizontal = PockitSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            Box(Modifier.size(44.dp).background(PockitColors.primarySoft, CircleShape), contentAlignment = Alignment.Center) {
                Icon(feature.icon, null, tint = PockitColors.brandText, modifier = Modifier.size(24.dp))
            }
            Text(feature.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PockitColors.text)
        }
    }
}

/** A tiny, non-interactive picture of Home with the "Momo says" card highlighted. */
@Composable
private fun MiniHomePreview(motion: Boolean, modifier: Modifier = Modifier) {
    val pulse = if (motion) rememberInfiniteTransition(label = "mini_home").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "mini_pulse"
    ) else null
    val ring = PockitColors.primary
    val enter = remember { Animatable(if (motion) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 160f)) }
    Surface(
        modifier = modifier
            .graphicsLayer { translationY = enter.value * 220f * density; alpha = 1f - enter.value }
            .clearAndSetSemantics { contentDescription = "Preview of Home with the Momo says card" },
        shape = PockitRadius.heroShape,
        color = PockitColors.background,
        border = BorderStroke(1.dp, PockitColors.border)
    ) {
        Column(Modifier.padding(PockitSpacing.md), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Home", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PockitColors.text, modifier = Modifier.weight(1f))
                Box(Modifier.size(22.dp).background(PockitColors.elevated, CircleShape))
            }
            Surface(shape = PockitRadius.cardShape, color = PockitColors.hero) {
                Column(Modifier.fillMaxWidth().padding(PockitSpacing.md), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recorded balance", style = MaterialTheme.typography.labelSmall, color = PockitColors.onHeroMuted)
                    Box(Modifier.width(110.dp).height(14.dp).background(PockitColors.primary, RoundedCornerShape(7.dp)))
                    Box(Modifier.width(70.dp).height(8.dp).background(PockitColors.onHeroMuted.copy(alpha = 0.35f), RoundedCornerShape(4.dp)))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                listOf("Add expense", "Add income").forEach {
                    Surface(Modifier.weight(1f), shape = PockitRadius.pillShape, color = PockitColors.elevated) {
                        Text(it, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.labelSmall, color = PockitColors.textMuted, textAlign = TextAlign.Center)
                    }
                }
            }
            Box {
                Surface(
                    shape = PockitRadius.cardShape,
                    color = PockitColors.surface,
                    border = BorderStroke(2.dp, ring),
                    modifier = Modifier.fillMaxWidth().graphicsLayer {
                        val p = pulse?.value ?: 0f
                        val s = 1f + 0.025f * sin(p * 2f * PI.toFloat())
                        scaleX = s; scaleY = s
                    }
                ) {
                    Row(Modifier.padding(PockitSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Momo(Modifier.size(40.dp), mood = MomoMood.HAPPY, interactive = false)
                        Column(Modifier.padding(start = PockitSpacing.sm)) {
                            Text("Momo says", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = PockitColors.textMuted)
                            Text("A tip from your own numbers", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = PockitColors.text)
                        }
                    }
                }
                Icon(
                    Icons.Outlined.TouchApp, null, tint = PockitColors.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).size(30.dp).graphicsLayer {
                        val p = pulse?.value ?: 0f
                        translationX = -10f * density
                        translationY = (14f + 6f * sin(p * 2f * PI.toFloat())) * density
                    }
                )
            }
        }
    }
}

@Composable
private fun TapMePill(motion: Boolean) {
    val bounce = if (motion) rememberInfiniteTransition(label = "tap_me").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "tap_me_bounce"
    ) else null
    Surface(
        modifier = Modifier.graphicsLayer { translationY = -(bounce?.value ?: 0f) * 6f * density },
        shape = PockitRadius.pillShape,
        color = PockitColors.primary,
        contentColor = PockitColors.onPrimary
    ) {
        Row(Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.TouchApp, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tap me!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Coins and confetti (plain objects, drawn from the frame clock; no state per particle)
// ---------------------------------------------------------------------------------------------

internal class CoinColors(val fill: Color, val rim: Color, val shine: Color)

private class Particle(
    val x0: Float, val y0: Float, val vx: Float, val vy: Float,
    val born: Long, val life: Long, val size: Float, val spin: Float,
    val color: Color?, val phase: Float
)

private class Particles {
    private val items = ArrayList<Particle>()

    fun prune(now: Long) {
        items.removeAll { now - it.born > it.life }
    }

    /** A small upward fan of spinning coins from a card. */
    fun coins(origin: Offset, now: Long, dp: Float, random: Random) {
        repeat(7) {
            val angle = Math.toRadians(-150.0 + random.nextDouble() * 120.0)
            val speed = (380f + random.nextFloat() * 260f) * dp
            items += Particle(
                origin.x, origin.y, (cos(angle) * speed).toFloat(), (sin(angle) * speed).toFloat(),
                now, 1_100L, (7f + random.nextFloat() * 4f) * dp, 6f + random.nextFloat() * 6f, null, random.nextFloat()
            )
        }
    }

    /** Confetti burst from Momo's headpat. */
    fun confetti(origin: Offset, now: Long, dp: Float, colors: List<Color>, random: Random) {
        repeat(40) {
            val angle = Math.toRadians(-172.0 + random.nextDouble() * 164.0)
            val speed = (480f + random.nextFloat() * 560f) * dp
            items += Particle(
                origin.x, origin.y - 30f * dp, (cos(angle) * speed).toFloat(), (sin(angle) * speed).toFloat(),
                now, 1_700L + random.nextLong(400L), (5f + random.nextFloat() * 4f) * dp, 4f + random.nextFloat() * 8f,
                colors[random.nextInt(colors.size)], random.nextFloat() * 6f
            )
        }
    }

    fun draw(scope: DrawScope, now: Long, coin: CoinColors, dp: Float) = with(scope) {
        val gravity = 1_500f * dp
        for (p in items) {
            val age = now - p.born
            if (age < 0) continue
            val t = age / 1000f
            val life = (age.toFloat() / p.life).coerceIn(0f, 1f)
            val fade = if (life > 0.7f) 1f - (life - 0.7f) / 0.3f else 1f
            val confetti = p.color != null
            val drag = if (confetti) 0.55f else 1f
            val x = p.x0 + p.vx * t * drag + if (confetti) sin(t * 7f + p.phase) * 10f * dp else 0f
            val y = p.y0 + p.vy * t * drag + 0.5f * gravity * t * t * (if (confetti) 0.6f else 1f)
            if (p.color != null) {
                rotate(t * p.spin * 57f + p.phase * 57f, Offset(x, y)) {
                    drawRect(p.color, Offset(x - p.size / 2f, y - p.size / 4f), Size(p.size, p.size / 2f), alpha = fade)
                }
            } else drawCoin(Offset(x, y), p.size, t * p.spin + p.phase, fade, coin)
        }
    }
}

/** A gold coin that "spins" by squeezing its width. */
internal fun DrawScope.drawCoin(center: Offset, r: Float, spin: Float, alpha: Float, c: CoinColors) {
    val sx = abs(cos(spin)).coerceAtLeast(0.22f)
    scale(sx, 1f, pivot = center) {
        drawCircle(c.fill, r, center, alpha = alpha)
        drawCircle(c.rim, r, center, alpha = alpha, style = Stroke(r * 0.16f))
        drawCircle(c.rim, r * 0.55f, center, alpha = alpha * 0.7f, style = Stroke(r * 0.1f))
        drawCircle(c.shine, r * 0.22f, Offset(center.x - r * 0.35f, center.y - r * 0.35f), alpha = alpha * 0.8f)
    }
}

/** Background coins in three depths; nearer ones are bigger, brighter, faster and shift more per scene. */
private val AMBIENT = List(12) { i ->
    val r = Random(31 * i + 7)
    floatArrayOf(r.nextFloat(), r.nextFloat(), listOf(0.35f, 0.65f, 1f)[i % 3], r.nextFloat() * 6f)
}

private fun DrawScope.drawAmbientCoins(t: Float, parallax: Float, alpha: Float, dp: Float, c: CoinColors) {
    for (coin in AMBIENT) {
        val (xf, yf, depth, phase) = coin
        val r = (5f + 7f * depth) * dp
        val travel = size.height + r * 4f
        val y = size.height + r * 2f - ((yf * travel + t * (18f + 30f * depth) * dp) % travel)
        val x = xf * size.width + sin(t * 0.7f + phase) * 14f * dp * depth - parallax * 22f * dp * depth
        val wrappedX = ((x % size.width) + size.width) % size.width
        drawCoin(Offset(wrappedX, y), r, t * (0.8f + depth) + phase, alpha * (0.14f + 0.3f * depth), c)
    }
}
