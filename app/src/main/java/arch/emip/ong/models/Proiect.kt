package arch.emip.ong.models

import com.google.gson.annotations.SerializedName

/**
 * Project data model.
 * Equivalent to ProiectDto in proiectService.ts (web app).
 */
data class Proiect(
    @SerializedName("proiectId") val proiectId: Int,
    @SerializedName("numeScurt") val numeScurt: String,
    @SerializedName("nume") val nume: String,
    @SerializedName("contractFinantare") val contractFinantare: String? = null,
    @SerializedName("cerereFinantare") val cerereFinantare: String? = null,
    @SerializedName("descriere") val descriere: String? = null,
    @SerializedName("sku") val sku: String,
    @SerializedName("axaId") val axaId: Int = 0,
    @SerializedName("createdBy") val createdBy: String? = null,
    @SerializedName("createdDate") val createdDate: String? = null,
    @SerializedName("modifiedBy") val modifiedBy: String? = null,
    @SerializedName("modifiedDate") val modifiedDate: String? = null,
    @SerializedName("deleted") val deleted: Boolean = false,
    @SerializedName("proiectGrupID") val proiectGrupID: Int = 0,
    @SerializedName("proiectStareID") val proiectStareID: Int = 0,
    @SerializedName("modulProiectCalendar") val modulProiectCalendar: Boolean = false,
    @SerializedName("modulProiectRapoarte") val modulProiectRapoarte: Boolean = false,
    @SerializedName("modulProiectArhive") val modulProiectArhive: Boolean = false,
    @SerializedName("modulProiectAsistentInteligent") val modulProiectAsistentInteligent: Boolean = false,
    @SerializedName("pachetEarlyAdopter") val pachetEarlyAdopter: Boolean = false,
    @SerializedName("pachetSilver") val pachetSilver: Boolean = false,
    @SerializedName("pretFunctie") val pretFunctie: Double = 0.0
)
