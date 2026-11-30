package mx.com.bandline.apptaxihgo.presenter

import mx.com.bandline.apptaxihgo.model.dataDisponibilidad
import mx.com.bandline.apptaxihgo.model.dataOferta
import mx.com.bandline.apptaxihgo.model.dataOfertas
import mx.com.bandline.apptaxihgo.model.dataPanelConductor
import mx.com.bandline.apptaxihgo.model.dataRespuesta
import mx.com.bandline.apptaxihgo.model.dataViaje

interface InicioConductorContract {
    interface View {
        fun mostrarPanel(panel: dataPanelConductor)
        fun mostrarDisponibilidad(disponible: Boolean)
        fun mostrarCargando(cargando: Boolean)
        fun mostrarError(mensaje: String)
        fun mostrarAvisoConductor(aviso: String)
        fun cuentaNoAprobada(estadoRevision: String)
        fun mostrarOferta(oferta: dataOferta)
        fun ofertaTerminada(mensaje: String?)
        fun documentosVencidos(mensaje: String)
        fun ubicacionNecesaria(mensaje: String)
        fun irAViaje(idViaje: Int)
        fun sesionExpirada()
    }

    interface Model {
        val ultimoCodigo: Int
        suspend fun panel(): dataRespuesta<dataPanelConductor>
        suspend fun disponibilidad(disponible: Boolean, lat: Double?, lng: Double?): dataRespuesta<dataDisponibilidad>
        suspend fun enviarUbicacion(lat: Double, lng: Double): dataRespuesta<dataDisponibilidad>
        suspend fun ofertas(): dataRespuesta<dataOfertas>
        suspend fun responderOferta(idOferta: Int, aceptar: Boolean): dataRespuesta<dataViaje>
    }
}
