package mx.com.bandline.apptaxihgo.model
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class dataPanelConductor(
    @SerializedName("nombre") val nombre: String = "",
    @SerializedName("estado_revision") val estadoRevision: String = "",
    @SerializedName("disponibilidad") val disponibilidad: String = "DESCONECTADO",
    @SerializedName("aviso") val aviso: String? = null,
    // calificacionDe() del PHP puede mandar un número (4.8) o un objeto ({"promedio": 4.8, ...}); se aceptan los dos
    @SerializedName("calificacion") val calificacion: JsonElement? = null,
    @SerializedName("vehiculo") val vehiculo: dataVehiculoResumen? = null,
    @SerializedName("viaje_activo") val viajeActivo: Int? = null,
    @SerializedName("hoy") val hoy: dataResumenHoy = dataResumenHoy()
) {
    fun promedioCalificacion(): Double? {
        val c = calificacion ?: return null
        return try {
            when {
                c.isJsonPrimitive -> c.asDouble
                c.isJsonObject && c.asJsonObject.has("promedio") && !c.asJsonObject.get("promedio").isJsonNull ->
                    c.asJsonObject.get("promedio").asDouble
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}

data class dataVehiculoResumen(
    @SerializedName("numero_economico") val numeroEconomico: String = "",
    @SerializedName("placas") val placas: String = "",
    @SerializedName("vehiculo") val vehiculo: String = "",
    @SerializedName("color") val color: String = ""
)
