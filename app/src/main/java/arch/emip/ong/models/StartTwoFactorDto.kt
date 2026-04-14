package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class StartTwoFactorDto(
    @SerializedName("twoFactorSessionId") val twoFactorSessionId: String,
    @SerializedName("method") val method: String  // "email" or "sms"
)
