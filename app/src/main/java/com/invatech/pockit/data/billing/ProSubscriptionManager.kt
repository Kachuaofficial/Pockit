package com.invatech.pockit.data.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.google.firebase.functions.HttpsCallableOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.security.MessageDigest
import java.nio.charset.StandardCharsets

enum class ProPlan { MONTHLY, YEARLY }

data class ProPlanOption(
    val product: ProductDetails,
    val offerToken: String,
    val displayPrice: String,
    val renewalPrice: String,
    val billingPeriod: String,
    val introPeriod: String? = null,
    /** Renewal price in micros and its ISO currency, for per-month and savings maths on the paywall. */
    val renewalMicros: Long = 0L,
    val currencyCode: String = ""
)

data class ProBillingState(
    val connected: Boolean = false,
    val checking: Boolean = true,
    val isPro: Boolean? = null,
    val monthly: ProPlanOption? = null,
    val yearly: ProPlanOption? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    /** True when [error] is a verification failure that a retry (refresh) can fix. */
    val canRetry: Boolean = false
)

/** Play Billing purchase flow. Entitlements are granted only after server-side Google verification. */
object ProSubscriptionManager : PurchasesUpdatedListener {
    const val PRODUCT_ID = "subs"
    const val MONTHLY_BASE_PLAN_ID = "monthly"
    const val YEARLY_BASE_PLAN_ID = "yearly"
    const val INTRO_OFFER_ID = "intro-29"
    private const val TAG = "ProSubscription"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(ProBillingState())
    val state = mutableState.asStateFlow()
    private var client: BillingClient? = null
    private var accountUid: String? = null
    /** Purchase tokens being verified right now, so the purchase listener and the owned-purchases query don't race. */
    private val verifying = mutableSetOf<String>()

    fun initialize(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            mutableState.value = ProBillingState(checking = false, isPro = false, error = "Sign in to manage Pockit Pro.")
            return
        }
        if (client != null && accountUid == uid) {
            connectAndRefresh()
            return
        }
        client?.endConnection()
        accountUid = uid
        mutableState.value = ProBillingState(checking = true)
        client = BillingClient.newBuilder(context.applicationContext)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
        connectAndRefresh()
    }

    private fun connectAndRefresh() {
        val billing = client ?: return
        if (billing.isReady) {
            queryPlans(billing)
            queryOwnedSubscriptions(billing)
            return
        }
        billing.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    mutableState.value = mutableState.value.copy(connected = true, error = null)
                    queryPlans(billing)
                    queryOwnedSubscriptions(billing)
                } else {
                    mutableState.value = mutableState.value.copy(
                        connected = false, checking = false, isPro = null,
                        error = "Google Play billing isn't available right now. Try again later."
                    )
                    syncEntitlement(emptyList())
                }
            }
            override fun onBillingServiceDisconnected() {
                mutableState.value = mutableState.value.copy(connected = false)
            }
        })
    }

    private fun queryPlans(billing: BillingClient) {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build())
        ).build()
        billing.queryProductDetailsAsync(params) { result, response ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                mutableState.value = mutableState.value.copy(error = "Couldn't load Pro plans from Google Play.")
                return@queryProductDetailsAsync
            }
            val product = response.productDetailsList.firstOrNull { it.productId == PRODUCT_ID }
            val offers = product?.subscriptionOfferDetails.orEmpty()
            val monthlyOffer = offers.firstOrNull { it.basePlanId == MONTHLY_BASE_PLAN_ID && it.offerId == INTRO_OFFER_ID }
                ?: offers.firstOrNull { it.basePlanId == MONTHLY_BASE_PLAN_ID }
            val yearlyOffer = offers.firstOrNull { it.basePlanId == YEARLY_BASE_PLAN_ID }
            mutableState.value = mutableState.value.copy(
                monthly = monthlyOffer?.let { it.toOption(product!!) },
                yearly = yearlyOffer?.let { it.toOption(product!!) },
                error = if (product == null) "Pockit Pro plans aren't available yet. Check Play Console setup." else null
            )
        }
    }

    private fun com.android.billingclient.api.ProductDetails.SubscriptionOfferDetails.toOption(product: ProductDetails): ProPlanOption {
        val phases = pricingPhases.pricingPhaseList
        val intro = phases.firstOrNull()
        val renewal = phases.lastOrNull() ?: intro
        val introPeriod = if (offerId == INTRO_OFFER_ID && phases.size > 1) {
            val count = (intro?.billingCycleCount ?: 1).coerceAtLeast(1)
            if (count == 1) "1 month" else "$count months"
        } else null
        return ProPlanOption(
            product = product,
            offerToken = offerToken,
            displayPrice = intro?.formattedPrice ?: "",
            renewalPrice = renewal?.formattedPrice ?: "",
            billingPeriod = renewal?.billingPeriod.orEmpty(),
            introPeriod = introPeriod,
            renewalMicros = renewal?.priceAmountMicros ?: 0L,
            currencyCode = renewal?.priceCurrencyCode.orEmpty()
        )
    }

    private fun queryOwnedSubscriptions(billing: BillingClient) {
        billing.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                syncEntitlement(emptyList())
                return@queryPurchasesAsync
            }
            val owned = purchases.filter { PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
            if (owned.isEmpty()) syncEntitlement(emptyList()) else owned.forEach(::verifyPurchase)
        }
    }

    private fun syncEntitlement(purchases: List<Purchase>) {
        scope.launch {
            runCatching {
                val callable = subscriptionCallable()
                val data = if (purchases.isEmpty()) emptyMap() else mapOf("purchaseToken" to purchases.first().purchaseToken)
                val result = callable.call(data).await().data as? Map<*, *>
                val active = result?.get("isPro") as? Boolean ?: false
                mutableState.value = mutableState.value.copy(checking = false, isPro = active, error = null, canRetry = false)
            }.onFailure {
                mutableState.value = mutableState.value.copy(checking = false, isPro = null,
                    error = verificationError(it, purchaseMade = false), canRetry = true)
            }
        }
    }

    private fun verifyPurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED || PRODUCT_ID !in purchase.products) return
        if (!synchronized(verifying) { verifying.add(purchase.purchaseToken) }) return
        scope.launch {
            mutableState.value = mutableState.value.copy(busy = true, message = null, error = null, canRetry = false)
            runCatching {
                val response = subscriptionCallable()
                    .call(mapOf("purchaseToken" to purchase.purchaseToken)).await().data as? Map<*, *>
                val active = response?.get("isPro") as? Boolean ?: false
                mutableState.value = mutableState.value.copy(
                    checking = false, busy = false, isPro = active,
                    message = if (active) "Pockit Pro is active on your account." else null,
                    error = if (active) null else "Google Play hasn't confirmed an active Pro subscription.",
                    canRetry = !active
                )
            }.onFailure {
                mutableState.value = mutableState.value.copy(checking = false, busy = false,
                    error = verificationError(it, purchaseMade = true), canRetry = true)
                // Keep the payment from being auto-refunded while our server can't reach Google Play.
                // Pro still stays locked until the server verifies; a purchase for another account is left alone.
                if ((it as? FirebaseFunctionsException)?.code != FirebaseFunctionsException.Code.PERMISSION_DENIED) {
                    acknowledgeFallback(purchase)
                }
            }
            synchronized(verifying) { verifying.remove(purchase.purchaseToken) }
        }
    }

    /** Client-side acknowledgement, used only when server verification failed (the server normally acknowledges). */
    private fun acknowledgeFallback(purchase: Purchase) {
        val billing = client ?: return
        if (purchase.isAcknowledged || !billing.isReady) return
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        billing.acknowledgePurchase(params) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "Fallback acknowledgement failed: ${result.responseCode} ${result.debugMessage}")
            }
        }
    }

    /** Maps a verify-call failure to an honest message: offline, device check, account mismatch or server trouble. */
    private fun verificationError(error: Throwable, purchaseMade: Boolean): String {
        val prefix = if (purchaseMade) "Payment received, but Pro isn't confirmed yet. " else ""
        val offline = generateSequence(error) { it.cause }.any { it is IOException }
        val code = (error as? FirebaseFunctionsException)?.code
        Log.w(TAG, "Pro verification failed (code=$code, offline=$offline)", error)
        return prefix + when {
            offline || code == FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                "You seem to be offline. Connect to the internet and tap Try again."
            code == FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                "We couldn't verify this device with Pockit's server. Tap Try again; if it keeps failing, update the app from Google Play."
            code == FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                error.message ?: "This Google Play purchase belongs to another Pockit account."
            else -> "Pockit's server couldn't reach Google Play right now. Tap Try again in a minute; you won't be charged twice."
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val received = purchases.orEmpty()
                val purchased = received.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                if (purchased.isNotEmpty()) purchased.forEach(::verifyPurchase)
                else mutableState.value = mutableState.value.copy(
                    busy = false,
                    message = if (received.any { it.purchaseState == Purchase.PurchaseState.PENDING })
                        "Purchase pending. Pro will turn on after Google Play confirms payment."
                    else mutableState.value.message
                )
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> mutableState.value = mutableState.value.copy(busy = false)
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                mutableState.value = mutableState.value.copy(busy = false)
                connectAndRefresh()
            }
            else -> mutableState.value = mutableState.value.copy(
                busy = false, error = result.debugMessage.ifBlank { "Purchase couldn't be completed. Try again." }
            )
        }
    }

    fun buy(activity: Activity, plan: ProPlan) {
        val billing = client
        val current = mutableState.value
        val option = if (plan == ProPlan.MONTHLY) current.monthly else current.yearly
        if (billing == null || !billing.isReady || option == null || current.busy) {
            mutableState.value = current.copy(error = "This plan isn't ready yet. Please retry in a moment.")
            connectAndRefresh()
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(option.product)
            .setOfferToken(option.offerToken)
            .build()
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .setObfuscatedAccountId(obfuscatedAccountId())
            .build()
        val result = billing.launchBillingFlow(activity, flow)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            mutableState.value = current.copy(error = result.debugMessage.ifBlank { "Google Play couldn't open checkout." })
        } else mutableState.value = current.copy(busy = true, error = null, message = null)
    }

    fun refresh() = connectAndRefresh()

    private fun subscriptionCallable() = FirebaseFunctions.getInstance("asia-south2")
        .getHttpsCallable(
            "syncPlayProSubscription",
            HttpsCallableOptions.Builder().setLimitedUseAppCheckTokens(true).build()
        )

    private fun obfuscatedAccountId(): String {
        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        return MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun close() { client?.endConnection(); client = null; accountUid = null }
}
