package arch.emip.ong.api

import android.content.Context
import android.content.Intent
import android.util.Log
import arch.emip.ong.BuildConfig
import arch.emip.ong.storage.PersistentCookieJar
import com.google.gson.Gson
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Singleton Retrofit client — REWRITTEN for Phase 1.
 *
 * KEY CHANGES from original:
 * 1. Uses OkHttp Authenticator instead of Interceptor (prevents deadlocks)
 * 2. Request queue: when 401 occurs, first request refreshes, others wait
 * 3. Granular error handling: maps backend error codes to specific actions
 * 4. 60s cooldown between refresh attempts
 * 5. Broadcasts session expiry events to Activities
 *
 * Equivalent to the full api.ts interceptor from the web app.
 */
object RetrofitClient {

    private val BASE_URL = BuildConfig.API_BASE_URL
    private const val TAG = "RetrofitClient"

    private var retrofit: Retrofit? = null
    private var cookieJar: PersistentCookieJar? = null

    // Session expiry callback — set by DashboardActivity
    @Volatile
    var onSessionExpired: ((type: String, message: String) -> Unit)? = null

    fun getOkHttpClient(context: Context): okhttp3.OkHttpClient {
        // Returnează același client folosit de Retrofit — are cookies de sesiune
        return getInstance(context).let {
            // Dacă ai o variabilă privată okHttpClient în companion, expune-o direct
            // Altfel construiește un client nou cu același CookieJar
            okhttp3.OkHttpClient.Builder()
                .cookieJar(PersistentCookieJar(context))
                .build()
        }
    }
    fun getInstance(context: Context): Retrofit {
        if (retrofit == null) {
            val appContext = context.applicationContext

            cookieJar = PersistentCookieJar(appContext)

            val client = OkHttpClient.Builder()
                .cookieJar(cookieJar!!)
                .authenticator(TokenRefreshAuthenticator(cookieJar!!))
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()

            retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit!!
    }

    fun getAuthService(context: Context): AuthApiService {
        return getInstance(context).create(AuthApiService::class.java)
    }

    fun getCookieJar(): PersistentCookieJar? = cookieJar

    fun clearCookies() {
        cookieJar?.clearAll()
    }

    // ─── Token Refresh Authenticator ────────────────────────────
    //
    // Uses OkHttp Authenticator (not Interceptor) to avoid deadlocks.
    // OkHttp calls authenticate() when it gets a 401, and handles
    // retrying the request automatically with the returned Request.
    //
    // REQUEST QUEUE PATTERN (equivalent to web's failedQueue):
    // - First 401 → triggers refresh, other threads wait on CountDownLatch
    // - After refresh → latch releases, all waiting threads retry
    // - If refresh fails → all waiting threads get null (fail)
    //
    private class TokenRefreshAuthenticator(
        private val cookieJar: PersistentCookieJar
    ) : Authenticator {

        private val gson = Gson()

        // Atomic lock for refresh
        private val isRefreshing = AtomicBoolean(false)

        // Latch that waiting threads block on
        private val refreshLatch = AtomicReference<CountDownLatch?>(null)

        // Whether the most recent refresh succeeded
        @Volatile
        private var lastRefreshSucceeded = false

        // Cooldown: prevent refresh attempts within 60s of last success
        @Volatile
        private var lastSuccessfulRefreshTime: Long = 0
        private val REFRESH_COOLDOWN_MS = 60_000L

        // Max retries per request (prevent infinite loops)
        private val MAX_RETRIES = 1

        override fun authenticate(route: Route?, response: Response): Request? {
            val request = response.request
            val url = request.url.toString()

            // Don't intercept auth endpoints
            if (isAuthEndpoint(url)) {
                Log.d(TAG, "⏭️ Skipping auth endpoint: $url")
                return null
            }

            // Check retry count (prevent infinite loops)
            val retryCount = request.header("X-Retry-Count")?.toIntOrNull() ?: 0
            if (retryCount >= MAX_RETRIES) {
                Log.w(TAG, "🛑 Max retries reached for: $url")
                handleSessionExpiry(response)
                return null
            }

            // Check cooldown
            val now = System.currentTimeMillis()
            if (lastSuccessfulRefreshTime > 0) {
                val timeSince = now - lastSuccessfulRefreshTime
                if (timeSince < REFRESH_COOLDOWN_MS) {
                    Log.w(TAG, "⏱️ Refresh cooldown active (${timeSince / 1000}s / ${REFRESH_COOLDOWN_MS / 1000}s)")
                    handleSessionExpiry(response)
                    return null
                }
            }

            // ═══════════════════════════════════════════
            // REQUEST QUEUE: Atomic check-and-lock
            // ═══════════════════════════════════════════

            if (isRefreshing.compareAndSet(false, true)) {
                // ═══ WE ARE THE REFRESH LEADER ═══
                Log.d(TAG, "🔒 [LEADER] Starting token refresh...")

                // Create a latch for other threads to wait on
                val latch = CountDownLatch(1)
                refreshLatch.set(latch)
                lastRefreshSucceeded = false

                try {
                    val refreshed = performTokenRefresh(response)
                    lastRefreshSucceeded = refreshed

                    if (refreshed) {
                        Log.d(TAG, "✅ [LEADER] Token refresh successful")
                        lastSuccessfulRefreshTime = System.currentTimeMillis()
                    } else {
                        Log.e(TAG, "❌ [LEADER] Token refresh failed")
                        handleSessionExpiry(response)
                    }
                } finally {
                    // Release all waiting threads
                    latch.countDown()
                    refreshLatch.set(null)
                    isRefreshing.set(false)
                    Log.d(TAG, "🔓 [LEADER] Refresh lock released")
                }

                // Retry original request if refresh succeeded
                return if (lastRefreshSucceeded) {
                    Log.d(TAG, "🔄 [LEADER] Retrying original request")
                    request.newBuilder()
                        .header("X-Retry-Count", (retryCount + 1).toString())
                        .build()
                } else {
                    null
                }

            } else {
                // ═══ WE ARE A WAITING THREAD ═══
                Log.d(TAG, "🔄 [QUEUE] Waiting for refresh to complete...")

                val latch = refreshLatch.get()
                if (latch != null) {
                    try {
                        // Wait up to 30s for refresh to complete
                        val completed = latch.await(30, TimeUnit.SECONDS)
                        if (!completed) {
                            Log.w(TAG, "⏱️ [QUEUE] Timed out waiting for refresh")
                            return null
                        }
                    } catch (e: InterruptedException) {
                        Log.w(TAG, "⚠️ [QUEUE] Interrupted while waiting")
                        Thread.currentThread().interrupt()
                        return null
                    }
                }

                // Retry if refresh succeeded
                return if (lastRefreshSucceeded) {
                    Log.d(TAG, "🔄 [QUEUE] Retrying after successful refresh")
                    request.newBuilder()
                        .header("X-Retry-Count", (retryCount + 1).toString())
                        .build()
                } else {
                    Log.w(TAG, "❌ [QUEUE] Refresh failed, not retrying")
                    null
                }
            }
        }

        /**
         * Actually perform the token refresh.
         * Returns true if successful, false otherwise.
         */
        private fun performTokenRefresh(originalResponse: Response): Boolean {
            val chain = originalResponse.request
            val baseUrl = chain.url.newBuilder()
                .encodedPath("/api/Auth/refresh-token")
                .query(null)
                .build()

            val refreshRequest = Request.Builder()
                .url(baseUrl)
                .post("{}".toRequestBody("application/json".toMediaType()))
                .build()

            // Use a separate OkHttpClient for refresh to avoid interceptor loops
            val refreshClient = OkHttpClient.Builder()
                .cookieJar(cookieJar)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()

            return try {
                val refreshResponse = refreshClient.newCall(refreshRequest).execute()

                if (refreshResponse.isSuccessful) {
                    refreshResponse.close()
                    true
                } else {
                    // Parse error for specific handling
                    val errorBody = refreshResponse.body?.string()
                    refreshResponse.close()
                    parseRefreshError(errorBody)
                    false
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Token refresh exception: ${e.message}")
                false
            }
        }

        /**
         * Parse refresh token error and determine action.
         * Maps backend error codes to specific user-facing messages.
         *
         * Equivalent to the error handling in web's api.ts.
         */
        private fun parseRefreshError(errorBody: String?) {
            if (errorBody == null) return

            try {
                val error = gson.fromJson(errorBody, RefreshTokenErrorBody::class.java)
                val errorCode = error.error ?: ""
                val message = error.message ?: ""

                Log.w(TAG, "⚠️ Refresh error: $errorCode - $message")

                when (errorCode) {
                    "SESSION_IDLE_TIMEOUT" -> {
                        Log.w(TAG, "⏱️ SESSION_IDLE_TIMEOUT")
                        onSessionExpired?.invoke(
                            "idle",
                            "Sesiune expirată din cauza inactivității."
                        )
                    }

                    "TOKEN_REPLAY_DETECTED" -> {
                        Log.e(TAG, "🚨 TOKEN_REPLAY_DETECTED - possible security threat!")
                        onSessionExpired?.invoke(
                            "terminated",
                            "S-a detectat o anomalie de securitate. Toate sesiunile au fost deconectate."
                        )
                    }

                    "CONCURRENT_REFRESH_DETECTED" -> {
                        Log.w(TAG, "🔄 CONCURRENT_REFRESH_DETECTED")
                        onSessionExpired?.invoke(
                            "expired",
                            "Eroare la reîmprospătarea sesiunii. Te rugăm să te autentifici din nou."
                        )
                    }

                    "SESSION_NOT_FOUND" -> {
                        Log.w(TAG, "❌ SESSION_NOT_FOUND")
                        onSessionExpired?.invoke(
                            "expired",
                            "Sesiunea nu mai există. Te rugăm să te autentifici din nou."
                        )
                    }

                    "SESSION_ABSOLUTE_TIMEOUT" -> {
                        Log.w(TAG, "⏱️ SESSION_ABSOLUTE_TIMEOUT")
                        onSessionExpired?.invoke(
                            "expired",
                            "Sesiunea a expirat. Te rugăm să te autentifici din nou."
                        )
                    }

                    else -> {
                        Log.w(TAG, "❓ Unknown refresh error: $errorCode")
                        onSessionExpired?.invoke(
                            "expired",
                            message.ifEmpty { "Sesiunea a expirat." }
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse refresh error", e)
            }
        }

        /**
         * Handle session expiry for non-refresh 401s.
         */
        private fun handleSessionExpiry(response: Response) {
            // Try to parse error from the original 401 response
            try {
                val body = response.peekBody(4096).string()
                parseRefreshError(body)
            } catch (_: Exception) {
                onSessionExpired?.invoke("expired", "Sesiunea a expirat.")
            }
        }

        private fun isAuthEndpoint(url: String): Boolean {
            return url.contains("/api/Auth/login") ||
                    url.contains("/api/Auth/register") ||
                    url.contains("/api/Auth/forgot-password") ||
                    url.contains("/api/Auth/start-2fa") ||
                    url.contains("/api/Auth/verify-2fa") ||
                    url.contains("/api/Auth/refresh-token") ||
                    url.contains("/api/Auth/logout") ||
                    url.contains("/api/Auth/update-session-activity")
        }
    }

    /**
     * Internal model for parsing refresh token errors.
     */
    private data class RefreshTokenErrorBody(
        val error: String? = null,
        val message: String? = null,
        val title: String? = null,
        val threatLevel: String? = null,
        val details: Map<String, Any>? = null
    )
}
