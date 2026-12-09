package com.invatech.pockit.ui.common.mascot

/*
 * Momo or Suzu living in every screen header. Each route has a companion (Suzu for friends,
 * groups and fun; Momo for money), a mood and a one-line tip. The header badge springs in, idles
 * (bob, blink, bow sway), hops now and then, and on tap reacts and shows its tip in a small speech
 * bubble. The first visit to a screen in a session shows the tip once by itself. Headers find
 * their own route from the NavBackStackEntry they are drawn in, so transitions never mix them up.
 * Motion is off with MotionSettings (the badge and bubble still show, without movement).
 */

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavBackStackEntry
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import kotlinx.coroutines.delay
import kotlin.random.Random

/** Who lives on a screen, how they feel and what they say when tapped. */
@Immutable
data class ScreenMascotSpec(
    val character: MascotCharacter,
    val mood: MascotMood,
    val line: String,
    /** Brings the other mascot along (welcome screens). */
    val duo: Boolean = false,
)

object ScreenMascots {
    private fun momo(mood: MascotMood, line: String) = ScreenMascotSpec(MascotCharacter.MOMO, mood, line)
    private fun suzu(mood: MascotMood, line: String) = ScreenMascotSpec(MascotCharacter.SUZU, mood, line)

    /**
     * Companion for a navigation route pattern (as declared in PockitApp, e.g. `bills/edit/{billId}`).
     * Every route gets one; unknown routes fall back to a friendly Momo.
     */
    fun forRoute(route: String?): ScreenMascotSpec {
        val r = route.orEmpty()
        return when {
            r == "home" -> suzu(MascotMood.WELCOME, "Add today's spends. Momo and I keep watch!")
            r == "all_transactions" -> momo(MascotMood.STUDYING, "Tap any entry to edit it. Search finds anything.")
            r.startsWith("transaction") -> momo(MascotMood.EXCITED, "Every rupee counted is a rupee saved!")
            r == "upi_review" -> momo(MascotMood.EXCITED, "UPI payments, ready for a quick check.")
            r == "insights" || r == "advanced_reports" -> suzu(MascotMood.THINKING, "Let's see where the money went...")
            r == "money_tools" -> momo(MascotMood.HAPPY, "All your money tools, in one place.")
            r == "budgets" -> momo(MascotMood.STUDYING, "I'll warn you at 80%, no surprises.")
            r == "goals" -> suzu(MascotMood.HAPPY, "Small savings, big dreams!")
            r == "planner" -> suzu(MascotMood.STUDYING, "A little plan goes a long way.")
            r == "wealth" -> momo(MascotMood.HAPPY, "Watch your net worth grow.")
            r.startsWith("bills") -> momo(MascotMood.NEUTRAL, "I'll remind you before every bill is due.")
            r.startsWith("debt") -> momo(MascotMood.STUDYING, "Never miss an EMI again.")
            r == "groups" || r == "space" -> suzu(MascotMood.WELCOME, "Trips, flatmates, dinners: split it fair!")
            r.startsWith("space_detail") && r.endsWith("add_expense") -> suzu(MascotMood.THINKING, "Who paid, who shares? I'll do the maths.")
            r.startsWith("space_detail") -> suzu(MascotMood.HAPPY, "Split fair, stay friends.")
            r.startsWith("friend") -> suzu(MascotMood.SHY, "Lent or borrowed? Just add a name.")
            r == "perks" || r.startsWith("perks") -> suzu(MascotMood.EXCITED, "Earn coins and treat yourself!")
            r == "spin" -> suzu(MascotMood.SURPRISED, "Feeling lucky today?")
            r == "themes" -> suzu(MascotMood.WELCOME, "Pick a theme. Momo and I change colours too!")
            r == "coach" -> momo(MascotMood.THINKING, "My best tips, all in one place.")
            r == "notifications" -> suzu(MascotMood.SURPRISED, "Here's what's new!")
            r == "experience" -> suzu(MascotMood.EXCITED, "Look how far you've come!")
            r == "profile" -> suzu(MascotMood.WELCOME, "Make Pockit feel like yours.")
            r.contains("layout") -> suzu(MascotMood.HAPPY, "Arrange Home your way.")
            r.contains("tools") -> momo(MascotMood.HAPPY, "Every tool Pockit has.")
            else -> momo(MascotMood.HAPPY, "I'm right here if you need me!")
        }
    }
}

/** Routes whose tip already showed in this app session (auto tip shows once per screen). */
private object ScreenMascotSession {
    val tipped = mutableSetOf<String>()
}

/** The route of the screen this composable is drawn in, or null outside navigation. */
@Composable
fun currentScreenRoute(): String? = (LocalLifecycleOwner.current as? NavBackStackEntry)?.destination?.route

/** Header companion for the current screen. Draws nothing outside a navigation destination. */
@Composable
fun ScreenMascotBadge(size: Dp = 44.dp, route: String? = currentScreenRoute()) {
    if (route == null) return
    ScreenMascotBadge(ScreenMascots.forRoute(route), size, tipKey = route)
}

/** Header companion with an explicit [spec]; [tipKey] limits the automatic tip to once per session. */
@Composable
fun ScreenMascotBadge(spec: ScreenMascotSpec, size: Dp = 44.dp, tipKey: String? = null) {
    val motion by MotionSettings.enabled.collectAsState()
    var hop by remember { mutableIntStateOf(0) }
    var showTip by remember { mutableStateOf(false) }

    // First visit this session: say the line once, a moment after arriving.
    LaunchedEffect(tipKey) {
        if (tipKey != null && ScreenMascotSession.tipped.add(tipKey)) {
            delay(900)
            showTip = true
        }
    }
    LaunchedEffect(showTip) {
        if (showTip) {
            delay(2_800)
            showTip = false
        }
    }
    // Now and then a little hop, so the screen feels alive.
    LaunchedEffect(motion) {
        if (!motion) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(11_000L, 19_000L))
            hop++
        }
    }

    val name = if (spec.character == MascotCharacter.MOMO) "Momo" else "Suzu"
    val other = if (spec.character == MascotCharacter.MOMO) MascotCharacter.SUZU else MascotCharacter.MOMO
    val onTap = { showTip = true }
    // Suzu's art has more padding, so she is drawn a little larger to look the same size.
    fun sizeOf(c: MascotCharacter) = if (c == MascotCharacter.SUZU) size * 1.14f else size

    Box(contentAlignment = Alignment.BottomCenter) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.Bottom) {
            if (spec.duo) MascotPopIn(
                other, if (other == MascotCharacter.SUZU) MascotMood.WELCOME else spec.mood,
                Modifier.size(sizeOf(other) * 0.86f).offset(x = 8.dp),
                delayMillis = 380,
                contentDescription = if (other == MascotCharacter.SUZU) "Suzu" else "Momo",
                celebrateKey = hop.takeIf { it > 0 },
                onTap = onTap,
            )
            MascotPopIn(
                spec.character, spec.mood,
                Modifier.size(sizeOf(spec.character)),
                delayMillis = 220,
                contentDescription = "$name: ${spec.line}",
                celebrateKey = hop.takeIf { it > 0 },
                onTap = onTap,
            )
        }
        if (showTip) Popup(
            alignment = Alignment.TopEnd,
            offset = IntOffset(0, with(androidx.compose.ui.platform.LocalDensity.current) { (size + 4.dp).roundToPx() }),
            onDismissRequest = { showTip = false },
            properties = PopupProperties(focusable = false)
        ) {
            TipBubble(spec.line, motion)
        }
    }
}

@Composable
private fun TipBubble(line: String, motion: Boolean) {
    val visible = remember { androidx.compose.animation.core.MutableTransitionState(!motion).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(160)) + scaleIn(tween(220), initialScale = 0.7f, transformOrigin = TransformOrigin(1f, 0f)),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
    ) {
        Surface(
            shape = PockitRadius.cardShape,
            color = PockitColors.hero,
            contentColor = PockitColors.onHero,
            shadowElevation = 6.dp,
            modifier = Modifier.padding(end = PockitSpacing.sm).widthIn(max = 240.dp)
        ) {
            Text(
                line,
                Modifier.padding(horizontal = PockitSpacing.md, vertical = PockitSpacing.sm),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
