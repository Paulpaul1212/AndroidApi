package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class RefreshTokenResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("expiresIn") val expiresIn: Int = 0,
    @SerializedName("message") val message: String = ""
)

data class RefreshTokenError(
    @SerializedName("error") val error: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("details") val details: RefreshTokenErrorDetails? = null,
    @SerializedName("threatLevel") val threatLevel: String? = null,
    @SerializedName("requiresRelogin") val requiresRelogin: Boolean? = null
)

data class RefreshTokenErrorDetails(
    @SerializedName("reason") val reason: String? = null,
    @SerializedName("requiresRelogin") val requiresRelogin: Boolean? = null,
    @SerializedName("idleMinutes") val idleMinutes: Int? = null,
    @SerializedName("maxIdleMinutes") val maxIdleMinutes: Int? = null,
    @SerializedName("sessionsRevoked") val sessionsRevoked: Int? = null,
    @SerializedName("tokensRevoked") val tokensRevoked: Int? = null,
    @SerializedName("isDifferentIp") val isDifferentIp: Boolean? = null
)

/** Generic error body returned by backend */
data class ApiError(
    @SerializedName("error") val error: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("title") val title: String? = null
)
