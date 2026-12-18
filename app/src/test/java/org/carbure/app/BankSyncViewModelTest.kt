package org.carbure.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.SessionManager
import org.carbure.app.features.banksync.BankSyncViewModel
import org.carbure.app.features.banksync.LogLine
import org.carbure.app.features.banksync.SyncState
import org.carbure.app.shared.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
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

    private fun viewModel(server: Interceptor) =
        BankSyncViewModel(OkHttpClient.Builder().addInterceptor(server).build(), session)

    /** Waits for the end of the synchronisation, streamed on the IO dispatcher. */
    private fun BankSyncViewModel.finished(): SyncState = runBlocking {
        withTimeout(5.seconds) { state.first { it != SyncState.Syncing } }
    }

    private val BankSyncViewModel.messages get() = logLines.value.map { it.message to it.type }

    private fun resource(id: Int, vararg args: Any) = UiText.Resource(id, args.toList())

    @Test
    fun `the logs of the server are shown as they come, then the sync completes`() {
        val viewModel = viewModel(server(body = "data: {\"message\": \"Import\", \"level\": \"info\"}\n: heartbeat\n\ndata: Done\n"))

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
        assertTrue(viewModel.logLines.value.all { it.timestamp.matches(Regex("\\d{2}:\\d{2}:\\d{2}")) })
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
        assertEquals(resource(R.string.sync_log_failed, resource(R.string.error_read_only)), readOnly.messages.last().first)

        val failing = viewModel(server(code = 500))
        failing.startSync()
        assertEquals(SyncState.Failed, failing.finished())
        assertEquals(resource(R.string.sync_log_failed, resource(R.string.error_server_code, 500)), failing.messages.last().first)
    }

    @Test
    fun `a network failure shows its message`() {
        val viewModel = viewModel { throw IOException("Connection reset") }

        viewModel.startSync()

        assertEquals(SyncState.Failed, viewModel.finished())
        assertEquals(resource(R.string.sync_log_failed, "Connection reset"), viewModel.messages.last().first)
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
        assertEquals("the second start was ignored", 1, viewModel.messages.count { it.first == resource(R.string.sync_log_starting) })
    }
}
