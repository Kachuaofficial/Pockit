package com.invatech.pockit.ui.common.mascot

/*
 * Shared API for Pockit's co-mascots. Momo (money tips, tracking, budgets) and Suzu (friends,
 * groups, gentle and social moments) share one mood vocabulary, so screens can say "a happy
 * mascot" and pick the character by context. MascotPopIn springs either one in; MascotDuo shows
 * both together. Colours follow the Store theme via LocalMascotSkin; motion is off with
 * MotionSettings.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.common.motion.MotionSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class MascotCharacter { MOMO, SUZU }

/** One mood vocabulary for both mascots; each maps to the closest face/pose of each character. */
enum class MascotMood(val momo: MomoMood, val suzu: SuzuMood) {
    HAPPY(MomoMood.HAPPY, SuzuMood.HAPPY),
    WELCOME(MomoMood.HAPPY, SuzuMood.WELCOME),
    EXCITED(MomoMood.EXCITED, SuzuMood.CELEBRATING),
    NEUTRAL(MomoMood.NEUTRAL, SuzuMood.THINKING),
    THINKING(MomoMood.NEUTRAL, SuzuMood.THINKING),
    STUDYING(MomoMood.NEUTRAL, SuzuMood.STUDYING),
    SHY(MomoMood.HAPPY, SuzuMood.SHY),
    SURPRISED(MomoMood.EXCITED, SuzuMood.SURPRISED),
    WORRIED(MomoMood.WORRIED, SuzuMood.SAD),
    SAD(MomoMood.WORRIED, SuzuMood.SAD),
    ANGRY(MomoMood.WORRIED, SuzuMood.ANGRY),
    SLEEPY(MomoMood.SLEEPY, SuzuMood.SLEEPY);

    companion object {
        fun of(momo: MomoMood): MascotMood = when (momo) {
            MomoMood.HAPPY -> HAPPY
            MomoMood.EXCITED -> EXCITED
            MomoMood.WORRIED -> WORRIED
            MomoMood.SLEEPY -> SLEEPY
            MomoMood.NEUTRAL -> NEUTRAL
        }

        fun of(suzu: SuzuMood): MascotMood = when (suzu) {
            SuzuMood.WELCOME -> WELCOME
            SuzuMood.HAPPY -> HAPPY
            SuzuMood.SHY -> SHY
            SuzuMood.SAD -> SAD
            SuzuMood.ANGRY -> ANGRY
            SuzuMood.THINKING -> THINKING
            SuzuMood.STUDYING -> STUDYING
            SuzuMood.CELEBRATING -> EXCITED
            SuzuMood.SLEEPY -> SLEEPY
            SuzuMood.SURPRISED -> SURPRISED
        }
    }
}

/** Draws [character] in [mood]. */
@Composable
fun Mascot(
    character: MascotCharacter,
    mood: MascotMood,
    modifier: Modifier = Modifier,
    celebrateKey: Any? = null,
    interactive: Boolean = true,
    contentDescription: String? = null,
    onTap: (() -> Unit)? = null,
) {
    when (character) {
        MascotCharacter.MOMO -> Momo(modifier, mood.momo, celebrateKey, interactive, onTap, contentDescription ?: "Momo, your Pockit buddy")
        MascotCharacter.SUZU -> Suzu(modifier, mood.suzu, celebrateKey, interactive, onTap, contentDescription ?: "Suzu, Momo's friend")
    }
}

/**
 * A mascot that springs in the first time it appears (drop, squash, settle), after [delayMillis].
 * With [shiver] (worried moments like over budget) it gives a short nervous shake after landing.
 * Motion is read in graphicsLayer only and skipped when animations are off.
 */
@Composable
fun MascotPopIn(
    character: MascotCharacter,
    mood: MascotMood,
    modifier: Modifier = Modifier,
    shiver: Boolean = false,
    interactive: Boolean = true,
    delayMillis: Long = 0L,
    contentDescription: String? = null,
    celebrateKey: Any? = null,
    onTap: (() -> Unit)? = null,
) {
    val motion by MotionSettings.enabled.collectAsState()
    val appear = remember { Animatable(if (motion) 0f else 1f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!motion) return@LaunchedEffect
        if (delayMillis > 0) delay(delayMillis)
        launch { appear.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
        if (shiver) {
            delay(380)
            repeat(3) {
                shake.animateTo(1f, tween(55)); shake.animateTo(-1f, tween(70))
            }
            shake.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 600f))
        }
    }
    Mascot(
        character = character,
        mood = mood,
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
        interactive = interactive,
        contentDescription = contentDescription,
        celebrateKey = celebrateKey,
        onTap = onTap,
    )
}

/**
 * Momo and Suzu side by side (Suzu pops in a beat later). [size] is Momo's size; Suzu is drawn
 * slightly larger because her art has more padding.
 */
@Composable
fun MascotDuo(
    modifier: Modifier = Modifier,
    momoMood: MascotMood = MascotMood.HAPPY,
    suzuMood: MascotMood = MascotMood.WELCOME,
    size: Dp = 88.dp,
    shiver: Boolean = false,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy((-6).dp), verticalAlignment = Alignment.Bottom) {
        MascotPopIn(MascotCharacter.MOMO, momoMood, Modifier.size(size), shiver = shiver)
        MascotPopIn(MascotCharacter.SUZU, suzuMood, Modifier.size(size * 1.12f), shiver = shiver, delayMillis = 140)
    }
}

/**
 * Mascot slot for cards and empty states: Momo when only [momo] is set, Suzu when only [suzu] is
 * set, both together when both are set. Draws nothing when both are null.
 */
@Composable
fun MascotSlot(
    momo: MomoMood?,
    suzu: SuzuMood?,
    size: Dp,
    shiver: Boolean = false,
    interactive: Boolean = true,
    contentDescription: String? = null,
) {
    when {
        momo != null && suzu != null -> MascotDuo(
            momoMood = MascotMood.of(momo), suzuMood = MascotMood.of(suzu), size = size * 0.86f, shiver = shiver
        )
        momo != null -> MascotPopIn(MascotCharacter.MOMO, MascotMood.of(momo), Modifier.size(size), shiver, interactive, contentDescription = contentDescription)
        suzu != null -> MascotPopIn(MascotCharacter.SUZU, MascotMood.of(suzu), Modifier.size(size * 1.12f), shiver, interactive, contentDescription = contentDescription)
    }
}
