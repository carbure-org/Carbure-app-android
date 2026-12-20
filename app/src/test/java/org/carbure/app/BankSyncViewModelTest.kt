package org.carbure.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.ServerCurrency
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.SessionManager
import org.carbure.app.features.banksync.BankSyncViewModel
import org.carbure.app.features.banksync.LogLine
import org.carbure.app.features.banksync.SyncState
import org.carbure.app.shared.UiText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds

class BankSyncViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val session = SessionManager().apply { start("jwt") }
    private var requestedUrl: String? = null

    /** The server answering the event stream with [code] and [body]. */
    private fun server(code: Int = 200, body: String = "") = Interceptor { chain ->
        requestedUrl = chain.request().url.toString()
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("HTTP $code")
            .body(body.toResponseBody())
            .build()
    }

    private val api = FakeCarbureApi()
    private val repository = CarbureRepository(api, ServerCurrency(testPreferences()))

    private val viewModels = mutableListOf<BankSyncViewModel>()

    private fun viewModel(server: Interceptor) =
        BankSyncViewModel(OkHttpClient.Builder().addInterceptor(server).build(), session, repository)
            .also { viewModels += it }

    /**
     * A cancelled stream still ends on the main dispatcher: it must be over before the
     * rule resets it, or its failure leaks into the next test.
     */
    @After
    fun waitForStreams() = runBlocking {
        withTimeout(5.seconds) { viewModels.forEach { it.awaitStream() } }
    }

    /** Waits for the end of the synchronisation, streamed on the IO dispatcher. */
    private fun BankSyncViewModel.finished(): SyncState = runBlocking {
        withTimeout(5.seconds) { state.first { it != SyncState.Syncing } }
    }

    private val BankSyncViewModel.messages get() = logLines.value.map { it.message to it.type }

    private fun resource(id: Int, vararg args: Any) = UiText.Resource(id, args.toList())

    @Test
    fun `the logs of the server are shown as they come, then the sync completes`() {
        val viewModel = viewModel(
            server(
                body = """
                    data: {"message": "Import", "level": "info"}
                    : heartbeat

                    data: Done
                """.trimIndent() + "\n",
            ),
        )

        viewModel.startSync()

        assertEquals(SyncState.Completed, viewModel.finished())
        assertEquals(CarbureApi.PLACEHOLDER_BASE_URL + CarbureApi.BANK_SYNC_PATH, requestedUrl)
        assertEquals(
            listOf(
                resource(R.string.sync_log_starting) to LogLine.Type.Info,
                resource(R.string.sync_log_connecting) to LogLine.Type.Info,
                resource(R.string.sync_log_connected) to LogLine.Type.Success,
                UiText.Raw("Import") to LogLine.Type.Info,
                UiText.Raw("Done") to LogLine.Type.Success,
                resource(R.string.sync_log_completed) to LogLine.Type.Success,
            ),
            viewModel.messages,
        )
        assertTrue(viewModel.logLines.value.all { it.timestamp.matches(Regex("""\d{2}:\d{2}:\d{2}""")) })
        val month = repository.selectedMonth.value
        assertTrue(
            "the month shown is reloaded with the imported transactions",
            "transactions ${month.monthValue} ${month.year}" in api.calls,
        )
    }

    @Test
    fun `a sync needs a session`() {
        session.clear()
        val viewModel = viewModel(server())

        viewModel.startSync()

        assertEquals(SyncState.Failed, viewModel.finished())
        assertEquals(
            resource(R.string.sync_log_failed, resource(R.string.error_not_authenticated)) to LogLine.Type.Error,
            viewModel.messages.last(),
        )
    }

    @Test
    fun `a refusal of the server is explained, read-only accounts included`() {
        val readOnly = viewModel(server(code = 403, body = """{"error_code": "read_only"}"""))
        readOnly.startSync()
        assertEquals(SyncState.Failed, readOnly.finished())
        assertEquals(
            resource(R.string.sync_log_failed, resource(R.string.error_read_only)),
            readOnly.messages.last().first,
        )

        val failing = viewModel(server(code = 500))
        failing.startSync()
        assertEquals(SyncState.Failed, failing.finished())
        assertEquals(
            resource(R.string.sync_log_failed, resource(R.string.error_server_code, 500)),
            failing.messages.last().first,
        )
    }

    @Test
    fun `a network failure is explained in the language of the app`() {
        val viewModel = viewModel { throw IOException("Connection reset") }

        viewModel.startSync()

        assertEquals(SyncState.Failed, viewModel.finished())
        assertEquals(
            resource(R.string.sync_log_failed, resource(R.string.error_unable_to_connect)),
            viewModel.messages.last().first,
        )
        assertTrue("nothing is reloaded after a failure", api.calls.isEmpty())
    }

    @Test
    fun `cancelling closes a stream blocked on its next line`() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val disconnected = CountDownLatch(1)
            // A server that sends the start of the stream, then stays silent
            thread(isDaemon = true) {
                server.accept().use { socket ->
                    val request = socket.getInputStream().bufferedReader()
                    do {
                        val header = request.readLine()
                    } while (!header.isNullOrEmpty())
                    socket.getOutputStream().apply {
                        val response = listOf(
                            "HTTP/1.1 200 OK",
                            "Content-Type: text/event-stream",
                            "",
                            "data: Import\n",
                        )
                        write(response.joinToString("\r\n").toByteArray())
                        flush()
                    }
                    if (socket.getInputStream().read() == -1) disconnected.countDown()
                }
            }
            val viewModel = viewModel { chain ->
                val url = chain.request().url.newBuilder()
                    .host(server.inetAddress.hostAddress!!)
                    .port(server.localPort)
                    .build()
                chain.proceed(chain.request().newBuilder().url(url).build())
            }

            viewModel.startSync()
            runBlocking {
                withTimeout(5.seconds) {
                    viewModel.logLines.first { lines ->
                        lines.any {
                            it.message ==
                                UiText.Raw(
                                    "Import",
                                )
                        }
                    }
                }
            }
            viewModel.cancelSync()

            assertEquals(SyncState.Failed, viewModel.state.value)
            assertTrue("the client closed the connection", disconnected.await(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `leaving the screen cancels the running sync, once`() {
        val requested = CountDownLatch(1)
        val release = CountDownLatch(1)
        val viewModel = viewModel {
            requested.countDown()
            release.await(5, TimeUnit.SECONDS)
            throw IOException("Canceled")
        }
        viewModel.cancelSync()
        assertEquals("nothing to cancel yet", SyncState.Idle, viewModel.state.value)

        viewModel.startSync()
        assertTrue(requested.await(5, TimeUnit.SECONDS))
        viewModel.startSync()
        viewModel.cancelSync()
        release.countDown()

        assertEquals(SyncState.Failed, viewModel.state.value)
        assertEquals(resource(R.string.sync_log_cancelled) to LogLine.Type.Warning, viewModel.messages.last())
        assertEquals(
            "the second start was ignored",
            1,
            viewModel.messages.count { it.first == resource(R.string.sync_log_starting) },
        )
    }
}
