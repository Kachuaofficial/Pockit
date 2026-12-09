package com.invatech.pockit.data.repository

/*
 * Owner-scoped recurring-expense definitions with Room/cloud snapshots and due-date helpers.
 * These are tracked subscriptions and reminders, not a mandate to debit a payment account.
 */

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.local.dao.SubscriptionDao
import com.invatech.pockit.data.local.entity.SubscriptionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.invatech.pockit.domain.BillCycle
import com.invatech.pockit.domain.BillSchedule

class SubscriptionRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val owner = auth.currentUser?.uid
    private val localDao: SubscriptionDao? = runCatching { PockitApplication.instance.database.subscriptionDao() }.getOrNull()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val syncError = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    private fun userId(): String? = owner?.takeIf { it == auth.currentUser?.uid }

    private fun subscriptionsCollection(uid: String) =
        firestore.collection("users")
            .document(uid)
            .collection("subscriptions")

    fun observeSubscriptions(): Flow<List<SubscriptionEntity>> = channelFlow {
        val uid = userId()
        if (uid == null) { send(emptyList()); close(); return@channelFlow }
        val local = launch { localDao?.observeSubscriptions()?.collect { send(it) } }
        syncFromFirebase()
        val listener = subscriptionsCollection(uid).addSnapshotListener { snapshot, failure ->
            if (failure != null) syncError.value = "Cloud sync failed: ${failure.message}"
            else if (snapshot != null && !snapshot.metadata.isFromCache) launch { syncFromFirebase() }
        }
        awaitClose { local.cancel(); listener.remove() }
    }

    fun observeActiveSubscriptions(): Flow<List<SubscriptionEntity>> {
        return observeSubscriptions().map { rows -> rows.filter { it.isActive } }
    }

    suspend fun getAllSubscriptions(): List<SubscriptionEntity> {
        return localDao?.getAllSubscriptions() ?: emptyList()
    }

    suspend fun addOrUpdateSubscription(subscription: SubscriptionEntity, expected: SubscriptionEntity? = null) {
        com.invatech.pockit.data.network.NetworkMonitor.requireOnline()
        // 1. Instant local Room persistence


        // 2. Firebase Cloud Firestore Sync
        val uid = userId() ?: error("Please sign in again.")
        run {
            val data = mapOf(
                "title" to subscription.title,
                "amountPaise" to subscription.amountPaise,
                "billingCycle" to subscription.billingCycle,
                "dueDayOfMonth" to subscription.dueDayOfMonth,
                "category" to subscription.category,
                "reminderDaysBefore" to subscription.reminderDaysBefore,
                "paymentMethod" to subscription.paymentMethod,
                "notes" to subscription.notes,
                "isActive" to subscription.isActive,
                "nextDueMillis" to subscription.nextDueMillis,
                "createdAtMillis" to subscription.createdAtMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = subscriptionsCollection(uid).document(subscription.id)
            firestore.runTransaction { tx ->
                val current = tx.get(ref)
                if (expected == null) {
                    check(!current.exists()) { "This bill was created on another device. Refresh and try again." }
                } else {
                    check(current.exists() && current.getString("title") == expected.title
                        && current.getLong("amountPaise") == expected.amountPaise
                        && current.getString("billingCycle") == expected.billingCycle
                        && current.getLong("dueDayOfMonth") == expected.dueDayOfMonth.toLong()
                        && current.getLong("nextDueMillis") == expected.nextDueMillis
                        && current.getBoolean("isActive") == expected.isActive) {
                        "This bill changed on another device. Refresh it before saving."
                    }
                }
                tx.set(ref, data, SetOptions.merge())
            }.await()
            localDao?.insertSubscription(subscription)
        }
    }

    suspend fun deleteSubscription(id: String) {
        com.invatech.pockit.data.network.NetworkMonitor.requireOnline()
        val uid = userId() ?: error("Please sign in again.")
        subscriptionsCollection(uid).document(id).delete().await()
        localDao?.deleteSubscription(id)
    }

    suspend fun toggleActive(id: String, isActive: Boolean) {
        val existing = localDao?.getSubscriptionById(id) ?: return
        val updated = existing.copy(isActive = isActive)
        addOrUpdateSubscription(updated, expected = existing)
    }

    suspend fun syncFromFirebase() {
        val uid = userId() ?: return
        try {
            val migration = PockitApplication.instance.getSharedPreferences("cloud_imports_$uid", 0)
            if (!migration.getBoolean("subscriptionsCollection_v1", false)) {
                for (row in localDao?.getAllSubscriptions().orEmpty()) {
                    val ref = subscriptionsCollection(uid).document(row.id)
                    firestore.runTransaction { tx -> if (!tx.get(ref).exists()) tx.set(ref, row) }.await()
                }
                migration.edit().putBoolean("subscriptionsCollection_v1", true).apply()
            }
            val snapshot = subscriptionsCollection(uid).get(com.google.firebase.firestore.Source.SERVER).await()
            val remoteList = snapshot.documents.mapNotNull { doc ->
                val title = doc.getString("title") ?: return@mapNotNull null
                val amountPaise = doc.getLong("amountPaise") ?: return@mapNotNull null
                val billingCycle = doc.getString("billingCycle") ?: "MONTHLY"
                val dueDayOfMonth = doc.getLong("dueDayOfMonth")?.toInt() ?: 1
                val category = doc.getString("category") ?: "Entertainment"
                val reminderDays = doc.getLong("reminderDaysBefore")?.toInt() ?: 1
                val paymentMethod = doc.getString("paymentMethod") ?: "Auto-debit / UPI"
                val notes = doc.getString("notes") ?: ""
                val isActive = doc.getBoolean("isActive") ?: true
                val nextDueMillis = doc.getLong("nextDueMillis") ?: 0L
                val createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()

                SubscriptionEntity(
                    id = doc.id,
                    title = title,
                    amountPaise = amountPaise,
                    billingCycle = billingCycle,
                    dueDayOfMonth = dueDayOfMonth,
                    category = category,
                    reminderDaysBefore = reminderDays,
                    paymentMethod = paymentMethod,
                    notes = notes,
                    isActive = isActive,
                    createdAtMillis = createdAtMillis,
                    nextDueMillis = nextDueMillis
                )
            }
            localDao?.replaceCloudSnapshot(remoteList)
            syncError.value = null
        } catch (e: Exception) { syncError.value = "Cloud sync failed: ${e.message}" }
    }

    /** Normalised monthly outflow for all active recurring commitments (see [BillSchedule.monthlyPaise]). */
    fun calculateMonthlyTotalPaise(subscriptions: List<SubscriptionEntity>): Long =
        com.invatech.pockit.domain.Money.sum(subscriptions.filter { it.isActive }.map {
            BillSchedule.monthlyPaise(it.amountPaise, BillCycle.of(it.billingCycle))
        })

    /** Next unpaid due date of [subscription] (stored anchor, else derived from its due day). */
    fun dueMillis(subscription: SubscriptionEntity): Long =
        BillSchedule.dueMillis(subscription.nextDueMillis, BillCycle.of(subscription.billingCycle), subscription.dueDayOfMonth)

    /** Days until [subscription]'s next unpaid due date; negative when overdue. */
    fun daysUntilDue(subscription: SubscriptionEntity): Int = BillSchedule.daysUntil(dueMillis(subscription))
}
