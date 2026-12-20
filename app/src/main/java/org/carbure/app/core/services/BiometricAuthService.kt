package org.carbure.app.core.services

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.crypto.Cipher
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Biometric failures, mapped from the `BiometricPrompt` error codes. */
sealed class BiometricException : Exception() {
    data object NotAvailable : BiometricException()
    data object NotEnrolled : BiometricException()
    data object Cancelled : BiometricException()
    data class Failed(val reason: String) : BiometricException()
}

/** Strong biometric authentication (fingerprint, face) of one Keystore operation. */
interface BiometricAuthService {
    val isBiometricAvailable: Boolean

    /**
     * Shows the system prompt and returns [cipher] once the user is recognised, authorized
     * for one operation with the Keystore key it was initialised with.
     *
     * @throws BiometricException when the prompt cannot be shown or is dismissed.
     */
    suspend fun authenticate(activity: FragmentActivity, title: String, negativeButton: String, cipher: Cipher): Cipher
}

/** [BiometricAuthService] wrapping `BiometricPrompt` behind a suspending call. */
@Singleton
class SystemBiometricAuthService @Inject constructor(@ApplicationContext private val context: Context) :
    BiometricAuthService {
    override val isBiometricAvailable: Boolean
        get() = BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

    override suspend fun authenticate(
        activity: FragmentActivity,
        title: String,
        negativeButton: String,
        cipher: Cipher,
    ): Cipher {
        when (BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Unit
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> throw BiometricException.NotEnrolled
            else -> throw BiometricException.NotAvailable
        }

        return suspendCancellableCoroutine { continuation ->
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (!continuation.isActive) return
                    val authorized = result.cryptoObject?.cipher
                    if (authorized != null) {
                        continuation.resume(authorized)
                    } else {
                        continuation.resumeWithException(BiometricException.Failed("No authorized cipher"))
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (!continuation.isActive) return
                    continuation.resumeWithException(mapError(errorCode, errString))
                }
            }

            val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setNegativeButtonText(negativeButton)
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()

            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
            continuation.invokeOnCancellation { prompt.cancelAuthentication() }
        }
    }

    private fun mapError(code: Int, message: CharSequence): BiometricException = when (code) {
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED,
        -> BiometricException.Cancelled

        BiometricPrompt.ERROR_NO_BIOMETRICS -> BiometricException.NotEnrolled

        BiometricPrompt.ERROR_HW_NOT_PRESENT,
        BiometricPrompt.ERROR_HW_UNAVAILABLE,
        -> BiometricException.NotAvailable

        else -> BiometricException.Failed(message.toString())
    }
}
