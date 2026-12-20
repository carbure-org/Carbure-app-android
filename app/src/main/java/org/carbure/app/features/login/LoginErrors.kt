package org.carbure.app.features.login

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.carbure.app.R
import org.carbure.app.core.network.AppUpdateRequiredException
import org.carbure.app.core.network.InvalidServerUrlException
import org.carbure.app.shared.UiText
import retrofit2.HttpException
import java.io.IOException

/** HTTP status the server answers with for wrong credentials (or a wrong two-factor code). */
const val HTTP_UNAUTHORIZED = 401

/** Two-factor challenge expired, or a login the server refuses with an explanation. */
const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404

/** Account locked after too many failed logins. */
const val HTTP_LOCKED = 423

/** User-facing message for a failed login attempt. */
fun loginErrorMessage(error: Throwable): UiText = when (error) {
    is HttpException -> when (error.code()) {
        HTTP_UNAUTHORIZED -> UiText.Resource(R.string.error_invalid_credentials)
        HTTP_LOCKED -> UiText.Resource(R.string.error_account_locked)
        HTTP_FORBIDDEN -> serverMessage(error)?.let(UiText::Raw) ?: UiText.Resource(R.string.error_server)
        HTTP_NOT_FOUND -> UiText.Resource(R.string.error_server_not_found)
        else -> UiText.Resource(R.string.error_server)
    }

    is AppUpdateRequiredException -> UiText.Resource(R.string.error_update_required)

    is InvalidServerUrlException -> UiText.Resource(R.string.error_invalid_server_url)

    is IOException -> UiText.Resource(R.string.error_unable_to_connect)

    // The message of another exception is English and technical, never shown as is
    else -> UiText.Resource(R.string.error_connection)
}

/** Whether the server refused the credentials or the code. */
fun isUnauthorized(error: Throwable): Boolean = error is HttpException && error.code() == HTTP_UNAUTHORIZED

/** HTTP status of a refused request, null for another failure. */
fun httpCode(error: Throwable): Int? = (error as? HttpException)?.code()

private val errorJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

/** Message of the API's error body (`{"error": "…", "code": 403}`), in English. */
private fun serverMessage(error: HttpException): String? = runCatching {
    val body = error.response()?.errorBody()?.string() ?: return null
    errorJson.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content
}.getOrNull()
