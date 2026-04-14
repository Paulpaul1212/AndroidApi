package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class ToggleTwoFactorDto(
    @SerializedName("enabled") val enabled: Boolean
)

data class ToggleTwoFactorResponse(
    @SerializedName("message") val message: String? = null,
    @SerializedName("twoFactorEnabled") val twoFactorEnabled: Boolean = false
)
