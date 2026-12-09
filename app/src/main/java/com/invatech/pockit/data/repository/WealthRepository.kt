package com.invatech.pockit.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.invatech.pockit.data.network.NetworkMonitor
import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.data.wealth.WealthAccountType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class WealthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private fun uid(): String = auth.currentUser?.uid ?: error("Please sign in again.")
    private fun collection() = db.collection("users").document(uid()).collection("accounts")

    fun observeAccounts(): Flow<List<WealthAccount>> = callbackFlow {
        val owner = runCatching(::uid).getOrElse { close(it); return@callbackFlow }
        val listener = db.collection("users").document(owner).collection("accounts")
            .addSnapshotListener { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                val rows = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val type = runCatching { WealthAccountType.valueOf(doc.getString("type").orEmpty()) }.getOrNull() ?: return@mapNotNull null
                    WealthAccount(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        type = type,
                        balancePaise = doc.getLong("balancePaise") ?: 0L,
                        reservedPaise = doc.getLong("reservedPaise") ?: 0L,
                        updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L,
                        tracked = doc.getBoolean("tracked") == true,
                        archived = doc.getBoolean("archived") == true,
                        sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt()
                    )
                }.sortedWith(compareBy<WealthAccount> { !it.type.isAsset }.thenBy { it.name })
                trySend(rows)
            }
        awaitClose { listener.remove() }
    }

    /** Saves a Net worth account. Money accounts (tracked) change only through MoneyAccountRepository. */
    suspend fun save(account: WealthAccount) {
        NetworkMonitor.requireOnline()
        require(!account.tracked) { "Use Your money to change a spending account." }
        require(account.name.isNotBlank() && account.balancePaise >= 0 && account.reservedPaise in 0..account.balancePaise)
        val id = account.id.ifBlank { UUID.randomUUID().toString() }
        collection().document(id).set(
            mapOf(
                "name" to account.name.trim(),
                "type" to account.type.name,
                "balancePaise" to account.balancePaise,
                "reservedPaise" to if (account.type.isLiquid) account.reservedPaise else 0L,
                "updatedAtMillis" to System.currentTimeMillis()
            )
        ).await()
    }

    /** Deletes a Net worth account. Tracked money accounts are archived instead (see MoneyAccountRepository). */
    suspend fun delete(id: String) {
        NetworkMonitor.requireOnline()
        check(collection().document(id).get().await().getBoolean("tracked") != true) { "Archive spending accounts from Your money instead." }
        collection().document(id).delete().await()
    }
}
