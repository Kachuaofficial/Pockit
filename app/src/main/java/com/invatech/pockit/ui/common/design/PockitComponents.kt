package com.invatech.pockit.ui.common.design

/*
 * Reusable design-system building blocks: screen scaffold with a back-enabled top bar, quick action
 * tiles, section headers and the standard empty / error / loading states. All read PockitTokens.
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.common.loading.ExpressiveLoadingIndicator
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitElevation
import com.invatech.pockit.ui.theme.PockitIconSize
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.common.motion.rememberPressScale
import com.invatech.pockit.ui.common.motion.pockitIconMotion

/**
 * Standard top app bar for every pushed screen: a visible 48dp back button, a single-line title
 * and optional trailing actions.
 */
@Composable
fun PockitAppBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val backSource = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = PockitSpacing.sm, end = PockitSpacing.md, top = PockitSpacing.xs, bottom = PockitSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(PockitIconSize.touchTarget),
            colors = IconButtonDefaults.iconButtonColors(containerColor = PockitColors.surface),
            interactionSource = backSource
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.pockitIconMotion(backSource), tint = PockitColors.text)
        }
        Column(Modifier.weight(1f).padding(start = PockitSpacing.xs)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = PockitColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = PockitColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Momo or Suzu lives in every screen header (see ScreenMascots).
        com.invatech.pockit.ui.common.mascot.ScreenMascotBadge()
        actions()
    }
}

/** Column page with [PockitAppBar] on top. Content receives the remaining height. */
@Composable
fun PockitPushedScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize()) {
        PockitAppBar(title = title, onBack = onBack, subtitle = subtitle, actions = actions)
        content()
    }
}

/**
 * Compact, tappable quick action: tinted icon tile with a label underneath. Presses compress
 * slightly; motion is skipped when animations are off.
 */
@Composable
fun QuickActionButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val motion by MotionSettings.enabled.collectAsState()
    val pressScale by rememberPressScale(source, 0.94f)
    Surface(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 88.dp)
            .scale(if (motion) pressScale else 1f),
        shape = PockitRadius.cardShape,
        color = PockitColors.surface,
        interactionSource = source
    ) {
        Column(
            Modifier.padding(vertical = PockitSpacing.md, horizontal = PockitSpacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            Surface(shape = PockitRadius.tileShape, color = container, modifier = Modifier.size(PockitIconSize.tile)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(PockitIconSize.lg).pockitIconMotion(source))
                }
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = PockitColors.text,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

/** Section title with an optional trailing text action ("View all"). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = PockitColors.text
        )
        if (actionLabel != null && onAction != null) TextButton(onClick = onAction, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) {
            Text(actionLabel, color = PockitColors.brandText, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Empty state with a themed icon, or a mascot: Momo for [mascot], Suzu for [suzu], both when both
 * are set (see MascotSlot), and optional primary action.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    mascot: com.invatech.pockit.ui.common.mascot.MomoMood? = null,
    suzu: com.invatech.pockit.ui.common.mascot.SuzuMood? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PockitRadius.cardShape,
        color = PockitColors.surface
    ) {
        Column(
            Modifier.padding(PockitSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            if (mascot != null || suzu != null) com.invatech.pockit.ui.common.mascot.MascotSlot(mascot, suzu, 96.dp)
            else PockitIconTile(icon, size = 56.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) androidx.compose.material3.Button(
                onClick = onAction,
                modifier = Modifier.padding(top = PockitSpacing.xs),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Inline error card with retry. */
@Composable
fun ErrorState(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Surface(modifier = modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = PockitColors.dangerSoft) {
        Row(
            Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            // A worried Momo instead of a bare icon; decorative, the message carries the meaning.
            com.invatech.pockit.ui.common.mascot.MascotPopIn(
                com.invatech.pockit.ui.common.mascot.MascotCharacter.MOMO,
                com.invatech.pockit.ui.common.mascot.MascotMood.WORRIED,
                Modifier.size(40.dp),
                shiver = true,
                interactive = false,
                contentDescription = ""
            )
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = PockitColors.text)
            if (onRetry != null) TextButton(onClick = onRetry, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Retry", color = PockitColors.danger, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Centered loading state for whole-page loads. */
@Composable
fun LoadingState(modifier: Modifier = Modifier, label: String = "Loading") {
    Box(modifier.fillMaxWidth().padding(PockitSpacing.xxxl), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            ExpressiveLoadingIndicator(size = 44.dp)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
        }
    }
}
