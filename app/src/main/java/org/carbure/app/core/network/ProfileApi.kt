package org.carbure.app.core.network

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.carbure.app.features.profile.model.MfaCode
import org.carbure.app.features.profile.model.MfaSetup
import org.carbure.app.features.profile.model.MfaStatus
import org.carbure.app.features.profile.model.MobileDevice
import org.carbure.app.features.profile.model.NotificationSettings
import org.carbure.app.features.profile.model.NotificationsUpdate
import org.carbure.app.features.profile.model.ProfileUpdate
import org.carbure.app.features.profile.model.RecoveryCodes
import org.carbure.app.features.profile.model.WebBrowser
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

/**
 * Routes of the account of the signed-in user (My profile of the portal). The values go in
 * a JSON body, never in the address: passwords and codes must not reach the logs of a proxy.
 */
@Suppress("TooManyFunctions") // One function per route of the server, as its API is
interface ProfileApi {

    /** The updated user, with `session` (the new token) after a change of their own password. */
    @PUT("user")
    suspend fun updateProfile(@Query("id") id: Int, @Body update: ProfileUpdate): JsonObject

    /** 404 on a server without the notification preferences. */
    @GET("user/notifications")
    suspend fun notifications(): NotificationSettings

    @PUT("user/notifications")
    suspend fun updateNotifications(@Body update: NotificationsUpdate): NotificationSettings

    /** 404 on a server without two-factor authentication. */
    @GET("user/mfa")
    suspend fun mfa(): MfaStatus

    @POST("user/mfa/setup")
    suspend fun setupMfa(): MfaSetup

    @POST("user/mfa/enable")
    suspend fun enableMfa(@Body code: MfaCode): RecoveryCodes

    @POST("user/mfa/recovery-codes")
    suspend fun renewRecoveryCodes(@Body code: MfaCode): RecoveryCodes

    @HTTP(method = "DELETE", path = "user/mfa", hasBody = true)
    suspend fun disableMfa(@Body code: MfaCode): JsonElement

    @GET("device")
    suspend fun devices(): List<MobileDevice>

    @DELETE("device")
    suspend fun deleteDevice(@Query("id") id: Int): JsonElement

    /** 404 on a server without the list of the browsers. */
    @GET("user/browser")
    suspend fun browsers(): List<WebBrowser>

    @DELETE("user/browser")
    suspend fun deleteBrowser(@Query("id") id: Int): JsonElement
}
