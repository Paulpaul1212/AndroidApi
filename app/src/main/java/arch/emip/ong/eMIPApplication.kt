package arch.emip.ong

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

/**
 * Main Application class.
 *
 * Tracks when the app goes to background/foreground to trigger
 * re-authentication with device lock screen (PIN/pattern/fingerprint).
 *
 * Grace period: app does not re-lock if it returns to foreground within
 * GRACE_PERIOD_MS (30s) — avoids re-auth on accidental home presses.
 *
 * suppressLockFor(): time-bounded suppression for external activities
 * (scanner, camera, share, PDF viewer). If the user stays away longer
 * than the suppression window, re-auth is required on return.
 */
class eMIPApplication : Application() {

    companion object {
        /** Whether the app is currently unlocked (authenticated) */
        var isUnlocked = false

        /** Whether the app is in the foreground */
        var isInForeground = false

        /** Timestamp when the app was backgrounded (0 = not backgrounded) */
        var backgroundedAt: Long = 0L

        /** System time until which background→lock is suppressed (external activities) */
        var suppressLockUntil: Long = 0L

        /** App does not re-lock if it returns to foreground within this window */
        const val GRACE_PERIOD_MS = 30_000L  // 30 seconds

        /**
         * Call this to lock the app (require re-authentication).
         */
        fun lock() {
            isUnlocked = false
        }

        /**
         * Call this after successful authentication.
         */
        fun unlock() {
            isUnlocked = true
        }

        /**
         * Suppress the next background→lock for [durationMs].
         * Call before launching external activities (scanner, camera, share, PDF viewer).
         * If the user stays away longer than the window, re-auth is required on return.
         */
        fun suppressLockFor(durationMs: Long = 5 * 60 * 1000L) {
            suppressLockUntil = System.currentTimeMillis() + durationMs
        }
    }

    override fun onCreate() {
        super.onCreate()
        ProcessLifecycleOwner.get().lifecycle.addObserver(AppLifecycleObserver())
    }

    /**
     * Observes the entire app's lifecycle.
     *
     * onStop: records when app was backgrounded (unless inside suppression window).
     * onStart: if app was backgrounded longer than GRACE_PERIOD_MS, locks it.
     */
    inner class AppLifecycleObserver : DefaultLifecycleObserver {

        override fun onStart(owner: LifecycleOwner) {
            isInForeground = true
            if (backgroundedAt > 0L) {
                if (System.currentTimeMillis() - backgroundedAt > GRACE_PERIOD_MS) lock()
                backgroundedAt = 0L
            }
        }

        override fun onStop(owner: LifecycleOwner) {
            isInForeground = false
            if (System.currentTimeMillis() < suppressLockUntil) {
                // Inside suppression window — external activity (scanner, camera, etc.)
                suppressLockUntil = 0L  // consume
            } else {
                // Record when we went to background; grace period check on onStart
                backgroundedAt = System.currentTimeMillis()
            }
        }
    }
}
