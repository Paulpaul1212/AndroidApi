package arch.emip.ong.models

/**
 * Represents a folder that can contain subfolders and scanned documents.
 * Supports infinite nesting via parentId reference.
 *
 * parentId = null → root folder (top level)
 * parentId = "abc" → subfolder inside folder with id "abc"
 */
data class Folder(
    val id: String,              // Unique ID
    val name: String,            // Folder name
    val parentId: String?,       // Parent folder ID (null = root level)
    val createdAt: Long,         // Creation timestamp
    val color: String = "#667EEA" // Folder accent color
) {
    fun formattedDate(): String {
        val sdf = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale("ro"))
        return sdf.format(java.util.Date(createdAt))
    }
}
