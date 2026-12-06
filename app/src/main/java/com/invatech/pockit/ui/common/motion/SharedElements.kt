package com.invatech.pockit.ui.common.motion

/*
 * Route-level shared-element helpers. They read the NavHost's SharedTransitionScope and the current
 * destination's AnimatedVisibilityScope, and do nothing when either is missing or motion is off.
 */

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/** Stable shared-element keys so both ends of a transition always agree. */
object SharedKeys {
    fun spaceCard(spaceId: String) = "space_card_$spaceId"
    fun memberAvatar(spaceId: String, memberId: String) = "member_avatar_${spaceId}_$memberId"
    fun memberName(spaceId: String, memberId: String) = "member_name_${spaceId}_$memberId"
    fun friendAvatar(friendId: String) = "friend_avatar_$friendId"
}

/**
 * Morphs this container's bounds into the matching [key] on the next/previous destination.
 * Respects the in-app animation switch and the system animator scale through [MotionSettings].
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.pockitSharedBounds(key: String): Modifier {
    val enabled by MotionSettings.enabled.collectAsState()
    val shared = LocalSharedTransitionScope.current
    val visibility = LocalNavAnimatedVisibilityScope.current
    if (!enabled || shared == null || visibility == null) return this
    return with(shared) {
        this@pockitSharedBounds.sharedBounds(
            rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds
        )
    }
}

/** Shared element for content that is identical on both ends, such as an avatar. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.pockitSharedElement(key: String): Modifier {
    val enabled by MotionSettings.enabled.collectAsState()
    val shared = LocalSharedTransitionScope.current
    val visibility = LocalNavAnimatedVisibilityScope.current
    if (!enabled || shared == null || visibility == null) return this
    return with(shared) {
        this@pockitSharedElement.sharedElement(
            rememberSharedContentState(key),
            animatedVisibilityScope = visibility
        )
    }
}
