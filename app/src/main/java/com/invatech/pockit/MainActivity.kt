package com.invatech.pockit

/*
 * Android entry activity. Hosts Compose and chooses onboarding, sign-in, optional app lock, or the main navigation.
 * Handles widget/notification intents, notification permission, ad consent and Play update callbacks.
 */

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.ads.AdManager
import com.invatech.pockit.data.ads.ConsentManager
import com.invatech.pockit.data.biometric.BiometricAuthManager
import com.invatech.pockit.data.notification.FcmTokenManager
import com.invatech.pockit.data.notification.NotificationHelper
import com.invatech.pockit.data.update.InAppUpdateManager
import com.invatech.pockit.ui.auth.AuthViewModel
import com.invatech.pockit.ui.auth.LoginScreen
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.common.security.AppLockScreen
import com.invatech.pockit.ui.navigation.PockitApp
import com.invatech.pockit.ui.splash.AnimatedSplashScreen
import com.invatech.pockit.ui.theme.CocoaEspresso
import com.invatech.pockit.ui.theme.PastelPeach
import com.invatech.pockit.ui.theme.PockitTheme
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private lateinit var consentManager: ConsentManager
    private lateinit var biometricAuthManager: BiometricAuthManager
    private lateinit var inAppUpdateManager: InAppUpdateManager
    private var pendingRoute by mutableStateOf<String?>(null)
    private var pendingOpenAddExpense by mutableStateOf(false)

    private val updateResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) {
            // Will handle later
        }
    }

    /**
     * Refreshes motion/consent/update state when the foreground activity resumes and records app
     * use for reminders.
     */
    override fun onResume() {
        super.onResume()
        if (::consentManager.isInitialized) consentManager.requestConsentAndInit {
            AdManager.initialize(
                this
            )
        }
        MotionSettings.refresh(this)
        com.invatech.pockit.data.notification.PockitEngagementNotificationManager.recordAppUse(this)
        if (::inAppUpdateManager.isInitialized) {
            inAppUpdateManager.onResumeCheck(this)
        }
    }

    /** Leaving the app refreshes any placed home-screen widget with the latest cached balance. */
    override fun onStop() {
        super.onStop()
        com.invatech.pockit.glance.PockitWidgetManager.updateWidget(this)
        if (!isChangingConfigurations) com.invatech.pockit.ui.coach.CoachViewModel.onAppBackgrounded()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::inAppUpdateManager.isInitialized) {
            inAppUpdateManager.onDestroy()
        }
    }

    /**
     * Receives notification/widget actions while this activity is already running. Mutable pending
     * flags let Compose consume the new route or quick-add request.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("navigate_to")?.let { route ->
            pendingRoute = route
        }
        if (intent.getStringExtra("action") == "quick_add" || intent.getBooleanExtra(
                "open_add_transaction", false
            )
        ) {
            pendingOpenAddExpense = true
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        lifecycleScope.launch {
            FcmTokenManager.syncCurrentToken()
        }
    }

    /**
     * Requests notification display permission on Android 13+ when needed, then synchronizes the
     * current messaging token. Display permission and notification-listener access are different
     * permissions.
     */
    private fun checkNotificationPermissionAndSyncToken() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                lifecycleScope.launch {
                    FcmTokenManager.syncCurrentToken()
                }
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            lifecycleScope.launch {
                FcmTokenManager.syncCurrentToken()
            }
        }
    }

    /**
     * Hands off from the system splash (Android 12+ native, compat below) to the Compose splash on
     * the same cream background: the logo shrinks and fades instead of cutting. Some API 31 launches
     * have no icon view, so anything unexpected just removes the splash.
     */
    private fun animateSystemSplashExit(provider: SplashScreenViewProvider) {
        val icon = runCatching { provider.iconView }.getOrNull()
        if (icon == null || !MotionSettings.enabled.value) {
            provider.remove()
            return
        }
        provider.view.animate().alpha(0f).setDuration(260L).start()
        icon.animate()
            .scaleX(0.55f).scaleY(0.55f).alpha(0f)
            .setDuration(220L)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            // onAnimationEnd also runs on cancel, so the splash view can never be left behind.
            .setListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) = provider.remove()
            })
            .start()
    }

    /**
     * Creates Android services and Compose content, then selects onboarding, sign-in, app lock or
     * the main graph. Notification/widget intents are held until navigation can consume them.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // The system splash ends on Compose's first frame; its logo shrinks away while Momo drops in.
        splashScreen.setOnExitAnimationListener(::animateSystemSplashExit)
        enableEdgeToEdge()

        pendingRoute = intent.getStringExtra("navigate_to")
        if (intent.getStringExtra("action") == "quick_add" || intent.getBooleanExtra(
                "open_add_transaction", false
            )
        ) {
            pendingOpenAddExpense = true
        }
        NotificationHelper.createNotificationChannel(this)
        biometricAuthManager = BiometricAuthManager(this)

        // Check for Google Play In-App Updates
        inAppUpdateManager = InAppUpdateManager(this)
        inAppUpdateManager.checkForUpdate(this, updateResultLauncher)

        // Initialize Google AdMob & UMP GDPR consent flow
        consentManager = ConsentManager(this)
        consentManager.requestConsentAndInit {
            AdManager.initialize(this)
        }

        // Widget/notification launches skip the brand beat and open as soon as auth is known.
        val launchedForAction = pendingRoute != null || pendingOpenAddExpense

        setContent(
            parent = window.decorView.createLifecycleAwareWindowRecomposer(
                MotionSettings.durationScale, lifecycle
            )
        ) {
            val onboardingPrefs = remember { getSharedPreferences("pockit_onboarding", 0) }
            var onboarded by remember {
                mutableStateOf(
                    onboardingPrefs.getBoolean(
                        "liquid_v2", false
                    )
                )
            }
            val authViewModel: AuthViewModel = viewModel()
            val uiState by authViewModel.uiState.collectAsState()

            var isAppLocked by remember {
                mutableStateOf(biometricAuthManager.isBiometricEnabled && biometricAuthManager.canAuthenticate())
            }
            var signingOut by remember { mutableStateOf(false) }
            var playLoginIntro by remember { mutableStateOf(false) }
            var lastSignedIn by remember { mutableStateOf(uiState.isSignedIn) }

            // Observe the host auth state: LoginScreen may leave composition before its own
            // success callback gets a frame after Firebase completes sign-in.
            LaunchedEffect(uiState.isSignedIn) {
                if (uiState.isSignedIn && !lastSignedIn) {
                    isAppLocked = biometricAuthManager.isBiometricEnabled && biometricAuthManager.canAuthenticate()
                    playLoginIntro = true
                }
                lastSignedIn = uiState.isSignedIn
            }

            // First remove the authenticated graph and its Firestore collectors, then revoke auth.
            LaunchedEffect(signingOut) {
                if (signingOut) {
                    withFrameNanos { }
                    authViewModel.signOut()
                    isAppLocked = false
                    signingOut = false
                }
            }

            // Sync FCM push token when user is logged in
            LaunchedEffect(uiState.isSignedIn) {
                if (uiState.isSignedIn) {
                    checkNotificationPermissionAndSyncToken()
                }
            }

            val isUpdateDownloaded by inAppUpdateManager.isUpdateDownloaded.collectAsState()

            // Saveable so rotation/theme recreation does not replay the splash.
            var showSplash by rememberSaveable { mutableStateOf(savedInstanceState == null) }

            // Dismiss the static system splash immediately so our animated splash screen takes over smoothly
            splashScreen.setKeepOnScreenCondition { false }

            PockitTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(), color = Color.Transparent
                ) {
                    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
                        Crossfade(
                            targetState = showSplash, animationSpec = tween(
                                durationMillis = com.invatech.pockit.ui.common.motion.M3Duration.Medium3,
                                easing = com.invatech.pockit.ui.common.motion.M3Easing.Emphasized
                            ), label = "splash_crossfade"
                        ) { isSplashVisible ->
                            if (isSplashVisible) {
                                AnimatedSplashScreen(
                                    isCheckingAuth = uiState.isCheckingAuth, onSplashFinished = {
                                        showSplash = false
                                    }, skipIntro = launchedForAction)
                            } else {
                                // Auth boundaries switch immediately so a signed-out account's
                                // collectors cannot survive in an outgoing Crossfade frame.
                                run {
                                    when {
                                        !onboarded -> {
                                            com.invatech.pockit.ui.finance.OnboardingScreen {
                                                onboardingPrefs.edit().putBoolean("liquid_v2", true)
                                                    .apply()
                                                onboarded = true
                                            }
                                        }

                                        signingOut -> Unit

                                        !uiState.isSignedIn -> {
                                            LoginScreen(
                                                viewModel = authViewModel, onLoginSuccess = {})
                                        }

                                        isAppLocked -> {
                                            AppLockScreen(
                                                onUnlockRequest = {
                                                    biometricAuthManager.promptBiometric(
                                                        activity = this@MainActivity, onSuccess = {
                                                            isAppLocked = false
                                                        })
                                                })
                                        }

                                        else -> {
                                            val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                                            val sessionOwner = remember(uid) {
                                                object : ViewModelStoreOwner {
                                                    override val viewModelStore = ViewModelStore()
                                                }
                                            }
                                            DisposableEffect(sessionOwner) {
                                                onDispose { sessionOwner.viewModelStore.clear() }
                                            }
                                            CompositionLocalProvider(LocalViewModelStoreOwner provides sessionOwner) {
                                                PockitApp(
                                                initialRoute = pendingRoute,
                                                openAddExpense = pendingOpenAddExpense,
                                                onRouteHandled = { pendingRoute = null },
                                                onAddExpenseHandled = {
                                                    pendingOpenAddExpense = false
                                                },
                                                playIntroAfterLogin = playLoginIntro,
                                                onLoginIntroStarted = { playLoginIntro = false },
                                                onSignOut = {
                                                    signingOut = true
                                                })
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Play Store In-App Update Ready Banner
                        if (isUpdateDownloaded && !showSplash) {
                            Surface(
                                color = com.invatech.pockit.ui.theme.PockitElevated,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 80.dp, start = 20.dp, end = 20.dp)
                                    .fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = 16.dp, vertical = 10.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Update ready. Restart to apply.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = com.invatech.pockit.ui.theme.PockitColors.text,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { inAppUpdateManager.completeUpdate() }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) {
                                        Text(
                                            text = "RESTART",
                                            fontWeight = FontWeight.Bold,
                                            color = com.invatech.pockit.ui.theme.PockitColors.brandText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
