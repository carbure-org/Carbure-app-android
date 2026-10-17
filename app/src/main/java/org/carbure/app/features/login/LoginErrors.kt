package io.carbure.app.features.login

import io.carbure.app.R
import io.carbure.app.core.network.InvalidServerUrlException
import io.carbure.app.shared.UiText
import retrofit2.HttpException
import java.io.IOException

/** HTTP status the server answers with for wrong credentials. */
const val HTTP_UNAUTHORIZED = 401
private const val HTTP_NOT_FOUND = 404

/** User-facing message for a failed login attempt. */
fun loginErrorMessage(error: Throwable): UiText = when (error) {
    is HttpException -> when (error.code()) {
        HTTP_UNAUTHORIZED -> UiText.Resource(R.string.error_invalid_credentials)
        HTTP_NOT_FOUND -> UiText.Resource(R.string.error_server_not_found)
        else -> UiText.Resource(R.string.error_server)
    }
    is InvalidServerUrlException -> UiText.Resource(R.string.error_invalid_server_url)
    is IOException -> UiText.Resource(R.string.error_unable_to_connect)
    else -> error.message?.let(UiText::Raw) ?: UiText.Resource(R.string.error_connection)
}

fun isUnauthorized(error: Throwable): Boolean =
    error is HttpException && error.code() == HTTP_UNAUTHORIZED
