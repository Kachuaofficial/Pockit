package com.invatech.pockit.ui.theme

/*
 * Pockit Material theme: brand palette (light or dark plus the selected Store theme, see
 * ThemeSettings), shared shapes,
 * typography and expressive motion. The Material scheme is derived from the active PockitPalette.
 */

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val PockitShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(PockitRadius.sm),
    medium = RoundedCornerShape(PockitRadius.md), large = RoundedCornerShape(PockitRadius.card),
    extraLarge = RoundedCornerShape(PockitRadius.hero)
)

private fun PockitPalette.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primarySoft, onPrimaryContainer = onPrimarySoft,
        inversePrimary = brandText,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = secondarySoft, onSecondaryContainer = text,
        tertiary = success, onTertiary = onSuccess,
        tertiaryContainer = successSoft, onTertiaryContainer = text,
        background = background, onBackground = text,
        surface = surface, onSurface = text,
        surfaceVariant = elevated, onSurfaceVariant = textMuted,
        surfaceTint = Color.Transparent,
        surfaceDim = background, surfaceBright = surface,
        surfaceContainerLowest = background, surfaceContainerLow = surface,
        surfaceContainer = surface, surfaceContainerHigh = elevated,
        surfaceContainerHighest = elevated,
        outline = textSubtle, outlineVariant = border,
        error = danger, onError = onDanger,
        errorContainer = dangerSoft, onErrorContainer = danger,
        inverseSurface = text, inverseOnSurface = background, scrim = scrim
    )
}

private val LightScheme = LightPockitPalette.toColorScheme()
private val DarkScheme = DarkPockitPalette.toColorScheme()

/** Brand theme across screens, sheets, dialogs and platform system bars. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PockitTheme(
    darkTheme: Boolean = when (ThemeSettings.mode.collectAsState().value) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    },
    content: @Composable () -> Unit
) {
    val storeTheme by ThemeSettings.storeTheme.collectAsState()
    val palette = remember(darkTheme, storeTheme) {
        (if (darkTheme) DarkPockitPalette else LightPockitPalette).withTheme(storeTheme)
    }
    val scheme = remember(palette) {
        when (palette) {
            LightPockitPalette -> LightScheme
            DarkPockitPalette -> DarkScheme
            else -> palette.toColorScheme()
        }
    }
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    val mascotSkin = remember(storeTheme) { MascotSkins.forTheme(storeTheme) }
    CompositionLocalProvider(LocalPockitPalette provides palette, LocalMascotSkin provides mascotSkin) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            typography = PockitTypography,
            shapes = PockitShapes,
            motionScheme = MotionScheme.expressive()
        ) {
            Box(Modifier.fillMaxSize().background(palette.background)) { content() }
        }
    }
}

/** Text buttons/links: brand text colour, since yellow text on light surfaces is not legible. */
@Composable
fun pockitTextButtonColors(): ButtonColors = ButtonDefaults.textButtonColors(contentColor = PockitColors.brandText)

/** Outlined buttons: brand text colour with the default outline. */
@Composable
fun pockitOutlinedButtonColors(): ButtonColors = ButtonDefaults.outlinedButtonColors(contentColor = PockitColors.brandText)

/** Outlined fields: yellow focus outline, text-safe focused label and cursor. */
@Composable
fun pockitTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PockitColors.primary,
    focusedLabelColor = PockitColors.brandText,
    cursorColor = PockitColors.brandText,
    focusedLeadingIconColor = PockitColors.brandText
)
