package org.carbure.app

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.carbure.app.core.network.DeviceInfo
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.services.PushRegistrar
import org.carbure.app.core.services.PushTokenSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PushRegistrarTest {

    private val sent = mutableListOf<DeviceInfo>()
    private var signedIn = true
    private var failure: Exception? = null

    private fun TestScope.registrar(tokens: PushTokenSource) = PushRegistrar(
        send = { device ->
            failure?.let { throw it }
            sent += device
        },
        isSignedIn = { signedIn },
        tokens = tokens,
        scope = backgroundScope,
        retryDelaysMs = listOf(1_000L, 2_000L),
    )

    @Test
    fun `a token that came after the login is sent once signed in`() = runTest {
        val tokens = FakePushTokens()
        val registrar = registrar(tokens)

        registrar.loggedIn("")
        advanceTimeBy(1_500)
        runCurrent()
        assertEquals(emptyList<DeviceInfo>(), sent)

        // Firebase answers: the next attempt sends it, with the details of the device
        tokens.token = "fcm-late"
        advanceTimeBy(2_500)
        runCurrent()
        assertEquals(listOf("fcm-late"), sent.map { it.token })
        assertEquals("Android 15", sent.single().osVersion)
        assertEquals("fcm-late", registrar.registeredToken)
    }

    @Test
    fun `a renewed token is sent, the one of the login is not sent again`() = runTest {
        val registrar = registrar(FakePushTokens("fcm-login"))

        registrar.loggedIn("fcm-login")
        registrar.tokenChanged("fcm-login")
        runCurrent()
        assertEquals(emptyList<DeviceInfo>(), sent)

        registrar.tokenChanged("fcm-renewed")
        runCurrent()
        assertEquals(listOf("fcm-renewed"), sent.map { it.token })
    }

    @Test
    fun `nothing is sent signed out, nor retried without Firebase`() = runTest {
        signedIn = false
        registrar(FakePushTokens()).tokenChanged("fcm-token")
        runCurrent()

        signedIn = true
        val registrar = registrar(FakePushTokens("fcm-token", isPushConfigured = false))
        registrar.loggedIn("")
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(emptyList<DeviceInfo>(), sent)
    }

    @Test
    fun `the registrar of the app sends the device through the API once signed in`() = runTest {
        val api = FakeCarbureApi()
        val session = SessionManager()
        val registrar = PushRegistrar(api, session, FakePushTokens())

        assertFalse(registrar.register("fcm-token"))
        session.start("jwt")
        assertTrue(registrar.register("fcm-token"))
        assertTrue("already registered", registrar.register("fcm-token"))

        assertEquals(listOf("fcm-token"), api.registeredDevices.map { it.token })
    }

    @Test
    fun `the token of the device is never given to the shared demo account`() = runTest {
        val api = FakeCarbureApi()
        val session = SessionManager().apply {
            useDemoServer(true)
            start("demo-jwt")
        }
        val registrar = PushRegistrar(api, session, FakePushTokens())

        assertFalse(registrar.register("fcm-token"))
        assertTrue(api.registeredDevices.isEmpty())
    }

    @Test
    fun `a network failure leaves the token to send again`() = runTest {
        failure = IOException("offline")
        val registrar = registrar(FakePushTokens())

        assertFalse(registrar.register("fcm-token"))
        assertNull(registrar.registeredToken)
    }

    @Test
    fun `a server without the route keeps the device without token`() = runTest {
        failure = httpError(404)
        val registrar = registrar(FakePushTokens("fcm-token"))

        registrar.loggedIn("")
        advanceTimeBy(5_000)
        runCurrent()
        assertNull(registrar.registeredToken)

        // Signed in again with the token: known
        registrar.loggedIn("fcm-token")
        assertEquals("fcm-token", registrar.registeredToken)
    }
}
