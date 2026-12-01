package de.revlog.app.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.revlog.app.RevlogApplication
import java.util.concurrent.TimeUnit

/** The daily reminder check, for time-based intervals that change status without any new data. */
class ReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as RevlogApplication).container.reminders.check()
        return Result.success()
    }

    companion object {
        private const val NAME = "daily_reminder_check"

        /** Schedules the daily check once a day, without constraints; an existing schedule is kept. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequest.Builder(ReminderWorker::class.java, 1, TimeUnit.DAYS).build()
            WorkManager
                .getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
