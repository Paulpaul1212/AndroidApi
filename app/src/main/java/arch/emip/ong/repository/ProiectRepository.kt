package arch.emip.ong.repository

import android.content.Context
import android.util.Log
import arch.emip.ong.api.ProiectApiService
import arch.emip.ong.api.RetrofitClient
import arch.emip.ong.models.Proiect
import arch.emip.ong.storage.ProjectCache

/**
 * Repository for Projects.
 * Combines API calls with local caching.
 * Equivalent to proiectService + projectCache in the web app.
 */
class ProiectRepository(context: Context) {

    companion object {
        private const val TAG = "ProiectRepository"
    }

    private val api: ProiectApiService =
        RetrofitClient.getInstance(context).create(ProiectApiService::class.java)
    val cache = ProjectCache(context)

    /**
     * Get projects: returns cached data first, then fetches fresh data.
     * If forceRefresh is true, always hits the API.
     */
    suspend fun getProjects(forceRefresh: Boolean = false): List<Proiect> {
        // Return cache immediately if available and not forcing refresh
        if (!forceRefresh) {
            val cached = cache.getProjects()
            if (cached != null && !cache.isStale()) {
                Log.d(TAG, "📦 Returning ${cached.size} projects from cache")
                return cached
            }
        }

        // Fetch from API
        return fetchProjectsFromApi()
    }

    /**
     * Fetch projects from API and update cache.
     * Throws exception on failure.
     */
    suspend fun fetchProjectsFromApi(): List<Proiect> {
        Log.d(TAG, "🌐 Fetching projects from API...")

        val response = api.getProjects()

        if (response.isSuccessful) {
            val projects = response.body() ?: emptyList()
            cache.setProjects(projects)
            Log.d(TAG, "✅ Fetched ${projects.size} projects")
            return projects
        } else {
            val errorMsg = response.errorBody()?.string() ?: "Failed to load projects"
            Log.e(TAG, "❌ API error: ${response.code()} - $errorMsg")
            throw Exception(errorMsg)
        }
    }

    /**
     * Get a single project by ID (from cache).
     */
    fun getProjectById(id: Int): Proiect? {
        return cache.getProjectById(id)
    }

    /**
     * Sync projects after login.
     * Called once after successful authentication.
     */
    suspend fun syncAfterLogin(): List<Proiect> {
        return try {
            fetchProjectsFromApi()
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ Failed to sync projects after login: ${e.message}")
            emptyList()
        }
    }

    /**
     * Clear cache (on logout).
     */
    fun clearCache() {
        cache.clearAll()
    }
}
