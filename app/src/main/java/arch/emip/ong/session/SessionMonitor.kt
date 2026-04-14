package arch.emip.ong.session

import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Session idle monitor for Android.
 *
 * Equivalent to useSessionMonitor.ts in the Vue.js web app.
 *
 * Features:
 * - Tracks user activity (touch, scroll, key events)
 * - Warning dialog at WARNING_THRESHOLD (12 min)
 * - Critical dialog at CRITICAL_THRESHOLD (14 min)
 * - Auto-logout at MAX_IDLE_TIME (15 min)
 * - Backend activity updates every 5s when active
 * - "Rămâi Activ" button to acknowledge and reset
 * - Activity BLOCKED while warning is showing (must acknowledge)
 */
class SessionMonitor(
    private val listener: SessionMonitorListener
) {

    companion object {
        private const val TAG = "SessionMonitor"

        // ============================================
        // CONFIGURATION (matches web app)
        // ============================================
        const val WARNING_THRESHOLD = 12 * 60          // 12 minutes → warning
        const val CRITICAL_THRESHOLD = 14 * 60         // 14 minutes → critical
        const val MAX_IDLE_TIME = 15 * 60              // 15 minutes → auto-logout

        private const val CHECK_INTERVAL_MS = 1000L    // Check every 1 second
        private const val BACKEND_UPDATE_INTERVAL = 5   // Update backend every 5s
        private const val BACKEND_UPDATE_MAX_IDLE = 5   // Only if idle < 5s
    }

    // ============================================
    // STATE
    // ============================================
    private var lastActivityTime: Long = System.currentTimeMillis()
    private var lastBackendUpdateTime: Long = 0L
    private var isMonitoring = false
    private var isLoggingOut = false
    private var waitingForAcknowledgment = false
    private var currentWarningLevel: WarningLevel? = null

    private val handler = Handler(Looper.getMainLooper())

    // ============================================
    // IDLE CHECK RUNNABLE (runs every second)
    // ============================================
    private val idleCheckRunnable = object : Runnable {
        override fun run() {
            if (!isMonitoring || isLoggingOut) return

            checkIdleStatus()

            // Schedule next check
            handler.postDelayed(this, CHECK_INTERVAL_MS)
        }
    }

    // ============================================
    // BACKEND UPDATE RUNNABLE (runs every 5s)
    // ============================================
    private val backendUpdateRunnable = object : Runnable {
        override fun run() {
            if (!isMonitoring || isLoggingOut) return

            checkAndUpdateBackend()

            handler.postDelayed(this, BACKEND_UPDATE_INTERVAL * 1000L)
        }
    }

    // ============================================
    // PUBLIC API
    // ============================================

    /**
     * Start monitoring session idle time.
     * Call this when user is authenticated (e.g., in DashboardActivity.onCreate)
     */
    fun startMonitoring() {
        if (isMonitoring) {
            Log.w(TAG, "⚠️ Session monitoring already started")
            return
        }

        Log.d(TAG, "🚀 Starting session monitoring")
        Log.d(TAG, "📊 Warning: ${WARNING_THRESHOLD}s, Critical: ${CRITICAL_THRESHOLD}s, Logout: ${MAX_IDLE_TIME}s")
        Log.d(TAG, "📊 Backend update: Every ${BACKEND_UPDATE_INTERVAL}s if idle < ${BACKEND_UPDATE_MAX_IDLE}s")

        isMonitoring = true
        isLoggingOut = false
        waitingForAcknowledgment = false
        currentWarningLevel = null
        lastActivityTime = System.currentTimeMillis()
        lastBackendUpdateTime = System.currentTimeMillis()

        // Start periodic checks
        handler.postDelayed(idleCheckRunnable, CHECK_INTERVAL_MS)
        // Delay the first backend update to avoid racing with parallel API calls
        // that fire during dashboard initialization (loadUserData, preloadArhiva).
        // Calling update-session-activity immediately after login is unnecessary
        // anyway — the session was just created.
        handler.postDelayed(backendUpdateRunnable, 15_000L)

        Log.d(TAG, "✅ Session monitoring started")
    }

    /**
     * Stop monitoring. Call in onDestroy or before logout.
     */
    fun stopMonitoring() {
        if (!isMonitoring) return

        Log.d(TAG, "🛑 Stopping session monitoring")
        isMonitoring = false
        waitingForAcknowledgment = false
        currentWarningLevel = null

        handler.removeCallbacks(idleCheckRunnable)
        handler.removeCallbacks(backendUpdateRunnable)

        Log.d(TAG, "✅ Session monitoring stopped")
    }

    /**
     * Call this on every user interaction (touch, scroll, key press).
     * Activity is BLOCKED if a warning is showing and awaiting acknowledgment.
     */
    fun onUserActivity() {
        if (!isMonitoring) return

        // 🚨 CRITICAL: If warning is showing, BLOCK activity
        if (waitingForAcknowledgment) {
            Log.w(TAG, "⚠️ Activity blocked - user must acknowledge warning first!")
            return
        }

        lastActivityTime = System.currentTimeMillis()
    }

    /**
     * User clicked "Rămâi Activ" in the warning dialog.
     * Resets idle timer, updates backend, refreshes token.
     */
    fun onStayActiveClicked() {
        Log.d(TAG, "👆 User clicked 'Rămâi Activ' - acknowledging warning")

        val previousLevel = currentWarningLevel

        // Unblock activity
        waitingForAcknowledgment = false
        currentWarningLevel = null

        // Reset idle timer
        lastActivityTime = System.currentTimeMillis()

        // Dismiss dialog
        listener.onDismissWarning()

        // Update backend immediately
        lastBackendUpdateTime = System.currentTimeMillis()
        listener.onBackendActivityUpdate("stay-active-button")

        // Refresh token
        listener.onRefreshToken()

        Log.d(TAG, "✅ Warning acknowledged (was: $previousLevel), idle timer reset")
    }

    /**
     * Returns current idle time in seconds.
     */
    fun getIdleSeconds(): Int {
        return ((System.currentTimeMillis() - lastActivityTime) / 1000).toInt()
    }

    /**
     * Returns remaining seconds before auto-logout.
     */
    fun getRemainingSeconds(): Int {
        return maxOf(0, MAX_IDLE_TIME - getIdleSeconds())
    }

    fun isWaitingForAcknowledgment(): Boolean = waitingForAcknowledgment

    // ============================================
    // IDLE STATUS CHECK (runs every second)
    // ============================================
    private fun checkIdleStatus() {
        val idleSeconds = getIdleSeconds()
        val remainingSeconds = getRemainingSeconds()

        // ─── AUTO-LOGOUT ─────────────────────────────────
        if (idleSeconds >= MAX_IDLE_TIME) {
            if (!isLoggingOut) {
                Log.e(TAG, "🚨 AUTO-LOGOUT: User idle for ${idleSeconds}s (max: ${MAX_IDLE_TIME}s)")

                isLoggingOut = true
                waitingForAcknowledgment = false
                currentWarningLevel = null

                // Stop monitoring
                stopMonitoring()

                // Dismiss any dialog
                listener.onDismissWarning()

                // Trigger logout
                listener.onAutoLogout("Sesiune expirată din cauza inactivității.")
            }
            return
        }

        // ─── CRITICAL WARNING (14 min) ───────────────────
        if (idleSeconds >= CRITICAL_THRESHOLD && currentWarningLevel != WarningLevel.CRITICAL) {
            Log.w(TAG, "🚨 CRITICAL: ${remainingSeconds}s remaining before auto-logout")

            currentWarningLevel = WarningLevel.CRITICAL
            waitingForAcknowledgment = true

            listener.onShowWarning(WarningLevel.CRITICAL, remainingSeconds)
            return
        }

        // ─── WARNING (12 min) ────────────────────────────
        if (idleSeconds >= WARNING_THRESHOLD && currentWarningLevel == null) {
            Log.w(TAG, "⚠️ WARNING: ${remainingSeconds}s remaining before auto-logout")

            currentWarningLevel = WarningLevel.WARNING
            waitingForAcknowledgment = true

            listener.onShowWarning(WarningLevel.WARNING, remainingSeconds)
            return
        }

        // ─── UPDATE REMAINING SECONDS IN DIALOG ──────────
        if (currentWarningLevel != null) {
            listener.onUpdateRemainingSeconds(remainingSeconds)
        }
    }

    // ============================================
    // BACKEND UPDATE CHECK (runs every 5s)
    // ============================================
    private fun checkAndUpdateBackend() {
        val now = System.currentTimeMillis()
        val secondsSinceLastUpdate = ((now - lastBackendUpdateTime) / 1000).toInt()
        val idleSeconds = getIdleSeconds()

        // Only update if user is active (idle < 5s) and enough time passed
        if (secondsSinceLastUpdate >= BACKEND_UPDATE_INTERVAL && idleSeconds < BACKEND_UPDATE_MAX_IDLE) {
            Log.d(TAG, "⏱️ Backend update: user active (idle: ${idleSeconds}s)")
            lastBackendUpdateTime = now
            listener.onBackendActivityUpdate("periodic-5s")
        }
    }

    // ============================================
    // WARNING LEVELS
    // ============================================
    enum class WarningLevel {
        WARNING,    // 12 min → yellow
        CRITICAL    // 14 min → red
    }

    // ============================================
    // LISTENER INTERFACE
    // ============================================
    interface SessionMonitorListener {
        /** Show idle warning dialog */
        fun onShowWarning(level: WarningLevel, remainingSeconds: Int)

        /** Update countdown in dialog */
        fun onUpdateRemainingSeconds(remainingSeconds: Int)

        /** Dismiss warning dialog */
        fun onDismissWarning()

        /** Auto-logout triggered */
        fun onAutoLogout(message: String)

        /** Update backend session activity */
        fun onBackendActivityUpdate(reason: String)

        /** Refresh access token */
        fun onRefreshToken()
    }
}
