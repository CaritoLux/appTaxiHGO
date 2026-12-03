package mx.com.bandline.apptaxihgo.presenter

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mx.com.bandline.apptaxihgo.model.ViajeModel

/**
 * Botón de emergencia (P20/P21 del pasajero y "Emergencia" del conductor en C15–C19).
 * enviar_emergencia.php acepta PASAJERO y CONDUCTOR; manda la última ubicación conocida.
 */
class EmergenciaPresenter(
    private val vista: Vista,
    private val modelo: ViajeModel = ViajeModel()
) {

    interface Vista {
        fun alertaEnviada(mensaje: String, folio: String)
        fun errorEmergencia(mensaje: String)
        fun sesionExpirada()
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var enviando = false

    /**
     * [ubicacion] da la posición actual (lat, lng); si tarda más de 4 s la alerta se manda sin ella,
     * porque lo importante es que llegue rápido a la central.
     */
    fun enviar(token: String, idViaje: Int, ubicacion: (suspend () -> Pair<Double, Double>?)? = null) {
        if (idViaje <= 0 || enviando) {
            return
        }
        enviando = true
        alcance.launch {
            try {
                val punto = if (ubicacion == null) null else withTimeoutOrNull(4000L) { ubicacion() }
                val respuesta = modelo.emergencia(token, idViaje, punto?.first, punto?.second)
                if (respuesta.exito) {
                    vista.alertaEnviada(respuesta.mensaje, respuesta.datos?.folio ?: "")
                } else if (modelo.ultimoCodigo == 401) {
                    vista.sesionExpirada()
                } else {
                    vista.errorEmergencia(respuesta.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.errorEmergencia("No se pudo enviar la alerta. Llama al 911. (" + e.localizedMessage + ")")
            } finally {
                enviando = false
            }
        }
    }

    fun destruir() {
        alcance.cancel()
    }
}
