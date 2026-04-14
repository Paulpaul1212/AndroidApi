package arch.emip.ong.api

import arch.emip.ong.models.Proiect
import retrofit2.Response
import retrofit2.http.GET

/**
 * Retrofit API interface for Projects.
 * Equivalent to proiectService.ts in the web app.
 */
interface ProiectApiService {

    /**
     * Fetch all projects the user has access to.
     * GET /api/Proiect
     */
    @GET("api/Proiect")
    suspend fun getProjects(): Response<List<Proiect>>
}
