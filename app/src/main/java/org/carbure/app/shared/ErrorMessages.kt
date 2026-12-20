package org.carbure.app.shared

import kotlinx.serialization.SerializationException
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
