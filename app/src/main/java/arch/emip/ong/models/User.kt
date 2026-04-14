package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

data class User(
    @SerializedName("email") val email: String,
    @SerializedName("fullName") val fullName: String,
    @SerializedName("firstName") val firstName: String? = null,
    @SerializedName("lastName") val lastName: String? = null,
    @SerializedName("phoneNumber") val phoneNumber: String? = null,
    @SerializedName("twoFactorEnabled") val twoFactorEnabled: Boolean? = null,
    @SerializedName("sub") val sub: String? = null,
    @SerializedName("defaultProiectID") val defaultProiectID: String? = null,
    @SerializedName("defaultLanguageID") val defaultLanguageID: String? = null
)
