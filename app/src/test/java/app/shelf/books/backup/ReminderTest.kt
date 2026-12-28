package app.shelf.books.backup

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ReminderTest {
    private val app = ApplicationProvider.getApplicationContext<TestApplication>()
    private val reminder = app.container.reminder
    private val notifications = app.getSystemService(NotificationManager::class.java)

    @Before
    fun start() = WorkManagerTestInitHelper.initializeTestWorkManager(app)

    private fun planned(): List<WorkInfo> =
        WorkManager.getInstance(app).getWorkInfosForUniqueWork(Reminder.WORK).get().filterNot { it.state.isFinished }

    private fun shown() = shadowOf(notifications).allNotifications

    /** Lets the month pass. */
    private fun waitAMonth() {
        val driver = WorkManagerTestInitHelper.getTestDriver(app)!!
        planned().forEach { driver.setInitialDelayMet(it.id) }
        val end = System.currentTimeMillis() + 5_000
        while (shown().isEmpty() && System.currentTimeMillis() < end) Thread.sleep(20)
    }

    @Test
    fun `it is off until I switch it on, and off again after`() = runBlocking<Unit> {
        reminder.keep()
        assertTrue(planned().isEmpty())

        reminder.set(true)
        assertTrue(reminder.isOn.first())
        val plan = planned().single()
        assertEquals(TimeUnit.DAYS.toMillis(30), plan.initialDelayMillis)
        assertEquals(TimeUnit.DAYS.toMillis(30), plan.periodicityInfo!!.repeatIntervalMillis)
        assertTrue("Not at once", shown().isEmpty())

        reminder.set(false)
        assertFalse(reminder.isOn.first())
        assertTrue(planned().isEmpty())
    }

    @Test
    fun `after a month it shows one message, which opens Settings`() = runBlocking {
        reminder.set(true)
        waitAMonth()
        val message = shown().single()
        val intent: Intent = shadowOf(message.contentIntent).savedIntent
        assertEquals(MainActivity.OPEN_SETTINGS, intent.action)
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        assertTrue(message.contentIntent.isImmutable)
        assertEquals("And again next month", 1, planned().size)
    }

    @Test
    fun `a saved backup starts the month again and takes the message away`() = runBlocking {
        reminder.set(true)
        waitAMonth()
        val before = planned().single().id
        app.container.backups.save(Uri.fromFile(File(app.cacheDir, "out.zip")))
        assertNotEquals(before, planned().single().id)
        assertTrue(shown().isEmpty())
    }

    @Test
    fun `opening the app does not start the month again`() = runBlocking {
        reminder.set(true)
        val before = planned().single().id
        reminder.keep()
        assertEquals(before, planned().single().id)
    }

    @Test
    fun `opening the app plans it again if the plan is gone`() = runBlocking {
        reminder.set(true)
        WorkManager.getInstance(app).cancelUniqueWork(Reminder.WORK).result.get()
        assertTrue(planned().isEmpty())
        reminder.keep()
        assertEquals(1, planned().size)
    }

    @Test
    fun `a backup without the reminder plans nothing`() = runBlocking {
        app.container.backups.save(Uri.fromFile(File(app.cacheDir, "out.zip")))
        assertTrue(planned().isEmpty())
    }

    @Test
    fun `no message when Android does not allow it`() = runBlocking {
        reminder.set(true)
        shadowOf(notifications).setNotificationsEnabled(false)
        assertFalse(reminder.isAllowed())
        reminder.remind()
        assertTrue(shown().isEmpty())
    }
}
