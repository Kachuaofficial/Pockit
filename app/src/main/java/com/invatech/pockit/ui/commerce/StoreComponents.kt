package com.invatech.pockit.ui.commerce

/*
 * Shared building blocks for the Store, spin wheel and Themes screens: the coin/XP balance header,
 * compact balance pill, status badge, server-clock countdown and activity lookup for rewarded ads.
 */

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.data.gamification.levelForXp
import com.invatech.pockit.data.repository.ServerClock
import com.invatech.pockit.ui.common.loading.ShimmerBox
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitIconSize
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

private val countFormat: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN"))

/** Indian-grouped whole number for coin and XP counts (not money). */
internal fun formatCount(value: Long): String = countFormat.format(value)

/**
 * Hero header with the coin balance and total XP side by side, plus progress to the next level.
 * Charcoal hero card (mockup design system); content uses the onHero roles, progress is brand yellow.
 */
@Composable
internal fun StoreBalanceHeader(coins: Long, xp: Long, loading: Boolean, modifier: Modifier = Modifier) {
    val onPrimary = PockitColors.onHero
    val bar = PockitColors.primary
    val level = remember(xp) { levelForXp(xp) }
    Surface(modifier = modifier.fillMaxWidth(), shape = PockitRadius.heroShape, color = PockitColors.hero) {
        Column(
            Modifier.padding(PockitSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.lg)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                BalanceStat(Icons.Outlined.MonetizationOn, "Coins", formatCount(coins), loading, onPrimary, Modifier.weight(1f))
                BalanceStat(Icons.Outlined.Bolt, "Total XP", formatCount(xp), loading, onPrimary, Modifier.weight(1f))
            }
            Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Level ${level.number} · ${level.title}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = onPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    level.nextLevelXp?.let {
                        Text("${formatCount(it - xp)} XP to next", style = MaterialTheme.typography.labelMedium, color = onPrimary.copy(alpha = .78f))
                    }
                }
                LinearProgressIndicator(
                    progress = { if (loading) 0f else level.progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = bar,
                    trackColor = onPrimary.copy(alpha = .16f),
                    drawStopIndicator = {}
                )
            }
        }
    }
}

@Composable
private fun BalanceStat(icon: ImageVector, label: String, value: String, loading: Boolean, content: Color, modifier: Modifier) {
    Surface(modifier = modifier, shape = PockitRadius.cardShape, color = content.copy(alpha = .08f)) {
        Row(
            Modifier.padding(PockitSpacing.md).semantics(mergeDescendants = true) { contentDescription = "$label $value" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            Icon(icon, null, tint = content, modifier = Modifier.size(PockitIconSize.lg))
            Column {
                Text(label, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = .78f))
                if (loading) {
                    ShimmerBox(Modifier.padding(top = PockitSpacing.xs).width(64.dp).height(22.dp), shape = PockitRadius.pillShape, baseColor = content.copy(alpha = .12f), highlightColor = content.copy(alpha = .22f))
                } else {
                    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = content, maxLines = 1)
                }
            }
        }
    }
}

/** Small coin balance pill for app-bar actions. */
@Composable
internal fun CoinPill(coins: Long) {
    Surface(shape = PockitRadius.pillShape, color = PockitColors.primarySoft, contentColor = PockitColors.onPrimarySoft) {
        Row(
            Modifier.padding(horizontal = PockitSpacing.md, vertical = PockitSpacing.sm)
                .semantics(mergeDescendants = true) { contentDescription = "${formatCount(coins)} coins" },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.MonetizationOn, null, Modifier.size(PockitIconSize.sm))
            Spacer(Modifier.width(PockitSpacing.xs))
            Text(formatCount(coins), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/** Status chip (Active, Unlocked, Locked…). */
@Composable
internal fun StatusBadge(label: String, container: Color, content: Color, icon: ImageVector? = null) {
    Surface(shape = PockitRadius.pillShape, color = container, contentColor = content) {
        Row(Modifier.padding(horizontal = PockitSpacing.sm, vertical = PockitSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(14.dp))
                Spacer(Modifier.width(PockitSpacing.xs))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

/** Round tinted icon tile used by Store cards. */
@Composable
internal fun StoreIconTile(icon: ImageVector, container: Color, content: Color) {
    Box(Modifier.size(PockitIconSize.tile).background(container, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = content, modifier = Modifier.size(PockitIconSize.lg))
    }
}

/** Milliseconds left until [targetMillis] on the server clock, ticking once a second. */
@Composable
internal fun rememberServerCountdown(targetMillis: Long): Long {
    var now by remember { mutableLongStateOf(ServerClock.now()) }
    LaunchedEffect(targetMillis) {
        while (true) {
            now = ServerClock.now()
            if (targetMillis <= now) break
            delay(1_000L - now % 1_000L)
        }
    }
    return (targetMillis - now).coerceAtLeast(0L)
}

/** HH:MM:SS for a countdown. */
internal fun formatCountdown(millis: Long): String {
    val total = millis / 1000
    return "%02d:%02d:%02d".format(Locale.US, total / 3600, (total % 3600) / 60, total % 60)
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
