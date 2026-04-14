package arch.emip.ong.storage

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent cookie jar for OkHttp with AES-256 encryption.
 * UPDATED for Phase 1: Thread-safe cookieStore using ConcurrentHashMap + synchronized.
 *
 * Equivalent to the browser's automatic cookie handling (withCredentials: true).
 *
 * Changes from original:
 * - cookieStore is now ConcurrentHashMap (was MutableMap)
 * - saveFromResponse() and loadForRequest() use synchronized blocks
 * - Prevents race conditions on parallel OkHttp requests
 */
class PersistentCookieJar(context: Context) : CookieJar {

    companion object {
        private const val TAG = "PersistentCookieJar"
        private const val PREFS_NAME = "emip_cookies_encrypted"
    }

    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    // Thread-safe in-memory cache
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val storeLock = Object()

    init {
        loadFromPrefs()
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to create EncryptedSharedPreferences, falling back", e)
            context.getSharedPreferences("emip_cookies_fallback", Context.MODE_PRIVATE)
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(storeLock) {
            val host = url.host
            val existing = cookieStore.getOrPut(host) { mutableListOf() }

            for (cookie in cookies) {
                existing.removeAll { it.name == cookie.name }
                if (cookie.expiresAt > System.currentTimeMillis()) {
                    existing.add(cookie)
                }
            }

            persistToPrefs()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(storeLock) {
            val host = url.host
            val cookies = cookieStore[host] ?: return emptyList()

            val now = System.currentTimeMillis()
            val valid = cookies.filter { it.expiresAt > now }

            if (valid.size != cookies.size) {
                cookieStore[host] = valid.toMutableList()
                persistToPrefs()
            }

            return valid
        }
    }

    fun clearAll() {
        synchronized(storeLock) {
            cookieStore.clear()
            prefs.edit().clear().apply()
            Log.d(TAG, "🗑️ All encrypted cookies cleared")
        }
    }

    // ─── Persistence (Encrypted) ────────────────────────────────

    private fun persistToPrefs() {
        val editor = prefs.edit()
        editor.clear()

        for ((host, cookies) in cookieStore) {
            val serialized = cookies.joinToString("|") { serializeCookie(it) }
            editor.putString(host, serialized)
        }

        editor.apply()
    }

    private fun loadFromPrefs() {
        try {
            for ((host, serialized) in prefs.all) {
                if (serialized is String && serialized.isNotEmpty()) {
                    val cookies = serialized.split("|").mapNotNull { deserializeCookie(it) }
                    cookieStore[host] = cookies.toMutableList()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to load encrypted cookies, clearing", e)
            prefs.edit().clear().apply()
        }
    }

    private fun serializeCookie(cookie: Cookie): String {
        return buildString {
            append(cookie.name).append("=").append(cookie.value)
            append("; domain=").append(cookie.domain)
            append("; path=").append(cookie.path)
            append("; expires=").append(cookie.expiresAt)
            if (cookie.secure) append("; secure")
            if (cookie.httpOnly) append("; httpOnly")
        }
    }

    private fun deserializeCookie(serialized: String): Cookie? {
        try {
            var name = ""
            var value = ""
            var domain = ""
            var path = "/"
            var expiresAt = 0L
            var secure = false
            var httpOnly = false

            val parts = serialized.split("; ")
            for ((index, part) in parts.withIndex()) {
                if (index == 0) {
                    val eqIndex = part.indexOf('=')
                    if (eqIndex > 0) {
                        name = part.substring(0, eqIndex)
                        value = part.substring(eqIndex + 1)
                    }
                } else {
                    val lower = part.lowercase()
                    when {
                        lower.startsWith("domain=") -> domain = part.substringAfter("=")
                        lower.startsWith("path=") -> path = part.substringAfter("=")
                        lower.startsWith("expires=") -> expiresAt = part.substringAfter("=").toLongOrNull() ?: 0L
                        lower == "secure" -> secure = true
                        lower == "httponly" -> httpOnly = true
                    }
                }
            }

            if (name.isEmpty() || domain.isEmpty()) return null

            return Cookie.Builder()
                .name(name)
                .value(value)
                .domain(domain)
                .path(path)
                .expiresAt(expiresAt)
                .apply {
                    if (secure) secure()
                    if (httpOnly) httpOnly()
                }
                .build()
        } catch (e: Exception) {
            return null
        }
    }
}
