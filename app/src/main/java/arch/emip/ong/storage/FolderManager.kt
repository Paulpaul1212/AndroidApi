package arch.emip.ong.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import arch.emip.ong.models.Folder
import arch.emip.ong.models.ScannedFile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileOutputStream

/**
 * Manages folders (infinite nesting) and scanned documents.
 * Creates REAL folders on device storage in Downloads/eMIP/
 *
 * Structure on device:
 *   Downloads/eMIP/
 *   ├── Facturi 2026/
 *   │   ├── Electricitate/
 *   │   │   └── scan1.pdf
 *   │   └── Gaz/
 *   └── Contracte/
 */
class FolderManager(private val context: Context) {

    companion object {
        private const val TAG = "FolderManager"
        private const val FOLDERS_INDEX = "folders_index.json"
        private const val FILES_INDEX = "files_index.json"
        private const val SCAN_DIRECTORY = "scanned_docs"
        const val PUBLIC_ROOT = "Download/eMIP"
    }

    private val gson = Gson()

    // ════════════════════════════════════════════════════════════
    // SCAN DIRECTORY (app private, for index)
    // ════════════════════════════════════════════════════════════

    fun getScanDirectory(): File {
        val dir = File(context.filesDir, SCAN_DIRECTORY)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    // ════════════════════════════════════════════════════════════
    // PUBLIC FOLDER PATH (Downloads/eMIP/...)
    // ════════════════════════════════════════════════════════════

    /**
     * Get the full public path for a folder.
     * Example: Downloads/eMIP/Facturi 2026/Electricitate
     */
    fun getPublicFolderPath(folderId: String?): String {
        if (folderId == null) return PUBLIC_ROOT

        val breadcrumbs = getBreadcrumbs(folderId)
        val path = breadcrumbs.joinToString("/") { it.name }
        return "$PUBLIC_ROOT/$path"
    }

    /**
     * Create the real folder on device storage.
     * Android 9-: Direct file system
     * Android 10+: Direct file system (Downloads is still writable)
     */
    fun createPublicFolder(folderId: String): Boolean {
        return try {
            val relativePath = getPublicFolderPath(folderId)
            val publicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                relativePath.removePrefix("Download/")
            )
            if (!publicDir.exists()) {
                val created = publicDir.mkdirs()
                Log.d(TAG, "Created public folder: ${publicDir.absolutePath} = $created")
                created
            } else {
                Log.d(TAG, "Public folder already exists: ${publicDir.absolutePath}")
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create public folder", e)
            false
        }
    }

    /**
     * Save a PDF to the public folder on device.
     * Returns the public Uri if successful.
     */
    fun saveToPublicFolder(sourceUri: Uri, displayName: String, folderId: String?): Uri? {
        return try {
            val relativePath = getPublicFolderPath(folderId)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10+: MediaStore
                val contentValues = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, "$displayName.pdf")
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }

                val uri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues
                )
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        context.contentResolver.openInputStream(sourceUri)?.use { input ->
                            input.copyTo(output)
                        }
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                    context.contentResolver.update(uri, contentValues, null, null)
                    Log.d(TAG, "Saved PDF to public: $relativePath/$displayName.pdf")
                }
                uri
            } else {
                // Android 9-: Direct file write
                val publicDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    relativePath.removePrefix("Download/")
                )
                if (!publicDir.exists()) publicDir.mkdirs()

                val publicFile = File(publicDir, "$displayName.pdf")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(publicFile).use { output -> input.copyTo(output) }
                }
                Log.d(TAG, "Saved PDF to: ${publicFile.absolutePath}")
                Uri.fromFile(publicFile)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save to public folder", e)
            null
        }
    }

    /**
     * Delete a real public folder from device storage (recursive).
     */
    fun deletePublicFolder(folderId: String) {
        try {
            val relativePath = getPublicFolderPath(folderId)
            val publicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                relativePath.removePrefix("Download/")
            )
            if (publicDir.exists()) {
                publicDir.deleteRecursively()
                Log.d(TAG, "Deleted public folder: ${publicDir.absolutePath}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete public folder", e)
        }
    }

    /**
     * Rename a real public folder on device storage.
     */
    fun renamePublicFolder(folderId: String, oldName: String, newName: String) {
        try {
            val folder = getFolder(folderId) ?: return
            val parentPath = getPublicFolderPath(folder.parentId)
            val parentDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                parentPath.removePrefix("Download/")
            )
            val oldDir = File(parentDir, oldName)
            val newDir = File(parentDir, newName)
            if (oldDir.exists()) {
                oldDir.renameTo(newDir)
                Log.d(TAG, "Renamed public folder: $oldName -> $newName")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to rename public folder", e)
        }
    }

    // ════════════════════════════════════════════════════════════
    // FOLDERS (index)
    // ════════════════════════════════════════════════════════════

    fun getFolders(parentId: String?): List<Folder> {
        return getAllFolders().filter { it.parentId == parentId }
            .sortedByDescending { it.createdAt }
    }

    fun getFolder(folderId: String): Folder? {
        return getAllFolders().find { it.id == folderId }
    }

    /**
     * Create a new folder in index. Public folder creation is handled by DashboardActivity.
     */
    fun createFolder(name: String, parentId: String?): Folder {
        val folder = Folder(
            id = System.currentTimeMillis().toString(),
            name = name,
            parentId = parentId,
            createdAt = System.currentTimeMillis()
        )
        val folders = getAllFolders().toMutableList()
        folders.add(folder)
        saveFoldersIndex(folders)
        Log.d(TAG, "Created folder index: ${folder.name} (parent: ${parentId ?: "root"})")
        return folder
    }

    fun renameFolder(folderId: String, newName: String) {
        val folders = getAllFolders().toMutableList()
        val index = folders.indexOfFirst { it.id == folderId }
        if (index >= 0) {
            val oldName = folders[index].name
            folders[index] = folders[index].copy(name = newName)
            saveFoldersIndex(folders)

            // Rename real folder on device
            renamePublicFolder(folderId, oldName, newName)
            Log.d(TAG, "Renamed folder: $oldName -> $newName")
        }
    }

    fun deleteFolder(folderId: String) {
        val allFolders = getAllFolders().toMutableList()
        val allFiles = getAllFiles().toMutableList()

        // Delete real public folder first
        deletePublicFolder(folderId)

        // Collect all folder IDs to delete (recursive)
        val folderIdsToDelete = mutableSetOf(folderId)
        collectChildFolderIds(folderId, allFolders, folderIdsToDelete)

        // Delete all files in these folders (private storage)
        val filesToDelete = allFiles.filter { it.folderId in folderIdsToDelete }
        for (file in filesToDelete) {
            File(file.filePath).delete()
        }
        allFiles.removeAll { it.folderId in folderIdsToDelete }

        // Delete the folders from index
        allFolders.removeAll { it.id in folderIdsToDelete }

        saveFoldersIndex(allFolders)
        saveFilesIndex(allFiles)

        Log.d(TAG, "Deleted folder + ${folderIdsToDelete.size - 1} subfolders + ${filesToDelete.size} files")
    }

    private fun collectChildFolderIds(
        parentId: String,
        allFolders: List<Folder>,
        result: MutableSet<String>
    ) {
        val children = allFolders.filter { it.parentId == parentId }
        for (child in children) {
            result.add(child.id)
            collectChildFolderIds(child.id, allFolders, result)
        }
    }

    fun getBreadcrumbs(folderId: String?): List<Folder> {
        if (folderId == null) return emptyList()

        val breadcrumbs = mutableListOf<Folder>()
        var currentId: String? = folderId

        while (currentId != null) {
            val folder = getFolder(currentId) ?: break
            breadcrumbs.add(0, folder)
            currentId = folder.parentId
        }

        return breadcrumbs
    }

    fun getSubfolderCount(folderId: String): Int {
        return getAllFolders().count { it.parentId == folderId }
    }

    fun getFileCountInFolder(folderId: String?): Int {
        return getAllFiles().count { it.folderId == folderId }
    }

    // ════════════════════════════════════════════════════════════
    // FILES (index)
    // ════════════════════════════════════════════════════════════

    fun getFiles(folderId: String?): List<ScannedFile> {
        return getAllFiles()
            .filter { it.folderId == folderId }
            .sortedByDescending { it.createdAt }
    }

    fun saveFileEntry(file: ScannedFile) {
        val files = getAllFiles().toMutableList()
        files.add(0, file)
        saveFilesIndex(files)
        Log.d(TAG, "Saved file: ${file.name} in folder ${file.folderId ?: "root"}")
    }

    fun deleteFile(fileId: String): Boolean {
        val files = getAllFiles().toMutableList()
        val fileToDelete = files.find { it.id == fileId } ?: return false

        File(fileToDelete.filePath).delete()
        files.removeAll { it.id == fileId }
        saveFilesIndex(files)

        Log.d(TAG, "Deleted file: ${fileToDelete.name}")
        return true
    }

    fun renameFile(fileId: String, newName: String) {
        val files = getAllFiles().toMutableList()
        val index = files.indexOfFirst { it.id == fileId }
        if (index >= 0) {
            files[index] = files[index].copy(name = newName)
            saveFilesIndex(files)
        }
    }

    fun getFile(fileId: String): ScannedFile? {
        return getAllFiles().find { it.id == fileId }
    }

    fun generateFileName(userTitle: String): String {
        val sanitized = userTitle
            .replace(Regex("[^a-zA-Z0-9\\s-]"), "")
            .replace(Regex("\\s+"), "_")
            .take(50)
        return "${sanitized}.pdf"
    }

    // ════════════════════════════════════════════════════════════
    // STATS
    // ════════════════════════════════════════════════════════════

    fun getTotalFileCount(): Int = getAllFiles().size
    fun getTotalFolderCount(): Int = getAllFolders().size
    fun getTotalStorageUsed(): Long = getAllFiles().sumOf { it.fileSizeBytes }

    // ════════════════════════════════════════════════════════════
    // PERSISTENCE
    // ════════════════════════════════════════════════════════════

    private fun getAllFolders(): List<Folder> {
        val file = File(context.filesDir, FOLDERS_INDEX)
        if (!file.exists()) return emptyList()
        return try {
            val type = object : TypeToken<List<Folder>>() {}.type
            gson.fromJson(file.readText(), type) ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read folders index", e)
            emptyList()
        }
    }

    private fun saveFoldersIndex(folders: List<Folder>) {
        try {
            File(context.filesDir, FOLDERS_INDEX).writeText(gson.toJson(folders))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save folders index", e)
        }
    }

    private fun getAllFiles(): List<ScannedFile> {
        val file = File(context.filesDir, FILES_INDEX)
        if (!file.exists()) return emptyList()
        return try {
            val type = object : TypeToken<List<ScannedFile>>() {}.type
            val files: List<ScannedFile> = gson.fromJson(file.readText(), type) ?: emptyList()
            files.filter { File(it.filePath).exists() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read files index", e)
            emptyList()
        }
    }

    private fun saveFilesIndex(files: List<ScannedFile>) {
        try {
            File(context.filesDir, FILES_INDEX).writeText(gson.toJson(files))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save files index", e)
        }
    }
}