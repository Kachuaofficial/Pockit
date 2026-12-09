package com.invatech.pockit.data.ads

import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.billing.ProSubscriptionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RewardedFeature(val title: String, val description: String) {
    RECEIPT_SCAN("Smart receipt scan", "Scan receipts and fill in the amount, shop and category automatically."),
    ADVANCED_REPORTS("Advanced reports", "Explore 3, 6 and 12-month reports and export your records as CSV.")
}

data class RewardedUnlockState(
    val loading: Boolean = false,
    val ready: Boolean = false,
    val showing: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

/** Local, ad-only feature access. A completed rewarded ad unlocks one feature for 24 hours. */
object RewardedFeatureAccess {
    const val UNLOCK_DURATION_MS = 24L * 60L * 60L * 1000L
    private val changes = MutableStateFlow(0)
    private val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    init { auth.addAuthStateListener { changes.value += 1 } }
    val updates = changes.asStateFlow()
    private val prefs get() = PockitApplication.instance.getSharedPreferences("rewarded_feature_access", 0)
    private fun key(feature: RewardedFeature): String = "${com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: "signed_out"}:${feature.name}"

    fun expiresAt(feature: RewardedFeature): Long = prefs.getLong(key(feature), 0L)
    fun isUnlocked(feature: RewardedFeature, now: Long = System.currentTimeMillis()): Boolean =
        ProSubscriptionManager.state.value.isPro == true || expiresAt(feature) > now

    fun unlock(feature: RewardedFeature) {
        val now = System.currentTimeMillis()
        val start = maxOf(now, expiresAt(feature))
        check(com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) { "Sign in to save this unlock to your account." }
        prefs.edit().putLong(key(feature), start + UNLOCK_DURATION_MS).apply()
        changes.value += 1
    }

    fun refresh() { changes.value += 1 }
}

/**
 * Plain rewarded video (no coins). Used for 24-hour feature unlocks and, with [availableToPro], the
 * one-time home-screen widget unlock, whose reward is recorded by the server (WIDGET_UNLOCK receipt).
 */
class RewardedFeatureController(private val availableToPro: Boolean = false) {
    private val mutable = MutableStateFlow(RewardedUnlockState())
    val state = mutable.asStateFlow()
    private val main = Handler(Looper.getMainLooper())
    private var ad: RewardedAd? = null
    private var loadedAt = 0L
    private var closed = false

    fun load() {
        if (closed || (!availableToPro && ProSubscriptionManager.state.value.isPro == true) || mutable.value.loading || mutable.value.showing || ad != null ||
            !AdManager.adsReady.value || !com.invatech.pockit.data.network.NetworkMonitor.online.value) return
        mutable.value = RewardedUnlockState(loading = true)
        RewardedAd.load(
            AdRequest.Builder(AdConfig.REWARDED_AD_UNIT_ID).build(),
            object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(ad: RewardedAd) {
                    main.post {
                        if (closed) ad.destroy() else {
                            this@RewardedFeatureController.ad = ad
                            loadedAt = android.os.SystemClock.elapsedRealtime()
                            mutable.value = RewardedUnlockState(ready = true)
                        }
                    }
                }

                override fun onAdFailedToLoad(adError: com.google.android.libraries.ads.mobile.sdk.common.LoadAdError) {
                    main.post {
                        AdManager.reportLoadFailure("rewarded feature", adError)
                        if (!closed) mutable.value = RewardedUnlockState(error = "No rewarded ad is available right now. Please try again later.")
                    }
                }
            }
        )
    }

    /** Must be called from a clearly labelled user action that names the feature and 24-hour reward. */
    fun show(activity: Activity, feature: RewardedFeature) = show(activity, "The feature was not unlocked.") {
        RewardedFeatureAccess.unlock(feature)
        mutable.value = mutable.value.copy(message = "${feature.title} is active for 24 hours.")
    }

    /** Shows the video and runs [onEarned] on the main thread once the reward is earned. */
    fun show(activity: Activity, notUnlockedNote: String = "Nothing was unlocked.", onEarned: () -> Unit) {
        val value = ad ?: run { load(); return }
        if (closed || mutable.value.showing || !AdManager.adsReady.value) return
        if (android.os.SystemClock.elapsedRealtime() - loadedAt >= 45L * 60L * 1000L) {
            value.destroy(); ad = null; load(); return
        }
        mutable.value = RewardedUnlockState(showing = true)
        value.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                main.post {
                    value.destroy(); ad = null
                    mutable.value = RewardedUnlockState(message = mutable.value.message)
                    load()
                }
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                main.post {
                    value.destroy(); ad = null
                    mutable.value = RewardedUnlockState(error = "The video could not open. $notUnlockedNote")
                    load()
                }
            }
        }
        ad = null
        value.show(activity, OnUserEarnedRewardListener { main.post(onEarned) })
    }

    fun close() {
        closed = true
        ad?.destroy()
        ad = null
    }
}

/** Explicit opt-in rewarded interstitial used only for the clearly labelled +200 coin offer. */
class RewardedCoinController {
    private val mutable = MutableStateFlow(RewardedUnlockState())
    val state = mutable.asStateFlow()
    private val main = Handler(Looper.getMainLooper())
    private var ad: RewardedInterstitialAd? = null
    private var loadedAt = 0L
    private var closed = false

    fun load() {
        if (closed || mutable.value.loading || mutable.value.showing || ad != null ||
            !AdManager.adsReady.value || !com.invatech.pockit.data.network.NetworkMonitor.online.value) return
        mutable.value = RewardedUnlockState(loading = true)
        RewardedInterstitialAd.load(
            AdRequest.Builder(AdConfig.COIN_REWARDED_AD_UNIT_ID).build(),
            object : AdLoadCallback<RewardedInterstitialAd> {
                override fun onAdLoaded(ad: RewardedInterstitialAd) {
                    main.post {
                        if (closed) ad.destroy() else {
                            this@RewardedCoinController.ad = ad
                            loadedAt = android.os.SystemClock.elapsedRealtime()
                            mutable.value = RewardedUnlockState(ready = true)
                        }
                    }
                }

                override fun onAdFailedToLoad(adError: com.google.android.libraries.ads.mobile.sdk.common.LoadAdError) {
                    main.post {
                        AdManager.reportLoadFailure("coin rewarded", adError)
                        if (!closed) {
                            val rejected = adError.message.contains("403", ignoreCase = true)
                            mutable.value = RewardedUnlockState(
                                error = if (rejected) {
                                    "AdMob rejected this ad request. Update the app and try again; if this is a release build, check the app and ad-unit status in AdMob."
                                } else {
                                    "No coin ad is available right now. Please try again later."
                                }
                            )
                        }
                    }
                }
            }
        )
    }

    /** Reward callback only opens the single-use server receipt; the backend owns the coin balance. */
    fun show(activity: Activity, onEarned: () -> Unit) {
        val value = ad ?: run { load(); return }
        if (closed || mutable.value.showing || !AdManager.adsReady.value) return
        if (android.os.SystemClock.elapsedRealtime() - loadedAt >= 45L * 60L * 1000L) {
            value.destroy(); ad = null; load(); return
        }
        mutable.value = RewardedUnlockState(showing = true)
        value.adEventCallback = object : RewardedInterstitialAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                main.post {
                    value.destroy(); ad = null
                    mutable.value = RewardedUnlockState()
                    load()
                }
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                main.post {
                    value.destroy(); ad = null
                    mutable.value = RewardedUnlockState(error = "The reward video could not open. No coins were charged or added.")
                    load()
                }
            }
        }
        ad = null
        value.show(activity, OnUserEarnedRewardListener { main.post(onEarned) })
    }

    fun close() {
        closed = true
        ad?.destroy()
        ad = null
    }
}
