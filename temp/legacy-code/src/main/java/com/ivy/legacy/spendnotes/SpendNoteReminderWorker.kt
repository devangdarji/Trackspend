package com.ivy.wallet.domain.deprecated.logic.spendnotes

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.domain.AppStarter
import com.ivy.legacy.utils.format
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.wallet.android.notification.NotificationService
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.withContext

@HiltWorker
class SpendNoteReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val spendNotesRepository: SpendNotesRepository,
    private val notificationService: NotificationService,
    private val sharedPrefs: SharedPrefs,
    private val appStarter: AppStarter,
    private val timeProvider: TimeProvider,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val dispatchers: DispatchersProvider,
) : CoroutineWorker(appContext, params) {

    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result = withContext(dispatchers.io) {
        val showNotifications = sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)
        if (!showNotifications) return@withContext Result.success()

        val today = timeProvider.localDateNow()
        val tomorrow = today.plusDays(1)
        val currency = baseCurrencyAct(Unit)
        val notes = spendNotesRepository.loadAll()

        notes.filter { !it.isDone && it.notifyOneDayBefore }
            .forEach { note ->
                val due = note.dueDate()
                val shouldNotify = (due == tomorrow || due == today) &&
                    note.lastNotifiedForDueDate != note.dueDateIso
                if (shouldNotify) {
                    val whenLabel = if (due == tomorrow) "tomorrow" else "today"
                    val title = if (due == tomorrow) {
                        "Upcoming Spend Tomorrow"
                    } else {
                        "Spend Due Today"
                    }
                    val amountText = if (note.amount > 0.0) {
                        " — ${note.amount.format(currency)} $currency"
                    } else {
                        ""
                    }
                    val notification = notificationService
                        .defaultIvyNotification(
                            channel = IvyNotificationChannel.SPEND_NOTES,
                            priority = NotificationCompat.PRIORITY_HIGH
                        )
                        .setContentTitle(title)
                        .setContentText("${note.title}$amountText (due $whenLabel)")
                        .setContentIntent(
                            PendingIntent.getActivity(
                                applicationContext,
                                note.id.hashCode(),
                                appStarter.getRootIntent(),
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                    notificationService.showNotification(notification, note.id.hashCode())
                    spendNotesRepository.upsert(
                        note.copy(lastNotifiedForDueDate = note.dueDateIso)
                    )
                }
            }

        Result.success()
    }
}
