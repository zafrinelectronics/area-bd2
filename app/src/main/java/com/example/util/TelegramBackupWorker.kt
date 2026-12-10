package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.io.File

class TelegramBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (!TelegramBackupManager.isConfigured(applicationContext)) return Result.failure()
        val isDailyRun = inputData.getBoolean(TelegramBackupScheduler.INPUT_IS_DAILY, false)
        val snapshot = File(applicationContext.filesDir, "apple_area_shop_auto_backup.json")
        if (!snapshot.exists()) return Result.retry()
        val json = runCatching { snapshot.readText(Charsets.UTF_8) }.getOrElse { return Result.retry() }
        val result = TelegramBackupManager.sendEncryptedBackup(applicationContext, json)
        return if (result.isSuccess) {
            if (isDailyRun) TelegramBackupScheduler.scheduleFollowingMidnight(applicationContext)
            Result.success()
        } else {
            Result.retry()
        }
    }
}
