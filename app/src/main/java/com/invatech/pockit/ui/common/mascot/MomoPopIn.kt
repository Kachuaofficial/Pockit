package com.invatech.pockit.ui.common.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.invatech.pockit.ui.common.motion.MotionSettings
import kotlinx.coroutines.launch

/**
 * [Momo] that springs in the first time it appears (drop, squash, settle). With [shiver] (worried
 * moments like over budget) it gives a short nervous side-to-side shake after landing. Motion is
 * read in graphicsLayer only and skipped when animations are off.
 */
@Composable
fun MomoPopIn(
    modifier: Modifier = Modifier,
    mood: MomoMood = MomoMood.HAPPY,
    shiver: Boolean = false,
    interactive: Boolean = true,
    contentDescription: String = "Momo, your Pockit buddy"
) {
    val motion by MotionSettings.enabled.collectAsState()
    val appear = remember { Animatable(if (motion) 0f else 1f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!motion) return@LaunchedEffect
        launch { appear.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
        if (shiver) {
            kotlinx.coroutines.delay(380)
            repeat(3) {
                shake.animateTo(1f, tween(55)); shake.animateTo(-1f, tween(70))
            }
            shake.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 600f))
        }
    }
    Momo(
        modifier = modifier.graphicsLayer {
            val p = appear.value
            scaleY = 0.55f + 0.45f * p
            scaleX = 1f + (1f - p) * 0.3f                         // keeps volume: squash wide, stretch thin on overshoot
            alpha = (p * 2f).coerceIn(0f, 1f)
            translationY = (1f - p) * -18f * density
            translationX = shake.value * 3f * density
            rotationZ = shake.value * 4f
            transformOrigin = TransformOrigin(0.5f, 1f)
        },
        mood = mood,
        interactive = interactive,
        contentDescription = contentDescription
    )
}
