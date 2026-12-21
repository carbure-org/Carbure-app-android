package org.carbure.app.core.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Single source of truth for how the app reaches its backend. */
object ServerConfiguration {

    /** Server URL used when the user has not configured one. */
    const val DEFAULT_BASE_URL = "http://192.168.2.2:3002/api/"

    /** Public demo server, opened by "Try the demo" with its shared account. */
    const val DEMO_BASE_URL = "https://demo.carbure.org/api/"
    const val DEMO_USERNAME = "demo"
    const val DEMO_PASSWORD = "carbure"

    /** The URL with a trailing slash, so endpoints can simply be resolved against it. */
    fun normalize(url: String): String = if (url.endsWith("/")) url else "$url/"

    /**
     * Whether [url] is an absolute http(s) URL with a host, and without credentials, which
     * would hide the real host (`https://carbure.org@evil.com`).
     */
    fun isValidUrl(url: String): Boolean {
        val trimmed = url.trim()
        val isHttp = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        val parsed = trimmed.takeIf { isHttp }?.toHttpUrlOrNull()
        return parsed != null && parsed.host.isNotEmpty() && parsed.username.isEmpty() && parsed.password.isEmpty()
    }

    /** Whether [url] sends the passwords and the banking data in clear text. */
    fun isInsecure(url: String): Boolean = url.trim().startsWith("http://", ignoreCase = true)

    /** [url] trimmed and normalized, as an [HttpUrl]; null when it is not a URL. */
    fun httpUrl(url: String): HttpUrl? = normalize(url.trim()).toHttpUrlOrNull()
}
