package org.carbure.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Outcome of `POST user/login`: the session, or the second step of a two-factor login. */
sealed interface LoginResult {
    data object Session : LoginResult
    data class Challenge(val challenge: MfaChallenge) : LoginResult
}

/**
 * Challenge returned when the server asks for a code of an authenticator app (TOTP), to
 * send with the code to `POST user/login/mfa`.
 */
data class MfaChallenge(
    val kind: Kind,
    val token: String,
    /** Base32 secret to type in the authenticator app (registration only). */
    val secret: String? = null,
    /** `otpauth://` URI opening the authenticator app (registration only). */
    val otpauth: String? = null,
) {
    /** Whether the user types the code of an authenticator app already set up, or sets one up first. */
    enum class Kind { Verify, Enroll }

    companion object {
        /** The challenge of a login response, or null when it carries none. */
        fun from(response: LoginResponse): MfaChallenge? {
            val token = response.mfaToken
            val kind = when (response.mfa) {
                "verify" -> Kind.Verify
                "enroll" -> Kind.Enroll
                else -> null
            }
            return if (token == null || kind == null) {
                null
            } else {
                MfaChallenge(kind, token, response.secret, response.otpauth?.takeIf(::isAuthenticatorUri))
            }
        }

        /** The server chooses the URI: only one opening an authenticator app is followed. */
        private fun isAuthenticatorUri(uri: String): Boolean = uri.startsWith("otpauth://", ignoreCase = true)
    }
}

/**
 * A login whose second factor was accepted, waiting to open its session, with the push
 * token sent with it (empty: none).
 */
data class VerifiedLogin(val token: String, val recoveryCodes: List<String>, val deviceToken: String = "")

/** The server needs a newer version of the app (`min_mobile_version` of `GET health`). */
class AppUpdateRequiredException : Exception("This server needs a newer version of the app")

/** Numeric comparison of dotted versions: "1.10" is after "1.9", "1.0" equals "1". */
fun compareVersions(left: String, right: String): Int {
    val a = left.split('.').map { it.toIntOrNull() ?: 0 }
    val b = right.split('.').map { it.toIntOrNull() ?: 0 }
    for (index in 0 until maxOf(a.size, b.size)) {
        val difference = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
        if (difference != 0) return difference
    }
    return 0
}

/** Whether the server needs a newer app than [appVersion]. */
fun ServerHealth.requiresUpdate(appVersion: String): Boolean =
    minMobileVersion?.takeIf { it.isNotBlank() }?.let { compareVersions(appVersion, it) < 0 } ?: false

/** Result of the test notification for one device (`POST device/push`). */
@Serializable
data class PushDeviceResult(val success: Boolean = false, val status: String? = null, val error: String? = null) {
    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

        /** The results keyed by device token; an empty JSON list when no device is registered. */
        fun parse(body: JsonElement): List<PushDeviceResult> = (body as? JsonObject)?.values?.mapNotNull {
            runCatching { json.decodeFromJsonElement(serializer(), it) }.getOrNull()
        }.orEmpty()
    }
}
