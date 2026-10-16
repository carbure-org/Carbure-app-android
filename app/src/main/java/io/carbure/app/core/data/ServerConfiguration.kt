package io.carbure.app.core.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Single source of truth for how the app reaches its backend. */
object ServerConfiguration {

    /** Server URL used when the user has not configured one. */
    const val DEFAULT_BASE_URL = "http://192.168.2.2:3002/api/"

    /** The URL with a trailing slash, so endpoints can simply be resolved against it. */
    fun normalize(url: String): String = if (url.endsWith("/")) url else "$url/"

    /** Whether [url] is an absolute http(s) URL with a host. */
    fun isValidUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        return trimmed.toHttpUrlOrNull()?.host?.isNotEmpty() == true
    }

    fun httpUrl(url: String): HttpUrl? = normalize(url.trim()).toHttpUrlOrNull()
}
