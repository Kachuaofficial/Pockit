package com.invatech.pockit.ui.space.model

/*
 * Shared-space domain/UI models, membership helpers and join results.
 * Historic amount and share fields are in rupees; BalanceCalculator converts them before monetary arithmetic.
 */

import androidx.compose.ui.graphics.Color
import com.google.firebase.auth.FirebaseAuth

/**
 * Returns the currently signed-in user's Firebase UID, or fallback for demo/offline.
 */
val CurrentUserId: String
    get() = FirebaseAuth.getInstance().currentUser?.uid ?: "me"

/** Space accent tints, resolved from the active palette. */
val SpaceAccents: List<Color>
    @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable
    get() = com.invatech.pockit.ui.theme.LocalPockitPalette.current.let { listOf(it.tintFresh, it.primarySoft, it.tintWarm, it.tintCool) }
val SpaceEmojis = listOf("🏠", "✈️", "🍕", "🎉", "🏖️", "🛒", "🎬", "💼")
val OwedColor: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = com.invatech.pockit.ui.theme.OwedColor

data class Member(
    val id: String,
    val name: String
) {
    val isYou: Boolean get() = id == CurrentUserId
    val displayName: String get() = if (isYou) "You" else name
    val sentenceName: String get() = if (isYou) "you" else name
}

data class SpaceExpense(
    val id: String,
    val title: String,
    val amount: Double,
    val paidById: String,
    /** memberId -> amount that member owes for this expense. */
    val shares: Map<String, Double>,
    val dateLabel: String,
    val isSettlement: Boolean = false,
    val isConfirmed: Boolean = true
)

enum class SpaceType {
    BILL_SPLIT,
    HOUSEHOLD
}

data class Space(
    val id: String,
    val name: String,
    val emoji: String,
    val themeIndex: Int,
    val inviteCode: String,
    val members: List<Member>,
    /** Newest first. */
    val expenses: List<SpaceExpense> = emptyList(),
    val createdBy: String = "",
    val type: SpaceType = SpaceType.BILL_SPLIT
) {
    val accent: Color
        @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable
        get() = SpaceAccents.let { it[themeIndex.mod(it.size)] }
    val totalSpent: Double get() = expenses.filter { !it.isSettlement && it.isConfirmed }.sumOf { it.amount }
    val isHousehold: Boolean get() = type == SpaceType.HOUSEHOLD
    val isCreator: Boolean
        get() = (createdBy.isNotEmpty() && createdBy == CurrentUserId) ||
                (createdBy.isEmpty() && members.firstOrNull()?.isYou == true)
}

enum class SplitMode { Equal, Custom }

sealed interface JoinResult {
    data class Success(val spaceId: String) : JoinResult
    object NotFound : JoinResult
    object AlreadyMember : JoinResult
}
