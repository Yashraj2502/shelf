package app.shelf.books

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivacyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the app asks for nothing that the README does not name`() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val foreign = info.requestedPermissions.orEmpty().filterNot { it.startsWith(context.packageName) }
        val named = setOf("INTERNET", "CAMERA", "POST_NOTIFICATIONS").map { "android.permission.$it" }
        assertEquals(named.toSet(), foreign.toSet() - "android.permission.REORDER_TASKS")
    }

    @Test
    fun `automatic cloud backup is off`() {
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}
