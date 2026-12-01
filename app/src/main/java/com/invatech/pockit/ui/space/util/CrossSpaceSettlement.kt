package com.invatech.pockit.ui.space.util

import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.friends.model.FriendWithBalance
import com.invatech.pockit.ui.space.model.Space

data class CrossSpaceSettlement(
    val friendId: String,
    val friendName: String,
    /** Positive means the friend owes the current user; negative means the user owes the friend. */
    val netPaise: Long,
    val sourceCount: Int
)

/**
 * Combines the direct friend ledger with simplified transfers across every shared bill-split
 * Space. It never writes settlements; it presents a consent-based final suggestion.
 */
object CrossSpaceSettlementCalculator {
    fun calculate(
        currentUserId: String,
        friends: List<FriendWithBalance>,
        spaces: List<Space>
    ): List<CrossSpaceSettlement> = friends.mapNotNull { item ->
        var net = Money.legacyPaise(item.netBalance)
        var sources = if (net != 0L) 1 else 0

        spaces.asSequence()
            .filter { space -> space.members.any { it.id == currentUserId } && space.members.any { it.id == item.friend.id } }
            .forEach { space ->
                val transfers = runCatching {
                    BalanceCalculator.settlements(BalanceCalculator.netBalances(space))
                }.getOrDefault(emptyList())
                var spaceNet = 0L
                transfers.forEach { transfer ->
                    val amount = Money.legacyPaise(transfer.amount)
                    when {
                        transfer.fromId == item.friend.id && transfer.toId == currentUserId -> spaceNet = Math.addExact(spaceNet, amount)
                        transfer.fromId == currentUserId && transfer.toId == item.friend.id -> spaceNet = Math.subtractExact(spaceNet, amount)
                    }
                }
                if (spaceNet != 0L) {
                    net = Math.addExact(net, spaceNet)
                    sources++
                }
            }

        if (sources < 2 || net == 0L) null else CrossSpaceSettlement(
            friendId = item.friend.id,
            friendName = item.friend.name,
            netPaise = net,
            sourceCount = sources
        )
    }.sortedByDescending { kotlin.math.abs(it.netPaise) }
}
