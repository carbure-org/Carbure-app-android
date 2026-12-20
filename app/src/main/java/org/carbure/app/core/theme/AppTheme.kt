package org.carbure.app.core.theme

import kotlinx.serialization.Serializable

/** Display theme of the user, shared with the web portal (`theme` of the user profile). */
enum class AppTheme(val apiValue: String) {
    /** Follows the light or dark appearance of the system. */
    System("system"),
    Light("light"),
    Dark("dark"),
    ;

    /** Whether the dark colour scheme applies, given the appearance of the system. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        /** The theme named [value], or null when the server does not send a known one. */
        fun fromApi(value: String?): AppTheme? = entries.firstOrNull { it.apiValue == value }
    }
}

/**
 * The part of `GET user/me` the app uses; [theme] is absent on servers without themes, and
 * [role] (`admin`, `member` or `viewer`) on servers without roles (before 1.14.0).
 */
@Serializable
data class UserProfile(
    val id: Int,
    val theme: String? = null,
    val role: String? = null,
    val username: String? = null,
    val firstname: String? = null,
    val lastname: String? = null,
    val email: String? = null,
    /** Language of the portal, the notifications and the emails. */
    val language: String? = null,
) {
    /** First and last names, or the username without them. */
    val displayName: String
        get() = listOfNotNull(firstname, lastname).filter { it.isNotBlank() }.joinToString(" ").ifEmpty {
            username.orEmpty()
        }
}
