package com.newswatch.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class CheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Checks.runAll(applicationContext).forEach { Notifications.changed(applicationContext, it) }
        return Result.success()
    }

    companion object {
        private const val NAME = "periodic-check"
        private const val PREFS = "settings"
        private const val KEY_HOURS = "interval_hours"
        val INTERVALS = listOf(1, 3, 6, 12, 24)

        fun intervalHours(context: Context): Int =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_HOURS, 3)

        fun setIntervalHours(context: Context, hours: Int) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_HOURS, hours).apply()
            schedule(context, ExistingPeriodicWorkPolicy.UPDATE)
        }

        fun schedule(context: Context, policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.KEEP) {
            val req = PeriodicWorkRequestBuilder<CheckWorker>(intervalHours(context).toLong(), TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, policy, req)
        }
    }
}
