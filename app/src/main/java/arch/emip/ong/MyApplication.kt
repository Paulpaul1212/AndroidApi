package arch.emip.ong

import android.app.Application
import android.util.Log

/**
 * Custom Application class.
 * Initializes global app state.
 *
 * Register in AndroidManifest.xml:
 * android:name=".MyApplication"
 */
class MyApplication : Application() {

    companion object {
        private const val TAG = "aRchApp"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "aRch Android app started")
    }
}
