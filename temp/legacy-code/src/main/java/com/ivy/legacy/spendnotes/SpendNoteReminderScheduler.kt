package com.ivy.wallet.domain.deprecated.logic.spendnotes

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpendNoteReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        private const val PERIODIC_WORK_NAME = "TRACKSPEND_SPEND_NOTE_PERIODIC"
        private const val CHECK_INTERVAL_HOURS = 6L
        private const val REMINDER_HOUR = 9
    }

    fun schedulePeriodicCheck() {
        val periodic = PeriodicWorkRequestBuilder<SpendNoteReminderWorker>(
            CHECK_INTERVAL_HOURS,
            TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )
    }

    fun scheduleForNote(note: SpendNote) {
        schedulePeriodicCheck()
        if (note.isDone || !note.notifyOneDayBefore) return

        val now = LocalDateTime.now()
        val remindAt = note.dueDate().minusDays(1).atTime(REMINDER_HOUR, 0)
        val delayMillis = Duration.between(now, remindAt).toMillis().coerceAtLeast(0L)

        val request = OneTimeWorkRequestBuilder<SpendNoteReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "spend_note_${note.id}",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelForNote(noteId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("spend_note_$noteId")
    }
}
