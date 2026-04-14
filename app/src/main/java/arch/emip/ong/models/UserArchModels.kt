package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

// ── EF keyless models ────────────────────────────────────────────

data class UserArchLibrarieDto(
    @SerializedName("userArchLibrarieID") val userArchLibrarieID: Int,
    @SerializedName("userID")             val userID: String,
    @SerializedName("librarieNume")       val librarieNume: String,
    @SerializedName("librarieDescriere")  val librarieDescriere: String?,
    @SerializedName("createdDate")        val createdDate: String,
    @SerializedName("createdBy")          val createdBy: String?
)

data class UserArchFolderDto(
    @SerializedName("folderID")           val folderID: Int,
    @SerializedName("parentFolderID")     val parentFolderID: Int?,
    @SerializedName("userArchLibrarieID") val userArchLibrarieID: Int,
    @SerializedName("userID")             val userID: String,
    @SerializedName("folderNume")         val folderNume: String,
    @SerializedName("folderDescriere")    val folderDescriere: String?,
    @SerializedName("createdDate")        val createdDate: String,
    @SerializedName("createdBy")          val createdBy: String?
)

data class UserArchFisierDto(
    @SerializedName("fisierID")           val fisierID: Int,
    @SerializedName("folderID")           val folderID: Int?,
    @SerializedName("userArchLibrarieID") val userArchLibrarieID: Int,
    @SerializedName("userID")             val userID: String,
    @SerializedName("fisierNume")         val fisierNume: String,
    @SerializedName("fisierPath")         val fisierPath: String,
    @SerializedName("fisierExtensie")     val fisierExtensie: String?,
    @SerializedName("fisierSize")         val fisierSize: Long?,
    @SerializedName("observatii")         val observatii: String?,
    @SerializedName("createdDate")        val createdDate: String,
    @SerializedName("createdBy")          val createdBy: String?
) {
    fun formattedSize(): String = when {
        fisierSize == null   -> ""
        fisierSize < 1024    -> "$fisierSize B"
        fisierSize < 1048576 -> "${fisierSize / 1024} KB"
        else -> String.format("%.1f MB", fisierSize / 1048576.0)
    }
}

// ── Composite responses ──────────────────────────────────────────

data class UserArchRootResponse(
    @SerializedName("librarie") val librarie: UserArchLibrarieDto,
    @SerializedName("foldere")  val foldere: List<UserArchFolderDto>
)

data class UserArchFolderDetailResponse(
    @SerializedName("folder")     val folder: UserArchFolderDto,
    @SerializedName("breadcrumb") val breadcrumb: List<UserArchFolderDto>,
    @SerializedName("subfoldere") val subfoldere: List<UserArchFolderDto>,
    @SerializedName("fisiere")    val fisiere: List<UserArchFisierDto>
)

data class CheckFolderNumeResponse(
    @SerializedName("exists") val exists: Boolean
)

data class UploadFisierResponse(
    @SerializedName("fisierID") val fisierID: Int
)

// ── Request bodies ───────────────────────────────────────────────

data class AddFolderRequest(
    @SerializedName("folderNume")     val folderNume: String,
    @SerializedName("parentFolderID") val parentFolderID: Int? = null
)

data class UpdateFolderRequest(
    @SerializedName("folderNume") val folderNume: String
)

data class UpdateFisierObservatiiRequest(
    @SerializedName("observatii") val observatii: String
)