package arch.emip.ong.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import arch.emip.ong.eMIPApplication
import arch.emip.ong.storage.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Transparent gate activity — no visible UI.
 *
 * Flow:
 * 1. Not authenticated → Login direct (no biometric)
 * 2. Already unlocked → navigate through immediately
 * 3. Authenticated + locked → show biometric/PIN prompt immediately
 * 4. On success → Dashboard
 * 5. On cancel → stay (system Back exits the app)
 */
class LockScreenActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "LockScreenActivity"
    }

    private lateinit var tokenManager: TokenManager

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        tokenManager = TokenManager(this)

        if (eMIPApplication.isUnlocked) {
            navigateNext()
            return
        }

        lifecycleScope.launch {
            val isAuthenticated = withContext(Dispatchers.IO) { tokenManager.isAuthenticated() }
            if (!isAuthenticated) {
                Log.d(TAG, "User not authenticated — going to Login")
                goToLogin()
                return@launch
            }

            val isDemo = withContext(Dispatchers.IO) { tokenManager.isDemoUser() }
            if (isDemo) {
                eMIPApplication.unlock()
                navigateNext()
                return@launch
            }

            if (!canAuthenticate()) {
                Toast.makeText(this@LockScreenActivity, "Setează PIN/amprentă pe telefon pentru securitate.", Toast.LENGTH_LONG).show()
                eMIPApplication.unlock()
                navigateNext()
            } else {
                showBiometricPrompt()
            }
        }
    }

    private fun canAuthenticate(): Boolean {
        val result = BiometricManager.from(this).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun showBiometricPrompt() {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                Log.d(TAG, "Authentication succeeded")
                eMIPApplication.unlock()
                navigateNext()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                Log.d(TAG, "Authentication error: $errorCode - $errString")
                when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON -> {
                        // User cancelled — stay on activity, system Back will exit
                    }
                    BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                        Toast.makeText(
                            this@LockScreenActivity,
                            "Prea multe încercări. Așteaptă și încearcă din nou.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    else -> {
                        Toast.makeText(
                            this@LockScreenActivity,
                            "Eroare: $errString",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // Wrong fingerprint/face — system handles retry automatically
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("eMIP Arch")
            .setSubtitle("Confirmă-ți identitatea pentru acces securizat")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback)
            .authenticate(promptInfo)
    }

    private fun navigateNext() {
        lifecycleScope.launch {
            val isAuthenticated = withContext(Dispatchers.IO) { tokenManager.isAuthenticated() }
            val destination = if (isAuthenticated) DashboardActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this@LockScreenActivity, destination).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        }
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}
