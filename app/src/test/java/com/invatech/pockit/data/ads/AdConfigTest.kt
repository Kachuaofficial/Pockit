package com.invatech.pockit.data.ads

import com.invatech.pockit.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdConfigTest {
    @Test
    fun debugBuildUsesOnlyOfficialGoogleTestPlacements() {
        if (!BuildConfig.DEBUG) return
        assertEquals("ca-app-pub-3940256099942544~3347511713", AdConfig.APP_ID)
        assertEquals("ca-app-pub-3940256099942544/9214589741", AdConfig.BANNER_AD_UNIT_ID)
        assertEquals("ca-app-pub-3940256099942544/5224354917", AdConfig.REWARDED_AD_UNIT_ID)
        assertEquals("ca-app-pub-3940256099942544/5354046379", AdConfig.COIN_REWARDED_AD_UNIT_ID)
        assertEquals("ca-app-pub-3940256099942544/2247696110", AdConfig.NATIVE_AD_UNIT_ID)
        assertTrue(AdConfig.canShowForProState(null))
        assertTrue(AdConfig.canShowForProState(false))
        assertFalse(AdConfig.canShowForProState(true))
    }
}
