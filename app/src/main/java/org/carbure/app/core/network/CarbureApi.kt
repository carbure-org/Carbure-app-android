package io.carbure.app.core.network

import io.carbure.app.features.budget.model.Budget
import io.carbure.app.features.category.model.Category
import io.carbure.app.features.insight.model.Insight
import io.carbure.app.features.transaction.model.Transaction
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

/**
 * Carbure REST API. Paths are relative: [BaseUrlInterceptor] resolves them against the
 * server URL configured at request time, so changing it in the settings needs no restart.
 *
 * Mutations take their parameters in the query string, as the server expects.
 */
interface CarbureApi {

    @POST("user/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @GET("transaction")
    suspend fun transactions(
        @Query("month") month: Int,
        @Query("year") year: Int,
    ): List<Transaction>

    @GET("category")
    suspend fun categories(): List<Category>

    @GET("budget")
    suspend fun budgets(
        @Query("month") month: Int,
        @Query("year") year: Int,
        @Query("category") category: Int? = null,
    ): List<Budget>

    @GET("budget/insights")
    suspend fun insights(
        @Query("month") month: Int,
        @Query("year") year: Int,
    ): List<Insight>

    @PUT("transaction/pointed")
    suspend fun pointTransaction(@Query("id") id: Int)

    @PUT("transaction/category")
    suspend fun updateTransactionCategory(
        @Query("id") id: Int,
        @Query("category") category: Int,
    )

    @POST("budget")
    suspend fun createBudget(
        @Query("month") month: Int,
        @Query("year") year: Int,
        @Query("amount") amount: Double,
        @Query("category") category: Int,
    )

    @POST("device/push")
    suspend fun sendTestPush()

    companion object {
        /** Placeholder host rewritten by [BaseUrlInterceptor]. */
        const val PLACEHOLDER_BASE_URL = "http://carbure.invalid/"

        const val BANK_SYNC_PATH = "bank/sync"
    }
}

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    val device: DeviceInfo,
) {
    @Serializable
    data class DeviceInfo(val name: String, val token: String)
}

@Serializable
data class LoginResponse(val token: String)
