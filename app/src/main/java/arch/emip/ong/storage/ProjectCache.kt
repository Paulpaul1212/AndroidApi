package arch.emip.ong.storage

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import arch.emip.ong.models.Proiect
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Project cache using SharedPreferences.
 * Equivalent to projectCache.js in the web app (localStorage-backed).
 *
 * Two cache levels:
 * 1. In-memory cache for instant access
 * 2. SharedPreferences for persistence across app restarts
 */
class ProjectCache(context: Context) {

    companion object {
        private const val TAG = "ProjectCache"
        private const val PREFS_NAME = "emip_projects_cache"
        private const val KEY_PROJECTS_JSON = "projects_json"
        private const val KEY_PROJECTS_TIMESTAMP = "projects_timestamp"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    // In-memory cache for instant access (no disk I/O)
    @Volatile
    private var memoryCache: List<Proiect>? = null

    // ============================================
    // PROJECTS LIST CACHE
    // ============================================

    /**
     * Save projects to both memory and disk cache.
     */
    fun setProjects(projects: List<Proiect>) {
        memoryCache = projects
        try {
            prefs.edit()
                .putString(KEY_PROJECTS_JSON, gson.toJson(projects))
                .putLong(KEY_PROJECTS_TIMESTAMP, System.currentTimeMillis())
                .apply()
            Log.d(TAG, "✅ Cached ${projects.size} projects")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to cache projects", e)
        }
    }

    /**
     * Get projects from memory first, then disk.
     * Returns null if no cache exists.
     */
    fun getProjects(): List<Proiect>? {
        // Memory first
        memoryCache?.let { return it }

        // Disk fallback
        return try {
            val json = prefs.getString(KEY_PROJECTS_JSON, null) ?: return null
            val type = object : TypeToken<List<Proiect>>() {}.type
            val projects: List<Proiect> = gson.fromJson(json, type)
            memoryCache = projects // Promote to memory
            Log.d(TAG, "📦 Loaded ${projects.size} projects from disk cache")
            projects
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to read projects cache", e)
            null
        }
    }

    /**
     * Find a single project by ID from cache.
     */
    fun getProjectById(id: Int): Proiect? {
        return getProjects()?.find { it.proiectId == id }
    }

    /**
     * Get cache timestamp (millis since epoch).
     */
    fun getTimestamp(): Long {
        return prefs.getLong(KEY_PROJECTS_TIMESTAMP, 0)
    }

    /**
     * Check if cache is stale (older than maxAgeMs).
     */
    fun isStale(maxAgeMs: Long = 5 * 60 * 1000): Boolean {
        val timestamp = getTimestamp()
        if (timestamp == 0L) return true
        return (System.currentTimeMillis() - timestamp) > maxAgeMs
    }

    /**
     * Clear all project caches.
     */
    fun clearAll() {
        memoryCache = null
        prefs.edit().clear().apply()
        Log.d(TAG, "🗑️ Project cache cleared")
    }
}
