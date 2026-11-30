package mx.com.bandline.apptaxihgo.model
import com.google.gson.annotations.SerializedName

data class dataDisponibilidad(
    @SerializedName("disponibilidad") val disponibilidad: String = ""
)
