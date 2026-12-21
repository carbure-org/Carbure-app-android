package org.carbure.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.Headers
import okhttp3.Headers.Companion.headersOf
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.carbure.app.core.data.ChangeTracker
import org.carbure.app.core.data.DataKind
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.data.UserAccess
import org.carbure.app.core.network.ApiAuthService
import org.carbure.app.core.network.AppUpdateRequiredException
import org.carbure.app.core.network.AuthInterceptor
import org.carbure.app.core.network.BaseUrlInterceptor
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.ChangeInterceptor
import org.carbure.app.core.network.HttpsUpgradeInterceptor
import org.carbure.app.core.network.InvalidServerUrlException
import org.carbure.app.core.network.LoginResponse
import org.carbure.app.core.network.LoginResult
import org.carbure.app.core.network.MfaChallenge
import org.carbure.app.core.network.ReadOnlyInterceptor
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.network.VerifiedLogin
import org.carbure.app.core.services.PushRegistrar
import org.carbure.app.features.category.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import org.junit.Assert.assertThrows as assertThrowsBlocking

class SessionManagerTest {

    private val session = SessionManager()

    @Test
    fun `a session holds its token until cleared, with the demo server`() = runTest {
        assertFalse(session.isAuthenticated)
        assertFalse(session.isAuthenticatedFlow.first())

        session.useDemoServer(true)
        session.start("jwt")

        assertTrue(session.isAuthenticated)
        assertTrue(session.isAuthenticatedFlow.first())
        assertEquals("jwt", session.token)
        assertEquals("jwt", session.tokenFlow.value)
        assertTrue(session.isDemo)
        assertTrue(session.isDemoFlow.value)

        session.clear()

        assertNull(session.token)
        assertFalse(session.isAuthenticated)
        assertFalse(session.isDemo)
    }

    @Test
    fun `an empty token is no session`() {
        session.start("")
        assertFalse(session.isAuthenticated)
    }
}

class InterceptorTest {

    private val preferences = testPreferences()
    private val session = SessionManager()
    private val access = UserAccess()
    private var lastRequest: Request? = null

    /** A client whose requests stop after [interceptors], answered with [code] and [body]. */
    private fun client(
        vararg interceptors: Interceptor,
        code: Int = 200,
        body: String = "",
        headers: Headers = headersOf(),
    ) = OkHttpClient.Builder().apply {
        interceptors.forEach(::addInterceptor)
        addInterceptor { chain ->
            lastRequest = chain.request()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("HTTP $code")
                .headers(headers)
                .body(body.toResponseBody())
                .build()
        }
    }.build()

    private fun OkHttpClient.get(url: String) = newCall(Request.Builder().url(url).build()).execute().close()

    @Test
    fun `the change markers of the responses are followed, not those of another server`() {
        val tracker = ChangeTracker()
        fun client(version: Int) = client(
            ChangeInterceptor(tracker),
            BaseUrlInterceptor(preferences, session),
            headers = headersOf("X-Carbure-Changes", "budgets=$version"),
        )
        client(1).get(CarbureApi.PLACEHOLDER_BASE_URL + "budget")

        client(2).get("https://other.example/health")
        assertTrue(tracker.moved.value.isEmpty())

        client(2).get(CarbureApi.PLACEHOLDER_BASE_URL + "budget")
        assertEquals(setOf(DataKind.Budgets), tracker.moved.value)
    }

    @Test
    fun `relative paths go to the configured server, or the demo one during a demo`() {
        preferences.setServerUrl("https://carbure.example/api")
        val client = client(BaseUrlInterceptor(preferences, session))

        client.get(CarbureApi.PLACEHOLDER_BASE_URL + "budget?month=3&year=2026")
        assertEquals("https://carbure.example/api/budget?month=3&year=2026", lastRequest?.url.toString())

        session.useDemoServer(true)
        client.get(CarbureApi.PLACEHOLDER_BASE_URL + "category")
        assertEquals(ServerConfiguration.DEMO_BASE_URL + "category", lastRequest?.url.toString())
    }

    @Test
    fun `absolute URLs are left as they are, an invalid server fails the request`() {
        val client = client(BaseUrlInterceptor(preferences, session))

        client.get("https://other.example/api/health")
        assertEquals("https://other.example/api/health", lastRequest?.url.toString())

        preferences.setServerUrl("not a url")
        assertThrowsBlocking(InvalidServerUrlException::class.java) {
            client.get(CarbureApi.PLACEHOLDER_BASE_URL + "category")
        }
    }

    @Test
    fun `the bearer token is sent once signed in`() {
        val client = client(AuthInterceptor(session))

        client.get("https://carbure.example/api/category")
        assertNull(lastRequest?.header("Authorization"))

        session.start("jwt")
        client.get("https://carbure.example/api/category")
        assertEquals("Bearer jwt", lastRequest?.header("Authorization"))
    }

    @Test
    fun `only a read-only refusal turns the app read-only`() {
        client(ReadOnlyInterceptor(access), code = 403, body = """{"error": "Forbidden"}""").get(
            "https://carbure.example/api/budget",
        )
        client(ReadOnlyInterceptor(access), code = 200, body = """{"error_code": "read_only"}""").get(
            "https://carbure.example/api/budget",
        )
        assertFalse(access.readOnly.value)

        client(ReadOnlyInterceptor(access), code = 403, body = """{"error_code": "read_only"}""").get(
            "https://carbure.example/api/budget",
        )
        assertTrue(access.readOnly.value)
    }

    /**
     * A client whose requests are answered as OkHttp does after following a redirect to
     * [redirectTo] (the final answer keeps the 301 in its priorResponse), or without redirect.
     */
    private fun redirectingClient(redirectTo: String?) = OkHttpClient.Builder()
        .addInterceptor(BaseUrlInterceptor(preferences, session))
        .addInterceptor(HttpsUpgradeInterceptor(preferences, session))
        .addInterceptor { chain ->
            val request = chain.request()
            val redirect = redirectTo?.let {
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(301)
                    .message("Moved")
                    .header("Location", it)
                    .build()
            }
            Response.Builder()
                .request(redirectTo?.let { request.newBuilder().url(it).build() } ?: request)
                .priorResponse(redirect)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("{}".toResponseBody())
                .build()
        }.build()

    @Test
    fun `a server redirecting its HTTP URL to HTTPS is moved to HTTPS`() {
        preferences.setServerUrl("http://carbure.example/api")

        redirectingClient("https://carbure.example/api/health").get(CarbureApi.PLACEHOLDER_BASE_URL + "health")

        assertEquals("https://carbure.example/api/", preferences.serverUrl.value)
    }

    @Test
    fun `the port of a server redirected to HTTPS is kept`() {
        preferences.setServerUrl("http://carbure.example:8080/api/")

        redirectingClient("https://carbure.example:8080/api/health").get(CarbureApi.PLACEHOLDER_BASE_URL + "health")

        assertEquals("https://carbure.example:8080/api/", preferences.serverUrl.value)
    }

    @Test
    fun `a server is only moved to the HTTPS version of its own URL`() {
        val server = "http://carbure.example/api/"
        listOf(
            null,
            "http://carbure.example/api/health/",
            "https://other.example/api/health",
            "https://carbure.example/login",
            "https://carbure.example:8443/api/health",
        ).forEach { target ->
            preferences.setServerUrl(server)
            redirectingClient(target).get(CarbureApi.PLACEHOLDER_BASE_URL + "health")
            assertEquals("redirect to $target", server, preferences.serverUrl.value)
        }
    }

    @Test
    fun `neither another server nor the demo one moves the configured server`() {
        preferences.setServerUrl("http://carbure.example/api/")

        redirectingClient("https://other.example/api/health").get("http://other.example/api/health")
        assertEquals("http://carbure.example/api/", preferences.serverUrl.value)

        session.useDemoServer(true)
        redirectingClient("https://carbure.example/api/health").get("http://carbure.example/api/health")
        assertEquals("http://carbure.example/api/", preferences.serverUrl.value)
    }
}

class ApiAuthServiceTest {

    private val api = FakeCarbureApi()
    private val session = SessionManager()
    private val tokens = FakePushTokens("fcm-token")
    private val repository = testRepository(api)

    private fun TestScope.service(): Pair<ApiAuthService, PushRegistrar> {
        val registrar = PushRegistrar(
            send = { api.registerDevice(it) },
            isSignedIn = { session.isAuthenticated },
            tokens = tokens,
            scope = backgroundScope,
            retryDelaysMs = emptyList(),
        )
        return ApiAuthService(api, session, tokens, repository, registrar) to registrar
    }

    private suspend inline fun <reified T : Throwable> assertThrows(crossinline block: suspend () -> Unit): T {
        try {
            block()
        } catch (error: Throwable) {
            if (error is T) return error
            throw AssertionError("Expected ${T::class.simpleName}, got $error", error)
        }
        throw AssertionError("Expected ${T::class.simpleName}")
    }

    @Test
    fun `a login opens the session with the device and its push token`() = runTest {
        val (service, registrar) = service()

        assertEquals(LoginResult.Session, service.login("alice", "secret"))

        assertEquals(listOf("health", "login alice"), api.calls)
        val request = api.logins.single()
        assertEquals("secret", request.password)
        assertTrue(request.mfa)
        assertEquals("fcm-token", request.device.token)
        assertEquals("session", session.token)
        assertFalse(session.isDemo)
        assertEquals("fcm-token", registrar.registeredToken)
    }

    @Test
    fun `a second factor is returned as a challenge, an empty answer is an error`() = runTest {
        val (service, _) = service()
        api.loginResponse = LoginResponse(mfa = "verify", mfaToken = "mfa-token")

        assertEquals(
            LoginResult.Challenge(MfaChallenge(MfaChallenge.Kind.Verify, "mfa-token")),
            service.login("alice", "secret"),
        )
        assertFalse(session.isAuthenticated)

        api.loginResponse = LoginResponse()
        assertThrows<IllegalStateException> { service.login("alice", "secret") }
    }

    @Test
    fun `a server needing a newer app refuses the login, a silent health check does not`() = runTest {
        val (service, _) = service()
        api.health = ServerHealth(version = "9.0", minMobileVersion = "99.0")

        assertThrows<AppUpdateRequiredException> { service.login("alice", "secret") }
        assertTrue(api.logins.isEmpty())

        api.failures["health"] = IOException()
        assertEquals(LoginResult.Session, service.login("alice", "secret"))
    }

    @Test
    fun `the code of the second factor is checked, then the session opened`() = runTest {
        val (service, registrar) = service()
        val challenge = MfaChallenge(MfaChallenge.Kind.Enroll, "mfa-token")

        val verified = service.verifyMfa(challenge, " 123456 ")

        assertEquals(VerifiedLogin("mfa-session", listOf("code-1"), "fcm-token"), verified)
        assertEquals("123456", api.mfaLogins.single().code)
        assertEquals("mfa-token", api.mfaLogins.single().mfaToken)
        assertFalse("the session waits for the recovery codes", session.isAuthenticated)

        service.open(verified)
        assertEquals("mfa-session", session.token)
        assertEquals("fcm-token", registrar.registeredToken)

        api.mfaResponse = LoginResponse(token = "")
        assertThrows<IllegalStateException> { service.verifyMfa(challenge, "123456") }
    }

    @Test
    fun `the health of a typed server is read at its URL`() = runTest {
        val (service, _) = service()

        assertEquals(api.health, service.health(" https://carbure.example/api "))
        assertEquals(listOf("healthAt https://carbure.example/api/health"), api.calls)

        assertThrows<InvalidServerUrlException> { service.health("not a url") }
    }

    @Test
    fun `the demo signs in on the demo server with its account, and signs out if it fails`() = runTest {
        val (service, _) = service()
        api.categories = listOf(Category(1))
        repository.loadCategories()

        service.startDemo()

        assertTrue(repository.categories.value.isEmpty())
        assertTrue(session.isDemo)
        assertEquals(ServerConfiguration.DEMO_USERNAME, api.logins.single().username)
        assertEquals(ServerConfiguration.DEMO_PASSWORD, api.logins.single().password)
        assertEquals("no push token for the shared demo account", "", api.logins.single().device.token)

        session.clear()
        api.loginResponse = LoginResponse(mfa = "verify", mfaToken = "mfa-token")
        assertThrows<IllegalStateException> { service.startDemo() }
        assertFalse(session.isDemo)
        assertFalse(session.isAuthenticated)
    }

    @Test
    fun `a logout ends the session and drops the data`() = runTest {
        val (service, _) = service()
        service.login("alice", "secret")
        api.categories = listOf(Category(1))
        repository.loadCategories()

        service.logout()

        assertFalse(session.isAuthenticated)
        assertTrue(repository.categories.value.isEmpty())
    }
}
