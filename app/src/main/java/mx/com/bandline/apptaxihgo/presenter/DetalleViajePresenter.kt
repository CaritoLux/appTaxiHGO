package mx.com.bandline.apptaxihgo.presenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.ViajeModel
import mx.com.bandline.apptaxihgo.view.ActivityDetalleViaje

class DetalleViajePresenter (private val vista: ActivityDetalleViaje){

    private val modelo = ViajeModel()

    fun cargar(token: String, idViaje: Int) {
        if (idViaje <= 0) {
            vista.mostrarError("No se recibió el viaje.")
            return
        }
        CoroutineScope(Dispatchers.Main).launch {
            try {
                vista.mostrarCargando(true)
                val respuesta = modelo.detalle(token, idViaje)
                vista.mostrarCargando(false)
                val viaje = respuesta.datos

                if (respuesta.exito && viaje != null) {
                    vista.mostrarDetalle(viaje)
                    cargarReportes(token, idViaje)
                } else if (modelo.ultimoCodigo == 401) {
                    vista.sesionExpirada()
                } else {
                    vista.mostrarError(respuesta.mensaje)
                }
            } catch (e: Exception) {
                vista.mostrarCargando(false)
                vista.mostrarError("Error al cargar el viaje: " + e.localizedMessage)
            }
        }
    }

    // Seguimiento de los reportes del viaje (lo que responde la base)
    fun cargarReportes(token: String, idViaje: Int) {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val respuesta = GestionModel(token).incidentes(idViaje)
                if (respuesta.exito) {
                    vista.mostrarReportes(respuesta.datos?.incidentes.orEmpty())
                }
            } catch (e: Exception) {
                // sin red: el detalle del viaje ya se mostró; los reportes salen al volver a abrir
            }
        }
    }

    // El usuario confirma que en la base le dieron solución (o le regresaron su objeto)
    fun confirmar(token: String, idViaje: Int, idIncidente: Int) {
        CoroutineScope(Dispatchers.Main).launch {
            val gestion = GestionModel(token)
            try {
                val respuesta = gestion.confirmarIncidente(idIncidente)
                if (gestion.ultimoCodigo == 401) {
                    vista.sesionExpirada()
                    return@launch
                }
                vista.mostrarError(respuesta.mensaje)
                cargarReportes(token, idViaje)
            } catch (e: Exception) {
                vista.mostrarError("Sin conexión. Intenta de nuevo.")
            }
        }
    }
}
