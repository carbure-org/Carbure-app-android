package org.carbure.app

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.carbure.app.core.network.DeviceInfo
import org.carbure.app.core.services.PushRegistrar
import org.carbure.app.core.services.PushTokenSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class PushRegistrarTest {

    private class FakeTokens(var token: String? = null, override val isPushConfigured: Boolean = true) : PushTokenSource {
        override fun updateDeviceToken(token: String) {
            this.token = token
        }

        override suspend fun refreshDeviceToken(): String? = token

        override fun deviceInfo(token: String) = DeviceInfo("Pixel 8", token, DeviceInfo.PLATFORM, "Google Pixel 8", "Android 15", "1.2")
    }

    private val sent = mutableListOf<DeviceInfo>()
    private var signedIn = true
    private var failure: Exception? = null

    private fun TestScope.registrar(tokens: PushTokenSource) = PushRegistrar(
        send = { device -> failure?.let { throw it }; sent += device },
        isSignedIn = { signedIn },
        tokens = tokens,
        scope = backgroundScope,
        retryDelaysMs = listOf(1_000L, 2_000L),
    )

    @Test
    fun `a token that came after the login is sent once signed in`() = runTest {
        val tokens = FakeTokens()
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
        val registrar = registrar(FakeTokens("fcm-login"))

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
        registrar(FakeTokens()).tokenChanged("fcm-token")
        runCurrent()

        signedIn = true
        val registrar = registrar(FakeTokens("fcm-token", isPushConfigured = false))
        registrar.loggedIn("")
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(emptyList<DeviceInfo>(), sent)
    }

    @Test
    fun `a server without the route keeps the device without token`() = runTest {
        failure = HttpException(Response.error<Any>(404, "".toResponseBody()))
        val registrar = registrar(FakeTokens("fcm-token"))

        registrar.loggedIn("")
        advanceTimeBy(5_000)
        runCurrent()
        assertNull(registrar.registeredToken)

        // Signed in again with the token: known
        registrar.loggedIn("fcm-token")
        assertEquals("fcm-token", registrar.registeredToken)
    }
}
