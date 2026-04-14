package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class VerifyTwoFactorDto(
    @SerializedName("twoFactorSessionId") val twoFactorSessionId: String,
    @SerializedName("code") val code: String
)
