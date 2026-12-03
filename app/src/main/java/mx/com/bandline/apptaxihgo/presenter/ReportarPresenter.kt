package mx.com.bandline.apptaxihgo.presenter

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.ViajeModel
import mx.com.bandline.apptaxihgo.model.dataTipoIncidente
import mx.com.bandline.apptaxihgo.model.dataViaje

/** P28 a P30 · Reportar incidente (obtener_tipos_incidente.php y reportar_incidente.php). */
class ReportarPresenter(
    private val vista: Vista,
    private val token: String,
    private val modelo: GestionModel = GestionModel(token),
    private val viajes: ViajeModel = ViajeModel()
) {
    interface Vista {
        fun mostrarViaje(viaje: dataViaje)
        fun mostrarTipos(tipos: List<dataTipoIncidente>)
        fun mostrarErrores(tipo: String?, descripcion: String?)
        fun mostrarCargando(cargando: Boolean)
        fun mostrarError(mensaje: String)
        fun reporteEnviado(mensaje: String)
        fun sesionExpirada()
    }

    companion object {
        const val MINIMO = 20
        const val MAXIMO = 500
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var enviando = false
    var tipos: List<dataTipoIncidente> = emptyList()
        private set

    fun cargar(idViaje: Int) {
        alcance.launch {
            try {
                val r = modelo.tiposIncidente()
                val datos = r.datos
                if (r.exito && datos != null) {
                    tipos = datos.tipos
                    vista.mostrarTipos(tipos)
                } else if (modelo.ultimoCodigo == 401) {
                    vista.sesionExpirada()
                    return@launch
                } else {
                    vista.mostrarError(r.mensaje)
                }
                val d = viajes.detalle(token, idViaje)
                val v = d.datos
                if (d.exito && v != null) vista.mostrarViaje(v)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarError("Error de conexión: " + e.localizedMessage)
            }
        }
    }

    fun validar(idTipo: Int, descripcion: String): Pair<String?, String?> {
        val largo = descripcion.trim().length
        val errorTipo = if (idTipo <= 0) "Elige el tipo de incidente." else null
        val errorDescripcion = if (largo < MINIMO || largo > MAXIMO) "Describe lo que pasó (de $MINIMO a $MAXIMO caracteres)." else null
        return errorTipo to errorDescripcion
    }

    fun enviar(idViaje: Int, idTipo: Int, descripcion: String) {
        val (errorTipo, errorDescripcion) = validar(idTipo, descripcion)
        vista.mostrarErrores(errorTipo, errorDescripcion)
        if (errorTipo != null || errorDescripcion != null || enviando) return
        enviando = true
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                val r = modelo.reportar(idViaje, idTipo, descripcion.trim())
                vista.mostrarCargando(false)
                when {
                    r.exito -> vista.reporteEnviado(r.mensaje)
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    r.errores != null -> vista.mostrarErrores(r.errores["id_tipo_incidente"], r.errores["descripcion"])
                    // 409 "Ya reportaste esto con folio..." también se muestra como enviado
                    modelo.ultimoCodigo == 409 && r.mensaje.startsWith("Ya reportaste") -> vista.reporteEnviado(r.mensaje)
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
