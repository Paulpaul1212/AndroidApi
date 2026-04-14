package arch.emip.ong.api

import arch.emip.ong.models.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

/**
 * Auth API service — UPDATED for Phase 1.
 *
 * Changes from original:
 * + Added logout-by-idle endpoint (for SessionMonitor)
 * + Added session-status endpoint (for session validation)
 */
interface AuthApiService {

    // ============================================
    // LOGIN
    // ============================================
    @POST("api/Auth/login")
    suspend fun login(@Body credentials: LoginDto): Response<LoginResponse>

    // ============================================
    // REGISTER
    // ============================================
    @POST("api/Auth/register")
    suspend fun register(@Body data: RegisterDto): Response<RegisterResponse>

    // ============================================
    // TWO-FACTOR AUTHENTICATION
    // ============================================
    @POST("api/Auth/start-2fa")
    suspend fun startTwoFactor(@Body data: StartTwoFactorDto): Response<StartTwoFactorResponse>

    @POST("api/Auth/verify-2fa")
    suspend fun verifyTwoFactor(@Body data: VerifyTwoFactorDto): Response<TwoFactorResponse>

    // ============================================
    // USER PROFILE
    // ============================================
    @GET("api/Auth/me")
    suspend fun getCurrentUser(): Response<User>

    // ============================================
    // TOGGLE TWO-FACTOR AUTHENTICATION
    // ============================================
    @PUT("api/Auth/toggle-2fa")
    suspend fun toggleTwoFactor(@Body data: ToggleTwoFactorDto): Response<ToggleTwoFactorResponse>

    // ============================================
    // FORGOT PASSWORD
    // ============================================
    @POST("api/Auth/forgot-password")
    suspend fun forgotPassword(@Body data: ForgotPasswordDto): Response<ForgotPasswordResponse>

    // ============================================
    // TOKEN REFRESH
    // ============================================
    @POST("api/Auth/refresh-token")
    suspend fun refreshToken(): Response<RefreshTokenResponse>

    // ============================================
    // SESSION MANAGEMENT
    // ============================================

    /**
     * Update session activity on backend.
     * Called periodically by SessionMonitor when user is active.
     */
    @POST("api/Auth/update-session-activity")
    suspend fun updateSessionActivity(): Response<Unit>

    /**
     * Get current session status from backend.
     * Returns whether session is still valid, remaining time, etc.
     *
     * NEW - Phase 1: Needed by SessionMonitor for server-side validation.
     * Equivalent to: authService.getSessionStatus() in web app.
     */
    @GET("api/Auth/session-status")
    suspend fun getSessionStatus(): Response<SessionStatusResponse>

    // ============================================
    // LOGOUT
    // ============================================
    @POST("api/Auth/logout")
    suspend fun logout(): Response<Void>

    @POST("api/Auth/logout-all")
    suspend fun logoutAll(): Response<Unit>

    /**
     * Logout due to idle timeout.
     * Informs backend that logout was caused by inactivity (not user-initiated).
     * Backend records this differently in security audit logs.
     *
     * NEW - Phase 1: Called by SessionMonitor on auto-logout.
     * Equivalent to: authService.logoutByIdle() in web app.
     */
    @POST("api/Auth/logout-by-idle")
    suspend fun logoutByIdle(): Response<Unit>
}
