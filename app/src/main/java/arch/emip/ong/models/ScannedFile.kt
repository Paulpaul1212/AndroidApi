package arch.emip.ong.models

/**
 * Represents a locally scanned document inside a folder.
 */
data class ScannedFile(
    val id: String,              // Unique ID (timestamp-based)
    val name: String,            // User-given name
    val fileName: String,        // Actual file name on disk
    val folderId: String?,       // Which folder this file belongs to (null = root)
    val pageCount: Int,          // Number of pages scanned
    val fileSizeBytes: Long,     // File size in bytes
    val createdAt: Long,         // Timestamp when scanned
    val filePath: String         // Full path to the PDF file
) {
    fun formattedSize(): String {
        return when {
            fileSizeBytes < 1024 -> "$fileSizeBytes B"
            fileSizeBytes < 1024 * 1024 -> "${fileSizeBytes / 1024} KB"
            else -> String.format("%.1f MB", fileSizeBytes / (1024.0 * 1024.0))
        }
    }

    fun formattedDate(): String {
        val sdf = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale("ro"))
        return sdf.format(java.util.Date(createdAt))
    }
}
