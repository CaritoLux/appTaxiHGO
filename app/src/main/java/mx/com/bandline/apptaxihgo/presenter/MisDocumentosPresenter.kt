package mx.com.bandline.apptaxihgo.presenter

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.dataCapturaVehiculo
import mx.com.bandline.apptaxihgo.model.dataDocumentos
import mx.com.bandline.apptaxihgo.model.dataVehiculo
import java.util.Calendar

/**
 * C01 a C06 · Mis documentos (obtener_documentos.php, guardar_vehiculo.php y enviar_documentos.php).
 * "Enviar a revisión" guarda primero los datos del taxi y luego manda la solicitud.
 */
class MisDocumentosPresenter(
    private val vista: Vista,
    private val modelo: GestionModel
) {
    interface Vista {
        fun mostrarDocumentos(datos: dataDocumentos, mensaje: String)
        fun mostrarErrores(errores: Map<String, String>)
        fun mostrarCargando(cargando: Boolean)
        fun mostrarError(mensaje: String)
        fun solicitudEnviada(datos: dataDocumentos, mensaje: String)
        fun sesionExpirada()
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var ocupado = false
    var ultimo: dataDocumentos? = null
        private set

    fun cargar() {
        if (ocupado) return
        ocupado = true
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                val r = modelo.documentos()
                vista.mostrarCargando(false)
                val d = r.datos
                when {
                    r.exito && d != null -> { ultimo = d; vista.mostrarDocumentos(d, r.mensaje) }
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    else -> vista.mostrarError(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarCargando(false)
                vista.mostrarError("Error de conexión: " + e.localizedMessage)
            } finally {
                ocupado = false
            }
        }
    }

    /** Mismas reglas que guardar_vehiculo.php, para marcar los campos sin esperar al servidor (C02). */
    fun validarVehiculo(c: dataCapturaVehiculo, anioActual: Int = Calendar.getInstance().get(Calendar.YEAR)): Map<String, String> {
        val e = linkedMapOf<String, String>()
        if (!Regex("^[A-Z0-9-]{1,6}$").matches(c.numeroEconomico)) e["numero_economico"] = "Escribe el número económico de tu taxi (hasta 6 caracteres)."
        if (!Regex("^[A-Z0-9-]{5,10}$").matches(c.placas)) e["placas"] = "Escribe las placas tal como aparecen en tu tarjeta de circulación."
        if (c.idMarca <= 0) e["id_marca"] = "Elige la marca."
        if (c.modelo.isBlank() || c.modelo.length > 30) e["modelo"] = "Escribe el modelo de tu taxi."
        if (c.anio < 1990 || c.anio > anioActual + 1) e["anio"] = "Escribe un año válido, por ejemplo 2019."
        if (c.idColor <= 0) e["id_color"] = "Elige el color."
        return e
    }

    private fun mismoVehiculo(v: dataVehiculo?, c: dataCapturaVehiculo) = v != null &&
        v.numeroEconomico == c.numeroEconomico && v.placas == c.placas && v.idMarca == c.idMarca &&
        v.modelo == c.modelo && v.anio == c.anio && v.idColor == c.idColor

    fun enviar(captura: dataCapturaVehiculo) {
        val errores = validarVehiculo(captura)
        vista.mostrarErrores(errores)
        if (errores.isNotEmpty() || ocupado) return
        ocupado = true
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                if (!mismoVehiculo(ultimo?.vehiculo, captura)) {
                    val g = modelo.guardarVehiculo(captura)
                    val d = g.datos
                    if (!g.exito || d == null) {
                        vista.mostrarCargando(false)
                        when {
                            modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                            g.errores != null -> vista.mostrarErrores(g.errores)
                            else -> vista.mostrarError(g.mensaje)
                        }
                        return@launch
                    }
                    ultimo = d
                }
                val r = modelo.enviarDocumentos()
                vista.mostrarCargando(false)
                val d = r.datos
                when {
                    r.exito && d != null -> { ultimo = d; vista.solicitudEnviada(d, r.mensaje) }
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    r.errores != null -> { vista.mostrarErrores(r.errores); vista.mostrarError(r.mensaje) }
                    else -> vista.mostrarError(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarCargando(false)
                vista.mostrarError("Error de conexión: " + e.localizedMessage)
            } finally {
                ocupado = false
            }
        }
    }

    fun destruir() = alcance.cancel()
}
