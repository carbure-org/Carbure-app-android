package org.carbure.app

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.features.login.ServerCheck
import org.carbure.app.features.login.checkServer
import org.carbure.app.shared.CarbureWebsite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import javax.net.ssl.SSLHandshakeException

class ServerCheckTest {

    private val auth = FakeAuthService()

    private suspend fun check(answer: suspend () -> ServerHealth): ServerCheck {
        auth.onHealth = answer
        return auth.checkServer(" https://carbure.example/api/ ")
    }

    @Test
    fun `a Carbure server is recognised with its version, unless one of the two is too old`() = runTest {
        assertEquals(ServerCheck.Reachable("1.14.0"), check { ServerHealth("1.14.0", "1.0") })
        assertEquals(ServerCheck.Reachable("dev"), check { ServerHealth("dev", "1.0") })
        assertEquals(ServerCheck.UpdateRequired, check { ServerHealth("3.0.0", "99.0") })
        assertEquals(ServerCheck.ServerTooOld, check { ServerHealth("1.4.0") })
        assertEquals("from its sources, before 1.5.0", ServerCheck.ServerTooOld, check { ServerHealth("dev") })
        assertEquals("https://carbure.example/api/", auth.healthChecks.first())
    }

    @Test
    fun `the reason of a failure is told`() = runTest {
        assertEquals("JSON of something else", ServerCheck.NotCarbure, check { ServerHealth() })
        assertEquals("a web page", ServerCheck.NotCarbure, check { throw SerializationException("<html>") })
        assertEquals(ServerCheck.NotCarbure, check { throw httpError(404) })
        assertEquals(ServerCheck.ServerError, check { throw httpError(500) })
        assertEquals(ServerCheck.InvalidCertificate, check { throw SSLHandshakeException("expired") })
        assertEquals(ServerCheck.Unreachable, check { throw IOException("down") })
    }

    @Test
    fun `only an http address is not secured`() {
        listOf("http://192.168.1.2/api/", " HTTP://carbure.example").forEach {
            assertTrue(it, ServerConfiguration.isInsecure(it))
        }
        listOf("https://carbure.example/api/", "", "http").forEach {
            assertFalse(it, ServerConfiguration.isInsecure(it))
        }
    }

    @Test
    fun `the installation guide is in French or in English`() {
        fun guide(language: String) = CarbureWebsite.url(CarbureWebsite.Page.Installation, language)

        assertEquals("https://carbure.org/installation/", guide("fr"))
        assertEquals("https://carbure.org/en/installation/", guide("de"))
    }
}
