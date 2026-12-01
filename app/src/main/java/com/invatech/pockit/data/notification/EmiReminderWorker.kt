package com.invatech.pockit.data.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.invatech.pockit.PockitApplication
import com.invatech.pockit.data.repository.LoanRepository
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/** Local, best-effort EMI reminders. The worker records no payment and initiates no debit. */
class EmiReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = runCatching {
        val dao = PockitApplication.instance.database.loanDao()
        val repository = LoanRepository()
        val now = System.currentTimeMillis()
        dao.getActiveLoans().forEach { loan ->
            val due = repository.nextDueMillis(loan)
            val days = ceil((due - now) / 86_400_000.0).toInt()
            val reminderDays = loan.reminderDaysCsv.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
            if (days in reminderDays || days < 0) {
                val amount = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("en-IN")).apply { maximumFractionDigits = 0 }.format(loan.monthlyEmiPaise / 100.0)
                val body = when (days) {
                    7 -> "Your ${loan.name} EMI is due next week."
                    3 -> "Keep $amount ready for your upcoming ${loan.name} EMI."
                    1 -> "Your ${loan.name} EMI is due tomorrow."
                    0 -> "Your ${loan.name} EMI is due today."
                    else -> "Your ${loan.name} EMI payment is overdue. Record it when paid — you've got this."
                }
                NotificationHelper.showAndStoreNotification(
                    context = applicationContext,
                    title = if (loan.tenureMonths - loan.emisPaid == 1) "One payment away! 🎉" else "EMI reminder",
                    body = body,
                    type = "emi",
                    extraData = mapOf("navigate_to" to "debt"),
                    stableId = "emi_${loan.id}_${Calendar.getInstance().get(Calendar.YEAR)}_${Calendar.getInstance().get(Calendar.MONTH)}_$days".hashCode()
                )
            }
        }
        Result.success()
    }.getOrElse { Result.retry() }

    companion object {
        private const val NAME = "pockit_emi_reminders"
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<EmiReminderWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
