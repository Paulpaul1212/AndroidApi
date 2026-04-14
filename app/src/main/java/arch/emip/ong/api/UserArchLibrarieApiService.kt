package arch.emip.ong.api

import arch.emip.ong.models.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.*

interface UserArchLibrarieApiService {

    @GET("api/UserArchLibrarie/folders")
    suspend fun getFoldereRoot(): UserArchRootResponse

    @GET("api/UserArchLibrarie/folders/check-name")
    suspend fun checkFolderNume(
        @Query("folderNume") folderNume: String,
        @Query("parentFolderID") parentFolderID: Int? = null
    ): CheckFolderNumeResponse

    @GET("api/UserArchLibrarie/folders/{id}")
    suspend fun getFolderDetail(@Path("id") id: Int): UserArchFolderDetailResponse

    @POST("api/UserArchLibrarie/folders")
    suspend fun addFolder(@Body body: AddFolderRequest): UserArchFolderDto

    @PUT("api/UserArchLibrarie/folders/{id}")
    suspend fun updateFolder(
        @Path("id") id: Int,
        @Body body: UpdateFolderRequest
    )

    @DELETE("api/UserArchLibrarie/folders/{id}")
    suspend fun deleteFolder(@Path("id") id: Int)

    @Multipart
    @POST("api/UserArchLibrarie/files")
    suspend fun uploadFisier(
        @Part file: MultipartBody.Part,
        @Part("folderID") folderID: RequestBody
    ): UploadFisierResponse

    @PUT("api/UserArchLibrarie/files/{id}")
    suspend fun updateFisierObservatii(
        @Path("id") id: Int,
        @Body body: UpdateFisierObservatiiRequest
    )

    @DELETE("api/UserArchLibrarie/files/{id}")
    suspend fun deleteFisier(@Path("id") id: Int)
}