package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class RegisterDto(
    @SerializedName("nume") val nume: String,
    @SerializedName("prenume") val prenume: String,
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("confirmPassword") val confirmPassword: String
)

data class RegisterResponse(
    @SerializedName("message") val message: String? = null
)
