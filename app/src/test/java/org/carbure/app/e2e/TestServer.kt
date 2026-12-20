package org.carbure.app.e2e

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * The real Carbure server the compatibility tests run against: the server's e2e router
 * (`APP_ENV=e2e`), started by `e2e/run.sh` (see `e2e/README.md`).
 *
 * Its URL comes from the Gradle property `carbure.e2e.server`, given to the tests as a system
 * property, or from the `CARBURE_E2E_SERVER` environment variable (a run configuration of
 * Android Studio); without it the suite is skipped. The database is recreated with the
 * server's data set (`tests/e2e/server/seed.php`) before each test.
 *
 * Its requests set up the server, outside the code of the app.
 */
object TestServer {

    /** Users of the server's data set (password: `<username>-password`). */
    enum class User(val username: String) {
        /** Administrator. */
        Admin("admin"),

        /** Member of the household. */
        Marie("marie"),
        ;

        val password: String get() = "$username-password"
    }

    private const val SYSTEM_PROPERTY = "carbure.e2e.server"
    private const val ENVIRONMENT_KEY = "CARBURE_E2E_SERVER"
    private const val RESET_PATH = "__e2e/reset"
    private const val TIMEOUT_SECONDS = 30L
    private const val TOTP_PERIOD_SECONDS = 30L
    private const val TOTP_DIGITS = 1_000_000
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** Base URL of the API (`…/api/`), null when no test server is configured. */
    val baseUrl: String? = (
        System.getProperty(SYSTEM_PROPERTY)?.takeIf { it.isNotBlank() }
            ?: System.getenv(ENVIRONMENT_KEY)?.takeIf { it.isNotBlank() }
        )
        ?.let { if (it.endsWith("/")) it else "$it/" }

    val isConfigured: Boolean get() = baseUrl != null

    private val client = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json".toMediaType()

    // Data set

    /** Recreates the database with the data set. */
    fun reset() {
        send("GET", RESET_PATH)
    }

    /** Changes the role of [user] (`admin`, `member` or `viewer`), as an administrator. */
    fun setRole(role: String, user: User) {
        val token = token(User.Admin)
        val id = send("GET", "user", token)?.jsonArray
            ?.map { it.jsonObject }
            ?.firstOrNull { it["username"]?.jsonPrimitive?.content == user.username }
            ?.get("id")
            ?: error("User ${user.username} not found")
        send(
            "PUT",
            "user",
            token,
            buildJsonObject {
                put("id", id)
                put("role", role)
            },
        )
    }

    /** Requires the two-factor authentication of every user, as an administrator. */
    fun requireMfa() {
        send(
            "PUT",
            "system/config",
            token(User.Admin),
            buildJsonObject {
                putJsonObject("values") { put("mfa_required", true) }
            },
        )
    }

    // Two-factor codes

    /** Code of an authenticator app for [secret] (RFC 6238: SHA-1, 30 s, 6 digits). */
    fun totp(secret: String, epochSeconds: Long = System.currentTimeMillis() / 1_000): String {
        val counter = ByteBuffer.allocate(Long.SIZE_BYTES).putLong(epochSeconds / TOTP_PERIOD_SECONDS).array()
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(base32Decode(secret), "HmacSHA1")) }
        val hash = mac.doFinal(counter)
        val offset = hash.last().toInt() and 0x0f
        val value = ((hash[offset].toInt() and 0x7f) shl 24) or
            ((hash[offset + 1].toInt() and 0xff) shl 16) or
            ((hash[offset + 2].toInt() and 0xff) shl 8) or
            (hash[offset + 3].toInt() and 0xff)
        return "%06d".format(value % TOTP_DIGITS)
    }

    private fun base32Decode(value: String): ByteArray {
        var buffer = 0
        var bits = 0
        val bytes = mutableListOf<Byte>()
        for (character in value.uppercase()) {
            if (character == '=' || character == ' ') continue
            val index = BASE32_ALPHABET.indexOf(character)
            require(index >= 0) { "Invalid base32 secret" }
            buffer = (buffer shl 5) or index
            bits += 5
            if (bits >= 8) {
                bits -= 8
                bytes += (buffer shr bits and 0xff).toByte()
            }
        }
        return bytes.toByteArray()
    }

    // Requests

    /** Session token of [user], from a login without the second factor. */
    private fun token(user: User): String {
        val session = send(
            "POST",
            "user/login",
            body = buildJsonObject {
                put("username", user.username)
                put("password", user.password)
            },
        )
        return session?.jsonObject?.get("token")?.jsonPrimitive?.content ?: error("No session for ${user.username}")
    }

    /** Sends a JSON request to the test server, and gives its JSON answer. */
    private fun send(method: String, path: String, token: String? = null, body: JsonObject? = null): JsonElement? {
        val url = (baseUrl ?: error("No test server configured")) + path
        val request = Request.Builder()
            .url(url)
            .method(method, body?.toString()?.toRequestBody(jsonType))
            .apply { token?.let { header("Authorization", "Bearer $it") } }
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            check(response.isSuccessful) { "$method $path: ${response.code} $text" }
            return if (text.isBlank()) null else Json.parseToJsonElement(text)
        }
    }
}
