package arch.emip.ong.activities

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import arch.emip.ong.R
import arch.emip.ong.models.TwoFactorMethodOption
import arch.emip.ong.repository.AuthRepository
import kotlinx.coroutines.launch

/**
 * 2FA Method Selection screen — equivalent to TwoFactorMethodSelect.vue
 *
 * Flow:
 * 1. Load available methods from TokenManager (saved during login)
 * 2. Show SMS option (if available) and Email option
 * 3. User selects method
 * 4. Calls AuthRepository.startTwoFactor() → sends code
 * 5. Navigate to Verify2FAActivity
 */
class Select2FAMethodActivity : AppCompatActivity() {

    private lateinit var authRepository: AuthRepository

    // UI elements
    private lateinit var smsOption: LinearLayout
    private lateinit var emailOption: LinearLayout
    private lateinit var smsCheck: ImageView
    private lateinit var emailCheck: ImageView
    private lateinit var smsDestination: TextView
    private lateinit var emailDestination: TextView
    private lateinit var sendCodeButton: Button
    private lateinit var sendProgress: ProgressBar
    private lateinit var errorLayout: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var backToLogin: TextView

    private var selectedMethod: String? = null
    private var sessionId: String? = null
    private var methods: List<TwoFactorMethodOption> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_select_2fa)

        authRepository = AuthRepository(this)

        initViews()
        loadMethods()
        setupListeners()
    }

    private fun initViews() {
        smsOption = findViewById(R.id.smsOption)
        emailOption = findViewById(R.id.emailOption)
        smsCheck = findViewById(R.id.smsCheck)
        emailCheck = findViewById(R.id.emailCheck)
        smsDestination = findViewById(R.id.smsDestination)
        emailDestination = findViewById(R.id.emailDestination)
        sendCodeButton = findViewById(R.id.sendCodeButton)
        sendProgress = findViewById(R.id.sendProgress)
        errorLayout = findViewById(R.id.errorLayout)
        errorText = findViewById(R.id.errorText)
        backToLogin = findViewById(R.id.backToLogin)
    }

    /**
     * Load 2FA session data saved during login step.
     * Show SMS option only if available.
     */
    private fun loadMethods() {
        lifecycleScope.launch {
            sessionId = authRepository.tokenManager.getTwoFactorSessionId()
            methods = authRepository.tokenManager.getTwoFactorMethods()

            if (sessionId == null || methods.isEmpty()) {
                // Session lost — go back to login
                navigateToLogin("Sesiune expirată", "Te rog autentifică-te din nou.")
                return@launch
            }

            // Setup method options
            val smsMethod = methods.find { it.type == "sms" }
            val emailMethod = methods.find { it.type == "email" }

            if (smsMethod != null) {
                smsOption.visibility = View.VISIBLE
                smsDestination.text = "Trimite cod la ${smsMethod.display}"
            }

            if (emailMethod != null) {
                emailDestination.text = "Trimite cod la ${emailMethod.display}"
            }

            // If only one method, auto-select it
            if (methods.size == 1) {
                selectMethod(methods[0].type)
            }
        }
    }

    private fun setupListeners() {
        smsOption.setOnClickListener { selectMethod("sms") }
        emailOption.setOnClickListener { selectMethod("email") }

        sendCodeButton.setOnClickListener { sendCode() }

        backToLogin.setOnClickListener {
            lifecycleScope.launch {
                authRepository.tokenManager.clearTwoFactorData()
            }
            navigateToLogin(null, null)
        }
    }

    /**
     * Select a 2FA method and update UI.
     * Equivalent to selectMethod() in TwoFactorMethodSelect.vue.
     */
    private fun selectMethod(method: String) {
        selectedMethod = method

        // Update visual selection
        if (method == "sms") {
            smsOption.isSelected = true
            smsOption.setBackgroundResource(R.drawable.bg_method_option_selected)
            smsCheck.visibility = View.VISIBLE

            emailOption.isSelected = false
            emailOption.setBackgroundResource(R.drawable.bg_method_option)
            emailCheck.visibility = View.GONE
        } else {
            emailOption.isSelected = true
            emailOption.setBackgroundResource(R.drawable.bg_method_option_selected)
            emailCheck.visibility = View.VISIBLE

            smsOption.isSelected = false
            smsOption.setBackgroundResource(R.drawable.bg_method_option)
            smsCheck.visibility = View.GONE
        }

        sendCodeButton.isEnabled = true
    }

    /**
     * Send 2FA code via selected method.
     * Calls AuthRepository.startTwoFactor().
     */
    private fun sendCode() {
        val method = selectedMethod ?: return
        val session = sessionId ?: return

        setLoading(true)
        hideError()

        lifecycleScope.launch {
            try {
                authRepository.startTwoFactor(session, method)

                // Navigate to verify screen
                val intent = Intent(this@Select2FAMethodActivity, Verify2FAActivity::class.java)
                startActivity(intent)
                finish()
            } catch (e: Exception) {
                showError(e.message ?: "Nu am putut trimite codul de verificare.")
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        sendCodeButton.isEnabled = !loading
        sendCodeButton.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        sendProgress.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun showError(message: String) {
        errorLayout.visibility = View.VISIBLE
        errorText.text = message
    }

    private fun hideError() {
        errorLayout.visibility = View.GONE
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
