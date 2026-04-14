package arch.emip.ong.activities

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import arch.emip.ong.eMIPApplication
import arch.emip.ong.storage.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Base activity that all app activities should extend.
 *
 * Handles:
 * 1. FLAG_SECURE → hides app content in task switcher (shows blank/logo)
 * 2. Lock check → redirects to LockScreenActivity if app is locked
 * 3. Auth check → skips lock screen if user is not authenticated
 *
 * Flow on resume:
 *   NOT authenticated → Login direct (no biometric)
 *   Authenticated + locked → LockScreen → biometric → back to activity
 *   Authenticated + unlocked → continue normally
 */
open class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hide content from task switcher and screenshots
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
    }

    override fun onResume() {
        super.onResume()

        // Skip lock check for LockScreenActivity itself and LoginActivity
        if (this is LockScreenActivity) return
        if (this is LoginActivity) return

        lifecycleScope.launch {
            val tokenManager = TokenManager(this@BaseActivity)
            val isAuthenticated = withContext(Dispatchers.IO) { tokenManager.isAuthenticated() }

            if (!isAuthenticated) {
                startActivity(Intent(this@BaseActivity, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
                return@launch
            }

            if (!eMIPApplication.isUnlocked) {
                val isDemo = withContext(Dispatchers.IO) { tokenManager.isDemoUser() }
                if (isDemo) {
                    eMIPApplication.unlock()
                } else {
                    startActivity(Intent(this@BaseActivity, LockScreenActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    })
                    finish()
                }
            }
        }
    }
}
