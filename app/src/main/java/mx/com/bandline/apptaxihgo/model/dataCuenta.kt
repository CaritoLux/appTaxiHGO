package mx.com.bandline.apptaxihgo.model

import com.google.gson.annotations.SerializedName

data class dataCuenta(
    @SerializedName("id_usuario") val idUsuario: Int = 0,
    @SerializedName("rol") val rol: String = "",
    @SerializedName("nombre") val nombre: String = "",
    @SerializedName("apellido_paterno") val apellidoPaterno: String = "",
    @SerializedName("apellido_materno") val apellidoMaterno: String? = null,
    @SerializedName("telefono") val telefono: String = "",
    @SerializedName("calle") val calle: String = "",
    @SerializedName("colonia") val colonia: String = "",
    @SerializedName("codigo_postal") val codigoPostal: String = "",
    @SerializedName("correo") val correo: String = "",
    @SerializedName("calificacion") val calificacion: Double = 5.0,
    // Solo conductores (obtener_perfil.php): número del taxi y estado de sus documentos
    @SerializedName("numero_economico") val numeroEconomico: String? = null,
    @SerializedName("estado_revision") val estadoRevision: String? = null
)