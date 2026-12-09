package com.invatech.pockit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.invatech.pockit.ui.home.model.WalletTransactionType

/** Stored on this device until connectivity returns and automatic cloud sync succeeds. */
@Entity(tableName = "pending_wallet_entries")
data class PendingWalletEntry(
    @PrimaryKey val id: String,
    val title: String,
    val amountPaise: Long,
    val type: WalletTransactionType,
    val category: String,
    val createdAtMillis: Long,
    val accountId: String? = null
) {
    fun cached() = WalletTransactionEntity(id, title, amountPaise, type, category, createdAtMillis, accountId)
    /** accountId is sent only when set, so batches from before money accounts keep their server fingerprint. */
    fun payload(): Map<String, Any> = buildMap {
        put("id", id); put("title", title); put("amountPaise", amountPaise)
        put("type", type.name); put("category", category); put("createdAtMillis", createdAtMillis)
        accountId?.let { put("accountId", it) }
    }
}
