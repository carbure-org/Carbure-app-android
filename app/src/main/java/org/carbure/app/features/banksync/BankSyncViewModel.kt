package org.carbure.app.features.banksync

import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.carbure.app.R
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.UserAccess
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.SessionManager
import org.carbure.app.shared.UiText
import org.carbure.app.shared.errorMessage
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Progress of the bank synchronisation shown by the screen. */
enum class SyncState { Idle, Syncing, Completed, Failed }

/** One line of the synchronisation console, timestamped when it was received. */
data class LogLine(val timestamp: String, val message: UiText, val type: Type) {
    /** Level of a line, which gives its colour and icon. */
    enum class Type { Info, Success, Warning, Error }

    companion object {
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss")

        /** A line received now. */
        fun now(message: UiText, type: Type = Type.Info) = LogLine(LocalTime.now().format(TIME_FORMAT), message, type)
    }
}

/**
 * Turns one line of the `bank/sync` event stream (`data: …` messages, `: heartbeat`
 * comments) into a log entry, whether its message is JSON or plain text.
 */
object BankSyncLogParser {

    private val json = Json { isLenient = true }

    private const val DATA_PREFIX = "data:"
    private const val COMMENT_PREFIX = ":"

    /** Steps that need the user's attention without failing the synchronization. */
    private val warningPrefixes = listOf(
        "coming failed",
        "bank message",
        "waiting for a validation",
        "synchronization already in progress",
    )

    /** Returns the message and its level, or null for a blank line or a comment. */
    fun parse(line: String): Pair<String, LogLine.Type>? {
        var trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(COMMENT_PREFIX)) return null
        if (trimmed.startsWith(DATA_PREFIX)) trimmed = trimmed.removePrefix(DATA_PREFIX).trim()
        if (trimmed.isEmpty()) return null
        val obj = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
        return if (obj != null) parseJson(obj) else trimmed to detectType(trimmed)
    }

    private fun parseJson(obj: JsonObject): Pair<String, LogLine.Type> {
        val message = obj.string("message") ?: obj.string("log") ?: obj.toString()
        val level = obj.string("level") ?: obj.string("type") ?: "info"
        val type = when (level.lowercase()) {
            "error", "err" -> LogLine.Type.Error
            "warning", "warn" -> LogLine.Type.Warning
            "success", "ok" -> LogLine.Type.Success
            else -> LogLine.Type.Info
        }
        return message to type
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** Level of a plain-text message, guessed from its keywords. */
    fun detectType(message: String): LogLine.Type {
        val lower = message.lowercase()
        return when {
            warningPrefixes.any(lower::startsWith) -> LogLine.Type.Warning
            listOf("error", "failed", "erreur").any(lower::contains) -> LogLine.Type.Error
            listOf("warning", "attention").any(lower::contains) -> LogLine.Type.Warning
            listOf("success", "complete", "done", "ok").any(lower::contains) -> LogLine.Type.Success
            else -> LogLine.Type.Info
        }
    }
}

/**
 * Streams the bank synchronisation logs line by line as the server produces them, then
 * reloads the month shown so that the imported transactions appear. The sync survives a
 * rotation and stops when the screen is left.
 */
@HiltViewModel
class BankSyncViewModel @Inject constructor(
    client: OkHttpClient,
    private val session: SessionManager,
    private val repository: CarbureRepository,
) : ViewModel() {

    /**
     * The sync can run for minutes, but the server writes a heartbeat after 15 s of
     * silence: a longer silence means the connection is dead.
     */
    private val streamingClient = client.newBuilder().readTimeout(STREAM_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

    private val _logLines = MutableStateFlow<List<LogLine>>(emptyList())
    val logLines: StateFlow<List<LogLine>> = _logLines.asStateFlow()

    private val _state = MutableStateFlow(SyncState.Idle)
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private var streamJob: Job? = null

    /** Starts a synchronisation, unless one is running, and streams its logs. */
    fun startSync() {
        if (_state.value == SyncState.Syncing) return
        _logLines.value = emptyList()
        _state.value = SyncState.Syncing
        addLog(UiText.Resource(R.string.sync_log_starting))

        streamJob = viewModelScope.launch {
            try {
                stream()
                repository.loadMonth(repository.selectedMonth.value)
                // The last log line is written before the final state, which closes the stream.
                addLog(UiText.Resource(R.string.sync_log_completed), LogLine.Type.Success)
                _state.value = SyncState.Completed
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value != SyncState.Syncing) return@launch
                addLog(UiText.Resource(R.string.sync_log_failed, listOf(errorReason(e))), LogLine.Type.Error)
                _state.value = SyncState.Failed
            }
        }
    }

    /** Stops the streaming request; called when the screen is left for good, not on a rotation. */
    @VisibleForTesting
    fun cancelSync() {
        if (_state.value != SyncState.Syncing) return
        streamJob?.cancel()
        _state.value = SyncState.Failed
        addLog(UiText.Resource(R.string.sync_log_cancelled), LogLine.Type.Warning)
    }

    override fun onCleared() = cancelSync()

    /** Waits until the stream, even cancelled, has stopped running. */
    @VisibleForTesting
    internal suspend fun awaitStream() {
        streamJob?.join()
    }

    private suspend fun stream() {
        if (!session.isAuthenticated) throw SyncError(UiText.Resource(R.string.error_not_authenticated))
        addLog(UiText.Resource(R.string.sync_log_connecting))

        val request = Request.Builder()
            .url(CarbureApi.PLACEHOLDER_BASE_URL + CarbureApi.BANK_SYNC_PATH)
            .header("Accept", "text/event-stream")
            .get()
            .build()
        val call = streamingClient.newCall(request)

        // Reading the stream blocks the thread: cancelling the coroutine alone would not
        // stop it, so a sibling closes the call as soon as the coroutine is cancelled.
        coroutineScope {
            val watchdog = launch {
                try {
                    awaitCancellation()
                } finally {
                    call.cancel()
                }
            }
            try {
                withContext(Dispatchers.IO) { read(call) }
            } finally {
                watchdog.cancel()
            }
        }
    }

    /** Sends [call] and logs each line of its event stream until the server closes it. */
    private suspend fun read(call: Call) = coroutineScope {
        call.execute().use { response ->
            if (!response.isSuccessful) {
                val readOnly = response.code == HTTP_FORBIDDEN &&
                    UserAccess.isReadOnlyError(response.peekBody(MAX_ERROR_BYTES).string())
                throw SyncError(
                    if (readOnly) {
                        UiText.Resource(R.string.error_read_only)
                    } else {
                        UiText.Resource(R.string.error_server_code, listOf(response.code))
                    },
                )
            }
            addLog(UiText.Resource(R.string.sync_log_connected), LogLine.Type.Success)
            val source = response.body?.source() ?: throw SyncError(UiText.Resource(R.string.error_invalid_response))
            while (true) {
                ensureActive()
                val line = source.readUtf8Line() ?: break
                BankSyncLogParser.parse(line)?.let { (message, type) -> addLog(UiText.Raw(message), type) }
            }
        }
    }

    /** What the failure log line shows: the reason of a [SyncError], else a translated message. */
    private fun errorReason(error: Exception): UiText = (error as? SyncError)?.reason ?: errorMessage(error)

    private fun addLog(message: UiText, type: LogLine.Type = LogLine.Type.Info) {
        _logLines.update { it + LogLine.now(message, type) }
    }

    /** A failure whose reason is shown to the user as is. */
    private class SyncError(val reason: UiText) : Exception()

    private companion object {
        const val HTTP_FORBIDDEN = 403
        const val MAX_ERROR_BYTES = 4_096L
        const val STREAM_READ_TIMEOUT_SECONDS = 90L
    }
}
