package mx.com.bandline.apptaxihgo.model

import com.google.gson.annotations.SerializedName

// ---------------------------------------------------------------- Calificar (C21 / P22)
data class dataCalificar(
    @SerializedName("id_viaje") val idViaje: Int,
    @SerializedName("estrellas") val estrellas: Int,
    @SerializedName("comentario") val comentario: String
)

// ---------------------------------------------------------------- Reportar incidente (P28 a P30)
data class dataTipoIncidente(
    @SerializedName("id_tipo_incidente") val idTipoIncidente: Int = 0,
    @SerializedName("nombre") val nombre: String = ""
)

data class dataTiposIncidente(
    @SerializedName("tipos") val tipos: List<dataTipoIncidente> = emptyList()
)

data class dataReporte(
    @SerializedName("id_viaje") val idViaje: Int,
    @SerializedName("id_tipo_incidente") val idTipoIncidente: Int,
    @SerializedName("descripcion") val descripcion: String
)

// ---------------------------------------------------------------- Mis documentos (C01 a C06)
data class dataOpcion(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("nombre") val nombre: String = ""
)

data class dataVehiculo(
    @SerializedName("numero_economico") val numeroEconomico: String = "",
    @SerializedName("placas") val placas: String = "",
    @SerializedName("id_marca") val idMarca: Int = 0,
    @SerializedName("marca") val marca: String = "",
    @SerializedName("modelo") val modelo: String = "",
    @SerializedName("anio") val anio: Int = 0,
    @SerializedName("id_color") val idColor: Int = 0,
    @SerializedName("color") val color: String = ""
)

data class dataDocumento(
    @SerializedName("id_tipo_documento") val idTipoDocumento: Int = 0,
    @SerializedName("clave") val clave: String = "",
    @SerializedName("nombre") val nombre: String = "",
    @SerializedName("descripcion") val descripcion: String? = null,
    @SerializedName("pide_folio") val pideFolio: Boolean = false,
    @SerializedName("pide_vigencia") val pideVigencia: Boolean = false,
    @SerializedName("solo_imagen") val soloImagen: Boolean = false,
    @SerializedName("cargado") val cargado: Boolean = false,
    // PENDIENTE, APROBADO o RECHAZADO (null si no se ha subido)
    @SerializedName("estado") val estado: String? = null,
    @SerializedName("folio") val folio: String? = null,
    // AAAA-MM-DD
    @SerializedName("vigencia") val vigencia: String? = null,
    @SerializedName("vencido") val vencido: Boolean = false,
    @SerializedName("observacion") val observacion: String? = null,
    @SerializedName("fecha_carga") val fechaCarga: String? = null
)

data class dataDocumentos(
    // SIN_DOCUMENTOS, EN_REVISION, APROBADO o RECHAZADO
    @SerializedName("estado_revision") val estadoRevision: String = "SIN_DOCUMENTOS",
    @SerializedName("motivo_rechazo") val motivoRechazo: String? = null,
    @SerializedName("puede_editar") val puedeEditar: Boolean = true,
    @SerializedName("vehiculo") val vehiculo: dataVehiculo? = null,
    @SerializedName("documentos") val documentos: List<dataDocumento> = emptyList(),
    @SerializedName("listos") val listos: Int = 0,
    @SerializedName("total") val total: Int = 0,
    @SerializedName("rechazados") val rechazados: Int = 0,
    @SerializedName("puede_enviar") val puedeEnviar: Boolean = false,
    @SerializedName("marcas") val marcas: List<dataOpcion> = emptyList(),
    @SerializedName("colores") val colores: List<dataOpcion> = emptyList()
)

data class dataCapturaVehiculo(
    @SerializedName("numero_economico") val numeroEconomico: String,
    @SerializedName("placas") val placas: String,
    @SerializedName("id_marca") val idMarca: Int,
    @SerializedName("modelo") val modelo: String,
    @SerializedName("anio") val anio: Int,
    @SerializedName("id_color") val idColor: Int
)
