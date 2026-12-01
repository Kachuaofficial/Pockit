package com.invatech.pockit.ui.theme

import android.content.Context
import android.animation.ValueAnimator
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FestivalThemeSelection(val storedValue: String, val label: String) {
    CHRISTMAS("christmas", "Christmas"),
    CLASSIC("classic", "Classic");

    companion object {
        fun fromStored(value: String?): FestivalThemeSelection =
            entries.firstOrNull { it.storedValue == value } ?: CLASSIC
    }
}

enum class AppFestival { CLASSIC, CHRISTMAS }

@Immutable
data class FestivalPalette(
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val primary: Color,
    val primarySoft: Color,
    val secondary: Color,
    val secondarySoft: Color,
    val accent: Color,
    val text: Color,
    val textMuted: Color,
    val success: Color
)

@Immutable
data class FestivalThemeState(
    val festival: AppFestival,
    val selection: FestivalThemeSelection,
    val palette: FestivalPalette
) {
    val isChristmas: Boolean get() = festival == AppFestival.CHRISTMAS
}

private val ClassicPalette = FestivalPalette(
    background = PockitBackground,
    surface = PockitSurface,
    elevated = PockitElevated,
    border = PockitBorder,
    primary = PockitOrangeDeep,
    primarySoft = PastelPink,
    secondary = PockitPurple,
    secondarySoft = PastelLilac,
    accent = PockitOrange,
    text = PockitText,
    textMuted = PockitSecondaryText,
    success = PockitGreen
)

private val ChristmasPalette = FestivalPalette(
    background = Color(0xFFFFFBF1),
    surface = Color(0xFFFFFEFA),
    elevated = Color(0xFFF2F7F0),
    border = Color(0xFFDCE8D8),
    primary = Color(0xFF0D6248),
    primarySoft = Color(0xFFDCEFE5),
    secondary = Color(0xFFB3263E),
    secondarySoft = Color(0xFFFFE3E7),
    accent = Color(0xFFD5A22F),
    text = Color(0xFF26372F),
    textMuted = Color(0xFF66756D),
    success = Color(0xFF287A59)
)

object FestivalThemeSettings {
    private const val PREFS = "pockit_festival_theme"
    private const val KEY_SELECTION = "selection"
    private val _selection = MutableStateFlow(FestivalThemeSelection.CLASSIC)
    val selection: StateFlow<FestivalThemeSelection> = _selection.asStateFlow()
    @Volatile private var initialized = false

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return
        val stored = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SELECTION, FestivalThemeSelection.CLASSIC.storedValue)
        _selection.value = FestivalThemeSelection.fromStored(stored)
        initialized = true
    }

    fun setSelection(context: Context, value: FestivalThemeSelection) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SELECTION, value.storedValue).apply()
        _selection.value = value
    }

    fun toggleChristmas(context: Context) {
        setSelection(
            context,
            if (_selection.value == FestivalThemeSelection.CHRISTMAS) {
                FestivalThemeSelection.CLASSIC
            } else {
                FestivalThemeSelection.CHRISTMAS
            }
        )
    }
}

fun resolveFestival(selection: FestivalThemeSelection): AppFestival = when (selection) {
    FestivalThemeSelection.CLASSIC -> AppFestival.CLASSIC
    FestivalThemeSelection.CHRISTMAS -> AppFestival.CHRISTMAS
}

fun festivalThemeState(selection: FestivalThemeSelection): FestivalThemeState {
    val festival = resolveFestival(selection)
    return FestivalThemeState(
        festival = festival,
        selection = selection,
        palette = if (festival == AppFestival.CHRISTMAS) ChristmasPalette else ClassicPalette
    )
}

val LocalFestivalTheme = compositionLocalOf {
    FestivalThemeState(AppFestival.CLASSIC, FestivalThemeSelection.CLASSIC, ClassicPalette)
}

@Composable
fun FestivalBackdrop(content: @Composable () -> Unit) {
    val festival = LocalFestivalTheme.current
    val motion = if (festival.isChristmas) rememberChristmasMotion() else ChristmasMotion.Static
    Box(Modifier.fillMaxSize().background(festival.palette.background)) {
        if (festival.isChristmas) ChristmasAtmosphere(Modifier.fillMaxSize(), foreground = false, motion = motion)
        content()
        if (festival.isChristmas) ChristmasAtmosphere(Modifier.fillMaxSize(), foreground = true, motion = motion)
    }
}

@Immutable
private data class ChristmasMotion(val snowfall: Float, val twinkle: Float, val travel: Float) {
    companion object { val Static = ChristmasMotion(.18f, .72f, .12f) }
}

/** One animation clock powers the whole app. Power-save/reduced-motion devices get a static scene. */
@Composable
private fun rememberChristmasMotion(): ChristmasMotion {
    val context = LocalContext.current
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    val motionEnabled = remember(powerManager.isPowerSaveMode) {
        !powerManager.isPowerSaveMode && (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled())
    }
    if (!motionEnabled) return ChristmasMotion.Static

    val transition = rememberInfiniteTransition(label = "christmas_scene")
    val snowfall by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "shared_snowfall"
    )
    val twinkle by transition.animateFloat(
        initialValue = .35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_350), RepeatMode.Reverse),
        label = "shared_lights"
    )
    val travel by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing)),
        label = "shared_santa_travel"
    )
    return ChristmasMotion(snowfall, twinkle, travel)
}

@Composable
private fun ChristmasAtmosphere(
    modifier: Modifier = Modifier,
    foreground: Boolean,
    motion: ChristmasMotion
) {
    val palette = LocalFestivalTheme.current.palette
    Canvas(modifier) {
        val flakes = if (foreground) 14 else 28
        repeat(flakes) { index ->
            val seedX = ((index * 37) % 101) / 100f
            val seedY = ((index * 61) % 97) / 97f
            val speed = .48f + (index % 5) * .11f
            val y = (seedY + motion.snowfall * speed) % 1.08f
            val drift = kotlin.math.sin((motion.snowfall * 6.283f) + index) * size.width * .012f
            drawCircle(
                color = Color.White.copy(alpha = if (foreground) .28f else .72f),
                radius = if (foreground) 2.2f + index % 3 else 3.2f + index % 4,
                center = Offset((size.width * seedX + drift).coerceIn(0f, size.width), size.height * y)
            )
        }

        if (!foreground) {
            val garland = Path().apply {
                moveTo(0f, size.height * .035f)
                cubicTo(size.width * .28f, size.height * .075f, size.width * .67f, 0f, size.width, size.height * .05f)
            }
            drawPath(garland, palette.primary.copy(alpha = .30f), style = Stroke(width = 3f))
            repeat(11) { index ->
                val x = size.width * (index / 10f)
                val y = size.height * (.038f + if (index % 2 == 0) .006f else .017f)
                val light = when (index % 3) {
                    0 -> palette.secondary
                    1 -> palette.accent
                    else -> Color(0xFF2E8B67)
                }
                drawCircle(light.copy(alpha = .16f * motion.twinkle), 11f, Offset(x, y))
                drawCircle(light.copy(alpha = .55f + .35f * motion.twinkle), 5f, Offset(x, y))
            }

            // A lightweight Santa sleigh and three reindeer silhouettes cross the winter sky.
            val sceneX = -size.width * .35f + motion.travel * size.width * 1.7f
            val sceneY = size.height * .115f
            val ink = Color(0xFF173D32).copy(alpha = .34f)
            repeat(3) { index ->
                val deerX = sceneX + index * 34f
                drawOval(ink, topLeft = Offset(deerX, sceneY), size = androidx.compose.ui.geometry.Size(22f, 12f))
                drawCircle(ink, 5f, Offset(deerX + 23f, sceneY - 1f))
                drawLine(ink, Offset(deerX + 21f, sceneY - 5f), Offset(deerX + 18f, sceneY - 12f), 2f)
                drawLine(ink, Offset(deerX + 24f, sceneY - 5f), Offset(deerX + 28f, sceneY - 12f), 2f)
                drawLine(ink, Offset(deerX + 4f, sceneY + 10f), Offset(deerX, sceneY + 18f), 2f)
                drawLine(ink, Offset(deerX + 17f, sceneY + 10f), Offset(deerX + 20f, sceneY + 18f), 2f)
            }
            val sleighX = sceneX + 118f
            drawArc(ink, 5f, 170f, false, Offset(sleighX, sceneY - 1f), androidx.compose.ui.geometry.Size(56f, 31f), style = Stroke(4f))
            drawRoundRect(ink, Offset(sleighX + 8f, sceneY - 10f), androidx.compose.ui.geometry.Size(34f, 20f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f))
            drawCircle(palette.secondary.copy(alpha = .42f), 9f, Offset(sleighX + 31f, sceneY - 17f))
            drawLine(ink, Offset(sceneX + 92f, sceneY + 2f), Offset(sleighX + 8f, sceneY), 2f)
        }
    }
}
