package com.invatech.pockit.ui.theme

// Legacy feature colour names kept for older features. Each resolves to a semantic role of the active
// palette (PockitPalette.kt), so they follow light/dark and future rebrands automatically.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

val WarmCream: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.background
val WarmCreamSurface: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.surface
val WarmCreamMuted: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.elevated
val WarmBorder: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.border
val WarmDivider: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.divider
val CocoaEspresso: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.text
val CocoaSoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textMuted
val CocoaMuted: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textSubtle
val CocoaFab: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primary
val CocoaPill: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.elevated
val Ink: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.text
val InkSoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textMuted
val InkMuted: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textSubtle
val Cloud: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.background
val CloudDeep: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.elevated
val PastelPeach: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintWarm
val PastelMint: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintFresh
val PastelPink: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintWarm
val PastelSky: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintCool
val PastelApricot: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
val PastelLilac: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
val PastelCyan: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintFresh
val PastelYellow: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
val Mint: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintFresh
val MintDeep: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.success
val Lavender: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
val LavenderDeep: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.brandText
val Peach: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintWarm
val PeachDeep: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.accent
val Rose: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintWarm
val BlobCoral: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.brandText
val BlobTeal: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primary
val BlobHoney: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.accent
val IncomeGreen: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.success
val IncomeGreenContainer: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.successSoft
val ExpenseRed: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.danger
val ExpenseRedDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.danger
val ExpenseRedContainer: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.dangerSoft
val ErrorRed: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.danger
val ErrorSoft: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.dangerSoft
val OwedColor: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.success
val ShimmerLightBase: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.shimmerBase
val ShimmerLightHighlight: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.shimmerHighlight
val ShimmerDarkBase: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.shimmerBase
val ShimmerDarkHighlight: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.shimmerHighlight
val DarkBackground: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.background
val DarkSurface: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.surface
val DarkSurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.elevated
val DarkSurfaceVariant: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.elevated
val DarkOutline: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.border
val DarkOutlineVariant: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.divider
val DarkTextPrimary: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.text
val DarkTextSecondary: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textMuted
val DarkTextMuted: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textSubtle
val MintDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.success
val MintContainerDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.successSoft
val LavenderDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.brandText
val LavenderContainerDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
val PeachDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.brandText
val PeachContainerDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintWarm
val RoseDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.danger
val RoseContainerDark: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.dangerSoft
