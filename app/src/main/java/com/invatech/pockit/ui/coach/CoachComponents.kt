package com.invatech.pockit.ui.coach

/*
 * Smart Coach UI pieces: the Home "Momo says" card and the tip card used on the Coach screen.
 * Tone maps to Momo's mood and a soft tinted tag; colours come only from PockitColors.
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.domain.coach.CoachAction
import com.invatech.pockit.domain.coach.CoachTip
import com.invatech.pockit.domain.coach.CoachTone
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitTextButtonColors

/** Momo's face for a tip tone. */
fun CoachTone.momoMood(): MomoMood = when (this) {
    CoachTone.ALERT, CoachTone.WARNING -> MomoMood.WORRIED
    CoachTone.CELEBRATE -> MomoMood.EXCITED
    CoachTone.POSITIVE -> MomoMood.HAPPY
    CoachTone.INFO -> MomoMood.NEUTRAL
    CoachTone.REST -> MomoMood.SLEEPY
}

private val CoachTone.tag: String get() = when (this) {
    CoachTone.ALERT -> "Heads up"
    CoachTone.WARNING -> "Watch out"
    CoachTone.INFO -> "Tip"
    CoachTone.POSITIVE -> "Nice"
    CoachTone.CELEBRATE -> "Yay"
    CoachTone.REST -> "Psst"
}

@Composable
@ReadOnlyComposable
private fun CoachTone.tagColors(): Pair<Color, Color> = when (this) {
    CoachTone.ALERT -> PockitColors.dangerSoft to PockitColors.danger
    CoachTone.WARNING -> PockitColors.warningSoft to PockitColors.text
    CoachTone.POSITIVE, CoachTone.CELEBRATE -> PockitColors.successSoft to PockitColors.success
    CoachTone.INFO, CoachTone.REST -> PockitColors.elevated to PockitColors.textMuted
}

@Composable
private fun ToneTag(tone: CoachTone) {
    val (container, content) = tone.tagColors()
    Surface(shape = PockitRadius.pillShape, color = container) {
        Text(
            tone.tag.uppercase(), Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = .6.sp, color = content
        )
    }
}

/**
 * Home card: Momo with the highest-priority tip. Tapping the card opens the Coach screen;
 * the tip can be acted on or dismissed. Celebrations make Momo jump.
 */
@Composable
fun CoachHomeCard(
    tip: CoachTip,
    moreCount: Int,
    onOpenCoach: () -> Unit,
    onAction: (CoachAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(onClick = onOpenCoach, modifier = modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = PockitColors.surface) {
        AnimatedContent(tip, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, contentKey = { it.id }, label = "coach_tip") { current ->
            Row(Modifier.padding(start = PockitSpacing.md, end = PockitSpacing.xs, top = PockitSpacing.md, bottom = PockitSpacing.xs), verticalAlignment = Alignment.Top) {
                Momo(
                    modifier = Modifier.size(76.dp),
                    mood = current.tone.momoMood(),
                    celebrateKey = current.id.takeIf { current.tone == CoachTone.CELEBRATE }
                )
                Column(Modifier.weight(1f).padding(start = PockitSpacing.sm, top = PockitSpacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                        Text("Momo says", style = MaterialTheme.typography.labelMedium, color = PockitColors.textMuted, fontWeight = FontWeight.SemiBold)
                        ToneTag(current.tone)
                    }
                    Text(current.title, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.text)
                    Text(current.message, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        current.action?.let { action ->
                            TextButton(onClick = { onAction(action) }, colors = pockitTextButtonColors()) {
                                Text(action.label, color = PockitColors.brandText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(Modifier.weight(1f))
                        if (moreCount > 0) Text("+$moreCount more", style = MaterialTheme.typography.labelMedium, color = PockitColors.textMuted)
                        IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Dismiss this tip", tint = PockitColors.textMuted, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
        }
    }
}

/** A tip on the Coach screen. */
@Composable
fun CoachTipCard(
    tip: CoachTip,
    onAction: (CoachAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = PockitColors.surface) {
        Column(Modifier.padding(start = PockitSpacing.lg, end = PockitSpacing.xs, top = PockitSpacing.lg, bottom = PockitSpacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToneTag(tip.tone)
                Box(Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Dismiss this tip", tint = PockitColors.textMuted, modifier = Modifier.size(20.dp)) }
            }
            Text(tip.title, Modifier.padding(end = PockitSpacing.md), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.text)
            Text(tip.message, Modifier.padding(top = 2.dp, end = PockitSpacing.md), style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
            tip.action?.let { action ->
                TextButton(onClick = { onAction(action) }, colors = pockitTextButtonColors()) {
                    Text(action.label, color = PockitColors.brandText, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 4.dp).size(16.dp), tint = PockitColors.brandText)
                }
            } ?: Box(Modifier.size(PockitSpacing.sm))
        }
    }
}

/** Small round dot used in the history list. */
@Composable
internal fun ToneDot(tone: CoachTone, modifier: Modifier = Modifier) {
    val (_, content) = tone.tagColors()
    Surface(modifier.size(8.dp), shape = CircleShape, color = content) {}
}

/**
 * Feature-discovery bubble shown over Home when the app opens: Momo waves and introduces one
 * feature the user has not explored. "Show me" deep-links, "Got it" hides that tip for good,
 * close just hides it for now.
 */
@Composable
fun MomoDiscoveryBubble(
    feature: com.invatech.pockit.domain.coach.AppFeature,
    onOpen: () -> Unit,
    onGotIt: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PockitRadius.cardShape,
        color = PockitColors.hero,
        contentColor = PockitColors.onHero,
        shadowElevation = 10.dp
    ) {
        Row(Modifier.padding(start = PockitSpacing.md, end = PockitSpacing.xs, top = PockitSpacing.md, bottom = PockitSpacing.sm), verticalAlignment = Alignment.Top) {
            // Suzu introduces the social and fun features; Momo the money ones.
            if (feature in SuzuFeatures) com.invatech.pockit.ui.common.mascot.Suzu(
                modifier = Modifier.size(88.dp),
                mood = com.invatech.pockit.ui.common.mascot.SuzuMood.WELCOME,
                celebrateKey = feature.id
            ) else Momo(modifier = Modifier.size(80.dp), mood = MomoMood.EXCITED, celebrateKey = feature.id)
            Column(Modifier.weight(1f).padding(start = PockitSpacing.sm, top = PockitSpacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Did you know?", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = PockitColors.onHeroMuted, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, "Close tip", tint = PockitColors.onHeroMuted, modifier = Modifier.size(18.dp))
                    }
                }
                Text(feature.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PockitColors.onHero)
                Text(feature.message, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = PockitColors.onHeroMuted)
                Row(Modifier.padding(top = PockitSpacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                    androidx.compose.material3.Button(
                        onClick = onOpen,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
                    ) { Text("Show me", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = onGotIt) { Text("Got it", color = PockitColors.onHero, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

private val SuzuFeatures = setOf(
    com.invatech.pockit.domain.coach.AppFeature.GROUPS,
    com.invatech.pockit.domain.coach.AppFeature.FRIENDS,
    com.invatech.pockit.domain.coach.AppFeature.THEMES,
    com.invatech.pockit.domain.coach.AppFeature.SPIN,
)
