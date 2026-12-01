package com.invatech.pockit.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.invatech.pockit.data.gamification.GamificationProgress
import com.invatech.pockit.data.gamification.CoinRewardResult
import com.invatech.pockit.data.gamification.ReminderTone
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
        user.getIdToken(forceRefresh).await()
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
                            .orEmpty().filterIsInstance<String>().toSet()
                    )
                )
            }
        }
        functions.getHttpsCallable("ensureGamificationProfile").call()
            .addOnFailureListener { trySend(GamificationProgress()) }
        awaitClose { listener.remove() }
    }

    suspend fun completeMoneyCheckIn() {
        uid()
        callAuthenticated("completeMoneyCheckIn")
    }

    suspend fun spinCoinWheel(): CoinRewardResult {
        uid()
        val result = callAuthenticated("spinCoinWheel")
        return CoinRewardResult(
            reward = (result["reward"] as? Number)?.toInt() ?: 0,
            balance = (result["coins"] as? Number)?.toLong() ?: 0L
        )
    }

    suspend fun beginRewardedCoinSession(): String {
        uid()
        return callAuthenticated("beginRewardedCoinSession")["sessionId"] as? String
            ?: error("Reward session could not be created.")
    }

    suspend fun claimRewardedCoinSession(sessionId: String): CoinRewardResult {
        val result = callAuthenticated("claimRewardedCoinSession", mapOf("sessionId" to sessionId))
        return CoinRewardResult(
            reward = (result["reward"] as? Number)?.toInt() ?: 0,
            balance = (result["coins"] as? Number)?.toLong() ?: 0L,
            remainingToday = (result["remainingToday"] as? Number)?.toInt()
        )
    }

    suspend fun sendPaymentReminder(friendId: String, amountPaise: Long, tone: ReminderTone) {
        require(amountPaise > 0)
        callAuthenticated(
            "sendPaymentReminder",
            mapOf("friendId" to friendId, "amountPaise" to amountPaise, "templateId" to tone.name)
        )
    }
}
