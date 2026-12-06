package com.invatech.pockit.ui.common.design

/*
 * Progress and status pieces shared by the Money screens (budgets, goals, planner, debts): animated
 * bars and rings, small status chips, hero stat columns and quick-amount pills. Fills animate in
 * from zero once and then follow value changes; everything snaps when MotionSettings is off.
 * Colours come only from PockitColors.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing

/** Fraction that grows from 0 on first show and eases to new targets; snaps when motion is off. */
@Composable
fun rememberAnimatedFraction(target: Float): Float {
    val motion by MotionSettings.enabled.collectAsState()
    val clamped = target.coerceIn(0f, 1f)
    val anim = remember { Animatable(if (motion) 0f else clamped) }
    LaunchedEffect(clamped, motion) {
        if (motion) anim.animateTo(clamped, tween(durationMillis = 700, easing = FastOutSlowInEasing)) else anim.snapTo(clamped)
    }
    return anim.value
}

/** Rounded progress bar. Defaults to yellow on the beige track used across the mockups. */
@Composable
fun PockitProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = PockitColors.primary,
    track: Color = PockitColors.elevated,
    height: Dp = 8.dp
) {
    val shown = rememberAnimatedFraction(fraction)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(track, PockitRadius.pillShape)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f) }
    ) {
        if (shown > 0f) Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(color, PockitRadius.pillShape))
    }
}

/** Circular progress ring with centred content (percent, icon). */
@Composable
fun PockitProgressRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    stroke: Dp = 10.dp,
    color: Color = PockitColors.primary,
    track: Color = PockitColors.elevated,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val shown = rememberAnimatedFraction(fraction)
    Box(
        modifier.size(size).semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f) },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val px = stroke.toPx()
            val inset = px / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - px, this.size.height - px)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, -90f, 360f, false, topLeft, arcSize, style = Stroke(px, cap = StrokeCap.Round))
            if (shown > 0f) drawArc(color, -90f, 360f * shown, false, topLeft, arcSize, style = Stroke(px, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Small rounded status chip ("Due in 3 days", "Over budget", "Draft"). */
@Composable
fun PockitChip(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = PockitColors.elevated,
    content: Color = PockitColors.text,
    icon: ImageVector? = null
) {
    Surface(modifier, shape = PockitRadius.pillShape, color = container, contentColor = content) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs)
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** Tone-coloured chip: Success / Warning / Danger / Neutral, matching [PockitStatusBanner]. */
@Composable
fun PockitToneChip(text: String, tone: PockitTone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val (container, content) = when (tone) {
        PockitTone.Success -> PockitColors.successSoft to PockitColors.success
        PockitTone.Warning -> PockitColors.warningSoft to PockitColors.warning
        PockitTone.Danger -> PockitColors.dangerSoft to PockitColors.danger
        PockitTone.Neutral -> PockitColors.elevated to PockitColors.text
    }
    PockitChip(text, modifier, container, content, icon)
}

/** Label over value for hero cards; pass the hero's on-colours. */
@Composable
fun PockitHeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = PockitColors.onHero,
    labelColor: Color = PockitColors.onHeroMuted
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** White rounded content card used by the Money screens (no border, soft surface on cream). */
@Composable
fun PockitSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = PockitColors.surface,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md), content = content)
    }
    if (onClick != null) Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = color) { inner() }
    else Surface(modifier = modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = color) { inner() }
}

/** Row of quick amount pills ("+₹500") used in add-money dialogs. */
@Composable
fun PockitAmountPills(amounts: List<Pair<String, String>>, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
        amounts.forEach { (label, value) ->
            Surface(
                onClick = { onPick(value) },
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                shape = PockitRadius.pillShape,
                color = PockitColors.elevated,
                contentColor = PockitColors.text
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}
