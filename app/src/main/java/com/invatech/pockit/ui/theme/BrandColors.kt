package com.invatech.pockit.ui.theme

// Legacy brand names kept for older features. Each resolves to a semantic role of the active
// palette (PockitPalette.kt), so they follow light/dark and future rebrands automatically.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

val PockitOrange: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primary
val PockitOrangeLight: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.accent
val PockitOrangeDeep: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.brandText
val PockitBackground: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.background
val PockitSurface: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.surface
val PockitElevated: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.elevated
val PockitBorder: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.border
val PockitText: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.text
val PockitSecondaryText: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textMuted
val PockitMutedText: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.textSubtle
val PockitGreen: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.success
val PockitBlue: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.info
val PockitPurple: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.secondary
