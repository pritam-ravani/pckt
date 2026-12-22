package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.KoshApp

class SmsSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? KoshApp ?: return Result.failure()
        if (!SmsInboxScanner.hasReadSmsPermission(applicationContext)) {
            return Result.success()
        }
        val daysBack = inputData.getInt(KEY_DAYS_BACK, 90)
        val result = SmsInboxScanner.scanAndImport(
            context = applicationContext,
            repository = app.repository,
            daysBack = daysBack
        )
        if (result != null) {
            app.preferences.setLastSmsSyncTimestamp(System.currentTimeMillis())
        }
        return Result.success()
    }

    companion object {
        const val KEY_DAYS_BACK = "days_back"
        const val UNIQUE_WORK_NAME = "kosh_sms_sync"
    }
}
