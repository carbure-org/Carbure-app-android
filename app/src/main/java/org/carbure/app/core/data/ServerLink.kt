package org.carbure.app.core.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * A link opening the app on a given Carbure server, typically scanned from a QR code:
 * `https://carbure.org/app/?server=https%3A%2F%2Fcarbure.example.com%2Fapi%2F&user=bob`.
 *
 * The same format is read by the iOS app (`ServerLink.swift`); the domain publishes the
 * association files (`/.well-known/assetlinks.json`, `/.well-known/apple-app-site-association`).
 */
data class ServerLink(
    /** Server URL, normalized with a trailing slash. */
    val serverUrl: String,
    /** Username to prefill, when the link carries one. */
    val username: String? = null,
) {
    companion object {
        private val HOSTS = setOf("carbure.org", "www.carbure.org")
        private const val PATH = "/app"
        private const val SERVER_PARAMETER = "server"
        private const val USER_PARAMETER = "user"

        /** The link read from [url], or null when it is not a valid server link. */
        fun parse(url: String?): ServerLink? {
            val link = url?.toHttpUrlOrNull() ?: return null
            if (!link.isHttps || link.host.lowercase() !in HOSTS) return null
            if (link.encodedPath.trimEnd('/') != PATH) return null
            val server = link.queryParameter(SERVER_PARAMETER)?.trim()
                ?.takeIf(ServerConfiguration::isValidUrl) ?: return null
            val username = link.queryParameter(USER_PARAMETER)?.trim()?.takeIf { it.isNotEmpty() }
            return ServerLink(ServerConfiguration.normalize(server), username)
        }
    }
}
