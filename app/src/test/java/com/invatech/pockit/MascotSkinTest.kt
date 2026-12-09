package com.invatech.pockit

/* Momo + Suzu theme colours (MascotSkins) and the generated Suzu art data. */

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.invatech.pockit.data.gamification.StoreTheme
import com.invatech.pockit.ui.common.mascot.MascotMood
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.common.mascot.SuzuArt
import com.invatech.pockit.ui.common.mascot.SuzuMood
import com.invatech.pockit.ui.common.mascot.SuzuPart
import com.invatech.pockit.ui.theme.MascotSkins
import com.invatech.pockit.ui.theme.MascotToneRole
import com.invatech.pockit.ui.theme.MomoColors
import com.invatech.pockit.ui.theme.MomoSkin
import com.invatech.pockit.ui.theme.SuzuTone
import com.invatech.pockit.ui.theme.ThemeSettings
import com.invatech.pockit.ui.theme.hsl
import com.invatech.pockit.ui.theme.hslToColor
import com.invatech.pockit.ui.theme.pockitAccentFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.min

class MascotSkinTest {
    private fun hueDistance(a: Float, b: Float): Float = abs(a - b).let { min(it, 360f - it) }

    private val themed = StoreTheme.entries.map { it.name }.filter { pockitAccentFor(it, dark = false) != null }

    @Test
    fun defaultThemeKeepsOriginalArt() {
        val skin = MascotSkins.forTheme(ThemeSettings.DEFAULT_THEME)
        assertSame(MascotSkins.Default, skin)
        assertEquals(MomoColors.bodyMid, skin.momo.bodyMid)
        assertEquals(MomoSkin.Default, skin.momo)
        SuzuTone.entries.forEach { assertEquals(it.name, Color(it.hex), skin.suzu[it]) }
    }

    @Test
    fun unknownThemeFallsBackToDefault() {
        assertSame(MascotSkins.Default, MascotSkins.forTheme("NOT_A_THEME"))
    }

    @Test
    fun everyStoreThemeHasItsOwnMascotColours() {
        assertTrue(themed.size >= 7)
        themed.forEach { id ->
            val skin = MascotSkins.forTheme(id)
            assertNotEquals(id, MascotSkins.Default.suzu[SuzuTone.DRESS_MID], skin.suzu[SuzuTone.DRESS_MID])
            assertNotEquals(id, MascotSkins.Default.momo.bodyMid, skin.momo.bodyMid)
        }
    }

    @Test
    fun outfitAndMomoBodyTakeTheThemeHueAndKeepLightness() {
        themed.forEach { id ->
            val primary = pockitAccentFor(id, dark = false)!!.primary
            val themeHsl = hsl(primary)
            if (themeHsl[1] < 0.2f) return@forEach // near-grey themes have no meaningful hue
            val skin = MascotSkins.forTheme(id)
            listOf(SuzuTone.DRESS_MID, SuzuTone.BOW_DEEP, SuzuTone.HEART_DEEP).forEach { tone ->
                val got = hsl(skin.suzu[tone])
                assertTrue("$id $tone hue", hueDistance(got[0], themeHsl[0]) < 3f)
                assertEquals("$id $tone lightness", hsl(Color(tone.hex))[2], got[2], 0.02f)
            }
            val body = hsl(skin.momo.bodyMid)
            assertTrue("$id Momo hue", hueDistance(body[0], themeHsl[0]) < 3f)
            assertEquals("$id Momo lightness", hsl(MomoColors.bodyMid)[2], body[2], 0.02f)
            // Suzu's body is a softer pastel than her dress, so the two stay distinct.
            assertTrue("$id skin softer", hsl(skin.suzu[SuzuTone.SKIN_MID])[1] < hsl(skin.suzu[SuzuTone.DRESS_MID])[1])
        }
    }

    @Test
    fun facesAndPropsNeverChange() {
        themed.forEach { id ->
            val skin = MascotSkins.forTheme(id)
            SuzuTone.entries.filter { it.role == MascotToneRole.FIXED }.forEach {
                assertEquals("$id $it", Color(it.hex), skin.suzu[it])
            }
            assertEquals(MomoColors.outline, skin.momo.outline)
            assertEquals(MomoColors.tongue, skin.momo.tongue)
            assertEquals(MomoColors.blush, skin.momo.blush)
            assertEquals(MomoColors.sweat, skin.momo.sweat)
        }
    }

    @Test
    fun hslRoundTrips() {
        listOf(Color(0xFFF2CF57), Color(0xFFFF9EC2), Color(0xFF3A3F4B), Color(0xFF552C20), Color.White).forEach { c ->
            val (h, s, l) = hsl(c)
            assertEquals(c.toArgb().toLong() and 0xFFFFFFFF, hslToColor(h, s, l).toArgb().toLong() and 0xFFFFFFFF)
        }
    }

    @Test
    fun everySuzuMoodParsesAndUsesOnlyKnownTones() {
        SuzuMood.entries.forEach { mood ->
            val specs = SuzuArt.specs(mood)
            assertTrue("$mood shapes", specs.size > 20)
            assertTrue("$mood has a bow", specs.any { it.part == SuzuPart.BOW })
            specs.forEach { spec ->
                spec.fillArgb?.let { assertNotNull("$mood fill ${Integer.toHexString(it)}", SuzuTone.fromArgb(it)) }
                spec.strokeArgb?.let { assertNotNull("$mood stroke ${Integer.toHexString(it)}", SuzuTone.fromArgb(it)) }
                assertTrue(spec.alpha in 0f..1f)
                assertTrue(spec.pathData.startsWith("M"))
            }
        }
    }

    @Test
    fun moodVocabularyRoundTripsForBothMascots() {
        MomoMood.entries.forEach { assertEquals(it, MascotMood.of(it).momo) }
        SuzuMood.entries.forEach { assertEquals(it, MascotMood.of(it).suzu) }
    }
}
