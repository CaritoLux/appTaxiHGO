package mx.com.bandline.apptaxihgo.model

import com.google.gson.annotations.SerializedName

// Seguimiento de un reporte (obtener_incidentes.php). La base responde desde la web;
// cuando lo habilita (puede_confirmar), el usuario confirma en la app que le dieron solución.
data class dataIncidente(
    @SerializedName("id_incidente") val idIncidente: Int = 0,
    @SerializedName("folio") val folio: String = "",
    @SerializedName("id_viaje") val idViaje: Int = 0,
    @SerializedName("tipo") val tipo: String = "",
    @SerializedName("es_objeto") val esObjeto: Boolean = false,
    @SerializedName("reportado_por_mi") val reportadoPorMi: Boolean = true,
    @SerializedName("reportado_por") val reportadoPor: String? = null,
    @SerializedName("descripcion") val descripcion: String? = null,
    @SerializedName("estado") val estado: String = "",
    @SerializedName("estado_texto") val estadoTexto: String = "",
    @SerializedName("seguimiento") val seguimiento: String = "",
    @SerializedName("mensaje_base") val mensajeBase: String? = null,
    @SerializedName("resolucion") val resolucion: String? = null,
    @SerializedName("objeto_estado") val objetoEstado: String? = null,
    @SerializedName("horario_recoger") val horarioRecoger: String? = null,
    @SerializedName("puede_confirmar") val puedeConfirmar: Boolean = false,
    @SerializedName("texto_confirmar") val textoConfirmar: String? = null,
    @SerializedName("aviso_legal") val avisoLegal: String? = null,
    @SerializedName("fecha_reporte") val fechaReporte: String = ""
)

data class dataIncidentes(
    @SerializedName("incidentes") val incidentes: List<dataIncidente> = emptyList()
)

data class dataConfirmarIncidente(
    @SerializedName("id_incidente") val idIncidente: Int
)

// Avisos de la base (Cuenta > Avisos y notificación del teléfono)
data class dataAviso(
    @SerializedName("id_aviso") val idAviso: Int = 0,
    @SerializedName("titulo") val titulo: String = "",
    @SerializedName("mensaje") val mensaje: String = "",
    @SerializedName("leido") val leido: Boolean = false,
    @SerializedName("fecha") val fecha: String = "",
    @SerializedName("id_viaje") val idViaje: Int? = null,
    @SerializedName("id_incidente") val idIncidente: Int? = null
)

data class dataAvisos(
    @SerializedName("no_leidos") val noLeidos: Int = 0,
    @SerializedName("avisos") val avisos: List<dataAviso> = emptyList()
)

data class dataMarcarAvisos(
    @SerializedName("id_aviso") val idAviso: Int? = null,
    @SerializedName("todos") val todos: Boolean = false
)
