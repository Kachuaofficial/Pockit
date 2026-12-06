package com.invatech.pockit.ui.navigation

/*
 * Double-back-to-exit for the app's root (Home). The callback is registered before the NavHost,
 * so any screen-level BackHandler, the NavHost's own pop and dialog/sheet windows win first; it
 * only runs when nothing else would consume Back. The second press within the window hands Back
 * to the platform, so the default exit (move-to-back on Android 12+) and its animation are kept.
 */

import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

const val EXIT_CONFIRM_WINDOW_MS = 2_000L
const val EXIT_CONFIRM_MESSAGE = "Press back again to exit"

/** Pure decision for unit tests: exit only when a previous press is still inside the window. */
fun shouldExitOnBack(lastPressAt: Long?, now: Long, windowMs: Long = EXIT_CONFIRM_WINDOW_MS): Boolean =
    lastPressAt != null && now - lastPressAt in 0..windowMs

@Composable
fun DoubleBackToExit(enabled: Boolean, snackbarHostState: SnackbarHostState) {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher ?: return
    val scope = rememberCoroutineScope()
    val currentEnabled = rememberUpdatedState(enabled)
    val callback = remember {
        object : OnBackPressedCallback(false) {
            var lastPressAt: Long? = null
            override fun handleOnBackPressed() {
                val now = SystemClock.elapsedRealtime()
                if (shouldExitOnBack(lastPressAt, now)) {
                    lastPressAt = null
                    snackbarHostState.currentSnackbarData?.dismiss()
                    isEnabled = false
                    dispatcher.onBackPressed()
                    isEnabled = currentEnabled.value
                } else {
                    lastPressAt = now
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        withTimeoutOrNull(EXIT_CONFIRM_WINDOW_MS) {
                            snackbarHostState.showSnackbar(EXIT_CONFIRM_MESSAGE, duration = SnackbarDuration.Indefinite)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(enabled) {
        callback.isEnabled = enabled
        if (!enabled) {
            // Leaving Home resets the window and clears the hint.
            callback.lastPressAt = null
            if (snackbarHostState.currentSnackbarData?.visuals?.message == EXIT_CONFIRM_MESSAGE) {
                snackbarHostState.currentSnackbarData?.dismiss()
            }
        }
    }
    DisposableEffect(dispatcher, callback) {
        dispatcher.addCallback(callback)
        onDispose { callback.remove() }
    }
}
