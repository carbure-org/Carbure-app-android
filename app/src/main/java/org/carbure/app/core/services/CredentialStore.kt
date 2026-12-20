package org.carbure.app.core.services

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.GeneralSecurityException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.spec.MGF1ParameterSpec
import javax.crypto.Cipher
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores the login credentials used by biometric sign-in: the counterpart of the iOS
 * Keychain entries. The credentials are bound to the server they were typed for.
 */
interface CredentialStore {
    data class Credentials(val username: String, val password: String, val server: String)

    /** Credentials whose password is still encrypted, waiting for the biometric prompt. */
    data class LockedCredentials(val username: String, val server: String, val cipher: Cipher)

    val hasStoredCredentials: Boolean

    /** Saving needs no authentication, only reading does; false when it failed. */
    fun saveCredentials(username: String, password: String, server: String): Boolean

    /**
     * The stored credentials with a cipher ready to decrypt the password once the user has
     * authenticated; `null` when there are none, or when they can no longer be decrypted
     * (they are then forgotten).
     */
    fun lockedCredentials(): LockedCredentials?

    /** Decrypts the password with the cipher of [locked], authorized by the biometric prompt. */
    fun unlock(locked: LockedCredentials, cipher: Cipher): Credentials?

    /** Forgets the saved credentials. */
    fun deleteCredentials()
}

/**
 * [CredentialStore] of the Android Keystore: the password is encrypted with an RSA key whose
 * private key only decrypts after a strong biometric authentication of this very operation
 * (the cipher of [lockedCredentials] goes in the `BiometricPrompt`), so no code can read it
 * without the user's finger or face.
 */
@Singleton
class KeystoreCredentialStore @Inject constructor(@ApplicationContext context: Context) : CredentialStore {
    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    init {
        // Encrypted by a key that did not require the biometrics: never trusted again
        if (prefs.contains(Keys.LEGACY_USERNAME)) deleteCredentials()
        try {
            keyStore().deleteEntry(LEGACY_KEY_ALIAS)
        } catch (error: GeneralSecurityException) {
            Log.w(TAG, "Unable to delete the former credentials key", error)
        }
    }

    override val hasStoredCredentials: Boolean
        get() = prefs.contains(Keys.PASSWORD) && prefs.contains(Keys.USERNAME) && prefs.contains(Keys.SERVER)

    /** Encrypts with the public key: saving needs no authentication, only reading does. */
    override fun saveCredentials(username: String, password: String, server: String): Boolean = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, publicKey(), OAEP_SPEC)
        val encrypted = Base64.encodeToString(cipher.doFinal(password.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        prefs.edit {
            putString(Keys.USERNAME, username)
            putString(Keys.SERVER, server)
            putString(Keys.PASSWORD, encrypted)
        }
        true
    } catch (error: GeneralSecurityException) {
        Log.e(TAG, "Unable to save credentials", error)
        false
    } catch (noBiometrics: IllegalStateException) {
        Log.e(TAG, "No biometrics enrolled: credentials not saved", noBiometrics)
        false
    }

    /** `null` also when the key was invalidated by a new fingerprint or face. */
    override fun lockedCredentials(): CredentialStore.LockedCredentials? {
        val username = prefs.getString(Keys.USERNAME, null)
        val server = prefs.getString(Keys.SERVER, null)
        if (username == null || server == null || !prefs.contains(Keys.PASSWORD)) return null
        return try {
            val privateKey = keyStore().getKey(KEY_ALIAS, null) as? PrivateKey
            if (privateKey == null) {
                deleteCredentials()
                null
            } else {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, privateKey, OAEP_SPEC)
                CredentialStore.LockedCredentials(username, server, cipher)
            }
        } catch (invalidated: KeyPermanentlyInvalidatedException) {
            Log.w(TAG, "Biometrics changed: saved credentials forgotten", invalidated)
            deleteCredentials()
            null
        } catch (error: GeneralSecurityException) {
            Log.e(TAG, "Unable to read credentials", error)
            null
        }
    }

    override fun unlock(locked: CredentialStore.LockedCredentials, cipher: Cipher): CredentialStore.Credentials? = try {
        val encrypted = prefs.getString(Keys.PASSWORD, null) ?: return null
        val password = String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), Charsets.UTF_8)
        CredentialStore.Credentials(locked.username, password, locked.server)
    } catch (error: GeneralSecurityException) {
        Log.e(TAG, "Unable to decrypt credentials", error)
        null
    } catch (error: IllegalArgumentException) {
        Log.e(TAG, "Stored credentials are corrupted", error)
        null
    }

    override fun deleteCredentials() {
        prefs.edit {
            remove(Keys.USERNAME)
            remove(Keys.PASSWORD)
            remove(Keys.SERVER)
            remove(Keys.LEGACY_USERNAME)
            remove(Keys.LEGACY_PASSWORD)
        }
        try {
            keyStore().deleteEntry(KEY_ALIAS)
        } catch (error: GeneralSecurityException) {
            Log.w(TAG, "Unable to delete the credentials key", error)
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun publicKey(): java.security.PublicKey {
        keyStore().getCertificate(KEY_ALIAS)?.let { return it.publicKey }

        val builder = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(KEY_SIZE_BITS)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, ANDROID_KEYSTORE)
        generator.initialize(builder.build())
        return generator.generateKeyPair().public
    }

    private object Keys {
        const val USERNAME = "username"
        const val PASSWORD = "password"
        const val SERVER = "server"
        const val LEGACY_USERNAME = "carbure_username"
        const val LEGACY_PASSWORD = "carbure_password"
    }

    private companion object {
        const val TAG = "CredentialStore"
        const val FILE_NAME = "carbure_credentials"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "org.carbure.app.credentials.biometric"
        const val LEGACY_KEY_ALIAS = "org.carbure.app.credentials"
        const val TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
        const val KEY_SIZE_BITS = 2048

        /** The Keystore only supports SHA-1 for MGF1 of the private key. */
        val OAEP_SPEC = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA1, PSource.PSpecified.DEFAULT)
    }
}
