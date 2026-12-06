package com.invatech.pockit.ui.theme

// Feature panel tints kept for older features. Each resolves to a semantic role of the active
// palette (PockitPalette.kt), so they follow light/dark and future rebrands automatically.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

val PockitCoral: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintWarm
val PockitLavender: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
val PockitYellow: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.primarySoft
val PockitTeal: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintFresh
val PockitCharcoal: Color @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.tintCool
