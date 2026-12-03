package mx.com.bandline.apptaxihgo.presenter

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.dataDocumento

/** C04 / C05 · Subir un documento (subir_documento.php): folio, vigencia y foto JPG de máximo 5 MB. */
class DocumentoPresenter(
    private val vista: Vista,
    private val modelo: GestionModel
) {
    interface Vista {
        fun mostrarErrores(errores: Map<String, String>)
        fun mostrarCargando(cargando: Boolean)
        fun mostrarError(mensaje: String)
        fun documentoGuardado(mensaje: String)
        fun sesionExpirada()
    }

    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var enviando = false

    /** [vigencia] en AAAA-MM-DD; [hoy] también, para poder probarlo. */
    fun validar(doc: dataDocumento, folio: String, vigencia: String, foto: ByteArray?, hoy: String): Map<String, String> {
        val e = linkedMapOf<String, String>()
        if (doc.pideFolio && !Regex("^[A-Z0-9-]{3,20}$").matches(folio)) {
            e["folio"] = if (doc.clave == "TARJETON") "Escribe el folio de tu tarjetón." else "Escribe el número de tu licencia."
        }
        if (doc.pideVigencia) {
            if (vigencia.isEmpty()) e["vigencia"] = "Elige la fecha de vigencia."
            else if (vigencia < hoy) e["vigencia"] = if (doc.clave == "TARJETON") "Tu tarjetón está vencido." else "Tu licencia está vencida. Renuévala antes de registrarte."
        }
        if (foto == null) e["archivo"] = "Toma o elige la foto."
        else if (foto.size > MAX_BYTES) e["archivo"] = "La foto debe ser JPG o PNG de máximo 5 MB."
        return e
    }

    fun guardar(doc: dataDocumento, folio: String, vigencia: String, foto: ByteArray?, hoy: String) {
        val limpio = folio.trim().uppercase()
        val errores = validar(doc, limpio, vigencia, foto, hoy)
        vista.mostrarErrores(errores)
        if (errores.isNotEmpty() || foto == null || enviando) return
        enviando = true
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                val r = modelo.subirDocumento(doc.idTipoDocumento, if (doc.pideFolio) limpio else "", if (doc.pideVigencia) vigencia else "", foto)
                vista.mostrarCargando(false)
                when {
                    r.exito -> vista.documentoGuardado(r.mensaje)
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    r.errores != null -> vista.mostrarErrores(r.errores)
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
