package com.invatech.pockit.ui.theme

/*
 * Single design-system source for Pockit: semantic colors, spacing, radii, elevation and icon sizes.
 * Screens read these tokens instead of hard-coding values so the app stays visually consistent.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Semantic brand roles for the active light/dark palette ([LocalPockitPalette]).
 * Read the role you need, e.g. `PockitColors.primary`; raw hex values live only in PockitPalette.kt.
 */
object PockitColors {
    val background: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.background
    val surface: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.surface
    val elevated: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.elevated
    val border: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.border
    val divider: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.divider
    val primary: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primary
    val onPrimary: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onPrimary
    val primarySoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
    val onPrimarySoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onPrimarySoft
    val brandText: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.brandText
    val secondary: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.secondary
    val onSecondary: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onSecondary
    val secondarySoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.secondarySoft
    val accent: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.accent
    val text: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.text
    val textMuted: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textMuted
    val textSubtle: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textSubtle
    val success: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.success
    val onSuccess: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onSuccess
    val successSoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.successSoft
    val danger: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.danger
    val onDanger: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onDanger
    val dangerSoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.dangerSoft
    val warning: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.warning
    val warningSoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.warningSoft
    val info: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.info
    val infoSoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.infoSoft
    val tintWarm: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintWarm
    val tintCool: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintCool
    val tintFresh: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintFresh
    val shimmerBase: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.shimmerBase
    val shimmerHighlight: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.shimmerHighlight
    val scrim: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.scrim
    val heroGradient: List<Color> @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.heroGradient
    val hero: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.hero
    val onHero: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onHero
    val onHeroMuted: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onHeroMuted
    val plum: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.plum
    val onPlum: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onPlum
    val onPlumMuted: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.onPlumMuted
    val tonalPink: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tonalPink
    val chart: List<Color> @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.chart
    val isDark: Boolean @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.isDark
}

/** 4-pt spacing scale. */
object PockitSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    /** Horizontal screen gutter. */
    val screen = 20.dp
    /** Vertical gap between stacked sections on a screen. */
    val section = 16.dp
}

/** Corner radii. Cards use [card], chips/pills use [pill]. */
object PockitRadius {
    val sm = 12.dp
    val md = 16.dp
    val card = 24.dp
    val hero = 28.dp
    val sheet = 32.dp
    val cardShape = RoundedCornerShape(card)
    val heroShape = RoundedCornerShape(hero)
    val tileShape = RoundedCornerShape(md)
    val pillShape = RoundedCornerShape(50)
}

/** Shadow elevation levels. Keep shadows soft; most cards use [card]. */
object PockitElevation {
    val none = 0.dp
    val subtle = 1.dp
    val card = 2.dp
    val raised = 6.dp
}

/** Icon sizes and minimum touch target. */
object PockitIconSize {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val tile = 44.dp
    val touchTarget = 48.dp
}
