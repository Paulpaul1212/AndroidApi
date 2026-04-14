package arch.emip.ong.activities

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import arch.emip.ong.R
import arch.emip.ong.repository.AuthRepository
import kotlinx.coroutines.launch

/**
 * Registration screen.
 *
 * Mirrors LoginActivity styling and uses the same AuthRepository.
 * Calls POST /api/Auth/register and on success returns to LoginActivity
 * with a success banner ("Cont creat! Te poți autentifica.").
 */
class RegisterActivity : AppCompatActivity() {

    private lateinit var authRepository: AuthRepository

    private lateinit var numeInput: EditText
    private lateinit var prenumeInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var confirmPasswordInput: EditText
    private lateinit var registerButton: Button
    private lateinit var registerProgress: ProgressBar
    private lateinit var errorLayout: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var loginLink: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        authRepository = AuthRepository(this)

        initViews()
        setupListeners()
    }

    private fun initViews() {
        numeInput = findViewById(R.id.numeInput)
        prenumeInput = findViewById(R.id.prenumeInput)
        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput)
        registerButton = findViewById(R.id.registerButton)
        registerProgress = findViewById(R.id.registerProgress)
        errorLayout = findViewById(R.id.errorLayout)
        errorText = findViewById(R.id.errorText)
        loginLink = findViewById(R.id.loginLink)
    }

    private fun setupListeners() {
        registerButton.setOnClickListener { performRegister() }

        loginLink.setOnClickListener { navigateToLogin(null) }

        confirmPasswordInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                performRegister()
                true
            } else false
        }
    }

    private fun performRegister() {
        val nume = numeInput.text.toString().trim()
        val prenume = prenumeInput.text.toString().trim()
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        val confirmPassword = confirmPasswordInput.text.toString()

        // ============================================
        // CLIENT-SIDE VALIDATION
        // ============================================
        if (email.isEmpty()) {
            showError("Introdu adresa de email.")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Adresa de email nu este validă.")
            return
        }
        if (password.isEmpty()) {
            showError("Introdu parola.")
            return
        }
        if (password.length < 8) {
            showError("Parola trebuie să conțină cel puțin 8 caractere.")
            return
        }
        if (password != confirmPassword) {
            showError("Parolele nu coincid.")
            return
        }

        setLoading(true)
        hideError()

        lifecycleScope.launch {
            try {
                authRepository.register(nume, prenume, email, password, confirmPassword)
                navigateToLogin("Cont creat! Te poți autentifica.")
            } catch (e: Exception) {
                showError(e.message ?: "Înregistrarea a eșuat. Încearcă din nou.")
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        registerButton.isEnabled = !loading
        registerButton.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        registerProgress.visibility = if (loading) View.VISIBLE else View.GONE
        numeInput.isEnabled = !loading
        prenumeInput.isEnabled = !loading
        emailInput.isEnabled = !loading
        passwordInput.isEnabled = !loading
        confirmPasswordInput.isEnabled = !loading
        loginLink.isEnabled = !loading
    }

    private fun showError(message: String) {
        errorLayout.visibility = View.VISIBLE
        errorText.text = message
    }

    private fun hideError() {
        errorLayout.visibility = View.GONE
    }

    private fun navigateToLogin(successMessage: String?) {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (successMessage != null) {
            intent.putExtra("timeout_type", "info")
            intent.putExtra("timeout_title", "Succes")
            intent.putExtra("timeout_message", successMessage)
        }
        startActivity(intent)
        finish()
    }
}
