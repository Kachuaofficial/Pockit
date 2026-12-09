package com.invatech.pockit.data.ads

import com.invatech.pockit.BuildConfig

/*
 * Ad placement configuration for the SDK integrations.
 * These identifiers select ad inventory; consent and resource lifecycle are handled by other classes.
 */

/** AdMob identifiers supplied by the owner. Test devices are configured in the AdMob console/SDK. */
object AdConfig {
    const val PRODUCTION_APP_ID = "ca-app-pub-3830730403902244~3227194792"
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val PRODUCTION_BANNER_UNIT = "ca-app-pub-3830730403902244/4135584808"
    const val PRODUCTION_REWARDED_UNIT = "ca-app-pub-3830730403902244/2684891435"
    // Coin offers are loaded with RewardedInterstitialAd, so use the matching AdMob format.
    const val PRODUCTION_COIN_REWARDED_UNIT = "ca-app-pub-3830730403902244/8128789802"
    const val TEST_REWARDED_INTERSTITIAL_UNIT = "ca-app-pub-3940256099942544/5354046379"
    const val TEST_REWARDED_UNIT = "ca-app-pub-3940256099942544/5224354917"
    const val TEST_BANNER_UNIT = "ca-app-pub-3940256099942544/9214589741"
    const val TEST_NATIVE_UNIT = "ca-app-pub-3940256099942544/2247696110"
    // Native advanced unit supplied for this production AdMob app.
    const val PRODUCTION_NATIVE_UNIT = "ca-app-pub-3830730403902244/3560869736"
    val APP_ID: String get() = if (BuildConfig.DEBUG) TEST_APP_ID else PRODUCTION_APP_ID
    val BANNER_AD_UNIT_ID: String get() = if (BuildConfig.DEBUG) TEST_BANNER_UNIT else PRODUCTION_BANNER_UNIT
    val REWARDED_AD_UNIT_ID: String get() = if (BuildConfig.DEBUG) TEST_REWARDED_UNIT else PRODUCTION_REWARDED_UNIT
    /** Debug builds must never request chargeable inventory from the production coin placement. */
    val COIN_REWARDED_AD_UNIT_ID: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_INTERSTITIAL_UNIT else PRODUCTION_COIN_REWARDED_UNIT
    val NATIVE_AD_UNIT_ID: String get() = if (BuildConfig.DEBUG) TEST_NATIVE_UNIT else PRODUCTION_NATIVE_UNIT

    /** Debug uses sample units, so unresolved Pro state may still preview placements safely. */
    fun canShowForProState(isPro: Boolean?): Boolean =
        if (BuildConfig.DEBUG) isPro != true else isPro == false
}
