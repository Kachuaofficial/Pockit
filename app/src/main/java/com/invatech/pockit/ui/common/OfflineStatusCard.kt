package com.invatech.pockit.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.invatech.pockit.data.offline.OfflineSyncState
import com.invatech.pockit.ui.home.components.PockitMark

@Composable
fun OfflineStatusCard(online: Boolean, sync: OfflineSyncState, onSync: () -> Unit) {
    // Offline has a dedicated full-screen state. Keep this banner only for pending
    // entries after the connection comes back, so technical sync copy never leaks
    // into the offline experience.
    if (!online || sync.count == 0) return
    Surface(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp)
        .testTag("offline_status_card"), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (online) Icons.Outlined.CloudUpload else Icons.Outlined.WifiOff, null)
                Column(Modifier.weight(1f)) {
                    Text(if (online) "${sync.count} entries waiting to sync" else "You're offline",
                        style = MaterialTheme.typography.titleSmall)
                    Text(if (!online) "Saved records, expense/income drafts and planner work offline."
                        else if (sync.busy) "Saving your entries securely…"
                        else "Watch a video to save these entries to your account. Pro syncs without ads.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            if (!online && sync.count > 0) Text("${sync.count} entries saved on this phone only. Sync when you're online.",
                style = MaterialTheme.typography.bodySmall)
            if (online && sync.count > 0) TextButton(onClick = onSync, enabled = !sync.busy,
                modifier = Modifier.align(Alignment.End), colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text(if (sync.busy) "Syncing…" else "Open sync options") }
            if (sync.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun OfflineFeatureScreen(onHome: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = com.invatech.pockit.ui.theme.PockitColors.surface
        ) {
            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Outlined.WifiOff, contentDescription = null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
                Surface(shape = RoundedCornerShape(50), color = com.invatech.pockit.ui.theme.PockitColors.hero) {
                    Text("YOU'RE OFFLINE", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = com.invatech.pockit.ui.theme.PockitColors.onHero, style = MaterialTheme.typography.labelLarge)
                }
                Text("No signal, no stress.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("Your saved money is safe on this phone. We'll be back when your connection returns.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
