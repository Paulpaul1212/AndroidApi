package arch.emip.ong.repository

import android.content.Context
import android.util.Log
import arch.emip.ong.api.RetrofitClient
import arch.emip.ong.models.*
import arch.emip.ong.storage.ProjectCache
import arch.emip.ong.storage.TokenManager
import arch.emip.ong.storage.UserArchCache
import com.google.gson.Gson

/**
 * Auth repository — UPDATED for Phase 1.
 *
 * Changes from original:
 * + Added logoutByIdle() for SessionMonitor auto-logout
 * + Logout methods now also clear ProjectCache
 * + Added updateSessionActivity() wrapper
 */
class AuthRepository(private val context: Context) {

    companion object {
        private const val TAG = "AuthRepository"
    }

    private val api = RetrofitClient.getAuthService(context)
    val tokenManager = TokenManager(context)
    private val projectCache = ProjectCache(context)
    private val userArchCache = UserArchCache(context)
    private val gson = Gson()

    // ============================================
    // 1. LOGIN
    // ============================================

    suspend fun login(email: String, password: String): LoginResponse {
        val response = api.login(LoginDto(email, password))

        if (response.isSuccessful) {
            val body = response.body()
                ?: throw Exception("Răspuns invalid de la server.")

            if (body.requiresTwoFactor && body.twoFactorSessionId != null) {
                tokenManager.saveTwoFactorSession(
                    sessionId = body.twoFactorSessionId,
                    methods = body.availableMethods ?: emptyList()
                )
                Log.d(TAG, "✅ Login OK → 2FA required, sessionId saved")
            }

            return body
        } else {
            val errorBody = response.errorBody()?.string()
            val errorMsg = try {
                val apiError = gson.fromJson(errorBody, ApiError::class.java)
                apiError.message ?: apiError.error ?: "Autentificarea a eșuat"
            } catch (_: Exception) {
                errorBody ?: "Autentificarea a eșuat"
            }
            throw Exception(errorMsg)
        }
    }

    // ============================================
    // 1.5 REGISTER
    // ============================================

    suspend fun register(nume: String, prenume: String, email: String, password: String, confirmPassword: String): RegisterResponse {
        val response = api.register(RegisterDto(nume, prenume, email, password, confirmPassword))

        if (response.isSuccessful) {
            val body = response.body()
                ?: throw Exception("Răspuns invalid de la server.")
            Log.d(TAG, "✅ Register OK: ${body.message}")
            return body
        } else {
            val errorBody = response.errorBody()?.string()
            val errorMsg = try {
                val apiError = gson.fromJson(errorBody, ApiError::class.java)
                apiError.error ?: apiError.message ?: "Înregistrarea a eșuat."
            } catch (_: Exception) {
                errorBody ?: "Înregistrarea a eșuat."
            }
            throw Exception(errorMsg)
        }
    }

    // ============================================
    // 2. START 2FA
    // ============================================

    suspend fun startTwoFactor(sessionId: String, method: String): StartTwoFactorResponse {
        val response = api.startTwoFactor(StartTwoFactorDto(sessionId, method))

        if (response.isSuccessful) {
            val body = response.body()
                ?: throw Exception("Răspuns invalid de la server.")

            tokenManager.saveTwoFactorMethod(method)
            tokenManager.saveTwoFactorDestination(body.destination)

            Log.d(TAG, "✅ 2FA code sent via $method to ${body.destination}")
            return body
        } else {
            val errorBody = response.errorBody()?.string()
            val errorMsg = try {
                val apiError = gson.fromJson(errorBody, ApiError::class.java)
                apiError.message ?: "Nu am putut trimite codul de verificare."
            } catch (_: Exception) {
                errorBody ?: "Nu am putut trimite codul de verificare."
            }
            throw Exception(errorMsg)
        }
    }

    // ============================================
    // 3. VERIFY 2FA
    // ============================================

    suspend fun verifyTwoFactor(sessionId: String, code: String): TwoFactorResponse {
        val response = api.verifyTwoFactor(VerifyTwoFactorDto(sessionId, code))

        if (response.isSuccessful) {
            val body = response.body()
                ?: throw Exception("Răspuns invalid de la server.")

            Log.d(TAG, "✅ 2FA verification successful")

            try {
                fetchAndSaveUser()
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Could not fetch user after 2FA: ${e.message}")
            }

            tokenManager.clearTwoFactorData()
            return body
        } else {
            val errorBody = response.errorBody()?.string()
            val errorMsg = try {
                val apiError = gson.fromJson(errorBody, ApiError::class.java)
                apiError.message ?: "Verificare eșuată"
            } catch (_: Exception) {
                errorBody ?: "Verificare eșuată"
            }
            throw Exception(errorMsg)
        }
    }

    // ============================================
    // FETCH USER PROFILE
    // ============================================

    suspend fun fetchAndSaveUser(): User {
        val response = api.getCurrentUser()

        if (response.isSuccessful) {
            val user = response.body()
                ?: throw Exception("Răspuns invalid de la server.")
            tokenManager.saveUser(user)
            Log.d(TAG, "✅ User profile saved: ${user.fullName}")
            return user
        } else {
            throw Exception("Nu am putut obține datele utilizatorului.")
        }
    }

    // ============================================
    // FORGOT PASSWORD
    // ============================================

    suspend fun forgotPassword(email: String): ForgotPasswordResponse {
        val response = api.forgotPassword(ForgotPasswordDto(email))

        if (response.isSuccessful) {
            val body = response.body()
                ?: throw Exception("Răspuns invalid de la server.")
            Log.d(TAG, "✅ Forgot password request sent for $email")
            return body
        } else {
            val errorBody = response.errorBody()?.string()
            val errorMsg = try {
                val apiError = gson.fromJson(errorBody, ApiError::class.java)
                apiError.message ?: apiError.error ?: "Trimiterea emailului de resetare a eșuat."
            } catch (_: Exception) {
                errorBody ?: "Trimiterea emailului de resetare a eșuat."
            }
            throw Exception(errorMsg)
        }
    }

    // ============================================
    // TOGGLE TWO-FACTOR AUTHENTICATION
    // ============================================

    suspend fun toggleTwoFactor(enabled: Boolean): ToggleTwoFactorResponse {
        val response = api.toggleTwoFactor(ToggleTwoFactorDto(enabled))

        if (response.isSuccessful) {
            val body = response.body()
                ?: throw Exception("Răspuns invalid de la server.")

            // Refresh saved user so the local twoFactorEnabled value stays in sync
            try {
                fetchAndSaveUser()
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Could not refresh user after toggling 2FA: ${e.message}")
            }

            Log.d(TAG, "✅ 2FA toggled to ${body.twoFactorEnabled}")
            return body
        } else {
            val errorBody = response.errorBody()?.string()
            val errorMsg = try {
                val apiError = gson.fromJson(errorBody, ApiError::class.java)
                apiError.message ?: apiError.error ?: "Actualizarea autentificării în doi pași a eșuat."
            } catch (_: Exception) {
                errorBody ?: "Actualizarea autentificării în doi pași a eșuat."
            }
            throw Exception(errorMsg)
        }
    }

    // ============================================
    // SESSION ACTIVITY (for SessionMonitor)
    // ============================================

    /**
     * Update session activity on backend.
     * Called by SessionMonitor every 5s when user is active.
     */
    suspend fun updateSessionActivity() {
        try {
            api.updateSessionActivity()
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ Failed to update session activity: ${e.message}")
        }
    }

    // ============================================
    // LOGOUT
    // ============================================

    /**
     * Standard logout (user-initiated).
     */
    suspend fun logout() {
        Log.d(TAG, "🚪 Starting logout...")

        try {
            api.logout()
            Log.d(TAG, "✅ Backend logout successful")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Backend logout failed: ${e.message}")
        }

        clearLocalData()
    }

    /**
     * Logout from ALL devices.
     */
    suspend fun logoutAllDevices() {
        Log.d(TAG, "🚪 Starting logout from all devices...")

        try {
            api.logoutAll()
            Log.d(TAG, "✅ Backend logout-all successful")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Backend logout-all failed: ${e.message}")
        }

        clearLocalData()
    }

    /**
     * Logout due to idle timeout.
     * NEW - Phase 1.
     *
     * Calls dedicated idle-logout endpoint so backend can:
     * - Record reason as "idle timeout" in audit logs
     * - Skip certain security alerts (it's not suspicious)
     * - Track idle timeout patterns
     *
     * Equivalent to authService.logoutByIdle() in web app.
     */
    suspend fun logoutByIdle() {
        Log.d(TAG, "🚪 Starting idle logout...")

        try {
            api.logoutByIdle()
            Log.d(TAG, "✅ Backend idle logout successful")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Backend idle logout failed: ${e.message}")
        }

        clearLocalData()
    }

    /**
     * Clear all local data (cookies, user data, project cache, librarie cache).
     * Critical for account-switching: a previous user's cached folders/files
     * must not be visible to the next user who logs in on the same device.
     */
    private suspend fun clearLocalData() {
        RetrofitClient.clearCookies()
        tokenManager.clearAll()
        projectCache.clearAll()
        userArchCache.clearAll()
        Log.d(TAG, "✅ Local data cleared (user + cookies + projects + librarie)")
    }

    // ============================================
    // HELPERS
    // ============================================

    suspend fun isAuthenticated(): Boolean {
        return tokenManager.isAuthenticated()
    }

    suspend fun getSavedUser(): User? {
        return tokenManager.getUser()
    }
}
