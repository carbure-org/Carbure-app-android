package org.carbure.app.device

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.carbure.app.core.services.KeystoreCredentialStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The credentials of the biometric sign-in in the Android Keystore of the device: the password
 * is never stored in clear, and its key only exists with an enrolled strong biometric.
 */
@RunWith(AndroidJUnit4::class)
class KeystoreCredentialStoreTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = context.getSharedPreferences("carbure_credentials", Context.MODE_PRIVATE)
    private val hasBiometrics =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    @Test
    fun withoutAnEnrolledBiometricNothingIsSaved() {
        assumeTrue("A biometric is enrolled on this device", !hasBiometrics)
        val store = KeystoreCredentialStore(context)

        assertFalse(store.saveCredentials("alice", "secret", "https://budget.example.org/api/"))

        assertFalse(store.hasStoredCredentials)
        assertNull(store.lockedCredentials())
        assertTrue(prefs.all.values.none { it == "secret" })
    }

    @Test
    fun withAnEnrolledBiometricThePasswordIsEncryptedAndWaitsForThePrompt() {
        assumeTrue("No biometric enrolled on this device", hasBiometrics)
        val store = KeystoreCredentialStore(context)

        assertTrue(store.saveCredentials("alice", "secret", "https://budget.example.org/api/"))

        assertTrue(store.hasStoredCredentials)
        assertTrue(prefs.all.values.none { it == "secret" })
        assertNotNull(store.lockedCredentials())
        store.deleteCredentials()
        assertFalse(store.hasStoredCredentials)
    }

    @Test
    fun credentialsWithoutTheirKeyAreForgotten() {
        prefs.edit {
            putString("username", "alice")
            putString("server", "https://budget.example.org/api/")
            putString("password", "c2VjcmV0")
        }
        val store = KeystoreCredentialStore(context)

        assertNull(store.lockedCredentials())
        assertFalse(store.hasStoredCredentials)
    }

    @Test
    fun credentialsOfTheFormerKeySavedWithoutBiometricsAreDeletedAtStart() {
        prefs.edit {
            putString("carbure_username", "alice")
            putString("carbure_password", "secret")
        }

        KeystoreCredentialStore(context)

        assertTrue(prefs.all.isEmpty())
    }
}
