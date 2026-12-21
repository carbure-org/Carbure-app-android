package org.carbure.app.core.network

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.carbure.app.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** Provides the HTTP stack: the JSON settings, the OkHttp client with its interceptors, and Retrofit. */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val TIMEOUT_SECONDS = 30L

    /** Lenient JSON: unknown fields are ignored and invalid values take their defaults, so a newer server does not break the app. */
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }

    /** The client of every request: change markers, server URL, bearer token and read-only detection, with the requests logged in debug builds. */
    @Provides
    @Singleton
    fun provideOkHttpClient(
        changeInterceptor: ChangeInterceptor,
        baseUrlInterceptor: BaseUrlInterceptor,
        httpsUpgradeInterceptor: HttpsUpgradeInterceptor,
        authInterceptor: AuthInterceptor,
        readOnlyInterceptor: ReadOnlyInterceptor,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .addInterceptor(changeInterceptor)
            .addInterceptor(baseUrlInterceptor)
            .addInterceptor(httpsUpgradeInterceptor)
            .addInterceptor(authInterceptor)
            .addInterceptor(readOnlyInterceptor)
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
            )
        }
        return builder.build()
    }

    /** The API, whose relative paths [BaseUrlInterceptor] resolves against the configured server. */
    @Provides
    @Singleton
    fun provideCarbureApi(retrofit: Retrofit): CarbureApi = retrofit.create(CarbureApi::class.java)

    /** The routes of the account of the signed-in user. */
    @Provides
    @Singleton
    fun provideProfileApi(retrofit: Retrofit): ProfileApi = retrofit.create(ProfileApi::class.java)

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(CarbureApi.PLACEHOLDER_BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
