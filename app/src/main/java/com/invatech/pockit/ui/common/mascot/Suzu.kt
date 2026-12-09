package com.invatech.pockit.ui.common.mascot

/*
 * Suzu, Momo's friend: a yellow bean in a dress and bow, drawn as vectors from Shivam's ten mood
 * SVGs (flattened into SuzuArtData by tools/mascot/gen_suzu.py, 1248 x 1248 viewport). Every colour
 * comes from LocalMascotSkin, so her dress, bow and body follow the active Store theme. Motion
 * matches Momo: idle bob/breathing, bow sway, twinkling sparkles, tap = jump + wiggle; all read in
 * draw and off when MotionSettings is disabled.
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.invatech.pockit.ui.theme.SuzuGradient
import com.invatech.pockit.ui.theme.SuzuSkin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Suzu's ten moods, one per source SVG. */
enum class SuzuMood(internal val data: String) {
    WELCOME(SuzuArtData.WELCOME),
    HAPPY(SuzuArtData.HAPPY),
    SHY(SuzuArtData.SHY),
    SAD(SuzuArtData.SAD),
    ANGRY(SuzuArtData.ANGRY),
    THINKING(SuzuArtData.THINKING),
    STUDYING(SuzuArtData.STUDYING),
    CELEBRATING(SuzuArtData.CELEBRATING),
    SLEEPY(SuzuArtData.SLEEPY),
    SURPRISED(SuzuArtData.SURPRISED),
}

/** Which part of Suzu a shape belongs to, so parts can animate. */
internal enum class SuzuPart { BODY, BOW, SPARKLE }

/** One parsed shape line of [SuzuArtData]. Colours are raw art ARGB, resolved against a skin. */
internal class SuzuShapeSpec(
    val part: SuzuPart,
    val fillArgb: Int?,
    val gradient: SuzuGradient?,
    val gradientStart: Offset,
    val gradientEnd: Offset,
    val strokeArgb: Int?,
    val strokeWidth: Float,
    val alpha: Float,
    val pathData: String,
)

internal object SuzuArt {
    const val VIEWPORT = 1248f
    private val parsed = arrayOfNulls<List<SuzuShapeSpec>>(SuzuMood.entries.size)

    /** Parses one line; pure Kotlin so unit tests can check the generated data. */
    fun parseLine(line: String): SuzuShapeSpec {
        val f = line.split('|')
        require(f.size == 6) { "Bad Suzu line: $line" }
        val part = when (f[0]) { "W" -> SuzuPart.BOW; "S" -> SuzuPart.SPARKLE; else -> SuzuPart.BODY }
        var fill: Int? = null
        var gradient: SuzuGradient? = null
        var start = Offset.Zero
        var end = Offset.Zero
        when {
            f[1] == "-" -> Unit
            f[1].startsWith("@") -> {
                val g = f[1].substring(1).split(' ')
                gradient = SuzuGradient.valueOf(g[0].uppercase())
                start = Offset(g[1].toFloat(), g[2].toFloat())
                end = Offset(g[3].toFloat(), g[4].toFloat())
            }
            else -> fill = hexArgb(f[1])
        }
        val stroke = if (f[2] == "-") null else hexArgb(f[2])
        return SuzuShapeSpec(part, fill, gradient, start, end, stroke, f[3].toFloat(), f[4].toFloat(), f[5])
    }

    private fun hexArgb(hex: String): Int = (0xFF000000 or hex.removePrefix("#").toLong(16)).toInt()

    fun specs(mood: SuzuMood): List<SuzuShapeSpec> = parsed[mood.ordinal]
        ?: mood.data.lineSequence().filter { it.isNotBlank() }.map(::parseLine).toList().also { parsed[mood.ordinal] = it }
}

/** A shape ready to draw with one skin: path and brushes are built once per mood + skin. */
private class SuzuShape(val part: SuzuPart, val fill: Brush?, val stroke: Brush?, val strokeStyle: Stroke, val alpha: Float, val path: Path, val center: Offset)

private class SuzuDrawing(val shapes: List<SuzuShape>, val bowPivot: Offset)

private fun buildDrawing(mood: SuzuMood, skin: SuzuSkin): SuzuDrawing {
    var bow: Rect? = null
    val shapes = SuzuArt.specs(mood).map { spec ->
        val path = PathParser().parsePathString(spec.pathData).toPath()
        val bounds = path.getBounds()
        if (spec.part == SuzuPart.BOW) bow = bow?.let { Rect(minOf(it.left, bounds.left), minOf(it.top, bounds.top), maxOf(it.right, bounds.right), maxOf(it.bottom, bounds.bottom)) } ?: bounds
        val fill: Brush? = when {
            spec.gradient != null -> Brush.linearGradient(
                *spec.gradient.stops.map { (offset, tone) -> offset to skin[tone] }.toTypedArray(),
                start = spec.gradientStart, end = spec.gradientEnd
            )
            spec.fillArgb != null -> SolidColor(skin.forArgb(spec.fillArgb))
            else -> null
        }
        SuzuShape(
            spec.part, fill, spec.strokeArgb?.let { SolidColor(skin.forArgb(it)) },
            Stroke(spec.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round), spec.alpha, path, bounds.center
        )
    }
    return SuzuDrawing(shapes, bow?.bottomCenter ?: Offset(SuzuArt.VIEWPORT / 2f, SuzuArt.VIEWPORT / 2f))
}

private const val TWO_PI = (2 * PI).toFloat()

/**
 * Draws Suzu at the size of [modifier] (square). [mood] picks the pose; changing [celebrateKey]
 * to a new non-null value plays a jump (use it for success moments). A tap gives a happy hop when
 * [interactive]. Motion is skipped when animations are turned off.
 */
@Composable
fun Suzu(
    modifier: Modifier = Modifier,
    mood: SuzuMood = SuzuMood.HAPPY,
    celebrateKey: Any? = null,
    interactive: Boolean = true,
    onTap: (() -> Unit)? = null,
    contentDescription: String = "Suzu, Momo's friend"
) {
    val motion by MotionSettings.enabled.collectAsState()
    val skin = LocalMascotSkin.current.suzu
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var reaction by remember { mutableStateOf<SuzuMood?>(null) }
    val pose = reaction ?: mood
    val drawing = remember(pose, skin) { buildDrawing(pose, skin) }

    val phase: State<Float>? = if (motion) {
        rememberInfiniteTransition(label = "suzu_idle").animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                tween(if (pose == SuzuMood.SLEEPY) 4400 else 3000, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "suzu_phase"
        )
    } else null
    val jump = remember { Animatable(0f) }
    val squash = remember { Animatable(1f) }
    val wiggle = remember { Animatable(0f) }

    fun react(target: SuzuMood?) {
        reaction = target
        scope.launch {
            if (motion) {
                launch {
                    squash.animateTo(0.92f, tween(90))
                    squash.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
                }
                launch {
                    delay(60)
                    jump.animateTo(-90f, tween(170, easing = FastOutSlowInEasing))
                    jump.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 420f))
                }
                launch {
                    wiggle.animateTo(0f, keyframes {
                        durationMillis = 620
                        6f at 110; -5f at 230; 3f at 350; -1.5f at 470
                    })
                }
            }
            delay(1400)
            reaction = null
        }
    }

    LaunchedEffect(celebrateKey) { if (celebrateKey != null) react(SuzuMood.CELEBRATING) }

    val semantics = Modifier.semantics { this.contentDescription = contentDescription }
    val tap = if (interactive) Modifier.clickable(
        interactionSource = null,
        indication = null,
        role = Role.Button,
        onClickLabel = "Pat Suzu"
    ) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        react(if (mood == SuzuMood.SAD || mood == SuzuMood.ANGRY) SuzuMood.SHY else SuzuMood.HAPPY)
        onTap?.invoke()
    } else Modifier

    Canvas(modifier.aspectRatio(1f).then(semantics).then(tap)) {
        val t = phase?.value ?: 0f
        val unit = size.minDimension / SuzuArt.VIEWPORT
        val bob = if (phase == null) 0f else sin(t) * if (pose == SuzuMood.SLEEPY) 9f else 16f
        val breathe = if (phase == null) 0f else sin(t) * 0.014f
        val shiver = if (phase != null && pose == SuzuMood.ANGRY) sin(t * 9f) * 3f else 0f
        val bowSway = if (phase == null) 0f else sin(t * 1.5f) * 4f
        translate(
            left = (size.width - SuzuArt.VIEWPORT * unit) / 2f,
            top = (size.height - SuzuArt.VIEWPORT * unit) / 2f
        ) {
            scale(unit, unit, pivot = Offset.Zero) {
                withTransform({
                    translate(left = shiver, top = bob + jump.value)
                    rotate(wiggle.value, pivot = Offset(624f, 760f))
                    scale(scaleX = (1f - breathe / 2f) * (2f - squash.value), scaleY = (1f + breathe) * squash.value, pivot = Offset(624f, 1110f))
                }) {
                    drawSuzu(drawing, bowSway, t, phase != null)
                }
            }
        }
    }
}

private fun DrawScope.drawSuzu(drawing: SuzuDrawing, bowSway: Float, t: Float, animated: Boolean) {
    drawing.shapes.forEachIndexed { index, shape ->
        when (shape.part) {
            SuzuPart.BODY -> drawShape(shape)
            SuzuPart.BOW -> rotate(bowSway, pivot = drawing.bowPivot) { drawShape(shape) }
            SuzuPart.SPARKLE -> {
                val s = if (animated) 0.75f + 0.25f * sin(t * 2f + index) else 1f
                scale(s, s, pivot = shape.center) { drawShape(shape) }
            }
        }
    }
}

private fun DrawScope.drawShape(shape: SuzuShape) {
    shape.fill?.let { drawPath(shape.path, it, alpha = shape.alpha) }
    shape.stroke?.let {
        drawPath(shape.path, it, alpha = shape.alpha, style = shape.strokeStyle)
    }
}
