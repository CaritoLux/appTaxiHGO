package mx.com.bandline.apptaxihgo.model

import com.google.gson.annotations.SerializedName

data class dataRespuesta<T>(
    @SerializedName("exito") val exito: Boolean = false,
    @SerializedName("mensaje") val mensaje: String = "",
    @SerializedName("datos") val datos: T? = null,
    @SerializedName("codigo") val codigo: String? = null,
    // Errores de captura (422): {"campo": "mensaje"} para marcar cada campo del formulario
    @SerializedName("errores") val errores: Map<String, String>? = null
)
