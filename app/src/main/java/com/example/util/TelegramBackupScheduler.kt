package com.example.util

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

object TelegramBackupScheduler {
    private const val DAILY_WORK = "apple_area_telegram_daily_backup"
    private const val NOW_WORK = "apple_area_telegram_backup_after_sync"

    fun scheduleDaily(context: Context) {
        scheduleNextMidnight(context)
    }

    fun scheduleNextMidnight(context: Context) {
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val delay = (next.timeInMillis - now.timeInMillis).coerceAtLeast(1L)
        val request = OneTimeWorkRequestBuilder<TelegramBackupWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(DAILY_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun enqueueAfterSuccessfulSync(context: Context) {
        val request = OneTimeWorkRequestBuilder<TelegramBackupWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_WORK)
        WorkManager.getInstance(context).cancelUniqueWork(NOW_WORK)
    }
}
