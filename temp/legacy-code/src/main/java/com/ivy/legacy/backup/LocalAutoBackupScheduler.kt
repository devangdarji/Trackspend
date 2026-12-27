package com.ivy.wallet.domain.deprecated.logic.backup

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalAutoBackupScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        private const val UNIQUE_PERIODIC_WORK = "TRACKSPEND_LOCAL_AUTO_BACKUP_WORK"
        private const val REPEAT_INTERVAL_HOURS = 24L
    }

    fun scheduleDaily() {
        val request = PeriodicWorkRequestBuilder<LocalAutoBackupWorker>(
            REPEAT_INTERVAL_HOURS,
            TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun runNow() {
        val request = OneTimeWorkRequestBuilder<LocalAutoBackupWorker>().build()
        WorkManager.getInstance(context).enqueue(request)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    }
}
