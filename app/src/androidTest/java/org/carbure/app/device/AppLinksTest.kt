package org.carbure.app.device

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.carbure.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The links the app handles, as the package manager of the device resolves them from the
 * manifest: only https://carbure.org/app, the address of the QR codes of the portal.
 */
@RunWith(AndroidJUnit4::class)
class AppLinksTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun handlers(url: String): List<String> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(context.packageName)
        // The flags overload of API 33 does not exist on Android 12, the minimum of the app
        @Suppress("DEPRECATION")
        return context.packageManager.queryIntentActivities(intent, 0).map { it.activityInfo.name }
    }

    @Test
    fun theLoginLinksOpenTheApp() {
        listOf(
            "https://carbure.org/app?server=https%3A%2F%2Fbudget.example.org%2Fapi%2F",
            "https://carbure.org/app/?server=https%3A%2F%2Fbudget.example.org%2Fapi%2F&user=alice",
        ).forEach { link ->
            assertEquals(link, listOf(MainActivity::class.java.name), handlers(link))
        }
    }

    @Test
    fun otherPagesAndHostsStayInTheBrowser() {
        listOf(
            "https://carbure.org/",
            "https://carbure.org/applications-mobiles/",
            "https://www.carbure.org/app/",
            "http://carbure.org/app/",
            "https://example.org/app/",
        ).forEach { link ->
            assertTrue(link, handlers(link).isEmpty())
        }
    }
}
