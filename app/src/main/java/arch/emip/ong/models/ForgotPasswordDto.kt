package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class ForgotPasswordDto(
    @SerializedName("email") val email: String
)

data class ForgotPasswordResponse(
    @SerializedName("message") val message: String? = null
)
