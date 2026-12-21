package org.carbure.app

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.profile.model.Channels
import org.carbure.app.features.profile.model.MfaCode
import org.carbure.app.features.profile.model.MfaSetup
import org.carbure.app.features.profile.model.MfaStatus
import org.carbure.app.features.profile.model.MobileDevice
import org.carbure.app.features.profile.model.NotificationSettings
import org.carbure.app.features.profile.model.NotificationsUpdate
import org.carbure.app.features.profile.model.ProfileUpdate
import org.carbure.app.features.profile.model.RecoveryCodes
import org.carbure.app.features.profile.model.WebBrowser

/**
 * The routes of the account answering from memory, as the server would. Each call is
 * recorded in [calls], and fails with the exception of [failures] under its name.
 */
class FakeProfileApi : ProfileApi {
    val calls = mutableListOf<String>()
    val failures = mutableMapOf<String, Exception>()

    var profile = UserProfile(id = 7, username = "marie", firstname = "Marie", email = "marie@example.org", language = "fr")

    /** The new token the server gives after a change of the password. */
    var newToken: String? = "renewed"
    val profileUpdates = mutableListOf<ProfileUpdate>()

    var notifications = NotificationSettings(
        preferences = mapOf("sync" to Channels(), "expense" to Channels(), "budget" to Channels(push = false)),
        smtp = true,
        address = "marie@example.org",
        emailAvailable = true,
        pushAvailable = true,
        alertThreshold = 200.0,
        budgetAll = true,
        budgetThresholds = listOf(),
    )
    val notificationUpdates = mutableListOf<NotificationsUpdate>()

    var mfa = MfaStatus(available = true)
    var codes = listOf("code-1", "code-2")
    var devices = listOf<MobileDevice>()
    var browsers = listOf<WebBrowser>()

    private fun call(name: String, vararg args: Any?) {
        calls += listOf(name, *args).joinToString(" ")
        failures[name]?.let { throw it }
    }

    override suspend fun updateProfile(id: Int, update: ProfileUpdate): JsonObject {
        call("updateProfile", id)
        profileUpdates += update
        profile = profile.copy(
            email = update.email ?: profile.email,
            firstname = update.firstname ?: profile.firstname,
            lastname = update.lastname ?: profile.lastname,
            language = update.language ?: profile.language,
        )
        return buildJsonObject {
            put("id", profile.id)
            put("username", profile.username)
            put("firstname", profile.firstname)
            put("lastname", profile.lastname)
            put("email", profile.email)
            put("language", profile.language)
            newToken?.takeIf { update.password != null }?.let { put("session", JsonObject(mapOf("token" to JsonPrimitive(it)))) }
        }
    }

    override suspend fun notifications(): NotificationSettings {
        call("notifications")
        return notifications
    }

    override suspend fun updateNotifications(update: NotificationsUpdate): NotificationSettings {
        call("updateNotifications")
        notificationUpdates += update
        notifications = notifications.copy(
            preferences = notifications.preferences + update.preferences.orEmpty().mapValues { (kind, channels) ->
                val current = notifications.preferences[kind] ?: Channels()
                Channels(channels["push"] ?: current.push, channels["email"] ?: current.email)
            },
            budgetThreshold = update.budgetThreshold ?: notifications.budgetThreshold,
            alertThreshold = update.alertThreshold?.let { it.toDoubleOrNull() } ?: notifications.alertThreshold.takeIf { update.alertThreshold == null },
            budgetAll = update.budgetAll ?: notifications.budgetAll,
            budgetThresholds = update.budgetThresholds ?: notifications.budgetThresholds,
        )
        return notifications
    }

    override suspend fun mfa(): MfaStatus {
        call("mfa")
        return mfa
    }

    override suspend fun setupMfa(): MfaSetup {
        call("setupMfa")
        return MfaSetup("SECRET", "otpauth://totp/Carbure:marie?secret=SECRET")
    }

    override suspend fun enableMfa(code: MfaCode): RecoveryCodes {
        call("enableMfa", code.code)
        mfa = mfa.copy(enabled = true, recoveryCodesLeft = codes.size)
        return RecoveryCodes(codes)
    }

    override suspend fun renewRecoveryCodes(code: MfaCode): RecoveryCodes {
        call("renewRecoveryCodes", code.code)
        return RecoveryCodes(codes)
    }

    override suspend fun disableMfa(code: MfaCode): JsonElement {
        call("disableMfa", code.code)
        mfa = mfa.copy(enabled = false, recoveryCodesLeft = 0)
        return JsonObject(mapOf("enabled" to JsonPrimitive(false)))
    }

    override suspend fun devices(): List<MobileDevice> {
        call("devices")
        return devices
    }

    override suspend fun deleteDevice(id: Int): JsonElement {
        call("deleteDevice", id)
        devices = devices.filterNot { it.id == id }
        return JsonPrimitive(true)
    }

    override suspend fun browsers(): List<WebBrowser> {
        call("browsers")
        return browsers
    }

    override suspend fun deleteBrowser(id: Int): JsonElement {
        call("deleteBrowser", id)
        browsers = browsers.filterNot { it.id == id }
        return JsonPrimitive(true)
    }
}
