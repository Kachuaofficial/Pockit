package com.invatech.pockit.ui.theme

/*
 * The only place raw brand hex values live. Each palette instance fills the same semantic roles,
 * so swapping the brand (or adding a scheme) means editing these two objects and nothing else.
 * Rules: content on [PockitPalette.primary] uses [PockitPalette.onPrimary] (never white); in light
 * mode yellow is never a text/icon colour on white, use [PockitPalette.brandText] instead.
 */

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

@Immutable
data class PockitPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    /** Cream tile / raised container. */
    val elevated: Color,
    val border: Color,
    val divider: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val onPrimarySoft: Color,
    /** Brand colour safe for text and icons on [surface]/[background]. */
    val brandText: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondarySoft: Color,
    val accent: Color,
    val text: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val success: Color,
    val onSuccess: Color,
    val successSoft: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val info: Color,
    val infoSoft: Color,
    /** Warm decorative tile tint (peach). */
    val tintWarm: Color,
    /** Cool decorative tile tint (sky). */
    val tintCool: Color,
    /** Fresh decorative tile tint (mint). */
    val tintFresh: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val scrim: Color,
    /** Brand gradient for Store/theme previews; content on it uses [onPrimary]. */
    val heroGradient: List<Color>,
    /** Dark charcoal hero card (balance, profile header); content uses [onHero]/[onHeroMuted]. */
    val hero: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    /** Plum/aubergine hero card (Money tools); content uses [onPlum]/[onPlumMuted]. */
    val plum: Color,
    val onPlum: Color,
    val onPlumMuted: Color,
    /** Soft pink tonal card (featured tool). Text on it uses [text]. */
    val tonalPink: Color,
    /** Distinct series colours for category charts (brand-led, legible on [surface]). */
    val chart: List<Color>,
)

val LightPockitPalette = PockitPalette(
    isDark = false,
    background = Color(0xFFF5F2EA),
    surface = Color(0xFFFFFFFF),
    elevated = Color(0xFFEEE9DE),
    border = Color(0xFFE5DFD2),
    divider = Color(0xFFEFEAE0),
    primary = Color(0xFFF2CF57),
    onPrimary = Color(0xFF23231D),
    primarySoft = Color(0xFFFAEFC6),
    onPrimarySoft = Color(0xFF5C4700),
    brandText = Color(0xFF8A6A00),
    secondary = Color(0xFF4A3346),
    onSecondary = Color(0xFFFFFFFF),
    secondarySoft = Color(0xFFF1E0E8),
    accent = Color(0xFFF7DE85),
    text = Color(0xFF23231D),
    textMuted = Color(0xFF6B675D),
    textSubtle = Color(0xFF8F8A7E),
    success = Color(0xFF3B7A55),
    onSuccess = Color(0xFFFFFFFF),
    successSoft = Color(0xFFE0ECE1),
    danger = Color(0xFFB4483B),
    onDanger = Color(0xFFFFFFFF),
    dangerSoft = Color(0xFFF6E3DE),
    warning = Color(0xFFA86400),
    warningSoft = Color(0xFFF8ECD2),
    info = Color(0xFF3D6E9E),
    infoSoft = Color(0xFFE1EAF2),
    tintWarm = Color(0xFFF3E4DC),
    tintCool = Color(0xFFE3E8EC),
    tintFresh = Color(0xFFE0ECE1),
    shimmerBase = Color(0xFFEDE8DD),
    shimmerHighlight = Color(0xFFF8F5EE),
    scrim = Color(0xFF000000),
    heroGradient = listOf(Color(0xFFF2CF57), Color(0xFFF5D873), Color(0xFFF8E3A0)),
    hero = Color(0xFF2B2B24),
    onHero = Color(0xFFF7F4EC),
    onHeroMuted = Color(0xFFC4C0B3),
    plum = Color(0xFF432C40),
    onPlum = Color(0xFFFAF4F8),
    onPlumMuted = Color(0xFFD5C5D1),
    tonalPink = Color(0xFFF0DCE6),
    chart = listOf(Color(0xFFE2B93B), Color(0xFF432C40), Color(0xFF3D6E9E), Color(0xFFC8734A), Color(0xFF3B7A55), Color(0xFF8F8A7E)),
)

val DarkPockitPalette = PockitPalette(
    isDark = true,
    background = Color(0xFF12110E),
    surface = Color(0xFF1C1B17),
    elevated = Color(0xFF28261F),
    border = Color(0xFF35322A),
    divider = Color(0xFF2A2823),
    primary = Color(0xFFF2CF57),
    onPrimary = Color(0xFF23231D),
    primarySoft = Color(0xFF3A3216),
    onPrimarySoft = Color(0xFFF7DE85),
    brandText = Color(0xFFF2CF57),
    secondary = Color(0xFFD9B8D0),
    onSecondary = Color(0xFF2A1C28),
    secondarySoft = Color(0xFF33242F),
    accent = Color(0xFFF7DE85),
    text = Color(0xFFF3F0E8),
    textMuted = Color(0xFFBDB8AC),
    textSubtle = Color(0xFF8F8A7E),
    success = Color(0xFF7CC79A),
    onSuccess = Color(0xFF10241A),
    successSoft = Color(0xFF1C3024),
    danger = Color(0xFFEE8A7C),
    onDanger = Color(0xFF2D120E),
    dangerSoft = Color(0xFF3A211D),
    warning = Color(0xFFF0B65A),
    warningSoft = Color(0xFF382B14),
    info = Color(0xFF8DB7E0),
    infoSoft = Color(0xFF1B2733),
    tintWarm = Color(0xFF33261F),
    tintCool = Color(0xFF1F262C),
    tintFresh = Color(0xFF1C2A21),
    shimmerBase = Color(0xFF221F1A),
    shimmerHighlight = Color(0xFF2E2B24),
    scrim = Color(0xFF000000),
    heroGradient = listOf(Color(0xFFE2B93B), Color(0xFFF2CF57), Color(0xFFF7DE85)),
    hero = Color(0xFF2C2B24),
    onHero = Color(0xFFF7F4EC),
    onHeroMuted = Color(0xFFB8B3A6),
    plum = Color(0xFF3A2737),
    onPlum = Color(0xFFF6EEF3),
    onPlumMuted = Color(0xFFCBB8C6),
    tonalPink = Color(0xFF33232D),
    chart = listOf(Color(0xFFF2CF57), Color(0xFFD9B8D0), Color(0xFF8DB7E0), Color(0xFFE59A72), Color(0xFF7CC79A), Color(0xFFBDB8AC)),
)

val LocalPockitPalette = staticCompositionLocalOf { LightPockitPalette }

/**
 * Brand roles for an unlockable Store theme. The palette derives all decorative surfaces from
 * these roles; semantic money colours and foreground contrast remain stable.
 */
@Immutable
data class PockitAccent(
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val onPrimarySoft: Color,
    val brandText: Color,
    val accent: Color,
)

private class AccentPair(val light: PockitAccent, val dark: PockitAccent)

private val Charcoal = Color(0xFF23231D)

private fun accentPair(
    primary: Long, softLight: Long, onSoftLight: Long, textLight: Long, accent: Long,
    softDark: Long, textDark: Long, darkPrimary: Long = primary, onPrimaryLight: Color = Charcoal,
) = AccentPair(
    light = PockitAccent(Color(primary), onPrimaryLight, Color(softLight), Color(onSoftLight), Color(textLight), Color(accent)),
    dark = PockitAccent(Color(darkPrimary), Charcoal, Color(softDark), Color(textDark), Color(textDark), Color(accent)),
)

/** Store theme colours keyed by StoreTheme id. SUNSHINE (default) uses the base palettes as-is. */
private val PockitAccents: Map<String, AccentPair> = mapOf(
    "MINT" to accentPair(0xFF5ED3A8, 0xFFDDF7EC, 0xFF0B5A3F, 0xFF11805A, 0xFF8BE3C2, 0xFF123A2D, 0xFF7FE6C0),
    "OCEAN" to accentPair(0xFF5AB8F0, 0xFFDDF0FC, 0xFF134C74, 0xFF1F6FA8, 0xFF8ACFFF, 0xFF12304A, 0xFF8ACFFF),
    "AURORA" to accentPair(0xFF49C7C0, 0xFFDDF7F5, 0xFF075B5A, 0xFF087C7A, 0xFF9D8CFF, 0xFF123A43, 0xFF7DE3DE),
    "CORAL" to accentPair(0xFFFF8A70, 0xFFFFE5DE, 0xFF7A2A18, 0xFFC2462B, 0xFFFFAE9A, 0xFF42221B, 0xFFFFAA95),
    "LAVENDER" to accentPair(0xFFB79CFF, 0xFFEEE7FF, 0xFF432C8C, 0xFF6E4FD1, 0xFFCFC0FF, 0xFF2A2148, 0xFFCBB8FF),
    "FOREST" to accentPair(0xFF7BC47F, 0xFFE3F4E4, 0xFF1D5126, 0xFF2F7A3A, 0xFFA6DBA9, 0xFF1A3520, 0xFF9EDBA2),
    "ROSE" to accentPair(0xFFFF9EC2, 0xFFFFE6EF, 0xFF7A1F47, 0xFFB83A6E, 0xFFFFC2D8, 0xFF3F1A2B, 0xFFFFB8D3),
    "GRAPHITE" to accentPair(
        0xFF3A3F4B, 0xFFE6E8EC, 0xFF22262E, 0xFF3A3F4B, 0xFF6B7280, 0xFF2A2E36, 0xFFD5DAE3,
        darkPrimary = 0xFFC9CED8, onPrimaryLight = Color(0xFFFFFFFF),
    ),
)

/** Accent swatch for theme previews, or null for the default yellow. */
fun pockitAccentFor(themeId: String, dark: Boolean): PockitAccent? =
    PockitAccents[themeId]?.let { if (dark) it.dark else it.light }

/** Primary swatch of a Store theme, including the default yellow. */
fun pockitThemeSwatch(themeId: String, dark: Boolean): Color =
    pockitAccentFor(themeId, dark)?.primary ?: (if (dark) DarkPockitPalette else LightPockitPalette).primary

/** Light or dark base palette with a Store theme applied, for previews. */
fun pockitPaletteFor(themeId: String, dark: Boolean): PockitPalette =
    (if (dark) DarkPockitPalette else LightPockitPalette).withTheme(themeId)

/** Applies a complete Store theme; unknown ids return the default palette unchanged. */
fun PockitPalette.withTheme(themeId: String): PockitPalette {
    val accent = pockitAccentFor(themeId, isDark) ?: return this
    // Keep foregrounds, semantic financial states and the balance hero stable. Tinted neutral
    // roles give every theme its own canvas, card hierarchy, borders and loading states.
    val themedBackground = lerp(background, accent.primarySoft, if (isDark) .30f else .72f)
    val themedSurface = lerp(surface, accent.primarySoft, if (isDark) .22f else .30f)
    val themedElevated = lerp(elevated, accent.primarySoft, if (isDark) .46f else .72f)
    val themedBorder = lerp(border, accent.primarySoft, if (isDark) .58f else .67f)
    return copy(
        background = themedBackground,
        surface = themedSurface,
        elevated = themedElevated,
        border = themedBorder,
        divider = lerp(divider, accent.primarySoft, if (isDark) .45f else .56f),
        primary = accent.primary,
        onPrimary = accent.onPrimary,
        primarySoft = accent.primarySoft,
        onPrimarySoft = accent.onPrimarySoft,
        brandText = accent.brandText,
        secondary = if (isDark) lerp(secondary, accent.brandText, .64f) else lerp(secondary, accent.brandText, .72f),
        onSecondary = if (isDark) Charcoal else Color.White,
        secondarySoft = lerp(secondarySoft, accent.primarySoft, .76f),
        accent = accent.accent,
        tintWarm = lerp(tintWarm, accent.primarySoft, .65f),
        tintCool = lerp(tintCool, accent.primarySoft, .55f),
        tintFresh = lerp(tintFresh, accent.primarySoft, .48f),
        shimmerBase = lerp(shimmerBase, themedElevated, .55f),
        shimmerHighlight = lerp(shimmerHighlight, themedSurface, .70f),
        plum = lerp(hero, accent.brandText, if (isDark) .30f else .55f),
        tonalPink = lerp(tonalPink, accent.primarySoft, .86f),
        heroGradient = listOf(accent.primary, accent.accent, lerp(accent.accent, themedSurface, .35f)),
        chart = listOf(accent.primary) + chart.drop(1),
    )
}

/**
 * Colours that must not follow the brand or light/dark mode: QR codes need maximum contrast to scan,
 * camera overlays sit on live video, and Google's sign-in mark requires a white backdrop.
 */
object PockitFixedColors {
    val qrDark = Color(0xFF111111)
    val qrLight = Color(0xFFFFFFFF)
    val onCamera = Color(0xFFFFFFFF)
    val googleLogoBackdrop = Color(0xFFFFFFFF)
}

/**
 * Momo mascot illustration colours (from Shivam's mascot.svg): Momo's default skin (SUNSHINE
 * theme). Other Store themes recolour Momo through MascotSkins.forTheme (LocalMascotSkin); coins
 * and sparkles drawn with these values stay gold in every theme.
 */
object MomoColors {
    val bodyLight = Color(0xFFFFF4BC)
    val bodyMid = Color(0xFFFFE58D)
    val bodyDeep = Color(0xFFFFC95B)
    val feetTop = Color(0xFFFFD16B)
    val feetBottom = Color(0xFFFFE9A4)
    val shine = Color(0xFFFFFDF2)
    val shade = Color(0xFFF7AE3C)
    val outline = Color(0xFF512C23)
    val eyeGlint = Color(0xFFFFF3C5)
    val tongue = Color(0xFFFF967F)
    val blush = Color(0xFFF48F76)
    val sweat = Color(0xFF8CC8F0)
}
