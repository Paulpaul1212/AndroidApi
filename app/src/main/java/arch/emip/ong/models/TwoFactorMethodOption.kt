package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class TwoFactorMethodOption(
    @SerializedName("type") val type: String,       // "email" or "sms"
    @SerializedName("display") val display: String   // Masked email/phone from backend
)
