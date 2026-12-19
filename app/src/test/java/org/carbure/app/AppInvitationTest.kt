package org.carbure.app

import org.carbure.app.features.menu.AppInvitation
import org.junit.Assert.assertEquals
import org.junit.Test

class AppInvitationTest {

    @Test
    fun `the page of the apps is in French for an app in French`() {
        assertEquals("https://carbure.org/applications-mobiles/", AppInvitation.pageUrl("fr"))
    }

    @Test
    fun `the page of the apps is in English for the other languages`() {
        listOf("en", "de", "es", "it", "pt").forEach {
            assertEquals("https://carbure.org/en/applications-mobiles/", AppInvitation.pageUrl(it))
        }
    }

    @Test
    fun `the text is the message then the page on its own line`() {
        assertEquals(
            "Je gère mon budget avec Carbure :\nhttps://carbure.org/applications-mobiles/",
            AppInvitation.text("Je gère mon budget avec Carbure :", "fr"),
        )
    }
}
