package org.carbure.app

import kotlinx.serialization.json.Json
import org.carbure.app.core.data.UserAccess
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.menu.MenuDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAccessTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Test
    fun `only a viewer is read-only, a server without roles gives full access`() {
        assertTrue(UserAccess.isReadOnly("viewer"))
        assertFalse(UserAccess.isReadOnly("member"))
        assertFalse(UserAccess.isReadOnly("admin"))
        assertFalse(UserAccess.isReadOnly(null))
    }

    @Test
    fun `the role is read from the profile`() {
        val viewer = json.decodeFromString<UserProfile>("""{"id":4,"is_admin":0,"role":"viewer","theme":null}""")
        assertEquals("viewer", viewer.role)
        assertNull(json.decodeFromString<UserProfile>("""{"id":4,"is_admin":1}""").role)
    }

    @Test
    fun `the profile, a refused write and the end of the session update the access`() {
        val access = UserAccess()
        access.update("viewer")
        assertTrue(access.readOnly.value)
        access.update("member")
        assertFalse(access.readOnly.value)
        access.markReadOnly()
        assertTrue(access.readOnly.value)
        access.sessionEnded()
        assertFalse(access.readOnly.value)
    }

    @Test
    fun `only the read_only error code is a read-only refusal`() {
        assertTrue(
            UserAccess.isReadOnlyError(
                """{"error":"Forbidden - Read-only account","code":403,"error_code":"read_only"}""",
            ),
        )
        assertFalse(
            UserAccess.isReadOnlyError(
                """{"error":"Forbidden - Administrator only","code":403,"error_code":"admin_only"}""",
            ),
        )
        assertFalse(UserAccess.isReadOnlyError("""{"error":"Forbidden","code":403}"""))
        assertFalse(UserAccess.isReadOnlyError("<html>403</html>"))
        assertFalse(UserAccess.isReadOnlyError(null))
    }

    @Test
    fun `a viewer does not see the bank sync in the menu`() {
        assertFalse(MenuDestination.BankSync in MenuDestination.visible(readOnly = true))
        assertTrue(MenuDestination.Settings in MenuDestination.visible(readOnly = true))
        assertEquals(MenuDestination.entries, MenuDestination.visible(readOnly = false))
    }
}
