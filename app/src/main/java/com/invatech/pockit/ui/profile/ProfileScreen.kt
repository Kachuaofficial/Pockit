package com.invatech.pockit.ui.profile

/*
 * Account profile: identity header with key stats, then grouped settings (appearance, money tools,
 * notifications, security, backup & sync, about). Device capabilities (notification access,
 * biometrics) stay local; account choices sync through AccountPreferences.
 */

import android.app.Activity
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.ump.ConsentInformation
import com.google.android.ump.UserMessagingPlatform
import com.google.firebase.auth.FirebaseAuth
import com.invatech.pockit.data.biometric.BiometricAuthManager
import com.invatech.pockit.data.gamification.GamificationLevel
import com.invatech.pockit.data.gamification.levelForXp
import com.invatech.pockit.data.notification.*
import com.invatech.pockit.data.offline.OfflineSyncManager
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.finance.ErrorNotice
import com.invatech.pockit.ui.home.GamificationViewModel
import com.invatech.pockit.ui.notification.UpiPermissionSheet
import com.invatech.pockit.ui.theme.*
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.ui.unit.sp

@Composable
fun ProfileScreen(
    onSignOut: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    modifier: Modifier = Modifier,
    onPerks: () -> Unit = {},
    onThemes: () -> Unit = {},
    onMeetMomo: () -> Unit = {},
    onCustomizeLayout: () -> Unit = {},
    onAllTools: () -> Unit = {},
    gamificationViewModel: GamificationViewModel = viewModel()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val motion by MotionSettings.enabled.collectAsState()
    val themeMode by ThemeSettings.mode.collectAsState()
    val tracking by UpiNotificationManager.isAutoTrackingEnabledFlow.collectAsState()
    val sync by OfflineSyncManager.state.collectAsState()
    val syncError by com.invatech.pockit.data.repository.AccountPreferences.error.collectAsState()
    val rewards by gamificationViewModel.uiState.collectAsState()
    val biometric = remember { BiometricAuthManager(context) }
    var locked by remember { mutableStateOf(biometric.isBiometricEnabled) }
    var lockAvailable by remember { mutableStateOf(biometric.canAuthenticate()) }
    var access by remember { mutableStateOf(UpiNotificationManager.isNotificationAccessGranted(context)) }
    var consentRequired by remember { mutableStateOf(UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) }
    var permission by remember { mutableStateOf(false) }
    var signOut by remember { mutableStateOf(false) }
    var legal by remember { mutableStateOf(false) }
    var reminders by remember { mutableStateOf(PockitEngagementNotificationManager.isSmartRemindersEnabled(context)) }
    var frequency by remember { mutableIntStateOf(PockitEngagementNotificationManager.frequency(context)) }
    val coachStore = remember(context) {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid?.let { com.invatech.pockit.data.coach.CoachStore(context, it) }
    }
    var coachTips by remember { mutableStateOf(coachStore?.notifyMode != com.invatech.pockit.data.coach.CoachNotifyMode.OFF) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                access = UpiNotificationManager.isNotificationAccessGranted(context)
                lockAvailable = biometric.canAuthenticate()
                locked = biometric.isBiometricEnabled
                consentRequired = UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val user = FirebaseAuth.getInstance().currentUser
    var name by remember(user?.uid) { mutableStateOf(user?.displayName?.takeIf { it.isNotBlank() } ?: "Your account") }
    DisposableEffect(user?.uid) {
        val listener = user?.uid?.let { uid ->
            com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("users").document(uid)
                .addSnapshotListener { snapshot, _ -> snapshot?.getString("name")?.takeIf { it.isNotBlank() }?.let { name = it } }
        }
        onDispose { listener?.remove() }
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PockitSpacing.lg)
    ) {
        item { com.invatech.pockit.ui.common.design.PockitTabHeader(title = "Profile", eyebrow = "A space that's yours") }
        item {
            ProfileHeader(
                verified = user?.isEmailVerified == true || user?.providerData?.any { it.providerId == "google.com" } == true,
                userId = user?.uid,
                name = name,
                subtitle = user?.email?.takeIf { it.isNotBlank() } ?: if (user == null) "Signed out" else "Signed in",
                loading = rewards.loading,
                level = levelForXp(rewards.progress.xp),
                coins = rewards.progress.coins,
                streak = rewards.progress.currentStreak,
                motion = motion,
                onRewards = onPerks
            )
        }
        if (syncError != null) item { ErrorNotice(syncError) }

        item {
            ProfileSection("Appearance") {
                Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                    RowLabel(Icons.Outlined.Palette, "Theme", "Light, dark or follow your device.")
                    ThemePicker(themeMode) { ThemeSettings.setMode(context, it) }
                }
                SectionDivider()
                SettingLink(Icons.Outlined.ColorLens, "Colour themes", "Unlock and apply Store themes", onThemes)
                SectionDivider()
                SettingLink(Icons.Outlined.Dashboard, "Customize layout", "Choose your Home sections, shortcuts and tabs", onCustomizeLayout)
                SectionDivider()
                SettingToggle(Icons.Outlined.Animation, "Animations", "Turn off motion for a calmer experience and less device work.", motion) {
                    MotionSettings.setEnabled(context, it)
                }
            }
        }

        item {
            ProfileSection("Money tools") {
                SettingLink(Icons.Outlined.Apps, "All tools", "Every Pockit feature in one place", onAllTools)
                SectionDivider()
                SettingLink(Icons.Outlined.PieChart, "Budgets", "Set monthly and category limits", onNavigateToBudgets)
                SectionDivider()
                SettingLink(Icons.Outlined.WorkspacePremium, "Pockit Store", "Coins, daily spin and ad-unlocked tools", onPerks)
            }
        }

        item {
            ProfileSection("Notifications") {
                SettingToggle(Icons.Outlined.ReceiptLong, "Review UPI payments", "Detected payments wait for your approval before they enter your wallet.", tracking) {
                    if (!it) UpiNotificationManager.setAutoTrackingEnabled(context, false)
                    else if (access) UpiNotificationManager.setAutoTrackingEnabled(context, true)
                    else permission = true
                }
                if (tracking && !access) {
                    Notice("Notification access is off, so payment detection is paused.", "Allow access") {
                        UpiNotificationManager.openNotificationListenerSettings(context)
                    }
                }
                SectionDivider()
                SettingToggle(Icons.Outlined.NotificationsActive, "Useful reminders", "Quiet hours 10 pm – 8:30 am.", reminders) {
                    reminders = it; PockitEngagementNotificationManager.setSmartRemindersEnabled(context, it)
                }
                AnimatedVisibility(visible = reminders) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 72.dp, end = PockitSpacing.lg, bottom = PockitSpacing.md),
                        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                    ) {
                        listOf("Low" to 1, "Standard" to 3, "Frequent" to 6).forEach { (label, value) ->
                            FilterChip(
                                selected = frequency == value,
                                onClick = { frequency = value; PockitEngagementNotificationManager.setFrequency(context, value) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PockitColors.primary,
                                    selectedLabelColor = PockitColors.onPrimary
                                )
                            )
                        }
                    }
                }
                if (coachStore != null) {
                    SectionDivider()
                    SettingToggle(androidx.compose.material.icons.Icons.Outlined.TipsAndUpdates, "Tips from Momo", "A short money nudge from your own numbers. Daily or weekly on the Coach page.", coachTips) {
                        coachTips = it
                        coachStore.notifyMode = if (it) com.invatech.pockit.data.coach.CoachNotifyMode.DAILY else com.invatech.pockit.data.coach.CoachNotifyMode.OFF
                    }
                }
            }
        }

        if (context is FragmentActivity && (lockAvailable || locked)) item {
            ProfileSection("Security") {
                SettingToggle(Icons.Outlined.Fingerprint, "App lock", "Use your device authentication to open Pockit.", locked) { enable ->
                    if (!enable) { biometric.isBiometricEnabled = false; locked = false }
                    else biometric.promptBiometric(context, onSuccess = { biometric.isBiometricEnabled = true; locked = true },
                        onError = { _, message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() })
                }
            }
        }

        item {
            ProfileSection("Backup & sync") {
                val error = sync.error
                val (syncTitle, syncDetail) = when {
                    user == null -> "Not backed up" to "Sign in to keep your records safe in your account."
                    sync.busy -> "Syncing…" to "Uploading changes made while you were offline."
                    error != null -> "Sync paused" to error
                    sync.count > 0 -> "${sync.count} change${if (sync.count == 1) "" else "s"} waiting" to "They upload automatically when you're back online."
                    else -> "Backed up" to "Records and preferences are saved to your account."
                }
                val healthy = user != null && error == null && sync.count == 0 && !sync.busy
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
                ) {
                    Box(Modifier.weight(1f)) {
                        RowLabel(
                            if (healthy) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync, syncTitle, syncDetail,
                            container = if (healthy) PockitColors.successSoft else PockitColors.primarySoft,
                            tint = if (healthy) PockitColors.success else PockitColors.brandText
                        )
                    }
                    if (sync.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = PockitColors.brandText)
                    else if (user != null && (sync.count > 0 || error != null)) {
                        TextButton(onClick = { scope.launch { OfflineSyncManager.sync() } }, colors = pockitTextButtonColors()) { Text("Sync now") }
                    }
                }
            }
        }

        item { com.invatech.pockit.ui.common.ads.PockitNativeAdCard(placementKey = "profile.preferences.native") }

        item {
            ProfileSection("About") {
                SettingLink(Icons.Outlined.EmojiEmotions, "Meet Momo & Suzu", "Replay the hello from Momo and Suzu", onMeetMomo)
                SectionDivider()
                SettingLink(Icons.Outlined.Policy, "Privacy & terms", "How your information is handled", { legal = true })
                if (context is Activity && consentRequired) {
                    SectionDivider()
                    SettingLink(Icons.Outlined.Tune, "Ad privacy choices", "Manage your advertising consent", {
                        com.invatech.pockit.data.ads.AdManager.beginPrivacyChoices()
                        UserMessagingPlatform.showPrivacyOptionsForm(context) { error ->
                            com.invatech.pockit.data.ads.AdManager.finishPrivacyChoices(context)
                            error?.let { Toast.makeText(context, "Couldn't open privacy choices. Try again later.", Toast.LENGTH_SHORT).show() }
                        }
                    })
                }
            }
        }

        if (user != null) item {
            OutlinedButton(
                onClick = { signOut = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = PockitIconSize.touchTarget),
                shape = PockitRadius.pillShape,
                border = BorderStroke(1.dp, PockitColors.danger.copy(alpha = .4f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PockitColors.danger)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(PockitIconSize.md))
                Spacer(Modifier.width(PockitSpacing.sm))
                Text("Sign out", fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Lock, null, Modifier.size(PockitIconSize.sm), tint = PockitColors.textMuted)
                    Text("Your money story stays yours.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                }
                Text(
                    "pockit ${com.invatech.pockit.BuildConfig.VERSION_NAME}  /  A little more in your corner.",
                    style = MaterialTheme.typography.labelSmall,
                    color = PockitColors.textSubtle,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (permission) UpiPermissionSheet(onDismiss = { permission = false }, onEnable = {
        permission = false
        UpiNotificationManager.setAutoTrackingEnabled(context, true)
        UpiNotificationManager.openNotificationListenerSettings(context)
    })
    if (legal) com.invatech.pockit.ui.common.legal.LegalBottomSheet(onDismiss = { legal = false })
    if (signOut) AlertDialog(onDismissRequest = { signOut = false }, title = { Text("Sign out?") },
        text = { Text("Your records stay linked to your account. Make sure pending changes have synced before signing out.") },
        confirmButton = { TextButton(onClick = { signOut = false; onSignOut() }, colors = ButtonDefaults.textButtonColors(contentColor = PockitColors.danger)) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { signOut = false }, colors = pockitTextButtonColors()) { Text("Cancel") } })
}

/** Charcoal identity card (mockup): name, level chip, email, verified line and reward stats. */
@Composable
private fun ProfileHeader(
    verified: Boolean,
    userId: String?,
    name: String,
    subtitle: String,
    loading: Boolean,
    level: GamificationLevel,
    coins: Long,
    streak: Int,
    motion: Boolean,
    onRewards: () -> Unit
) {
    val onHero = PockitColors.onHero
    val muted = PockitColors.onHeroMuted
    com.invatech.pockit.ui.common.design.PockitHeroCard {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold, color = onHero, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Surface(shape = PockitRadius.tileShape, color = PockitColors.primary, contentColor = PockitColors.onPrimary) {
                Text(
                    if (loading) "POCKIT" else "LEVEL ${level.number}",
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold
                )
            }
        }
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (verified) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.VerifiedUser, null, Modifier.size(PockitIconSize.md), tint = PockitColors.primary)
            Text("Verified account", style = MaterialTheme.typography.bodyMedium, color = onHero)
        }
        Surface(onClick = onRewards, shape = PockitRadius.tileShape, color = onHero.copy(alpha = .08f), contentColor = onHero) {
            Crossfade(targetState = loading, animationSpec = if (motion) tween(220) else snap(), label = "profile_stats") { isLoading ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = PockitSpacing.md)) {
                    Stat("Level", if (isLoading) "—" else "${level.number}", if (isLoading) "Loading" else level.title, Modifier.weight(1f))
                    VerticalDivider(color = muted.copy(alpha = .3f))
                    Stat("Coins", if (isLoading) "—" else "$coins", "Store", Modifier.weight(1f))
                    VerticalDivider(color = muted.copy(alpha = .3f))
                    Stat("Streak", if (isLoading) "—" else "$streak", if (streak == 1) "day" else "days", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, caption: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = PockitSpacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = PockitColors.onHeroMuted)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PockitColors.onHero)
        Text(caption, style = MaterialTheme.typography.labelSmall, color = PockitColors.onHeroMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val icons = mapOf(ThemeMode.System to Icons.Outlined.BrightnessAuto, ThemeMode.Light to Icons.Outlined.LightMode, ThemeMode.Dark to Icons.Outlined.DarkMode)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                icon = { Icon(icons.getValue(mode), null, Modifier.size(SegmentedButtonDefaults.IconSize)) },
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = PockitColors.primary,
                    activeContentColor = PockitColors.onPrimary,
                    activeBorderColor = PockitColors.primary,
                    inactiveContainerColor = PockitColors.surface,
                    inactiveContentColor = PockitColors.text,
                    inactiveBorderColor = PockitColors.border
                )
            ) { Text(mode.label) }
        }
    }
}

@Composable
private fun ProfileSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
        Text(
            title.uppercase(), style = MaterialTheme.typography.labelMedium, letterSpacing = .6.sp, color = PockitColors.textMuted,
            modifier = Modifier.padding(start = PockitSpacing.xs).semantics { heading() }
        )
        Surface(
            shape = PockitRadius.cardShape, color = PockitColors.surface, contentColor = PockitColors.text,
            modifier = Modifier.fillMaxWidth()
        ) { Column(content = content) }
    }
}

@Composable
private fun SectionDivider() = HorizontalDivider(Modifier.padding(start = 72.dp), color = PockitColors.divider)

@Composable
private fun RowLabel(
    icon: ImageVector,
    title: String,
    description: String,
    container: Color = PockitColors.elevated,
    tint: Color = PockitColors.text
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.lg)) {
        Surface(shape = PockitRadius.tileShape, color = container, modifier = Modifier.size(40.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(PockitIconSize.md), tint = tint) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = PockitColors.text)
            if (description.isNotBlank()) Text(description, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
        }
    }
}

@Composable
private fun SettingToggle(icon: ImageVector, title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 64.dp).padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
    ) {
        Box(Modifier.weight(1f)) { RowLabel(icon, title, description) }
        Switch(
            checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = PockitColors.primary, checkedThumbColor = PockitColors.onPrimary,
                checkedIconColor = PockitColors.primary,
                uncheckedBorderColor = PockitColors.border, uncheckedTrackColor = PockitColors.elevated,
                uncheckedThumbColor = PockitColors.textSubtle
            )
        )
    }
}

@Composable
private fun SettingLink(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick, role = Role.Button)
            .heightIn(min = 64.dp).padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
    ) {
        Box(Modifier.weight(1f)) { RowLabel(icon, title, description) }
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(PockitIconSize.md), tint = PockitColors.textSubtle)
    }
}

@Composable
private fun Notice(message: String, action: String, onAction: () -> Unit) {
    Surface(
        shape = PockitRadius.tileShape, color = PockitColors.warningSoft, contentColor = PockitColors.text,
        modifier = Modifier.fillMaxWidth().padding(start = 72.dp, end = PockitSpacing.lg, bottom = PockitSpacing.md)
    ) {
        Row(Modifier.padding(start = PockitSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, null, Modifier.size(PockitIconSize.sm), tint = PockitColors.warning)
            Text(message, Modifier.weight(1f).padding(horizontal = PockitSpacing.sm, vertical = PockitSpacing.sm), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onAction, colors = pockitTextButtonColors()) { Text(action) }
        }
    }
}
