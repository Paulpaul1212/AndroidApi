package arch.emip.ong.activities

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import arch.emip.ong.BuildConfig
import arch.emip.ong.R
import arch.emip.ong.eMIPApplication
import arch.emip.ong.models.User
import arch.emip.ong.repository.AuthRepository
import arch.emip.ong.storage.TokenManager
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

/**
 * Login screen — UPDATED for Phase 1.
 *
 * Changes from original:
 * + Styled timeout messages based on type (idle/expired/terminated)
 * + Color-coded message backgrounds matching web app
 *   - idle → orange/amber (inactivity)
 *   - expired → red (session expired)
 *   - terminated → blue (closed from another device)
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var authRepository: AuthRepository

    // UI elements
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var loginButton: Button
    private lateinit var loginProgress: ProgressBar
    private lateinit var errorLayout: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var timeoutMessageLayout: LinearLayout
    private lateinit var timeoutTitle: TextView
    private lateinit var timeoutMessage: TextView
    private lateinit var registerLink: TextView
    private lateinit var forgotPasswordLink: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        authRepository = AuthRepository(this)

        initViews()
        checkAlreadyAuthenticated()
        handleTimeoutMessage()
        setupListeners()
    }

    private fun initViews() {
        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)
        loginButton = findViewById(R.id.loginButton)
        loginProgress = findViewById(R.id.loginProgress)
        errorLayout = findViewById(R.id.errorLayout)
        errorText = findViewById(R.id.errorText)
        timeoutMessageLayout = findViewById(R.id.timeoutMessageLayout)
        timeoutTitle = findViewById(R.id.timeoutTitle)
        timeoutMessage = findViewById(R.id.timeoutMessage)
        registerLink = findViewById(R.id.registerLink)
        forgotPasswordLink = findViewById(R.id.forgotPasswordLink)
    }

    private fun checkAlreadyAuthenticated() {
        lifecycleScope.launch {
            if (authRepository.isAuthenticated()) {
                navigateToDashboard()
            }
        }
    }

    /**
     * Handle timeout messages passed from DashboardActivity.
     *
     * UPDATED — Phase 1:
     * Now uses `timeout_type` to apply different styling:
     * - "idle" → orange/amber background (inactivity warning)
     * - "expired" → red background (session expired)
     * - "terminated" → blue background (closed from another device)
     *
     * Equivalent to the route.query handling in Login.vue:
     *   ?timeout=idle → orange warning
     *   ?timeout=expired → red error
     *   ?reason=session_terminated → blue info
     */
    private fun handleTimeoutMessage() {
        val title = intent.getStringExtra("timeout_title")
        val message = intent.getStringExtra("timeout_message")
        val type = intent.getStringExtra("timeout_type") ?: "expired"

        if (title != null && message != null) {
            timeoutMessageLayout.visibility = View.VISIBLE
            timeoutTitle.text = title
            timeoutMessage.text = message

            // Apply styling based on type
            when (type) {
                "idle" -> {
                    // Orange/amber — inactivity timeout
                    timeoutMessageLayout.setBackgroundColor(Color.parseColor("#FFF3CD"))
                    timeoutTitle.setTextColor(Color.parseColor("#856404"))
                    timeoutMessage.setTextColor(Color.parseColor("#856404"))
                }
                "terminated" -> {
                    // Blue — session closed from another device
                    timeoutMessageLayout.setBackgroundColor(Color.parseColor("#CCE5FF"))
                    timeoutTitle.setTextColor(Color.parseColor("#004085"))
                    timeoutMessage.setTextColor(Color.parseColor("#004085"))
                }
                "info" -> {
                    // Green — generic info / success (e.g. after registration)
                    timeoutMessageLayout.setBackgroundColor(Color.parseColor("#D1FAE5"))
                    timeoutTitle.setTextColor(Color.parseColor("#166534"))
                    timeoutMessage.setTextColor(Color.parseColor("#166534"))
                }
                else -> {
                    // Red — session expired (default)
                    timeoutMessageLayout.setBackgroundColor(Color.parseColor("#F8D7DA"))
                    timeoutTitle.setTextColor(Color.parseColor("#721C24"))
                    timeoutMessage.setTextColor(Color.parseColor("#721C24"))
                }
            }
        }
    }

    private fun setupListeners() {
        loginButton.setOnClickListener { performLogin() }

        registerLink.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        forgotPasswordLink.setOnClickListener { showForgotPasswordDialog() }

        passwordInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                performLogin()
                true
            } else false
        }
    }

    private fun showForgotPasswordDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_forgot_password, null)
        val emailField    = view.findViewById<EditText>(R.id.dialogForgotEmail)
        val errorField    = view.findViewById<TextView>(R.id.dialogForgotError)
        val progressBar   = view.findViewById<ProgressBar>(R.id.dialogForgotProgress)
        val cancelButton  = view.findViewById<MaterialButton>(R.id.dialogForgotBtnCancel)
        val submitButton  = view.findViewById<MaterialButton>(R.id.dialogForgotBtnSubmit)

        // Pre-fill from the login form so the user doesn't have to retype
        emailField.setText(emailInput.text?.toString()?.trim().orEmpty())
        emailField.setSelection(emailField.text?.length ?: 0)

        val dialog = AlertDialog.Builder(this).setView(view).create()

        cancelButton.setOnClickListener { dialog.dismiss() }

        submitButton.setOnClickListener {
            val email = emailField.text.toString().trim()

            errorField.visibility = View.GONE

            if (email.isEmpty()) {
                errorField.text = "Introdu adresa de email."
                errorField.visibility = View.VISIBLE
                return@setOnClickListener
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                errorField.text = "Adresa de email nu este validă."
                errorField.visibility = View.VISIBLE
                return@setOnClickListener
            }

            progressBar.visibility = View.VISIBLE
            submitButton.isEnabled = false
            cancelButton.isEnabled = false
            emailField.isEnabled = false

            lifecycleScope.launch {
                try {
                    authRepository.forgotPassword(email)
                    dialog.dismiss()
                    Toast.makeText(
                        this@LoginActivity,
                        "Email de resetare trimis!",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (e: Exception) {
                    progressBar.visibility = View.GONE
                    submitButton.isEnabled = true
                    cancelButton.isEnabled = true
                    emailField.isEnabled = true
                    errorField.text = e.message ?: "Trimiterea emailului de resetare a eșuat."
                    errorField.visibility = View.VISIBLE
                }
            }
        }

        dialog.show()
    }

    private fun performLogin() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString().trim()

        if (email.isEmpty()) { showError("Introdu adresa de email."); return }
        if (password.isEmpty()) { showError("Introdu parola."); return }

        // Demo account — local only, no API call
        if (email.equals(BuildConfig.DEMO_EMAIL, ignoreCase = true) &&
            password == BuildConfig.DEMO_PASSWORD) {
            lifecycleScope.launch {
                TokenManager(this@LoginActivity).saveUser(
                    User(email = BuildConfig.DEMO_EMAIL, fullName = "Demo Account")
                )
                eMIPApplication.unlock()
                navigateToDashboard()
            }
            return
        }

        setLoading(true)
        hideError()
        // Hide timeout message on new login attempt
        timeoutMessageLayout.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val response = authRepository.login(email, password)

                if (response.requiresTwoFactor) {
                    // Standard flow: backend created a 2FA session, navigate to method selection
                    startActivity(Intent(this@LoginActivity, Select2FAMethodActivity::class.java))
                    finish()
                } else {
                    // 2FA bypass: backend already set auth cookies (user.TwoFactorEnabled == false).
                    // Fetch profile so isAuthenticated() returns true, then go straight to dashboard.
                    try { authRepository.fetchAndSaveUser() } catch (_: Exception) { }
                    navigateToDashboard()
                }
            } catch (e: Exception) {
                showError(e.message ?: "Autentificarea a eșuat. Încearcă din nou.")
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        loginButton.isEnabled = !loading
        loginButton.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        loginProgress.visibility = if (loading) View.VISIBLE else View.GONE
        emailInput.isEnabled = !loading
        passwordInput.isEnabled = !loading
    }

    private fun showError(message: String) {
        errorLayout.visibility = View.VISIBLE
        errorText.text = message
    }

    private fun hideError() {
        errorLayout.visibility = View.GONE
    }

    private fun navigateToDashboard() {
        val intent = Intent(this, DashboardActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
