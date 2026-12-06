package com.invatech.pockit.ui.space

/*
 * Shared-space list and the create/join entry points.
 * Observes SpaceViewModel and reports navigation rather than performing balance calculations in the card layout.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.invatech.pockit.ui.common.motion.pockitSharedBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.common.ads.PockitNativeAdCard
import com.invatech.pockit.ui.common.loading.ShimmerBox
import com.invatech.pockit.ui.space.components.CreateSpaceSheet
import com.invatech.pockit.ui.space.components.JoinSpaceSheet
import com.invatech.pockit.ui.space.components.SpaceActionPill
import com.invatech.pockit.ui.space.components.SpaceCard
import com.invatech.pockit.ui.space.components.SpacesEmptyState
import com.invatech.pockit.ui.theme.Lavender
import com.invatech.pockit.ui.theme.Mint
import com.invatech.pockit.ui.theme.PockitColors

@Composable
fun SpaceScreen(
    viewModel: SpaceViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onOpenSpace: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val spaces by viewModel.spaces.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    Surface(modifier = modifier.fillMaxSize(), color = PockitColors.background) {
      Column(Modifier.fillMaxSize()) {
        if (onBack != null) com.invatech.pockit.ui.common.design.PockitAppBar(
            title = "Groups",
            subtitle = "Trips, flats and everyday splits",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (onBack == null) item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Groups",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Trips, flats and everyday splits.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                com.invatech.pockit.ui.finance.FinanceCard(color = PockitColors.primarySoft) {
                    Text("Shared plans, sorted.", style = MaterialTheme.typography.headlineMedium)
                    Text("Keep trips, rent and everyday splits in one place.", style = MaterialTheme.typography.bodyMedium)
                    Text(if (isLoading) "Loading your groups…" else "${spaces.size} ${if (spaces.size == 1) "group" else "groups"}", style = MaterialTheme.typography.labelLarge)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SpaceActionPill(
                        label = "Create group",
                        icon = Icons.Outlined.Add,
                        container = PockitColors.primarySoft,
                        onClick = { showCreate = true },
                        modifier = Modifier.weight(1f)
                    )
                    SpaceActionPill(
                        label = "Join group",
                        icon = Icons.Outlined.Link,
                        container = PockitColors.elevated,
                        onClick = { showJoin = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (spaces.isNotEmpty()) item {
                Text("Your groups", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp))
            }

            if (isLoading && spaces.isEmpty()) {
                // High quality expressive shimmer skeletons during initial load
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        repeat(2) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(30.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                            ) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Row {
                                        ShimmerBox(
                                            modifier = Modifier.padding(end = 14.dp),
                                            shape = CircleShape
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            ShimmerBox(
                                                modifier = Modifier
                                                    .width(140.dp)
                                                    .height(20.dp),
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            ShimmerBox(
                                                modifier = Modifier
                                                    .width(100.dp)
                                                    .height(14.dp),
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Row {
                                        ShimmerBox(
                                            modifier = Modifier
                                                .width(80.dp)
                                                .height(30.dp),
                                            shape = CircleShape
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        ShimmerBox(
                                            modifier = Modifier
                                                .width(110.dp)
                                                .height(30.dp),
                                            shape = CircleShape
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (spaces.isEmpty()) {
                item {
                    SpacesEmptyState()
                }
            } else {
                itemsIndexed(spaces, key = { _, space -> space.id }) { index, space ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SpaceCard(
                            space = space,
                            onClick = { onOpenSpace(space.id) },
                            modifier = Modifier
                                .animateItem()
                                .pockitSharedBounds(com.invatech.pockit.ui.common.motion.SharedKeys.spaceCard(space.id))
                        )
                        if (com.invatech.pockit.ui.common.ads.NativePlacementPolicy.afterRow(index, spaces.size)) {
                            PockitNativeAdCard(placementKey = "SpaceScreen.native.$index", modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }
        }
      }
    }

    if (showCreate) {
        CreateSpaceSheet(
            onDismiss = { showCreate = false },
            onCreate = { name, emoji, themeIndex, type ->
                viewModel.createSpace(name, emoji, themeIndex, type) { id ->
                    showCreate = false
                    onOpenSpace(id)
                    com.invatech.pockit.ui.common.mascot.SaveCelebrations.play(com.invatech.pockit.ui.common.mascot.SaveCelebrationKind.GROUP_CREATED, 0, label = "Group ready")
                }
            }
        )
    }

    if (showJoin) {
        JoinSpaceSheet(
            onDismiss = { showJoin = false },
            onJoin = viewModel::joinSpace,
            onJoined = { id ->
                showJoin = false
                onOpenSpace(id)
            }
        )
    }
}
