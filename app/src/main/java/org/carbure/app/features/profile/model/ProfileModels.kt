package org.carbure.app.features.profile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Body of `PUT user`: only the fields sent change. [currentPassword] is required to change
 * [password] or [email]; an empty [password] keeps the current one.
 */
@Serializable
data class ProfileUpdate(
    val email: String? = null,
    val firstname: String? = null,
    val lastname: String? = null,
    val language: String? = null,
    val password: String? = null,
    @SerialName("current_password") val currentPassword: String? = null,
)

/** Body of `GET user/mfa`: two-factor authentication of the signed-in user. */
@Serializable
data class MfaStatus(
    /** The database migration of the server is applied. */
    val available: Boolean = false,
    /** Enforced by the administrator. */
    val required: Boolean = false,
    val enabled: Boolean = false,
    @SerialName("recovery_codes_left") val recoveryCodesLeft: Int = 0,
)

/** Body of `POST user/mfa/setup`: the secret to add to the authenticator app. */
@Serializable
data class MfaSetup(val secret: String, val otpauth: String? = null)

/** Recovery codes of `POST user/mfa/enable` and `POST user/mfa/recovery-codes`, shown once. */
@Serializable
data class RecoveryCodes(@SerialName("recovery_codes") val codes: List<String> = emptyList())

/** A code of the authenticator app, or a recovery code to disable two-factor authentication. */
@Serializable
data class MfaCode(val code: String)

/** A device of `GET device`: a mobile app signed in with the account. */
@Serializable
data class MobileDevice(
    val id: Int,
    val name: String? = null,
    /** Push token; null when the app sent none: no notification reaches it. */
    val token: String? = null,
    val platform: String? = null,
    val lastLogin: String? = null,
    val model: String? = null,
    @SerialName("os_version") val osVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
)

/** A web browser of `GET user/browser`, from which the user signed in to the portal. */
@Serializable
data class WebBrowser(
    val id: Int,
    /** User-Agent of the browser. */
    val label: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("last_login") val lastLogin: String? = null,
)
