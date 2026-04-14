package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class StartTwoFactorResponse(
    @SerializedName("twoFactorSessionId") val twoFactorSessionId: String,
    @SerializedName("method") val method: String,
    @SerializedName("destination") val destination: String,  // Masked email/phone
    @SerializedName("expiresIn") val expiresIn: Int,
    @SerializedName("message") val message: String
)
