package io.carbure.app.core.services

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores the login credentials used by biometric sign-in, encrypted with an AES key that
 * never leaves the Android Keystore: the counterpart of the iOS Keychain entries.
 */
@Singleton
class CredentialStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    data class Credentials(val username: String, val password: String)

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    val hasStoredCredentials: Boolean get() = getCredentials() != null

    fun saveCredentials(username: String, password: String): Boolean = try {
        prefs.edit {
            putString(Keys.USERNAME, encrypt(username))
            putString(Keys.PASSWORD, encrypt(password))
        }
        true
    } catch (error: GeneralSecurityException) {
        Log.e(TAG, "Unable to save credentials", error)
        false
    }

    fun getCredentials(): Credentials? = try {
        val username = prefs.getString(Keys.USERNAME, null)?.let(::decrypt)
        val password = prefs.getString(Keys.PASSWORD, null)?.let(::decrypt)
        if (username != null && password != null) Credentials(username, password) else null
    } catch (error: GeneralSecurityException) {
        Log.e(TAG, "Unable to read credentials", error)
        null
    } catch (error: IllegalArgumentException) {
        Log.e(TAG, "Stored credentials are corrupted", error)
        null
    }

    fun deleteCredentials() {
        prefs.edit {
            remove(Keys.USERNAME)
            remove(Keys.PASSWORD)
        }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val payload = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = payload.copyOfRange(0, IV_LENGTH)
        val cipherText = payload.copyOfRange(IV_LENGTH, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .build()
        )
        return generator.generateKey()
    }

    private object Keys {
        const val USERNAME = "carbure_username"
        const val PASSWORD = "carbure_password"
    }

    private companion object {
        const val TAG = "CredentialStore"
        const val FILE_NAME = "carbure_credentials"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "io.carbure.app.credentials"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val IV_LENGTH = 12
        const val TAG_LENGTH_BITS = 128
    }
}
