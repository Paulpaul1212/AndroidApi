package arch.emip.ong.repository

import android.content.Context
import android.util.Log
import arch.emip.ong.api.RetrofitClient
import arch.emip.ong.api.UserArchLibrarieApiService
import arch.emip.ong.models.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class UserArchLibrarieRepository(context: Context) {

    companion object {
        private const val TAG = "UserArchRepo"
    }

    private val api = RetrofitClient.getInstance(context)
        .create(UserArchLibrarieApiService::class.java)

    suspend fun getRoot(): UserArchRootResponse = api.getFoldereRoot()

    suspend fun getFolderDetail(folderID: Int): UserArchFolderDetailResponse =
        api.getFolderDetail(folderID)

    suspend fun checkFolderNume(parentFolderID: Int?, folderNume: String): Boolean =
        api.checkFolderNume(folderNume, parentFolderID).exists

    suspend fun addFolder(folderNume: String, parentFolderID: Int?): UserArchFolderDto =
        api.addFolder(AddFolderRequest(folderNume, parentFolderID))

    suspend fun renameFolder(folderID: Int, folderNume: String) =
        api.updateFolder(folderID, UpdateFolderRequest(folderNume))

    suspend fun deleteFolder(folderID: Int) = api.deleteFolder(folderID)

    suspend fun uploadFisier(folderID: Int, file: File): Int {
        val requestBody = file.asRequestBody("application/octet-stream".toMediaTypeOrNull())
        val multipart   = MultipartBody.Part.createFormData("file", file.name, requestBody)
        val folderPart  = folderID.toString().toRequestBody("text/plain".toMediaTypeOrNull())
        return api.uploadFisier(multipart, folderPart).fisierID
    }

    suspend fun updateFisierObservatii(fisierID: Int, observatii: String) =
        api.updateFisierObservatii(fisierID, UpdateFisierObservatiiRequest(observatii))

    suspend fun deleteFisier(fisierID: Int) = api.deleteFisier(fisierID)
}