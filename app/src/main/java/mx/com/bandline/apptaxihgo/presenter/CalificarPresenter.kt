package mx.com.bandline.apptaxihgo.presenter

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.ViajeModel
import mx.com.bandline.apptaxihgo.model.dataViaje

/** C21 / P22 · Calificar el viaje (calificar_viaje.php): estrellas de 1 a 5 y comentario opcional de 200. */
class CalificarPresenter(
    private val vista: Vista,
    private val token: String,
    private val modelo: GestionModel = GestionModel(token),
    private val viajes: ViajeModel = ViajeModel()
) {
    interface Vista {
        fun mostrarViaje(viaje: dataViaje)
        fun mostrarErrorEstrellas(mostrar: Boolean)
        fun mostrarErrorComentario(mensaje: String?)
        fun mostrarCargando(cargando: Boolean)
        fun mostrarError(mensaje: String)
        fun calificacionEnviada(mensaje: String)
        fun sesionExpirada()
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var enviando = false

    fun cargar(idViaje: Int) {
        if (idViaje <= 0) return
        alcance.launch {
            try {
                val r = viajes.detalle(token, idViaje)
                val v = r.datos
                if (r.exito && v != null) vista.mostrarViaje(v)
                else if (viajes.ultimoCodigo == 401) vista.sesionExpirada()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sin el detalle se puede calificar igual
            }
        }
    }

    fun enviar(idViaje: Int, estrellas: Int, comentario: String) {
        val texto = comentario.trim()
        val sinEstrellas = estrellas !in 1..5
        vista.mostrarErrorEstrellas(sinEstrellas)
        vista.mostrarErrorComentario(if (texto.length > 200) "El comentario puede tener hasta 200 caracteres." else null)
        if (sinEstrellas || texto.length > 200 || enviando) return
        enviando = true
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                val r = modelo.calificar(idViaje, estrellas, texto)
                vista.mostrarCargando(false)
                when {
                    r.exito -> vista.calificacionEnviada(r.mensaje.ifBlank { "Gracias por calificar." })
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    // 409: ya se calificó o pasaron 24 h; no tiene caso insistir
                    modelo.ultimoCodigo == 409 -> vista.calificacionEnviada(r.mensaje)
                    r.errores?.containsKey("estrellas") == true -> vista.mostrarErrorEstrellas(true)
                    r.errores?.containsKey("comentario") == true -> vista.mostrarErrorComentario(r.errores["comentario"])
                    else -> vista.mostrarError(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarCargando(false)
                vista.mostrarError("Error de conexión: " + e.localizedMessage)
            } finally {
                enviando = false
            }
        }
    }

    fun destruir() = alcance.cancel()
}
