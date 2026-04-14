package arch.emip.ong.activities

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import arch.emip.ong.R
import arch.emip.ong.repository.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 2FA Code Verification screen — equivalent to TwoFactorVerify.vue
 *
 * Flow:
 * 1. Show 6-digit code input
 * 2. Auto-focus between digits, paste support
 * 3. On submit → AuthRepository.verifyTwoFactor()
 * 4. On success → show success message → navigate to DashboardActivity
 * 5. Resend code option
 */
class Verify2FAActivity : AppCompatActivity() {

    private lateinit var authRepository: AuthRepository

    // UI elements
    private lateinit var subtitleText: TextView
    private lateinit var codeInputs: List<EditText>
    private lateinit var verifyButton: Button
    private lateinit var verifyProgress: ProgressBar
    private lateinit var errorLayout: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var successLayout: LinearLayout
    private lateinit var successText: TextView
    private lateinit var resendButton: TextView
    private lateinit var backToLogin: TextView

    private var sessionId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_verify_2fa11)

        authRepository = AuthRepository(this)

        initViews()
        loadSessionData()
        setupCodeInputs()
        setupListeners()
    }

    private fun initViews() {
        subtitleText = findViewById(R.id.subtitleText)
        verifyButton = findViewById(R.id.verifyButton)
        verifyProgress = findViewById(R.id.verifyProgress)
        errorLayout = findViewById(R.id.errorLayout)
        errorText = findViewById(R.id.errorText)
        successLayout = findViewById(R.id.successLayout)
        successText = findViewById(R.id.successText)
        resendButton = findViewById(R.id.resendButton)
        backToLogin = findViewById(R.id.backToLogin)

        codeInputs = listOf(
            findViewById(R.id.code1),
            findViewById(R.id.code2),
            findViewById(R.id.code3),
            findViewById(R.id.code4),
            findViewById(R.id.code5),
            findViewById(R.id.code6)
        )
    }

    /**
     * Load session data and update subtitle with destination info.
     */
    private fun loadSessionData() {
        lifecycleScope.launch {
            sessionId = authRepository.tokenManager.getTwoFactorSessionId()
            val method = authRepository.tokenManager.getTwoFactorMethod()
            val destination = authRepository.tokenManager.getTwoFactorDestination()

            if (sessionId == null) {
                navigateToLogin("Sesiune expirată", "Te rog autentifică-te din nou.")
                return@launch
            }

            // Update subtitle: "Codul a fost trimis prin Email la em***@ex.com"
            if (method != null && destination != null) {
                val methodText = if (method == "sms") "SMS" else "Email"
                subtitleText.text = "Codul a fost trimis prin $methodText la $destination"
            }
        }
    }

    /**
     * Setup 6-digit code input with auto-focus between fields.
     * Equivalent to the OTP input behavior in TwoFactorVerify.vue.
     */
    private fun setupCodeInputs() {
        for (i in codeInputs.indices) {
            val input = codeInputs[i]

            input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

                override fun afterTextChanged(s: Editable?) {
                    val text = s?.toString() ?: ""

                    // Handle paste — distribute digits across inputs
                    if (text.length > 1) {
                        val digits = text.filter { it.isDigit() }
                        for (j in digits.indices) {
                            if (i + j < codeInputs.size) {
                                codeInputs[i + j].setText(digits[j].toString())
                            }
                        }
                        // Focus on next empty or last filled
                        val focusIdx = (i + digits.length).coerceAtMost(codeInputs.size - 1)
                        codeInputs[focusIdx].requestFocus()
                        codeInputs[focusIdx].setSelection(codeInputs[focusIdx].text.length)
                        return
                    }

                    // Single digit — move to next
                    if (text.length == 1 && i < codeInputs.size - 1) {
                        codeInputs[i + 1].requestFocus()
                    }

                    // Check if all filled → enable verify button
                    updateVerifyButtonState()
                }
            })

            // Handle backspace — move to previous input
            input.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_DEL && event.action == KeyEvent.ACTION_DOWN) {
                    if (input.text.isEmpty() && i > 0) {
                        codeInputs[i - 1].requestFocus()
                        codeInputs[i - 1].setText("")
                        return@setOnKeyListener true
                    }
                }
                false
            }
        }

        // Auto-focus first input
        codeInputs[0].requestFocus()
    }

    private fun updateVerifyButtonState() {
        val allFilled = codeInputs.all { it.text.isNotEmpty() }
        verifyButton.isEnabled = allFilled
    }

    private fun getCode(): String {
        return codeInputs.joinToString("") { it.text.toString() }
    }

    private fun clearCode() {
        codeInputs.forEach { it.setText("") }
        codeInputs[0].requestFocus()
        verifyButton.isEnabled = false
    }

    private fun setupListeners() {
        verifyButton.setOnClickListener { verifyCode() }

        resendButton.setOnClickListener { resendCode() }

        backToLogin.setOnClickListener {
            lifecycleScope.launch {
                authRepository.tokenManager.clearTwoFactorData()
            }
            navigateToLogin(null, null)
        }
    }

    /**
     * Verify the 6-digit code.
     * Calls AuthRepository.verifyTwoFactor().
     */
    private fun verifyCode() {
        val code = getCode()
        val session = sessionId ?: return

        if (code.length != 6) {
            showError("Introdu codul complet de 6 cifre.")
            return
        }

        setLoading(true)
        hideError()
        hideSuccess()

        lifecycleScope.launch {
            try {
                authRepository.verifyTwoFactor(session, code)

                // Show success message, then navigate
                showSuccess("Verificare reușită! Se redirecționează...")

                delay(1500) // Brief delay so user sees success

                navigateToDashboard()
            } catch (e: Exception) {
                showError(e.message ?: "Cod invalid. Încearcă din nou.")
                clearCode()
            } finally {
                setLoading(false)
            }
        }
    }

    /**
     * Resend the 2FA code.
     * Goes back to method selection to re-send.
     */
    private fun resendCode() {
        lifecycleScope.launch {
            val method = authRepository.tokenManager.getTwoFactorMethod()
            val session = sessionId

            if (method == null || session == null) {
                navigateToLogin("Sesiune expirată", "Te rog autentifică-te din nou.")
                return@launch
            }

            resendButton.isEnabled = false
            resendButton.text = "Se trimite..."

            try {
                authRepository.startTwoFactor(session, method)
                showSuccess("Codul a fost retrimis cu succes!")
                clearCode()
            } catch (e: Exception) {
                showError(e.message ?: "Nu am putut retrimite codul.")
            } finally {
                resendButton.isEnabled = true
                resendButton.text = "Retrimite cod"
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        verifyButton.isEnabled = !loading
        verifyButton.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        verifyProgress.visibility = if (loading) View.VISIBLE else View.GONE
        codeInputs.forEach { it.isEnabled = !loading }
    }

    private fun showError(message: String) {
        errorLayout.visibility = View.VISIBLE
        errorText.text = message
        successLayout.visibility = View.GONE
    }

    private fun hideError() {
        errorLayout.visibility = View.GONE
    }

    private fun showSuccess(message: String) {
        successLayout.visibility = View.VISIBLE
        successText.text = message
        errorLayout.visibility = View.GONE
    }

    private fun hideSuccess() {
        successLayout.visibility = View.GONE
    }

    private fun navigateToDashboard() {
        val intent = Intent(this, DashboardActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun navigateToLogin(title: String?, message: String?) {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        if (title != null && message != null) {
            intent.putExtra("timeout_title", title)
            intent.putExtra("timeout_message", message)
        }
        startActivity(intent)
        finish()
    }
}
