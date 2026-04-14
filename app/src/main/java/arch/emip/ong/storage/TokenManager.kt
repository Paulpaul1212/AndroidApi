package arch.emip.ong.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import arch.emip.ong.BuildConfig
import arch.emip.ong.models.User
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Manages user data persistence using DataStore.
 *
 * Equivalent to localStorage.setItem('user', ...) in the web app.
 * Tokens are NOT stored here — they live in HttpOnly cookies
 * managed by PersistentCookieJar.
 */

private val Context.dataStore by preferencesDataStore(name = "emip_auth")

class TokenManager(private val context: Context) {

    companion object {
        private val USER_KEY = stringPreferencesKey("user_json")
        private val TWO_FACTOR_SESSION_KEY = stringPreferencesKey("two_factor_session_id")
        private val TWO_FACTOR_METHOD_KEY = stringPreferencesKey("two_factor_method")
        private val TWO_FACTOR_DESTINATION_KEY = stringPreferencesKey("two_factor_destination")
        private val TWO_FACTOR_METHODS_KEY = stringPreferencesKey("two_factor_methods_json")
    }

    private val gson = Gson()

    // ============================================
    // USER DATA (equivalent to localStorage 'user')
    // ============================================

    val userFlow: Flow<User?> = context.dataStore.data.map { prefs ->
        val json = prefs[USER_KEY]
        if (json != null) {
            try { gson.fromJson(json, User::class.java) } catch (_: Exception) { null }
        } else null
    }

    suspend fun saveUser(user: User) {
        context.dataStore.edit { prefs ->
            prefs[USER_KEY] = gson.toJson(user)
        }
    }

    suspend fun getUser(): User? {
        val json = context.dataStore.data.first()[USER_KEY] ?: return null
        return try { gson.fromJson(json, User::class.java) } catch (_: Exception) { null }
    }

    suspend fun removeUser() {
        context.dataStore.edit { prefs ->
            prefs.remove(USER_KEY)
        }
    }

    suspend fun isAuthenticated(): Boolean {
        return getUser() != null
    }

    suspend fun isDemoUser(): Boolean {
        return getUser()?.email?.equals(BuildConfig.DEMO_EMAIL, ignoreCase = true) == true
    }

    // ============================================
    // 2FA SESSION DATA (equivalent to sessionStorage in web app)
    // ============================================

    suspend fun saveTwoFactorSession(
        sessionId: String,
        methods: List<arch.emip.ong.models.TwoFactorMethodOption>
    ) {
        context.dataStore.edit { prefs ->
            prefs[TWO_FACTOR_SESSION_KEY] = sessionId
            prefs[TWO_FACTOR_METHODS_KEY] = gson.toJson(methods)
        }
    }

    suspend fun getTwoFactorSessionId(): String? {
        return context.dataStore.data.first()[TWO_FACTOR_SESSION_KEY]
    }

    suspend fun getTwoFactorMethods(): List<arch.emip.ong.models.TwoFactorMethodOption> {
        val json = context.dataStore.data.first()[TWO_FACTOR_METHODS_KEY] ?: return emptyList()
        return try {
            gson.fromJson(json, Array<arch.emip.ong.models.TwoFactorMethodOption>::class.java).toList()
        } catch (_: Exception) { emptyList() }
    }

    suspend fun saveTwoFactorMethod(method: String) {
        context.dataStore.edit { prefs ->
            prefs[TWO_FACTOR_METHOD_KEY] = method
        }
    }

    suspend fun getTwoFactorMethod(): String? {
        return context.dataStore.data.first()[TWO_FACTOR_METHOD_KEY]
    }

    suspend fun saveTwoFactorDestination(destination: String) {
        context.dataStore.edit { prefs ->
            prefs[TWO_FACTOR_DESTINATION_KEY] = destination
        }
    }

    suspend fun getTwoFactorDestination(): String? {
        return context.dataStore.data.first()[TWO_FACTOR_DESTINATION_KEY]
    }

    suspend fun clearTwoFactorData() {
        context.dataStore.edit { prefs ->
            prefs.remove(TWO_FACTOR_SESSION_KEY)
            prefs.remove(TWO_FACTOR_METHOD_KEY)
            prefs.remove(TWO_FACTOR_DESTINATION_KEY)
            prefs.remove(TWO_FACTOR_METHODS_KEY)
        }
    }

    // ============================================
    // CLEAR ALL (logout)
    // ============================================

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
