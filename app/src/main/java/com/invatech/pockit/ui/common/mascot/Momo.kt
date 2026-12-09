package com.invatech.pockit.ui.common.mascot

/*
 * Momo, Pockit's butter-yellow bean mascot, drawn directly in Compose from the parts of
 * Shivam's mascot.svg (512 x 512 viewport). Body, arms, feet and face are separate so they can
 * animate: idle bob/breathing and blinking, mood faces, arm waves and a tap "headpat" jump.
 * All motion is read in the draw phase (no recomposition per frame) and switches off when
 * MotionSettings is disabled. Illustration colours come from LocalMascotSkin (MascotSkins.kt), so Momo follows the Store theme;
 * MomoColors is the default skin.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.theme.LocalMascotSkin
import com.invatech.pockit.ui.theme.MomoSkin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Momo's facial expressions. Each maps to a face and a small idle behaviour. */
enum class MomoMood { HAPPY, EXCITED, WORRIED, SLEEPY, NEUTRAL }

/** Path data from mascot.svg, parsed once. Arms are split from the silhouette so they can wave. */
private object MomoArt {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()

    val footLeft by lazy { p("M162 375 C148 395 145 428 157 442 C172 461 199 447 213 419 L227 388 Z") }
    val footRight by lazy { p("M320 387 C315 410 321 445 341 449 C363 453 378 426 376 389 Z") }
    val body by lazy {
        p("M158 149 C145 154 127 156 123 144 C115 119 151 80 190 62 C249 34 322 41 366 76 C413 113 428 173 416 231 " +
            "C421 252 424 274 425 295 C417 340 391 378 355 397 C313 420 260 426 208 415 C156 405 120 378 108 341 " +
            "C102 324 100 305 102 285 C104 266 108 247 115 231 C122 197 137 166 158 149 Z")
    }
    val shade by lazy {
        p("M407 160 C418 198 411 228 401 253 C417 234 446 215 458 222 C469 230 456 258 420 281 C412 329 387 366 351 388 C313 410 260 416 211 405 " +
            "C167 396 137 376 122 347 C167 376 219 384 276 369 C351 349 389 276 407 160 Z")
    }
    // Fills reach into the body so the silhouette seam stays hidden; only the outer edge is stroked.
    val rightArmFill by lazy { p("M416 231 C434 212 452 204 465 216 C483 232 464 270 425 295 C408 282 404 250 416 231 Z") }
    val rightArmEdge by lazy { p("M416 231 C434 212 452 204 465 216 C483 232 464 270 425 295") }
    val leftArmFill by lazy { p("M102 285 C77 272 53 248 58 228 C64 206 91 211 115 231 C128 248 120 272 102 285 Z") }
    val leftArmEdge by lazy { p("M102 285 C77 272 53 248 58 228 C64 206 91 211 115 231") }
    val creases by lazy { p("M115 231 C123 237 130 244 136 251 M416 231 C408 240 402 248 398 256") }
    val headShine by lazy { p("M273 65 C300 61 334 70 352 87 C363 97 356 108 345 105 C325 99 306 86 280 82 C265 80 262 68 273 65 Z") }
    val armShine by lazy { p("M82 226 C92 224 105 232 112 240 C116 247 110 251 104 247 C94 239 85 236 79 236 C73 235 75 228 82 226 Z") }
    val mouthHappy by lazy { p("M246 241 C258 242 278 239 287 232 C291 250 289 266 278 273 C264 282 251 269 246 241 Z") }
    val tongueHappy by lazy { p("M258 259 C266 250 279 250 285 255 C283 264 278 270 272 270 C266 270 261 266 258 259 Z") }
    val mouthExcited by lazy { p("M238 238 C258 242 284 236 297 225 C303 252 298 276 281 284 C262 293 244 276 238 238 Z") }
    val tongueExcited by lazy { p("M254 266 C264 255 282 255 290 261 C287 273 280 281 271 281 C263 281 257 275 254 266 Z") }
    val mouthWorried by lazy { p("M247 264 C255 252 272 248 284 254") }
    val mouthNeutral by lazy { p("M247 246 C257 257 276 255 286 243") }
    val eyesHappyClosed by lazy { p("M196 230 C200 214 216 212 221 226 M307 216 C311 200 327 198 332 212") }
    val eyesSleepy by lazy { p("M196 222 C202 232 215 232 221 221 M307 208 C313 218 326 218 332 207") }
    val browsWorried by lazy { p("M190 202 L222 190 M305 178 L337 186") }
    val sweat by lazy { p("M398 132 C390 148 386 158 392 166 C398 174 410 170 410 160 C410 152 404 144 398 132 Z") }
    val zed by lazy { p("M0 0 H22 L0 26 H22") }
}

private const val ARM_RIGHT_PIVOT_X = 420f
private const val ARM_RIGHT_PIVOT_Y = 263f
private const val ARM_LEFT_PIVOT_X = 108f
private const val ARM_LEFT_PIVOT_Y = 258f
private const val TWO_PI = (2 * PI).toFloat()

/**
 * Draws Momo at the size of [modifier] (square). [mood] sets the face; changing [celebrateKey]
 * to a new non-null value plays a jump and arm wave (use it for success moments). A tap gives a
 * headpat reaction when [interactive]. Motion is skipped when animations are turned off.
 */
@Composable
fun Momo(
    modifier: Modifier = Modifier,
    mood: MomoMood = MomoMood.HAPPY,
    celebrateKey: Any? = null,
    interactive: Boolean = true,
    onTap: (() -> Unit)? = null,
    contentDescription: String = "Momo, your Pockit buddy"
) {
    val motion by MotionSettings.enabled.collectAsState()
    val skin = LocalMascotSkin.current.momo
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var reaction by remember { mutableStateOf<MomoMood?>(null) }
    val face = reaction ?: mood

    val phase: State<Float>? = if (motion) {
        rememberInfiniteTransition(label = "momo_idle").animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                tween(if (face == MomoMood.SLEEPY) 4200 else 2800, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "momo_phase"
        )
    } else null
    val blink = remember { Animatable(1f) }
    val jump = remember { Animatable(0f) }
    val squash = remember { Animatable(1f) }
    val wiggle = remember { Animatable(0f) }
    val wave = remember { Animatable(0f) }

    LaunchedEffect(motion, face) {
        blink.snapTo(1f)
        if (!motion || face == MomoMood.SLEEPY || face == MomoMood.EXCITED) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(2400L, 5200L))
            blink.animateTo(0.08f, tween(70))
            blink.animateTo(1f, tween(110))
        }
    }

    fun react(target: MomoMood) {
        reaction = target
        scope.launch {
            if (motion) {
                launch {
                    squash.animateTo(0.92f, tween(90))
                    squash.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
                }
                launch {
                    delay(60)
                    jump.animateTo(-38f, tween(170, easing = FastOutSlowInEasing))
                    jump.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 420f))
                }
                launch {
                    wiggle.animateTo(0f, keyframes {
                        durationMillis = 620
                        7f at 110; -6f at 230; 4f at 350; -2f at 470
                    })
                }
                launch {
                    wave.snapTo(0f)
                    wave.animateTo(1f, tween(1300, easing = LinearEasing))
                    wave.snapTo(0f)
                }
            }
            delay(1400)
            reaction = null
        }
    }

    LaunchedEffect(celebrateKey) { if (celebrateKey != null) react(MomoMood.EXCITED) }

    val semantics = Modifier.semantics { this.contentDescription = contentDescription }
    val tap = if (interactive) Modifier.clickable(
        interactionSource = null,
        indication = null,
        role = Role.Button,
        onClickLabel = "Pat Momo"
    ) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        react(MomoMood.EXCITED)
        onTap?.invoke()
    } else Modifier

    Canvas(modifier.aspectRatio(1f).then(semantics).then(tap)) {
        val t = phase?.value ?: 0f
        val unit = size.minDimension / 512f
        val bob = if (phase == null) 0f else sin(t) * if (face == MomoMood.SLEEPY) 4f else 7f
        val breathe = if (phase == null) 0f else sin(t) * 0.016f
        val shiver = if (phase != null && face == MomoMood.WORRIED) sin(t * 9f) * 1.6f else 0f
        val waveProgress = wave.value
        val celebrating = waveProgress > 0f
        // Arms: a decaying wave after a tap/celebration, a cheerful lift when excited, a tiny sway otherwise.
        val armLift = when {
            celebrating -> 12f + sin(waveProgress * TWO_PI * 3f) * 14f * (1f - waveProgress)
            face == MomoMood.EXCITED -> 10f + sin(t * 2f) * 8f
            face == MomoMood.WORRIED -> -4f
            phase != null -> sin(t) * 2.5f
            else -> 0f
        }
        translate(
            left = (size.width - 512f * unit) / 2f,
            top = (size.height - 512f * unit) / 2f
        ) {
            scale(unit, unit, pivot = Offset.Zero) {
                withTransform({
                    translate(left = shiver, top = bob + jump.value)
                    rotate(wiggle.value, pivot = Offset(256f, 300f))
                    scale(scaleX = (1f - breathe / 2f) * (2f - squash.value), scaleY = (1f + breathe) * squash.value, pivot = Offset(256f, 440f))
                }) {
                    drawMomo(skin, face, armLift, blink.value, t, phase != null)
                }
            }
        }
    }
}

private fun DrawScope.drawMomo(skin: MomoSkin, face: MomoMood, armLift: Float, blink: Float, t: Float, animated: Boolean) {
    val outline = skin.outline
    val line = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val bodyBrush = Brush.linearGradient(
        0f to skin.bodyLight, 0.57f to skin.bodyMid, 1f to skin.bodyDeep,
        start = Offset(145f, 70f), end = Offset(392f, 417f)
    )
    val feetBrush = Brush.verticalGradient(listOf(skin.feetTop, skin.feetBottom), startY = 375f, endY = 455f)

    // Feet sit behind the body.
    listOf(MomoArt.footLeft, MomoArt.footRight).forEach {
        drawPath(it, feetBrush)
        drawPath(it, outline, style = line)
    }
    // Body with its soft shade kept inside the silhouette.
    drawPath(MomoArt.body, bodyBrush)
    clipPath(MomoArt.body) { drawPath(MomoArt.shade, skin.shade, alpha = 0.24f) }
    drawPath(MomoArt.body, outline, style = line)

    // Arms rotate about the shoulders: positive lift raises both.
    rotate(-armLift, pivot = Offset(ARM_RIGHT_PIVOT_X, ARM_RIGHT_PIVOT_Y)) {
        drawPath(MomoArt.rightArmFill, bodyBrush)
        drawPath(MomoArt.rightArmEdge, outline, style = line)
    }
    rotate(armLift, pivot = Offset(ARM_LEFT_PIVOT_X, ARM_LEFT_PIVOT_Y)) {
        drawPath(MomoArt.leftArmFill, bodyBrush)
        drawPath(MomoArt.leftArmEdge, outline, style = line)
        drawPath(MomoArt.armShine, skin.shine, alpha = 0.75f)
    }
    drawPath(MomoArt.creases, outline, style = Stroke(width = 8f, cap = StrokeCap.Round))

    // Glossy highlights.
    drawPath(MomoArt.headShine, skin.shine, alpha = 0.92f)
    rotate(-34f, pivot = Offset(369f, 115f)) {
        drawOval(skin.shine, topLeft = Offset(359f, 102f), size = Size(20f, 26f), alpha = 0.85f)
    }

    drawFace(skin, face, blink, t, animated)
}

private fun DrawScope.drawFace(skin: MomoSkin, face: MomoMood, blink: Float, t: Float, animated: Boolean) {
    val outline = skin.outline
    val thin = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Eyes
    when (face) {
        MomoMood.EXCITED -> drawPath(MomoArt.eyesHappyClosed, outline, style = thin)
        MomoMood.SLEEPY -> drawPath(MomoArt.eyesSleepy, outline, style = thin)
        else -> {
            val eyeScale = if (face == MomoMood.WORRIED) 0.9f else 1f
            listOf(Offset(208f, 224f), Offset(319f, 210f)).forEach { c ->
                rotate(-8f, pivot = c) {
                    val w = 19.6f * eyeScale
                    val h = 22f * eyeScale * blink
                    drawOval(outline, topLeft = Offset(c.x - w / 2f, c.y - h / 2f), size = Size(w, h))
                    if (blink > 0.6f) drawCircle(skin.eyeGlint, radius = 2.5f, center = Offset(c.x - 3f, c.y - 4f), alpha = 0.85f)
                }
            }
        }
    }

    // Mouth
    when (face) {
        MomoMood.HAPPY -> {
            drawPath(MomoArt.mouthHappy, outline)
            drawPath(MomoArt.mouthHappy, outline, style = Stroke(5f, join = StrokeJoin.Round))
            drawPath(MomoArt.tongueHappy, skin.tongue)
        }
        MomoMood.EXCITED -> {
            drawPath(MomoArt.mouthExcited, outline)
            drawPath(MomoArt.mouthExcited, outline, style = Stroke(5f, join = StrokeJoin.Round))
            drawPath(MomoArt.tongueExcited, skin.tongue)
        }
        MomoMood.WORRIED -> {
            drawPath(MomoArt.mouthWorried, outline, style = thin)
            drawPath(MomoArt.browsWorried, outline, style = Stroke(7f, cap = StrokeCap.Round))
            val drip = if (animated) (sin(t) + 1f) * 3f else 0f
            translate(top = drip) { drawPath(MomoArt.sweat, skin.sweat, alpha = 0.9f) }
        }
        MomoMood.SLEEPY -> {
            drawOval(outline, topLeft = Offset(259f, 245f), size = Size(15f, 18f))
            val rise = if (animated) (t / TWO_PI) else 0.5f
            listOf(0f to 1f, 0.5f to 0.7f).forEach { (offset, s) ->
                val p = (rise + offset) % 1f
                translate(left = 392f + p * 26f, top = 96f - p * 46f) {
                    scale(s, s, pivot = Offset.Zero) {
                        drawPath(MomoArt.zed, outline, alpha = 1f - p * 0.8f, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
        MomoMood.NEUTRAL -> drawPath(MomoArt.mouthNeutral, outline, style = thin)
    }

    // Blush (softer when worried or sleepy).
    val blushAlpha = when (face) {
        MomoMood.EXCITED -> 1f
        MomoMood.WORRIED, MomoMood.SLEEPY -> 0.55f
        else -> 0.9f
    }
    listOf(
        Offset(171f, 247f), Offset(184f, 246f), Offset(342f, 230f), Offset(355f, 228f)
    ).forEach { start ->
        drawLine(skin.blush, start, Offset(start.x - 4f, start.y + 9f), strokeWidth = 8.5f, cap = StrokeCap.Round, alpha = blushAlpha)
    }
}
