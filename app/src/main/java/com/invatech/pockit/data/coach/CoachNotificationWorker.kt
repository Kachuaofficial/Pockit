package com.invatech.pockit.data.coach

/*
 * Optional Smart Coach nudge: at most one tip a day (or a week) from Momo, between 9 am and 9 pm,
 * through the existing NotificationHelper (tray + in-app inbox). Fully local; the user can switch
 * it off on the Coach screen or in Profile > Notifications.
 */

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.invatech.pockit.data.notification.NotificationHelper
import com.invatech.pockit.domain.coach.CoachEngine
import java.util.Calendar
import java.util.concurrent.TimeUnit

class CoachNotificationWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = runCatching {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@runCatching Result.success()
        val store = CoachStore(applicationContext, uid)
        val mode = store.notifyMode
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val gap = when (mode) {
            CoachNotifyMode.OFF -> return@runCatching Result.success()
            CoachNotifyMode.DAILY -> 20 * HOUR_MS
            CoachNotifyMode.WEEKLY -> 6 * 24 * HOUR_MS
        }
        if (hour !in 9..20 || now.timeInMillis - store.lastNotifiedAt < gap) return@runCatching Result.success()

        val snapshot = CoachDataSource.load(applicationContext, uid, now)
        val tip = CoachEngine.visible(CoachEngine.evaluate(snapshot), store.dismissed())
            .firstOrNull { it.priority >= MIN_NOTIFY_PRIORITY && it.id != store.lastNotifiedId }
            ?: return@runCatching Result.success()

        NotificationHelper.showAndStoreNotification(
            context = applicationContext,
            title = "Momo: ${tip.title}",
            body = tip.message,
            type = "coach",
            extraData = mapOf("navigate_to" to "coach"),
            stableId = "coach_${tip.id}".hashCode()
        )
        store.record(tip, now.timeInMillis)
        store.lastNotifiedAt = now.timeInMillis
        store.lastNotifiedId = tip.id
        Result.success()
    }.getOrElse { Result.retry() }

    companion object {
        private const val NAME = "pockit_coach_nudges"
        private const val HOUR_MS = 3_600_000L
        /** Skip filler tips (weekly "steady" summaries, first-run hints) in notifications. */
        private const val MIN_NOTIFY_PRIORITY = 35

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<CoachNotificationWorker>(4, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
