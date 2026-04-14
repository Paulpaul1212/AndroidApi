package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class LoginResponse(
    @SerializedName("requiresTwoFactor") val requiresTwoFactor: Boolean,
    @SerializedName("twoFactorSessionId") val twoFactorSessionId: String? = null,
    @SerializedName("availableMethods") val availableMethods: List<TwoFactorMethodOption>? = null,
    @SerializedName("securityReason") val securityReason: String? = null,
    @SerializedName("threatLevel") val threatLevel: String? = null,
    @SerializedName("reasons") val reasons: List<String>? = null,

    // Returned when 2FA is bypassed (user.TwoFactorEnabled == false).
    // In that case requiresTwoFactor == false and the backend has already set
    // the access/refresh/session cookies — the client can navigate to dashboard.
    @SerializedName("twoFactorEnabled") val twoFactorEnabled: Boolean? = null,
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("sessionId") val sessionId: String? = null,
    @SerializedName("accessToken") val accessToken: String? = null,
    @SerializedName("expiresIn") val expiresIn: Int? = null,
    @SerializedName("deviceTrusted") val deviceTrusted: Boolean? = null,
    @SerializedName("deviceName") val deviceName: String? = null
)
