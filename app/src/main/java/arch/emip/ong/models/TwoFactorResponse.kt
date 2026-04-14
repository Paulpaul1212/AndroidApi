package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class TwoFactorResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("sessionId") val sessionId: String? = null,
    @SerializedName("accessToken") val accessToken: String? = null,
    @SerializedName("expiresIn") val expiresIn: Int = 0,
    @SerializedName("deviceTrusted") val deviceTrusted: Boolean = false,
    @SerializedName("deviceName") val deviceName: String? = null
)
