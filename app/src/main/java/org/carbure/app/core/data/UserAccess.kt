package org.carbure.app.core.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the signed-in user may change. A read-only member (role `viewer`, server 1.14.0 and
 * later) reads the household data but cannot point, recategorise, set a budget or start a
 * bank sync: the app hides those actions. The server stays the reference: any write it
 * refuses with `403 read_only` turns the app read-only too, e.g. after a role change.
 */
@Singleton
class UserAccess @Inject constructor() {

    private val _readOnly = MutableStateFlow(false)
    val readOnly: StateFlow<Boolean> = _readOnly.asStateFlow()

    /** Applies the role of the user profile; a server without roles gives none: full access. */
    fun update(role: String?) {
        _readOnly.value = isReadOnly(role)
    }

    /** The server refused a write because the account is read-only. */
    fun markReadOnly() {
        _readOnly.value = true
    }

    /** Forgets the role of the ended session. */
    fun sessionEnded() {
        _readOnly.value = false
    }

    companion object {
        const val ROLE_VIEWER = "viewer"
        const val READ_ONLY_ERROR = "read_only"

        private val errorJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        /** Whether [role] (`admin`, `member` or `viewer`) can only read. */
        fun isReadOnly(role: String?): Boolean = role == ROLE_VIEWER

        /** Whether an API error body (`{"error": "…", "error_code": "read_only"}`) is a read-only refusal. */
        fun isReadOnlyError(body: String?): Boolean = runCatching {
            errorJson.parseToJsonElement(body ?: return false)
                .jsonObject["error_code"]?.jsonPrimitive?.content == READ_ONLY_ERROR
        }.getOrDefault(false)
    }
}
