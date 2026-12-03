package mx.com.bandline.apptaxihgo.presenter

import mx.com.bandline.apptaxihgo.model.dataCancelar
import mx.com.bandline.apptaxihgo.model.dataDisponibilidad
import mx.com.bandline.apptaxihgo.model.dataRespuesta
import mx.com.bandline.apptaxihgo.model.dataViaje

interface ViajeConductorContract {
    interface View {
        fun mostrarViaje(viaje: dataViaje)
        fun viajeFinalizado(viaje: dataViaje)
        /** El viaje se canceló (por el pasajero o la central). [viaje] trae quién canceló y el motivo, si se conoce. */
        fun viajeCancelado(mensaje: String, viaje: dataViaje? = null)
        fun mostrarSinConexion(sinConexion: Boolean)
        fun mostrarCargando(cargando: Boolean)
        fun mostrarError(mensaje: String)

        fun mostrarMotivos(motivos: List<String>, segundosParaNoSePresento: Int?)
        fun mostrarErrorCancelar(mensaje: String)
        fun mostrarCargandoCancelar(cargando: Boolean)
        fun cancelasteViaje(mensaje: String)
        fun sesionExpirada()

        /** C18 · Antes de iniciar: confirmar que abordó (sin PIN) o pedir el PIN de abordaje. */
        fun confirmarInicio()
        fun pedirPin(intentosRestantes: Int?)
        fun mostrarErrorPin(mensaje: String, bloqueado: Boolean)
        fun mostrarCargandoPin(cargando: Boolean)
    }

    interface Model {
        val ultimoCodigo: Int
        suspend fun viaje(idViaje: Int): dataRespuesta<dataViaje>
        suspend fun avanzar(idViaje: Int, accion: String, lat: Double?, lng: Double?, pin: String? = null): dataRespuesta<dataViaje>
        suspend fun enviarUbicacion(lat: Double, lng: Double): dataRespuesta<dataDisponibilidad>
        suspend fun cancelar(peticion: dataCancelar): dataRespuesta<dataViaje>
    }
}
