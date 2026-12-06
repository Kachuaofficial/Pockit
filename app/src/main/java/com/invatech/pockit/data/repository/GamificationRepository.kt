package com.invatech.pockit.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.invatech.pockit.data.gamification.GamificationProgress
import com.invatech.pockit.data.gamification.CoinRewardResult
import com.invatech.pockit.data.gamification.ReminderTone
import com.invatech.pockit.data.gamification.RewardPlacement
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class GamificationRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south2")
) {
    private fun uid(): String = auth.currentUser?.uid ?: error("Please sign in again.")

    /**
     * Callable requests normally attach Auth automatically, but a freshly restored Firebase session
     * can briefly expose currentUser before its ID token is ready. Warm the token and retry once when
     * the backend rejects stale credentials. App Check is refreshed alongside Auth for release builds.
     */
    private suspend fun prepareCallableCredentials(forceRefresh: Boolean) {
        val user = auth.currentUser ?: error("Please sign in again.")
        // A restored Google session can have a user object while its cached token is
        // no longer accepted by callable functions. Reload first, then warm a fresh
        // token so purchases do not randomly look signed out.
        runCatching { user.reload().await() }
        user.getIdToken(true).await()
        runCatching {
            FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await()
        }
        check(auth.currentUser?.uid == user.uid) { "Your account changed. Please try again." }
    }

    private suspend fun callAuthenticated(name: String, data: Map<String, Any?> = emptyMap()): Map<*, *> {
        prepareCallableCredentials(forceRefresh = false)
        val result = try {
            functions.getHttpsCallable(name).call(data).await()
        } catch (error: FirebaseFunctionsException) {
            if (error.code != FirebaseFunctionsException.Code.UNAUTHENTICATED) throw error
            prepareCallableCredentials(forceRefresh = true)
            functions.getHttpsCallable(name).call(data).await()
        }
        return result.data as? Map<*, *> ?: emptyMap<String, Any>()
    }

    fun observeProgress(): Flow<GamificationProgress> = callbackFlow {
        val owner = runCatching(::uid).getOrElse { close(it); return@callbackFlow }
        val ref = firestore.collection("users").document(owner)
            .collection("gamification").document("profile")
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (auth.currentUser?.uid != owner) return@addSnapshotListener
            if (error != null) {
                close(error)
            } else if (snapshot != null && snapshot.exists()) {
                trySend(
                    GamificationProgress(
                        xp = snapshot.getLong("xp") ?: 0,
                        coins = snapshot.getLong("coins") ?: 0,
                        currentStreak = (snapshot.getLong("currentStreak") ?: 0).toInt(),
                        completedMissionIds = (snapshot.get("completedMissionIds") as? List<*>)
                            .orEmpty().filterIsInstance<String>().toSet(),
                        unlockedAchievements = (snapshot.get("unlockedAchievements") as? List<*>)
                            .orEmpty().filterIsInstance<String>().toSet(),
                        unlockedThemes = (snapshot.get("unlockedThemes") as? List<*>)
                            .orEmpty().filterIsInstance<String>().toSet(),
                        widgetUnlocked = snapshot.getBoolean("widgetUnlocked") == true ||
                            snapshot.getBoolean("fullAccess") == true,
                        spinNextAtMillis = snapshot.getLong("spinNextAtMillis") ?: 0,
                        synced = true
                    )
                )
            }
        }
        functions.getHttpsCallable("ensureGamificationProfile").call()
            .addOnSuccessListener { result ->
                ((result.data as? Map<*, *>)?.get("serverNowMillis") as? Number)?.let { ServerClock.sync(it.toLong()) }
            }
            .addOnFailureListener { trySend(GamificationProgress()) }
        awaitClose { listener.remove() }
    }

    suspend fun completeMoneyCheckIn() {
        uid()
        callAuthenticated("completeMoneyCheckIn")
    }

    /** Free daily spin. The server picks the segment and enforces the 24-hour cooldown. */
    suspend fun spinCoinWheel(): CoinRewardResult {
        uid()
        val result = try {
            callAuthenticated("spinCoinWheel")
        } catch (error: FirebaseFunctionsException) {
            (error.details as? Map<*, *>)?.let { details ->
                (details["serverNowMillis"] as? Number)?.let { ServerClock.sync(it.toLong()) }
                (details["nextSpinAtMillis"] as? Number)?.let { throw SpinCooldownException(it.toLong()) }
            }
            throw error
        }
        (result["serverNowMillis"] as? Number)?.let { ServerClock.sync(it.toLong()) }
        return result.toRewardResult()
    }

    suspend fun beginRewardedCoinSession(
        placement: RewardPlacement = RewardPlacement.POCKIT_COINS_200,
        themeId: String? = null
    ): String {
        uid()
        val data = buildMap<String, Any?> {
            put("placement", placement.name)
            if (themeId != null) put("themeId", themeId)
        }
        return callAuthenticated("beginRewardedCoinSession", data)["sessionId"] as? String
            ?: error("Reward session could not be created.")
    }

    suspend fun claimRewardedCoinSession(sessionId: String): CoinRewardResult =
        callAuthenticated("claimRewardedCoinSession", mapOf("sessionId" to sessionId)).toRewardResult()

    /** Spends coins on a Store theme; the server checks the price and level gate. Returns the new balance. */
    suspend fun unlockTheme(themeId: String): Long {
        uid()
        val result = callAuthenticated("unlockTheme", mapOf("themeId" to themeId))
        return (result["coins"] as? Number)?.toLong() ?: 0L
    }

    private fun Map<*, *>.toRewardResult() = CoinRewardResult(
        reward = (this["reward"] as? Number)?.toInt() ?: 0,
        balance = (this["coins"] as? Number)?.toLong() ?: 0L,
        remainingToday = (this["remainingToday"] as? Number)?.toInt(),
        segmentIndex = (this["segmentIndex"] as? Number)?.toInt(),
        nextSpinAtMillis = (this["nextSpinAtMillis"] as? Number)?.toLong(),
        themeId = this["themeId"] as? String,
        widgetUnlocked = this["widgetUnlocked"] == true
    )

    suspend fun sendPaymentReminder(friendId: String, amountPaise: Long, tone: ReminderTone) {
        require(amountPaise > 0)
        callAuthenticated(
            "sendPaymentReminder",
            mapOf("friendId" to friendId, "amountPaise" to amountPaise, "templateId" to tone.name)
        )
    }
}

/** The free spin is still cooling down until [nextSpinAtMillis] (server time). */
class SpinCooldownException(val nextSpinAtMillis: Long) : IllegalStateException("Your next free spin is not ready yet.")

/**
 * Server time estimate anchored to the monotonic clock, so countdowns ignore device clock changes.
 * Before the first sync it falls back to the device clock; the server enforces the real cooldown.
 */
object ServerClock {
    @Volatile private var offsetFromElapsed: Long? = null

    fun sync(serverNowMillis: Long) {
        offsetFromElapsed = serverNowMillis - android.os.SystemClock.elapsedRealtime()
    }

    fun now(): Long = offsetFromElapsed?.let { it + android.os.SystemClock.elapsedRealtime() }
        ?: System.currentTimeMillis()
}
