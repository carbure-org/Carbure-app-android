package org.carbure.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.features.transaction.model.RecurringSeries
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.features.trend.model.TrendRow
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Carbure REST API. Paths are relative: [BaseUrlInterceptor] resolves them against the
 * server URL configured at request time, so changing it in the settings needs no restart.
 *
 * Mutations take their parameters in the query string, as the server expects.
 */
@Suppress("TooManyFunctions") // One function per route of the server, as its API is
interface CarbureApi {

    /** Opens a session, or answers with a two-factor challenge. */
    @POST("user/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    /** Push token received after the login or renewed by Firebase (server 1.11.0 and later). */
    @POST("device")
    suspend fun registerDevice(@Body device: DeviceInfo): JsonElement

    /** Second step of a two-factor login. */
    @POST("user/login/mfa")
    suspend fun loginMfa(@Body request: MfaLoginRequest): LoginResponse

    /** Public: version of the server and lowest version of the app it supports. */
    @GET("health")
    suspend fun health(): ServerHealth

    /** [health] of a server given by its absolute [url], e.g. typed on the login screen before being saved. */
    @GET
    suspend fun healthAt(@Url url: String): ServerHealth

    /** Version of every kind of data, by name (server 1.11.0 and later, 404 before). */
    @GET("changes")
    suspend fun changes(): Map<String, ChangeMarker>

    /** Totals of [months] months, the last one [offset] months before the current one. */
    @GET("budget/trends")
    suspend fun trends(@Query("months") months: Int, @Query("offset") offset: Int = 0): List<TrendRow>

    /** Transactions of a month. */
    @GET("transaction")
    suspend fun transactions(@Query("month") month: Int, @Query("year") year: Int): List<Transaction>

    /** Every category, the sub-categories included. */
    @GET("category")
    suspend fun categories(): List<Category>

    /**
     * Budgets of a month: of the top-level categories, or of the children of [category]. With
     * [own], also an item for the transactions put on [category] itself, if any.
     */
    @GET("budget")
    suspend fun budgets(
        @Query("month") month: Int,
        @Query("year") year: Int,
        @Query("category") category: Int? = null,
        @Query("own") own: Boolean? = null,
    ): List<Budget>

    /** Spending highlights of a month. */
    @GET("budget/insights")
    suspend fun insights(@Query("month") month: Int, @Query("year") year: Int): List<Insight>

    /** Recurring series of a month, received or expected (Carbure 1.0.5). */
    @GET("transaction/recurring")
    suspend fun recurringTransactions(@Query("month") month: Int, @Query("year") year: Int): List<RecurringSeries>

    /** Marks a transaction as checked. */
    @PUT("transaction/pointed")
    suspend fun pointTransaction(@Query("id") id: Int)

    /** Moves a transaction to another category; the server also points it. */
    @PUT("transaction/category")
    suspend fun updateTransactionCategory(@Query("id") id: Int, @Query("category") category: Int)

    /** Whether the budgets of the previous month can be copied to this one (server 1.12.0 and later). */
    @GET("budget/copy")
    suspend fun budgetCopyStatus(@Query("month") month: Int, @Query("year") year: Int): BudgetCopyStatus

    /** Copies the budgets of the previous month; with [overwrite], over those already set. */
    @POST("budget/copy")
    suspend fun copyBudgets(
        @Query("month") month: Int,
        @Query("year") year: Int,
        @Query("overwrite") overwrite: Boolean,
    ): JsonElement

    /** Sets the budget of a category for a month. */
    @POST("budget")
    suspend fun createBudget(
        @Query("month") month: Int,
        @Query("year") year: Int,
        @Query("amount") amount: Double,
        @Query("category") category: Int,
        @Query("note") note: String?,
    )

    /** Profile of the signed-in user, with the display theme chosen in the app or the portal. */
    @GET("user/me")
    suspend fun profile(): UserProfile

    /** Saves the display theme of the user (409 until its database migration is applied). */
    @PUT("user")
    suspend fun updateTheme(@Query("id") id: Int, @Query("theme") theme: String): JsonElement

    /** Result of each device, by token; an empty JSON list when none is registered. */
    @POST("device/push")
    suspend fun sendTestPush(): JsonElement

    companion object {
        /** Placeholder host rewritten by [BaseUrlInterceptor]. */
        const val PLACEHOLDER_BASE_URL = "http://carbure.invalid/"

        /** Event stream of the bank synchronisation, read by the bank sync screen without Retrofit. */
        const val BANK_SYNC_PATH = "bank/sync"
    }
}

/**
 * Body of `POST user/login`. [mfa] tells the server that the app can answer a two-factor
 * challenge; without it, a user who must give a code is refused (403).
 */
@Serializable
data class LoginRequest(val username: String, val password: String, val device: DeviceInfo, val mfa: Boolean)

/**
 * Device registered at login, or by `POST device` once signed in, for the push
 * notifications (FCM token), with its model and versions shown in "My devices".
 */
@Serializable
data class DeviceInfo(
    val name: String,
    val token: String,
    val platform: String,
    val model: String? = null,
    @SerialName("os_version") val osVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
) {
    companion object {
        const val PLATFORM = "android"
    }
}

/** Body of `POST user/login/mfa`: the code answering the challenge of [mfaToken]. */
@Serializable
data class MfaLoginRequest(@SerialName("mfa_token") val mfaToken: String, val code: String, val device: DeviceInfo)

/** Body of `POST user/login` and `POST user/login/mfa`: the session, or a two-factor challenge. */
@Serializable
data class LoginResponse(
    val token: String? = null,
    val mfa: String? = null,
    @SerialName("mfa_token") val mfaToken: String? = null,
    val secret: String? = null,
    val otpauth: String? = null,
    @SerialName("recovery_codes") val recoveryCodes: List<String> = emptyList(),
)

/** A kind of data in `GET changes`. */
@Serializable
data class ChangeMarker(val version: Int = 0)

/** Body of `GET budget/copy`. */
@Serializable
data class BudgetCopyStatus(val copyable: Boolean = false)

/** First server with the note of the budgets. */
private const val BUDGET_NOTES_VERSION = "1.13.0"

/** First server listing the transactions put on a parent category itself. */
private const val OWN_TRANSACTIONS_VERSION = "1.13.0"

/** Lowest version of the server the app works with, as on iOS: the two-factor login arrived with it. */
const val MINIMUM_SERVER_VERSION = "1.5.0"

/** Body of `GET health`. */
@Serializable
data class ServerHealth(
    val version: String? = null,
    @SerialName("min_mobile_version") val minMobileVersion: String? = null,
    /** ISO 4217 code of the amounts, absent from the servers before this setting. */
    val currency: String? = null,
) {
    /**
     * Whether the server has the note of the budgets. An older one does not ignore a parameter
     * it does not know: it refuses the request.
     */
    val hasBudgetNotes: Boolean get() = isAtLeast(BUDGET_NOTES_VERSION)

    /** Whether the server can list, with the sub-budgets, the transactions put on the parent itself. */
    val hasOwnTransactions: Boolean get() = isAtLeast(OWN_TRANSACTIONS_VERSION)

    /**
     * Whether the server is older than the app supports. One run from its sources says `dev`: it is
     * then recognized by `min_mobile_version`, answered since 1.5.0.
     */
    val isTooOld: Boolean
        get() {
            val release = version.orEmpty().removePrefix("v")
            val hasNumber = release.firstOrNull()?.isDigit() == true
            return if (hasNumber) compareVersions(release, MINIMUM_SERVER_VERSION) < 0 else minMobileVersion == null
        }

    /** A server run from its sources (`dev`, no number) is the latest; one without a version is the oldest. */
    private fun isAtLeast(minimum: String): Boolean {
        val release = version.orEmpty().removePrefix("v")
        return release.isNotEmpty() && (!release.first().isDigit() || compareVersions(release, minimum) >= 0)
    }
}
