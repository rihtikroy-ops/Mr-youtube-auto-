package com.example.data.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest

object AdminAuthManager {
    private const val ADMIN_EMAIL_NORMALIZED = "sajanrana602@gmail.com"
    // SHA-256 hex digest of admin password (never log or expose password plaintext)
    private const val ADMIN_PASSWORD_SHA256 = "cfaece144a22c8643ba0cb26f8dddd15edeb2544ba46f2bf9b618c28903c306b"

    enum class BiometricSupport {
        READY,
        NONE_ENROLLED,
        UNAVAILABLE,
    }

    fun verifyCredentials(username: String, password: String): Boolean {
        val emailOk = username.trim().equals(ADMIN_EMAIL_NORMALIZED, ignoreCase = true)
        if (!emailOk || password.isEmpty()) return false
        val actualDigest = sha256Bytes(password.toByteArray(Charsets.UTF_8))
        val expectedDigest = hexToBytes(ADMIN_PASSWORD_SHA256)
        return MessageDigest.isEqual(actualDigest, expectedDigest)
    }

    fun expectedEmailHint(): String = ADMIN_EMAIL_NORMALIZED

    fun checkBiometricSupport(context: Context): BiometricSupport {
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return when (manager.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricSupport.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricSupport.NONE_ENROLLED
            else -> BiometricSupport.UNAVAILABLE
        }
    }

    fun authenticateWithBiometric(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Biometric did not match. Try again or use Admin login.")
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Premium Admin Vault")
            .setSubtitle("Unlock full architecture & automation controls")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            .build()
        prompt.authenticate(promptInfo)
    }

    internal fun sha256Bytes(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            out[i] = clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }
}
