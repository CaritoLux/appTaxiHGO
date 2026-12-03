package mx.com.bandline.apptaxihgo.model
import com.google.gson.annotations.SerializedName
data class dataAvance(
    @SerializedName("id_viaje") val idViaje: Int,
    @SerializedName("accion") val accion: String,
    @SerializedName("lat") val lat: Double? = null,
    @SerializedName("lng") val lng: Double? = null,
    // PIN de abordaje de 4 dígitos que el pasajero ve en su app (solo con accion = INICIAR)
    @SerializedName("pin") val pin: String? = null
)
