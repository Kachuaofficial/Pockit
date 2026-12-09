package com.invatech.pockit.data.repository

/*
 * Money accounts (Cash, bank, digital wallet) that expenses and income move through.
 *
 * Invariant kept by every write here and in WalletRepository, always inside one Firestore
 * transaction: wallets/main.balancePaise is the total, wallets/main.assignedPaise is the sum of
 * tracked account balances, and the difference is "Not assigned" money. Old app versions only move
 * the total, so their entries land in Not assigned and the total is never wrong.
 */

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.network.NetworkMonitor
import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.data.wealth.WealthAccountType
import com.invatech.pockit.domain.Money
import com.invatech.pockit.domain.accounts.AccountLedger
import com.invatech.pockit.domain.accounts.AccountsSnapshot
import com.invatech.pockit.ui.home.model.WalletTransactionType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class AccountTransfer(
    val id: String,
    val fromAccountId: String?,
    val toAccountId: String?,
    val amountPaise: Long,
    val note: String,
    val createdAtMillis: Long
)

/**
 * Kinds of personal money movement tied to a shared record (group or friend). They change the
 * account and the total but are never income or spending; only [MoneyMove.spendPaise] (your own
 * share of a group bill) is recorded as a normal expense.
 */
enum class MoveKind(val label: String) {
    GROUP_PAID("Paid for group"),
    SETTLE_PAID("Paid back"),
    SETTLE_RECEIVED("Received back"),
    LENT("Gave udhaar"),
    BORROWED("Took udhaar")
}

data class MoneyMove(
    val id: String,
    val kind: MoveKind,
    val accountId: String?,
    /** Signed cash that is not spending: negative left your account (lent, paid back). */
    val cashPaise: Long,
    /** Your own share, saved as an expense entry with the same id. */
    val spendPaise: Long,
    val title: String,
    val category: String,
    val applied: Boolean,
    val createdAtMillis: Long
)

class MoneyAccountRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val wealth: WealthRepository = WealthRepository(auth, firestore),
    private val wallet: WalletRepository = WalletRepository(auth, firestore)
) {
    private val owner = auth.currentUser?.uid
    private val pendingDao = PockitApplication.instance.database.pendingWalletDao()

    private fun uid(): String = owner?.takeIf { it == auth.currentUser?.uid } ?: error("Please sign in again.")
    private fun user(uid: String) = firestore.collection("users").document(uid)
    private fun walletRef(uid: String) = user(uid).collection("wallets").document("main")
    private fun accountRef(uid: String, id: String) = user(uid).collection("accounts").document(id)
    private fun transferRef(uid: String, id: String) = user(uid).collection("transfers").document(id)

    /** Total, accounts and Not assigned, including entries still queued offline. */
    fun observeSnapshot(): Flow<AccountsSnapshot> =
        combine(wallet.observeBalance(), wealth.observeAccounts(), pendingDao.observe()) { total, accounts, pending ->
            AccountLedger.project(total, accounts, pending.map { Triple(it.accountId, it.type, it.amountPaise) })
        }

    fun observeTransfers(limit: Long = 30): Flow<List<AccountTransfer>> = callbackFlow {
        val uid = runCatching(::uid).getOrElse { close(it); return@callbackFlow }
        val listener = user(uid).collection("transfers").orderBy("createdAt", Query.Direction.DESCENDING).limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents.orEmpty().mapNotNull { it.toTransfer() })
            }
        awaitClose { listener.remove() }
    }

    private fun DocumentSnapshot.toTransfer(): AccountTransfer? {
        val amount = getLong("amountPaise") ?: return null
        return AccountTransfer(id, getString("fromAccountId"), getString("toAccountId"), amount,
            getString("note").orEmpty(), getTimestamp("createdAt")?.toDate()?.time ?: 0L)
    }

    /** Runs a money-account write with the same guards as wallet edits. */
    private suspend fun <T> guarded(block: suspend (String) -> T): T {
        val uid = uid()
        return WalletRepository.lockFor(uid).withLock {
            NetworkMonitor.requireOnline()
            check(pendingDao.all().isEmpty()) { "Sync your pending entries before changing accounts." }
            block(uid).also {
                runCatching { com.invatech.pockit.glance.PockitWidgetManager.updateWidget(PockitApplication.instance) }
            }
        }
    }

    private fun publish(uid: String, total: Long) = WalletRepository.acceptSyncedBalance(uid, total)

    /**
     * Creates a money account. Its opening balance is first taken from Not assigned money (money
     * already in the total), and only the rest raises the total, so nothing is counted twice.
     */
    suspend fun createAccount(name: String, type: WealthAccountType, openingPaise: Long, existingCount: Int): String = guarded { uid ->
        val cleanName = AccountLedger.validName(name)
        require(type.isLiquid) { "Only cash, bank and wallet accounts can be used for spending." }
        require(openingPaise in 0..Money.MAX_AMOUNT) { "Enter a valid opening balance." }
        check(existingCount < AccountLedger.MAX_SPENDING_ACCOUNTS) { "You can have up to ${AccountLedger.MAX_SPENDING_ACCOUNTS} accounts." }
        val id = UUID.randomUUID().toString()
        val ref = accountRef(uid, id)
        val audit = user(uid).collection("balanceAdjustments").document()
        val total = firestore.runTransaction { tx ->
            val main = tx.get(walletRef(uid))
            val balance = main.getLong("balancePaise") ?: 0L
            val assigned = main.getLong("assignedPaise") ?: 0L
            val split = AccountLedger.openingSplit(openingPaise, Math.subtractExact(balance, assigned))
            val newTotal = AccountLedger.requireInRange(Math.addExact(balance, split.newMoneyPaise))
            tx.set(walletRef(uid), mapOf("balancePaise" to newTotal, "assignedPaise" to Math.addExact(assigned, openingPaise),
                "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            tx.set(ref, mapOf(
                "name" to cleanName, "type" to type.name, "balancePaise" to openingPaise, "reservedPaise" to 0L,
                "tracked" to true, "archived" to false, "sortOrder" to existingCount,
                "openingBalancePaise" to openingPaise, "createdAt" to FieldValue.serverTimestamp(),
                "updatedAtMillis" to System.currentTimeMillis()))
            tx.set(audit, mapOf("reason" to "OPENING", "accountId" to id, "previousPaise" to balance, "balancePaise" to newTotal,
                "accountPaise" to openingPaise, "createdAt" to FieldValue.serverTimestamp()))
            newTotal
        }.await()
        publish(uid, total)
        id
    }

    /** Starts using an existing Net worth account (Cash/Bank/Wallet) for spending, same funding rule. */
    suspend fun startTracking(accountId: String, existingCount: Int) = guarded { uid ->
        check(existingCount < AccountLedger.MAX_SPENDING_ACCOUNTS) { "You can have up to ${AccountLedger.MAX_SPENDING_ACCOUNTS} accounts." }
        val ref = accountRef(uid, accountId)
        val audit = user(uid).collection("balanceAdjustments").document()
        val total = firestore.runTransaction { tx ->
            val main = tx.get(walletRef(uid))
            val account = tx.get(ref)
            check(account.exists()) { "This account no longer exists." }
            val type = runCatching { WealthAccountType.valueOf(account.getString("type").orEmpty()) }.getOrNull()
            check(type?.isLiquid == true) { "Only cash, bank and wallet accounts can be used for spending." }
            val balance = main.getLong("balancePaise") ?: 0L
            if (account.getBoolean("tracked") == true) return@runTransaction balance
            val assigned = main.getLong("assignedPaise") ?: 0L
            val opening = (account.getLong("balancePaise") ?: 0L).coerceAtLeast(0L)
            val split = AccountLedger.openingSplit(opening, Math.subtractExact(balance, assigned))
            val newTotal = AccountLedger.requireInRange(Math.addExact(balance, split.newMoneyPaise))
            tx.set(walletRef(uid), mapOf("balancePaise" to newTotal, "assignedPaise" to Math.addExact(assigned, opening),
                "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            tx.update(ref, mapOf("tracked" to true, "archived" to false, "sortOrder" to existingCount,
                "openingBalancePaise" to opening, "updatedAtMillis" to System.currentTimeMillis()))
            tx.set(audit, mapOf("reason" to "OPENING", "accountId" to accountId, "previousPaise" to balance, "balancePaise" to newTotal,
                "accountPaise" to opening, "createdAt" to FieldValue.serverTimestamp()))
            newTotal
        }.await()
        publish(uid, total)
    }

    /** Audited correction of one account. The total moves by the same difference. */
    suspend fun setBalance(accountId: String, value: Long, expected: Long) = guarded { uid ->
        AccountLedger.requireInRange(value, "Enter a valid balance.")
        val ref = accountRef(uid, accountId)
        val audit = user(uid).collection("balanceAdjustments").document()
        val total = firestore.runTransaction { tx ->
            val main = tx.get(walletRef(uid))
            val account = tx.get(ref)
            check(account.exists() && account.getBoolean("tracked") == true) { "This account no longer exists." }
            val previous = account.getLong("balancePaise") ?: 0L
            check(previous == expected) { "This balance changed on another device. Refresh and try again." }
            val delta = Math.subtractExact(value, previous)
            val balance = main.getLong("balancePaise") ?: 0L
            val newTotal = AccountLedger.requireInRange(Math.addExact(balance, delta))
            tx.set(walletRef(uid), mapOf("balancePaise" to newTotal,
                "assignedPaise" to Math.addExact(main.getLong("assignedPaise") ?: 0L, delta),
                "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            tx.update(ref, mapOf("balancePaise" to value, "updatedAtMillis" to System.currentTimeMillis()))
            tx.set(audit, mapOf("reason" to "CORRECTION", "accountId" to accountId, "previousPaise" to balance, "balancePaise" to newTotal,
                "accountPreviousPaise" to previous, "accountPaise" to value, "createdAt" to FieldValue.serverTimestamp()))
            newTotal
        }.await()
        publish(uid, total)
    }

    suspend fun rename(accountId: String, name: String) = guarded { uid ->
        accountRef(uid, accountId).update(mapOf("name" to AccountLedger.validName(name), "updatedAtMillis" to System.currentTimeMillis())).await()
    }

    /** Hides an account. Its remaining balance goes back to Not assigned; the total does not change. */
    suspend fun archive(accountId: String) = guarded { uid ->
        val ref = accountRef(uid, accountId)
        firestore.runTransaction { tx ->
            val main = tx.get(walletRef(uid))
            val account = tx.get(ref)
            if (!account.exists() || account.getBoolean("archived") == true) return@runTransaction Unit
            val remaining = if (account.getBoolean("tracked") == true) account.getLong("balancePaise") ?: 0L else 0L
            if (remaining != 0L) tx.set(walletRef(uid), mapOf(
                "assignedPaise" to Math.subtractExact(main.getLong("assignedPaise") ?: 0L, remaining),
                "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            tx.update(ref, mapOf("archived" to true, "balancePaise" to 0L, "reservedPaise" to 0L, "updatedAtMillis" to System.currentTimeMillis()))
            Unit
        }.await()
    }

    /** Saves the order shown in the breakup and pickers. */
    suspend fun reorder(orderedIds: List<String>) = guarded { uid ->
        val batch = firestore.batch()
        orderedIds.forEachIndexed { index, id -> batch.update(accountRef(uid, id), "sortOrder", index) }
        batch.commit().await()
    }

    /**
     * Moves money between accounts. A null side means Not assigned (for example, assigning money
     * that was never placed in an account). The total never changes.
     */
    suspend fun transfer(fromAccountId: String?, toAccountId: String?, amountPaise: Long, note: String, requestId: String) = guarded { uid ->
        require(amountPaise in 1..Money.MAX_AMOUNT) { "Amount must be greater than zero." }
        require(fromAccountId != toAccountId) { "Pick two different accounts." }
        require(note.length <= 120) { "Keep the note short." }
        val ref = transferRef(uid, requestId)
        val fromRef = fromAccountId?.let { accountRef(uid, it) }
        val toRef = toAccountId?.let { accountRef(uid, it) }
        firestore.runTransaction { tx ->
            val main = tx.get(walletRef(uid))
            val existing = tx.get(ref)
            val from = fromRef?.let { tx.get(it) }
            val to = toRef?.let { tx.get(it) }
            if (existing.exists()) return@runTransaction Unit // Retry of a saved transfer.
            if (from != null) check(WalletRepository.accountEffect(from, allowArchived = false)) { "The account you are moving from is no longer available." }
            if (to != null) check(WalletRepository.accountEffect(to, allowArchived = false)) { "The account you are moving to is no longer available." }
            var assignedDelta = 0L
            if (from != null) { tx.update(fromRef!!, mapOf("balancePaise" to AccountLedger.requireInRange(Math.subtractExact(from.getLong("balancePaise") ?: 0L, amountPaise)), "updatedAtMillis" to System.currentTimeMillis())); assignedDelta -= amountPaise }
            if (to != null) { tx.update(toRef!!, mapOf("balancePaise" to AccountLedger.requireInRange(Math.addExact(to.getLong("balancePaise") ?: 0L, amountPaise)), "updatedAtMillis" to System.currentTimeMillis())); assignedDelta += amountPaise }
            if (assignedDelta != 0L) tx.set(walletRef(uid), mapOf(
                "assignedPaise" to Math.addExact(main.getLong("assignedPaise") ?: 0L, assignedDelta),
                "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            tx.set(ref, buildMap<String, Any> {
                fromAccountId?.let { put("fromAccountId", it) }
                toAccountId?.let { put("toAccountId", it) }
                put("amountPaise", amountPaise); put("note", note.trim())
                put("createdAt", FieldValue.serverTimestamp())
            })
            Unit
        }.await()
    }

    /** Deletes a transfer and moves the money back. Archived or deleted sides fall back to Not assigned. */
    suspend fun deleteTransfer(transferId: String) = guarded { uid ->
        val ref = transferRef(uid, transferId)
        firestore.runTransaction { tx ->
            val transfer = tx.get(ref)
            if (!transfer.exists()) return@runTransaction Unit
            val amount = transfer.getLong("amountPaise") ?: 0L
            val fromRef = transfer.getString("fromAccountId")?.let { accountRef(uid, it) }
            val toRef = transfer.getString("toAccountId")?.let { accountRef(uid, it) }
            val main = tx.get(walletRef(uid))
            val from = fromRef?.let { tx.get(it) }
            val to = toRef?.let { tx.get(it) }
            var assignedDelta = 0L
            if (from != null && WalletRepository.accountEffect(from, allowArchived = false)) {
                tx.update(fromRef!!, mapOf("balancePaise" to AccountLedger.requireInRange(Math.addExact(from.getLong("balancePaise") ?: 0L, amount)), "updatedAtMillis" to System.currentTimeMillis())); assignedDelta += amount
            }
            if (to != null && WalletRepository.accountEffect(to, allowArchived = false)) {
                tx.update(toRef!!, mapOf("balancePaise" to AccountLedger.requireInRange(Math.subtractExact(to.getLong("balancePaise") ?: 0L, amount)), "updatedAtMillis" to System.currentTimeMillis())); assignedDelta -= amount
            }
            if (assignedDelta != 0L) tx.set(walletRef(uid), mapOf(
                "assignedPaise" to Math.addExact(main.getLong("assignedPaise") ?: 0L, assignedDelta),
                "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            tx.delete(ref)
            Unit
        }.await()
    }

    private fun moveRef(uid: String, id: String) = user(uid).collection("moneyMoves").document(id)

    private fun DocumentSnapshot.toMove(): MoneyMove? {
        val kind = runCatching { MoveKind.valueOf(getString("kind").orEmpty()) }.getOrNull() ?: return null
        return MoneyMove(id, kind, getString("accountId"), getLong("cashPaise") ?: 0L, getLong("spendPaise") ?: 0L,
            getString("title").orEmpty(), getString("category") ?: "Groups", getBoolean("applied") == true,
            getTimestamp("createdAt")?.toDate()?.time ?: 0L)
    }

    fun observeMoves(limit: Long = 30): Flow<List<MoneyMove>> = callbackFlow {
        val uid = runCatching(::uid).getOrElse { close(it); return@callbackFlow }
        val listener = user(uid).collection("moneyMoves").orderBy("createdAt", Query.Direction.DESCENDING).limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents.orEmpty().mapNotNull { it.toMove() })
            }
        awaitClose { listener.remove() }
    }

    /** Settlements you sent that wait for the other side's confirmation before touching your account. */
    fun observePendingMoveIds(): Flow<Set<String>> = callbackFlow {
        val uid = runCatching(::uid).getOrElse { close(it); return@callbackFlow }
        val listener = user(uid).collection("moneyMoves").whereEqualTo("applied", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents.orEmpty().map { it.id }.toSet())
            }
        awaitClose { listener.remove() }
    }

    /**
     * Records the personal side of a shared record, idempotently by [link] (for example
     * "space_<expenseId>"). With [applyNow] false it only stores the intent (a settle-up you sent),
     * applied later by [applyMove] once the other person confirms.
     */
    suspend fun recordMove(
        link: String, kind: MoveKind, accountId: String?, cashPaise: Long, spendPaise: Long,
        title: String, category: String = "Groups", applyNow: Boolean = true
    ) = guarded { uid ->
        require(spendPaise in 0..Money.MAX_AMOUNT && cashPaise in -Money.MAX_AMOUNT..Money.MAX_AMOUNT)
        require(cashPaise != 0L || spendPaise != 0L) { "Nothing to record." }
        val ref = moveRef(uid, link)
        firestore.runTransaction { tx ->
            val existing = tx.get(ref)
            if (existing.exists()) {
                // A confirmation can turn a stored intent into a real movement.
                @Suppress("UNCHECKED_CAST")
                if (applyNow && existing.getBoolean("applied") != true) applyInTransaction(tx, uid, ref, HashMap(existing.data as Map<String, Any>))
                return@runTransaction Unit
            }
            val data = hashMapOf<String, Any>("kind" to kind.name, "cashPaise" to cashPaise, "spendPaise" to spendPaise,
                "title" to title.trim().take(120), "category" to category, "applied" to false, "createdAt" to FieldValue.serverTimestamp())
            accountId?.let { data["accountId"] = it }
            if (applyNow) applyInTransaction(tx, uid, ref, data) else tx.set(ref, data)
            Unit
        }.await()
        if (applyNow && spendPaise > 0) runCatching { BudgetRepository().checkBudgetAlert(PockitApplication.instance, category, spendPaise) }
        refreshTotal(uid)
    }

    /** Applies a stored intent (idempotent). */
    suspend fun applyMove(link: String) = guarded { uid ->
        val ref = moveRef(uid, link)
        firestore.runTransaction { tx ->
            val move = tx.get(ref)
            if (!move.exists() || move.getBoolean("applied") == true) return@runTransaction Unit
            @Suppress("UNCHECKED_CAST")
            applyInTransaction(tx, uid, ref, HashMap(move.data as Map<String, Any>))
            Unit
        }.await()
        refreshTotal(uid)
    }

    /**
     * Writes the move (and its expense entry for [spendPaise]) and moves the total and account.
     * Reads happen first, as Firestore transactions require.
     */
    private fun applyInTransaction(tx: com.google.firebase.firestore.Transaction, uid: String,
                                   ref: com.google.firebase.firestore.DocumentReference, data: HashMap<String, Any>) {
        val cash = data["cashPaise"] as Long
        val spend = data["spendPaise"] as Long
        val accountId = data["accountId"] as String?
        val main = tx.get(walletRef(uid))
        val account = accountId?.let { tx.get(accountRef(uid, it)) }
        val useAccount = WalletRepository.accountEffect(account, allowArchived = false)
        val delta = Math.subtractExact(cash, spend)
        tx.set(walletRef(uid), buildMap<String, Any> {
            put("balancePaise", AccountLedger.requireInRange(Math.addExact(main.getLong("balancePaise") ?: 0L, delta)))
            put("updatedAt", FieldValue.serverTimestamp())
            if (useAccount) put("assignedPaise", Math.addExact(main.getLong("assignedPaise") ?: 0L, delta))
        }, SetOptions.merge())
        if (useAccount) tx.update(accountRef(uid, accountId!!), mapOf(
            "balancePaise" to AccountLedger.requireInRange(Math.addExact(account!!.getLong("balancePaise") ?: 0L, delta)),
            "updatedAtMillis" to System.currentTimeMillis()))
        if (spend > 0) tx.set(user(uid).collection("transactions").document(ref.id), buildMap<String, Any> {
            put("title", data["title"] as String); put("amountPaise", spend); put("type", WalletTransactionType.EXPENSE.name)
            put("category", data["category"] as String); put("createdAt", FieldValue.serverTimestamp()); put("recordedAt", FieldValue.serverTimestamp())
            put("source", "SHARED"); if (useAccount) put("accountId", accountId!!)
        })
        data["applied"] = true
        data["accountApplied"] = useAccount
        if (!useAccount) data.remove("accountId")
        tx.set(ref, data)
    }

    /**
     * Undoes the personal side of a deleted shared record and returns it so Undo can record it
     * again. If its expense entry was already deleted from Home, only the cash part is reversed.
     */
    suspend fun reverseMove(link: String): MoneyMove? = guarded { uid ->
        val ref = moveRef(uid, link)
        val spendRef = user(uid).collection("transactions").document(link)
        val result = firestore.runTransaction { tx ->
            val moveDoc = tx.get(ref)
            if (!moveDoc.exists()) return@runTransaction null
            val move = moveDoc.toMove()
            if (moveDoc.getBoolean("applied") != true) { tx.delete(ref); return@runTransaction move }
            val main = tx.get(walletRef(uid))
            val spendDoc = tx.get(spendRef)
            val cashAccountId = moveDoc.getString("accountId")?.takeIf { moveDoc.getBoolean("accountApplied") == true }
            // The expense entry may have been moved to another account on Home; reverse it where it is now.
            val spendStillHere = spendDoc.exists()
            val spendPaise = if (spendStillHere) spendDoc.getLong("amountPaise") ?: 0L else 0L
            val spendAccountId = if (spendStillHere) spendDoc.getString("accountId") else null
            val accountDeltas = LinkedHashMap<String, Long>()
            cashAccountId?.let { accountDeltas[it] = Math.negateExact(moveDoc.getLong("cashPaise") ?: 0L) }
            spendAccountId?.let { accountDeltas[it] = Math.addExact(accountDeltas[it] ?: 0L, spendPaise) }
            val accounts = accountDeltas.keys.associateWith { tx.get(accountRef(uid, it)) }
            val total = Math.addExact(Math.negateExact(moveDoc.getLong("cashPaise") ?: 0L), spendPaise)
            var assignedDelta = 0L
            accountDeltas.forEach { (id, change) ->
                val snap = accounts.getValue(id)
                if (change != 0L && WalletRepository.accountEffect(snap, allowArchived = true)) {
                    tx.update(accountRef(uid, id), mapOf(
                        "balancePaise" to AccountLedger.requireInRange(Math.addExact(snap.getLong("balancePaise") ?: 0L, change)),
                        "updatedAtMillis" to System.currentTimeMillis()))
                    assignedDelta = Math.addExact(assignedDelta, change)
                }
            }
            tx.set(walletRef(uid), buildMap<String, Any> {
                put("balancePaise", AccountLedger.requireInRange(Math.addExact(main.getLong("balancePaise") ?: 0L, total)))
                put("updatedAt", FieldValue.serverTimestamp())
                if (assignedDelta != 0L) put("assignedPaise", Math.addExact(main.getLong("assignedPaise") ?: 0L, assignedDelta))
            }, SetOptions.merge())
            if (spendStillHere) tx.delete(spendRef)
            tx.delete(ref)
            move
        }.await()
        refreshTotal(uid)
        result
    }

    private suspend fun refreshTotal(uid: String) {
        runCatching { walletRef(uid).get().await().getLong("balancePaise")?.let { publish(uid, it) } }
    }

    companion object {
        private const val PREFS = "money_accounts"

        /** Last account used for this entry type on this device, per signed-in user. */
        fun lastUsed(type: WalletTransactionType): String? {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
            return PockitApplication.instance.getSharedPreferences(PREFS, 0).getString("$uid:${type.name}", null)
        }

        fun rememberUsed(type: WalletTransactionType, accountId: String?) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
            PockitApplication.instance.getSharedPreferences(PREFS, 0).edit().apply {
                if (accountId == null) remove("$uid:${type.name}") else putString("$uid:${type.name}", accountId)
            }.apply()
        }
    }
}
