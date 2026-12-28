package app.shelf.books.backup

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import app.shelf.books.MainActivity
import app.shelf.books.R
import app.shelf.books.ShelfApplication
import app.shelf.books.data.ShelfPreferences
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Tells me to save a backup when a month has passed without one. Nothing leaves the phone for it. */
class Reminder(private val context: Context, private val preferences: ShelfPreferences) {
    private val one = Mutex()
    private val notifications = context.getSystemService(NotificationManager::class.java)

    /** What I chose. Android can still keep the message from showing: see [isAllowed]. */
    val isOn: Flow<Boolean> = preferences.reminder

    fun isAllowed(): Boolean = notifications.areNotificationsEnabled() &&
        notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    /** Returns once Android has accepted the plan, so the switch never promises too much. */
    suspend fun set(on: Boolean) = one.withLock {
        withContext(Dispatchers.IO) {
            if (on) {
                plan(ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
                preferences.setReminder(true)
            } else {
                preferences.setReminder(false)
                WorkManager.getInstance(context).cancelUniqueWork(WORK).await()
                notifications.cancel(MESSAGE)
            }
        }
    }

    /** After a backup was saved: the next message is a month from now. */
    suspend fun backupSaved() = ifOn(ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE) { notifications.cancel(MESSAGE) }

    /** When the app opens. Android forgets the plan when the phone restarts, or when the app was forced to stop. */
    suspend fun keep() = ifOn(ExistingPeriodicWorkPolicy.KEEP) {}

    private suspend fun ifOn(policy: ExistingPeriodicWorkPolicy, before: () -> Unit) = one.withLock {
        withContext(Dispatchers.IO) {
            try {
                if (preferences.reminder.first()) {
                    before()
                    plan(policy)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A backup is still a good one without its reminder.
                Log.e("Shelf", "The reminder could not be planned", e)
            }
        }
    }

    private suspend fun plan(policy: ExistingPeriodicWorkPolicy) {
        val month = PeriodicWorkRequestBuilder<ReminderWorker>(DAYS, TimeUnit.DAYS).setInitialDelay(DAYS, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, policy, month).await()
    }

    suspend fun remind() {
        if (!preferences.reminder.first() || !isAllowed()) return
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = Intent(context, MainActivity::class.java).setAction(MainActivity.OPEN_SETTINGS)
        notifications.notify(
            MESSAGE,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.reminder_title))
                .setContentText(context.getString(R.string.reminder_text))
                .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        const val WORK = "backup-reminder"
        const val MESSAGE = 1
        private const val CHANNEL = "backup"
        private const val DAYS = 30L
    }
}

/** Runs once a month, also when the app is closed. */
class ReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        (applicationContext as ShelfApplication).container.reminder.remind()
        return Result.success()
    }
}
