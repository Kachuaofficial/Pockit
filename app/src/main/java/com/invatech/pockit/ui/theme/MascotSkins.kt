package com.invatech.pockit.ui.theme

/*
 * Theme-adaptive colours for Pockit's co-mascots, Momo and Suzu. The default skin (SUNSHINE theme)
 * is the original art exactly: MomoColors for Momo and the SuzuTone hex values for Suzu (from
 * Shivam's Suzu SVGs). For any other Store theme, tones whose role follows the theme keep their
 * lightness but take the theme's hue (and a matching saturation), so a Rose theme gives Suzu a rose
 * dress/bow and a pastel rose body, and Momo a rose body. Outlines, eyes, tears, tongues and props
 * never change, so faces stay readable. Light/dark mode does not change the mascots (they are
 * illustrations drawn on their own colours). Coins keep MomoColors (money stays gold).
 */

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** How a mascot tone reacts to the active Store theme. */
enum class MascotToneRole {
    /** Never recoloured (outline, eyes, mouth, tears, props). */
    FIXED,
    /** Skin/body: Momo's whole body; Suzu's skin takes the theme hue as a softer pastel. */
    BODY,
    /** Clothing and accessories (dress, bow, heart, seams): fully follow the theme. */
    OUTFIT,
    /** Small decorative accents (sparkles): fully follow the theme. */
    ACCENT,
}

/** Every colour used by the Suzu art, with its original hex and theme role. */
enum class SuzuTone(val hex: Long, val role: MascotToneRole) {
    OUTLINE(0xFF552C20, MascotToneRole.FIXED),
    SKIN_LIGHT(0xFFFFF4C5, MascotToneRole.BODY),
    SKIN_MID(0xFFFFEBAB, MascotToneRole.BODY),
    SKIN_DEEP(0xFFFFDA79, MascotToneRole.BODY),
    SKIN_SHINE(0xFFFFF9E0, MascotToneRole.BODY),
    DRESS_LIGHT(0xFFFFD0D0, MascotToneRole.OUTFIT),
    DRESS_MID(0xFFFFAAAA, MascotToneRole.OUTFIT),
    DRESS_DEEP(0xFFFF969D, MascotToneRole.OUTFIT),
    DRESS_SEAM(0xFFF3818A, MascotToneRole.OUTFIT),
    BOW_LIGHT(0xFFFFBAB3, MascotToneRole.OUTFIT),
    BOW_DEEP(0xFFFF8188, MascotToneRole.OUTFIT),
    BOW_CREASE(0xFFF46F78, MascotToneRole.OUTFIT),
    BOW_SHINE(0xFFFFE0D9, MascotToneRole.OUTFIT),
    HEART_LIGHT(0xFFFF9699, MascotToneRole.OUTFIT),
    HEART_DEEP(0xFFFF636F, MascotToneRole.OUTFIT),
    HEM_TRIM(0xFFFFF5D9, MascotToneRole.FIXED),
    COLLAR(0xFFFFF9EC, MascotToneRole.FIXED),
    HIGHLIGHT(0xFFFFFDF1, MascotToneRole.FIXED),
    EYE_GLINT(0xFFFFFDF2, MascotToneRole.FIXED),
    SPARKLE_WHITE(0xFFFFF7ED, MascotToneRole.FIXED),
    CHEEK(0xFFFFA1A3, MascotToneRole.FIXED),
    BLUSH_LINES(0xFFFF8788, MascotToneRole.FIXED),
    BLUSH_LINES_SOFT(0xFFFF8A8D, MascotToneRole.FIXED),
    TONGUE(0xFFFF969C, MascotToneRole.FIXED),
    CONFETTI_PINK(0xFFFF8F9C, MascotToneRole.ACCENT),
    SPARKLE(0xFFFFCF51, MascotToneRole.ACCENT),
    SPARKLE_DEEP(0xFFF8B944, MascotToneRole.ACCENT),
    SPARKLE_GOLD(0xFFF5BF47, MascotToneRole.ACCENT),
    ANGER_MARK(0xFFE86B73, MascotToneRole.FIXED),
    JUMP_LINES(0xFFF4AE68, MascotToneRole.FIXED),
    TEAR(0xFF82C8F5, MascotToneRole.FIXED),
    TEAR_EDGE(0xFF4E9ACB, MascotToneRole.FIXED),
    PROP_PURPLE(0xFFA38BD7, MascotToneRole.FIXED),
    CONFETTI_PURPLE(0xFF9B8BDF, MascotToneRole.FIXED),
    BOOK_COVER(0xFFB2A1E4, MascotToneRole.FIXED),
    BOOK_LINES(0xFFD6C6A6, MascotToneRole.FIXED),
    CONFETTI_MINT(0xFF8ACFBA, MascotToneRole.FIXED);

    val argb: Int get() = hex.toInt()

    companion object {
        private val byArgb = entries.associateBy { it.argb }
        fun fromArgb(argb: Int): SuzuTone? = byArgb[argb]
    }
}

/** Suzu's gradients (stop offset to tone), from the SVG defs. */
enum class SuzuGradient(val stops: List<Pair<Float, SuzuTone>>) {
    SKIN(listOf(0f to SuzuTone.SKIN_LIGHT, 0.58f to SuzuTone.SKIN_MID, 1f to SuzuTone.SKIN_DEEP)),
    DRESS(listOf(0f to SuzuTone.DRESS_LIGHT, 0.5f to SuzuTone.DRESS_MID, 1f to SuzuTone.DRESS_DEEP)),
    BOW(listOf(0f to SuzuTone.BOW_LIGHT, 1f to SuzuTone.BOW_DEEP)),
    HEART(listOf(0f to SuzuTone.HEART_LIGHT, 1f to SuzuTone.HEART_DEEP)),
}

/** Momo's illustration colours for one theme (same slots as [MomoColors]). */
@Immutable
data class MomoSkin(
    val bodyLight: Color,
    val bodyMid: Color,
    val bodyDeep: Color,
    val feetTop: Color,
    val feetBottom: Color,
    val shine: Color,
    val shade: Color,
    val outline: Color,
    val eyeGlint: Color,
    val tongue: Color,
    val blush: Color,
    val sweat: Color,
) {
    companion object {
        val Default = MomoSkin(
            MomoColors.bodyLight, MomoColors.bodyMid, MomoColors.bodyDeep, MomoColors.feetTop,
            MomoColors.feetBottom, MomoColors.shine, MomoColors.shade, MomoColors.outline,
            MomoColors.eyeGlint, MomoColors.tongue, MomoColors.blush, MomoColors.sweat,
        )
    }
}

/** Suzu's colours for one theme, indexed by [SuzuTone]. */
@Immutable
class SuzuSkin internal constructor(private val tones: List<Color>) {
    operator fun get(tone: SuzuTone): Color = tones[tone.ordinal]

    /** Colour for an art hex; unknown hexes draw as authored. */
    fun forArgb(argb: Int): Color = SuzuTone.fromArgb(argb)?.let { get(it) } ?: Color(argb)

    override fun equals(other: Any?): Boolean = other is SuzuSkin && other.tones == tones
    override fun hashCode(): Int = tones.hashCode()
}

/** Both mascots' colours for the active Store theme. */
@Immutable
data class MascotSkin(val themeId: String, val momo: MomoSkin, val suzu: SuzuSkin)

object MascotSkins {
    /** Original art colours (SUNSHINE theme). */
    val Default = MascotSkin(
        ThemeSettings.DEFAULT_THEME,
        MomoSkin.Default,
        SuzuSkin(SuzuTone.entries.map { Color(it.hex) }),
    )

    /** Saturation of the default yellow, used to scale theme saturation onto the art. */
    private val defaultPrimarySaturation = hsl(LightPockitPalette.primary)[1]

    /** Mascot colours for a Store theme id; unknown ids and SUNSHINE return [Default]. */
    fun forTheme(themeId: String): MascotSkin {
        val primary = pockitAccentFor(themeId, dark = false)?.primary ?: return Default
        val (hue, sat) = hsl(primary)
        val satScale = (sat / defaultPrimarySaturation).coerceIn(0.25f, 1.1f)
        fun full(c: Color) = rehue(c, hue, satScale)
        fun soft(c: Color) = rehue(c, hue, satScale * SUZU_SKIN_SATURATION)
        val suzu = SuzuSkin(SuzuTone.entries.map { tone ->
            val c = Color(tone.hex)
            when (tone.role) {
                MascotToneRole.FIXED -> c
                MascotToneRole.BODY -> soft(c)
                MascotToneRole.OUTFIT, MascotToneRole.ACCENT -> full(c)
            }
        })
        val d = MomoSkin.Default
        val momo = d.copy(
            bodyLight = full(d.bodyLight), bodyMid = full(d.bodyMid), bodyDeep = full(d.bodyDeep),
            feetTop = full(d.feetTop), feetBottom = full(d.feetBottom), shine = full(d.shine),
            shade = full(d.shade), eyeGlint = full(d.eyeGlint),
        )
        return MascotSkin(themeId, momo, suzu)
    }

    /** Suzu's skin takes the theme hue at this share of the outfit's saturation (a pastel body). */
    const val SUZU_SKIN_SATURATION = 0.55f
}

val LocalMascotSkin = staticCompositionLocalOf { MascotSkins.Default }

/** Keeps [c]'s lightness and alpha, takes [hue], and scales its saturation. */
internal fun rehue(c: Color, hue: Float, satScale: Float): Color {
    val (_, s, l) = hsl(c)
    return hslToColor(hue, (s * satScale).coerceIn(0f, 1f), l, c.alpha)
}

/** [hue 0-360, saturation 0-1, lightness 0-1]. Pure maths so it runs in JVM unit tests. */
internal fun hsl(c: Color): FloatArray {
    val r = c.red; val g = c.green; val b = c.blue
    val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
    val l = (mx + mn) / 2f
    val d = mx - mn
    if (d == 0f) return floatArrayOf(0f, 0f, l)
    val s = d / (1f - abs(2f * l - 1f))
    val h = when (mx) {
        r -> 60f * (((g - b) / d) % 6f)
        g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    return floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l)
}

internal fun hslToColor(h: Float, s: Float, l: Float, alpha: Float = 1f): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r, g, b) = when ((h / 60f).toInt().coerceIn(0, 5)) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f), alpha)
}
