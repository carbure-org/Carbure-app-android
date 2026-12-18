package org.carbure.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.Color
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.theme.AppTheme
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.axisLabel
import org.carbure.app.shared.capitalizedSentence
import org.carbure.app.shared.formatApiDate
import org.carbure.app.shared.monthName
import org.carbure.app.shared.theme.namedColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import java.util.Locale

class CategoryIconsTest {

    @Test
    fun `material names come first, then SF Symbols`() {
        assertEquals(Icons.Filled.Restaurant, CategoryIcons.forSymbol("restaurant"))
        assertEquals(Icons.Filled.ShoppingCart, CategoryIcons.forSymbol("cart"))
    }

    @Test
    fun `style suffixes and variants fall back to the base symbol`() {
        assertEquals(Icons.Filled.ShoppingCart, CategoryIcons.forSymbol("cart.fill"))
        assertEquals(Icons.Filled.ShoppingCart, CategoryIcons.forSymbol("cart.circle.fill"))
        assertEquals(Icons.Filled.DirectionsCar, CategoryIcons.forSymbol("car.side.fill"))
        assertEquals(Icons.AutoMirrored.Filled.DirectionsRun, CategoryIcons.forSymbol("figure.run"))
    }

    @Test
    fun `unknown names show a star`() {
        assertEquals(Icons.Filled.Star, CategoryIcons.forSymbol("no.such.symbol"))
        assertEquals(Icons.Filled.Star, CategoryIcons.forSymbol(""))
    }
}

class NamedColorTest {

    @Test
    fun `every colour name of the server has its own colour`() {
        val names = listOf(
            "red", "blue", "green", "purple", "yellow", "brown", "cyan", "darkGray", "gray", "magenta",
            "pink", "orange", "mint", "teal", "indigo", "amber", "lime", "lightGray",
        )
        val colors = names.map(::namedColor)

        assertEquals(Color(0xFFFF0000), namedColor("red"))
        assertEquals(Color(0xFF0000FF), namedColor("blue"))
        assertEquals("each name gives its own colour", names.size, colors.toSet().size)
    }

    @Test
    fun `unknown names are gray`() {
        assertEquals(namedColor("gray"), namedColor("chartreuse"))
    }
}

class DateFormattingTest {

    private val french = Locale.FRANCE

    @Test
    fun `month names are sentence-cased in the locale`() {
        assertEquals("Octobre 2026", YearMonth.of(2026, 10).monthName(french))
        assertEquals("March 2026", YearMonth.of(2026, 3).monthName(Locale.US))
    }

    @Test
    fun `axis labels are the initial of the month and the short year`() {
        assertEquals("O 26", YearMonth.of(2026, 10).axisLabel(french))
    }

    @Test
    fun `sentences start with one capital letter`() {
        assertEquals("Hello world", "hELLO WORLD".capitalizedSentence(Locale.US))
        assertEquals("", "".capitalizedSentence())
    }

    @Test
    fun `API dates are shown in the medium style, unreadable ones as they are`() {
        assertEquals("5 mars 2026", formatApiDate("2026-03-05", french))
        assertEquals("05/03/2026?", formatApiDate("05/03/2026?", french))
    }
}

class AppPreferencesTest {

    private val storage = FakeSharedPreferences()

    @Test
    fun `defaults before anything is saved`() {
        val preferences = testPreferences(storage)

        assertEquals(ServerConfiguration.DEFAULT_BASE_URL, preferences.serverUrl.value)
        assertEquals(AppTheme.System, preferences.theme.value)
        assertFalse(preferences.biometricEnabled.value)
        assertEquals("", preferences.savedUsername)
    }

    @Test
    fun `settings are kept across launches`() {
        testPreferences(storage).apply {
            setServerUrl("https://carbure.example/api")
            setTheme(AppTheme.Dark)
            setBiometricEnabled(true)
            savedUsername = "alice"
        }

        val relaunched = testPreferences(storage)

        assertEquals("https://carbure.example/api", relaunched.serverUrl.value)
        assertEquals(AppTheme.Dark, relaunched.theme.value)
        assertTrue(relaunched.biometricEnabled.value)
        assertEquals("alice", relaunched.savedUsername)
    }

    @Test
    fun `the push token stored in clear by earlier versions is removed`() {
        storage.edit().putString("devicePushToken", "fcm-token").apply()
        val preferences: AppPreferences = testPreferences(storage)

        preferences.forgetLegacyDevicePushToken()
        preferences.forgetLegacyDevicePushToken()

        assertFalse(storage.contains("devicePushToken"))
    }
}
