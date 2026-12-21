package org.carbure.app.shared

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.carbure.app.R
import org.carbure.app.core.data.UserAccess
import retrofit2.HttpException
import java.io.IOException

private const val HTTP_FORBIDDEN = 403

/**
 * User-facing message for a failed API request, in the language of the app: the raw
 * exception message is English and technical, so it is never shown.
 */
fun errorMessage(error: Throwable): UiText = when (error) {
    is HttpException -> when {
        error.code() == HTTP_FORBIDDEN && isReadOnlyRefusal(error) -> UiText.Resource(R.string.error_read_only)
        else -> UiText.Resource(R.string.error_server_code, listOf(error.code()))
    }

    is IOException -> UiText.Resource(R.string.error_unable_to_connect)

    is SerializationException -> UiText.Resource(R.string.error_invalid_response)

    else -> UiText.Resource(R.string.error_server)
}

private fun isReadOnlyRefusal(error: HttpException): Boolean =
    UserAccess.isReadOnlyError(runCatching { error.response()?.errorBody()?.string() }.getOrNull())

private val errorJson = Json { ignoreUnknownKeys = true }

/** Messages of the stable error codes of the API (`error_code`) the screens of the account meet. */
private val API_ERRORS = mapOf(
    "current_password_invalid" to R.string.error_current_password_invalid,
    "current_password_required" to R.string.error_current_password_required,
    "email_exists" to R.string.error_email_exists,
    "password_too_short" to R.string.profile_password_too_short,
    "mfa_code_invalid" to R.string.error_mfa_invalid_code,
    "mfa_already_enabled" to R.string.error_mfa_already_enabled,
    "mfa_not_enabled" to R.string.error_mfa_not_enabled,
    "mfa_setup_missing" to R.string.error_mfa_setup_missing,
    "alert_threshold_invalid" to R.string.error_alert_threshold_invalid,
    "budget_alert_threshold_invalid" to R.string.error_budget_alert_threshold_invalid,
    "device_not_found" to R.string.error_device_not_found,
    "browser_not_found" to R.string.error_browser_not_found,
)

/** Values of the messages of [API_ERRORS] that carry some, in the order of their placeholders. */
private val API_ERROR_PARAMS = mapOf(
    "password_too_short" to listOf("min"),
    "budget_alert_threshold_invalid" to listOf("min", "max"),
)

/**
 * Message of a refused request: the stable code of the error (`error_code`) in the language of
 * the app when the app knows it, otherwise the message of [errorMessage].
 */
fun apiErrorMessage(error: Throwable): UiText {
    val body = (error as? HttpException)?.let { runCatching { it.response()?.errorBody()?.string() }.getOrNull() }
    val fields = body?.let { runCatching { errorJson.parseToJsonElement(it).jsonObject }.getOrNull() }
    val code = fields?.get("error_code")?.jsonPrimitive?.contentOrNull
    val message = code?.let(API_ERRORS::get) ?: return errorMessage(error)
    val params = fields["params"] as? JsonObject
    val values = API_ERROR_PARAMS[code].orEmpty().map { name -> params?.get(name)?.jsonPrimitive?.intOrNull ?: 0 }
    return UiText.Resource(message, values)
}
