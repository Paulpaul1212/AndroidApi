package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

/**
 * Response from GET /api/Auth/session-status.
 * Used by SessionMonitor to validate session with backend.
 */
data class SessionStatusResponse(
    @SerializedName("isActive") val isActive: Boolean,
    @SerializedName("remainingSeconds") val remainingSeconds: Int? = null,
    @SerializedName("idleSeconds") val idleSeconds: Int? = null,
    @SerializedName("maxIdleSeconds") val maxIdleSeconds: Int? = null,
    @SerializedName("absoluteTimeoutSeconds") val absoluteTimeoutSeconds: Int? = null
)
