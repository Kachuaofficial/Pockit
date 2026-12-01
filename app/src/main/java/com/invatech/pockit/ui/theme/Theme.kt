package com.invatech.pockit.ui.theme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val PockitShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)
private fun festivalColorScheme(palette: FestivalPalette) = lightColorScheme(
    primary = palette.primary, onPrimary = Color.White,
    primaryContainer = palette.primarySoft, onPrimaryContainer = palette.text,
    inversePrimary = palette.primary,
    secondary = palette.secondary, onSecondary = Color.White,
    secondaryContainer = palette.secondarySoft, onSecondaryContainer = palette.text,
    tertiary = palette.success, onTertiary = Color.White,
    tertiaryContainer = palette.elevated, onTertiaryContainer = palette.text,
    background = palette.background, onBackground = palette.text,
    surface = palette.surface, onSurface = palette.text,
    surfaceVariant = palette.elevated, onSurfaceVariant = palette.textMuted,
    surfaceTint = Color.Transparent,
    surfaceDim = palette.background, surfaceBright = palette.elevated,
    surfaceContainerLowest = palette.background, surfaceContainerLow = palette.surface,
    surfaceContainer = palette.surface, surfaceContainerHigh = palette.elevated,
    surfaceContainerHighest = palette.elevated,
    outline = palette.textMuted, outlineVariant = palette.border,
    error = ExpenseRed, onError = Color.White,
    errorContainer = ExpenseRedContainer, onErrorContainer = ExpenseRed,
    inverseSurface = palette.text, inverseOnSurface = palette.background, scrim = Color.Black
)
/** Fixed brand across screens, sheets, dialogs and platform system bars. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PockitTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    SideEffect { FestivalThemeSettings.initialize(context) }
    val selection by FestivalThemeSettings.selection.collectAsState()
    val festival = remember(selection) { festivalThemeState(selection) }
    CompositionLocalProvider(LocalFestivalTheme provides festival) {
        MaterialExpressiveTheme(
            colorScheme = festivalColorScheme(festival.palette),
            typography = PockitTypography,
            shapes = PockitShapes,
            motionScheme = MotionScheme.expressive()
        ) {
            FestivalBackdrop(content)
        }
    }
}
