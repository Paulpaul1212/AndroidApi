package arch.emip.ong.storage

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import arch.emip.ong.models.UserArchFisierDto
import arch.emip.ong.models.UserArchFolderDto
import arch.emip.ong.models.UserArchRootResponse
import arch.emip.ong.models.UserArchFolderDetailResponse
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Cache în două niveluri pentru Arhiva User (UserArchLibrarie).
 *
 * Nivel 1: memorie (instant, fără I/O)
 * Nivel 2: SharedPreferences (persistă între sesiuni)
 *
 * Același pattern ca ProjectCache.
 *
 * Utilizare în DashboardActivity:
 *   val cache = UserArchCache(this)
 *
 *   // La load arhivă root:
 *   val cached = cache.getRoot()
 *   if (cached != null) renderArhiva(cached.foldere, emptyList())  // instant
 *   val fresh = api.getRoot()
 *   cache.setRoot(fresh)   // update în background
 *   renderArhiva(fresh.foldere, emptyList())
 *
 *   // La navigare în folder:
 *   val cached = cache.getFolder(folderID)
 *   if (cached != null) renderArhiva(cached.subfoldere, cached.fisiere)
 *   val fresh = api.getFolderDetail(folderID)
 *   cache.setFolder(folderID, fresh)
 *   renderArhiva(fresh.subfoldere, fresh.fisiere)
 */
class UserArchCache(context: Context) {

    companion object {
        private const val TAG = "UserArchCache"
        private const val PREFS_NAME = "emip_user_arch_cache"

        private const val KEY_ROOT_JSON      = "root_json"
        private const val KEY_ROOT_TS        = "root_ts"
        private const val KEY_FOLDER_PREFIX  = "folder_"
        private const val KEY_FOLDER_TS      = "folder_ts_"

        // Cache valabil 5 minute pentru root, 2 minute pentru foldere
        private const val ROOT_MAX_AGE_MS   = 5 * 60 * 1000L
        private const val FOLDER_MAX_AGE_MS = 2 * 60 * 1000L
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    // ── Memorie ──────────────────────────────────────────────────
    @Volatile private var memRoot: UserArchRootResponse? = null
    private val memFolders = HashMap<Int, UserArchFolderDetailResponse>()

    // ════════════════════════════════════════════════════════════
    // ROOT (librarie + foldere radacina)
    // ════════════════════════════════════════════════════════════

    fun setRoot(data: UserArchRootResponse) {
        memRoot = data
        try {
            prefs.edit()
                .putString(KEY_ROOT_JSON, gson.toJson(data))
                .putLong(KEY_ROOT_TS, System.currentTimeMillis())
                .apply()
            Log.d(TAG, "Root cached (${data.foldere.size} foldere)")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cache root", e)
        }
    }

    fun getRoot(): UserArchRootResponse? {
        memRoot?.let { return it }
        return try {
            val json = prefs.getString(KEY_ROOT_JSON, null) ?: return null
            val data = gson.fromJson(json, UserArchRootResponse::class.java)
            memRoot = data
            Log.d(TAG, "Root loaded from disk cache")
            data
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read root cache", e)
            null
        }
    }

    fun isRootStale(): Boolean {
        val ts = prefs.getLong(KEY_ROOT_TS, 0)
        return ts == 0L || (System.currentTimeMillis() - ts) > ROOT_MAX_AGE_MS
    }

    // ════════════════════════════════════════════════════════════
    // FOLDER DETAIL (breadcrumb + subfoldere + fisiere)
    // ════════════════════════════════════════════════════════════

    fun setFolder(folderID: Int, data: UserArchFolderDetailResponse) {
        memFolders[folderID] = data
        try {
            prefs.edit()
                .putString(KEY_FOLDER_PREFIX + folderID, gson.toJson(data))
                .putLong(KEY_FOLDER_TS + folderID, System.currentTimeMillis())
                .apply()
            Log.d(TAG, "Folder $folderID cached (${data.subfoldere.size} sub, ${data.fisiere.size} fis)")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cache folder $folderID", e)
        }
    }

    fun getFolder(folderID: Int): UserArchFolderDetailResponse? {
        memFolders[folderID]?.let { return it }
        return try {
            val json = prefs.getString(KEY_FOLDER_PREFIX + folderID, null) ?: return null
            val data = gson.fromJson(json, UserArchFolderDetailResponse::class.java)
            memFolders[folderID] = data
            Log.d(TAG, "Folder $folderID loaded from disk cache")
            data
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read folder cache $folderID", e)
            null
        }
    }

    fun isFolderStale(folderID: Int): Boolean {
        val ts = prefs.getLong(KEY_FOLDER_TS + folderID, 0)
        return ts == 0L || (System.currentTimeMillis() - ts) > FOLDER_MAX_AGE_MS
    }

    // ════════════════════════════════════════════════════════════
    // INVALIDARE (după add/rename/delete)
    // ════════════════════════════════════════════════════════════

    /** Invalidează root-ul (după creare/ștergere folder la root) */
    fun invalidateRoot() {
        memRoot = null
        prefs.edit().remove(KEY_ROOT_JSON).remove(KEY_ROOT_TS).apply()
        Log.d(TAG, "Root cache invalidated")
    }

    /** Invalidează un folder specific (după modificare conținut) */
    fun invalidateFolder(folderID: Int) {
        memFolders.remove(folderID)
        prefs.edit()
            .remove(KEY_FOLDER_PREFIX + folderID)
            .remove(KEY_FOLDER_TS + folderID)
            .apply()
        Log.d(TAG, "Folder $folderID cache invalidated")
    }

    /** Invalidează root + folderul curent (ex: la creare subfolder) */
    fun invalidateAfterChange(parentFolderID: Int?) {
        if (parentFolderID == null) invalidateRoot()
        else invalidateFolder(parentFolderID)
    }

    /** Curăță tot cache-ul */
    fun clearAll() {
        memRoot = null
        memFolders.clear()
        prefs.edit().clear().apply()
        Log.d(TAG, "All UserArch cache cleared")
    }
}
