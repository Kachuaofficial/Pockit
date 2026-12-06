package com.invatech.pockit.data.ads

import com.invatech.pockit.BuildConfig

/*
 * Ad placement configuration for the SDK integrations.
 * These identifiers select ad inventory; consent and resource lifecycle are handled by other classes.
 */

/** AdMob identifiers supplied by the owner. Test devices are configured in the AdMob console/SDK. */
object AdConfig {
    const val PRODUCTION_APP_ID = "ca-app-pub-3830730403902244~3227194792"
    const val PRODUCTION_BANNER_UNIT = "ca-app-pub-3830730403902244/4135584808"
    const val PRODUCTION_REWARDED_UNIT = "ca-app-pub-3830730403902244/2684891435"
    // Coin offers are loaded with RewardedInterstitialAd, so use the matching AdMob format.
    const val PRODUCTION_COIN_REWARDED_UNIT = "ca-app-pub-3830730403902244/8128789802"
    const val TEST_REWARDED_INTERSTITIAL_UNIT = "ca-app-pub-3940256099942544/5354046379"
    // Native advanced unit supplied for this production AdMob app.
    const val PRODUCTION_NATIVE_UNIT = "ca-app-pub-3830730403902244/3560869736"
    const val APP_ID = PRODUCTION_APP_ID
    const val BANNER_AD_UNIT_ID = PRODUCTION_BANNER_UNIT
    const val REWARDED_AD_UNIT_ID = PRODUCTION_REWARDED_UNIT
    /** Debug builds must never request chargeable inventory from the production coin placement. */
    val COIN_REWARDED_AD_UNIT_ID: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_INTERSTITIAL_UNIT else PRODUCTION_COIN_REWARDED_UNIT
    const val NATIVE_AD_UNIT_ID = PRODUCTION_NATIVE_UNIT
}
