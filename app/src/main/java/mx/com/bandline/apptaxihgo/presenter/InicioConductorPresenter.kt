package mx.com.bandline.apptaxihgo.presenter

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.model.dataOferta
import kotlin.coroutines.CoroutineContext

/**
 * Inicio del conductor (Módulo 4).
 * Disponible: manda su GPS cada 5 s (actualizar_ubicacion.php) y consulta obtener_ofertas.php cada 3 s.
 * Cuando llega una solicitud tiene 20 s para aceptar (si no responde 3 seguidas, la API lo desconecta).
 */
class InicioConductorPresenter(
    private val vista: InicioConductorContract.View,
    private val modelo: InicioConductorContract.Model,
    contexto: CoroutineContext = Dispatchers.Main,
    private val reloj: () -> Long = { System.currentTimeMillis() }
) {

    companion object {
        const val VENCIDA = "El tiempo para aceptar terminó."
        const val CANCELADA = "El pasajero canceló la solicitud."
        const val SEGUNDOS_ENTRE_OFERTAS = 3
        const val SEGUNDOS_ENTRE_UBICACIONES = 5
    }

    private val alcance = CoroutineScope(SupervisorJob() + contexto)
    private var consultaOfertas: Job? = null

    private var disponible = false
    private var oferta: dataOferta? = null
    private var venceOferta = 0L
    private var respondiendo = false
    private var lat: Double? = null
    private var lng: Double? = null
    private var ultimoEnvio = 0L

    fun estaDisponible() = disponible

    fun cargarPanel() {
        alcance.launch {
            try {
                val r = modelo.panel()
                val p = r.datos
                if (!r.exito || p == null) {
                    if (modelo.ultimoCodigo == 401) vista.sesionExpirada() else vista.mostrarError(r.mensaje)
                    return@launch
                }
                vista.mostrarPanel(p)
                p.aviso?.let { vista.mostrarAvisoConductor(it) }
                if (p.estadoRevision.isNotEmpty() && p.estadoRevision != "APROBADO") {
                    vista.cuentaNoAprobada(p.estadoRevision)
                    return@launch
                }
                val activo = p.viajeActivo
                if (activo != null) {
                    vista.irAViaje(activo)
                    return@launch
                }
                cambiarDisponibilidad(p.disponibilidad == "DISPONIBLE")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarError("Error de conexión: " + e.localizedMessage)
            }
        }
    }

    private fun cambiarDisponibilidad(nueva: Boolean) {
        disponible = nueva
        vista.mostrarDisponibilidad(nueva)
        if (nueva) {
            iniciarConsultaOfertas()
        } else {
            detenerConsultaOfertas()
            if (oferta != null) {
                oferta = null
                vista.ofertaTerminada(null)
            }
        }
    }

    private fun iniciarConsultaOfertas() {
        detenerConsultaOfertas()
        consultaOfertas = alcance.launch {
            var seguir = true
            while (seguir) {
                seguir = consultarOfertas()
                if (seguir) delay(SEGUNDOS_ENTRE_OFERTAS * 1000L)
            }
        }
    }

    private fun detenerConsultaOfertas() {
        consultaOfertas?.cancel()
        consultaOfertas = null
    }

    fun conectar(lat: Double?, lng: Double?) {
        if (lat != null && lng != null) {
            this.lat = lat
            this.lng = lng
        }
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                val r = modelo.disponibilidad(true, this@InicioConductorPresenter.lat, this@InicioConductorPresenter.lng)
                vista.mostrarCargando(false)
                val codigo = modelo.ultimoCodigo
                when {
                    r.exito -> {
                        ultimoEnvio = reloj()
                        cambiarDisponibilidad(true)
                    }
                    codigo == 401 -> vista.sesionExpirada()
                    codigo == 422 -> vista.ubicacionNecesaria(r.mensaje)
                    codigo == 409 && r.mensaje.contains("venc") -> vista.documentosVencidos(r.mensaje)
                    codigo == 409 -> cargarPanel() // ya tiene un viaje en curso
                    else -> vista.mostrarError(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarCargando(false)
                vista.mostrarError("Error de conexión: " + e.localizedMessage)
            }
        }
    }

    fun desconectar() {
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                val r = modelo.disponibilidad(false, null, null)
                vista.mostrarCargando(false)
                when {
                    r.exito -> cambiarDisponibilidad(false)
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    else -> vista.mostrarError(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarCargando(false)
                vista.mostrarError("Error de conexión: " + e.localizedMessage)
            }
        }
    }

    fun ubicacionNueva(lat: Double, lng: Double) {
        this.lat = lat
        this.lng = lng
        if (!disponible || reloj() - ultimoEnvio < SEGUNDOS_ENTRE_UBICACIONES * 1000L) return
        ultimoEnvio = reloj()
        alcance.launch {
            try {
                val r = modelo.enviarUbicacion(lat, lng)
                if (r.exito && r.datos?.disponibilidad == "DESCONECTADO" && disponible) cambiarDisponibilidad(false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sin red: la siguiente lectura lo vuelve a intentar
            }
        }
    }

    private suspend fun consultarOfertas(): Boolean {
        try {
            val r = modelo.ofertas()
            val d = r.datos
            if (!r.exito || d == null) {
                if (modelo.ultimoCodigo == 401) {
                    vista.sesionExpirada()
                    return false
                }
                return true
            }
            d.aviso?.let { vista.mostrarAvisoConductor(it) }
            val activo = d.viajeActivo
            if (activo != null) {
                vista.irAViaje(activo)
                return false
            }
            if (d.disponibilidad != "DISPONIBLE") {
                cambiarDisponibilidad(false)
                return false
            }
            val nueva = d.oferta
            val actual = oferta
            if (nueva != null && nueva.idOferta != actual?.idOferta) {
                oferta = nueva
                venceOferta = reloj() + nueva.segundosRestantes * 1000L
                vista.mostrarOferta(nueva)
            } else if (nueva == null && actual != null && !respondiendo) {
                oferta = null
                vista.ofertaTerminada(if (reloj() >= venceOferta) VENCIDA else CANCELADA)
            }
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return true
        }
    }

    fun responder(aceptar: Boolean) {
        val actual = oferta ?: return
        if (respondiendo) return
        respondiendo = true
        alcance.launch {
            try {
                vista.mostrarCargando(true)
                val r = modelo.responderOferta(actual.idOferta, aceptar)
                vista.mostrarCargando(false)
                oferta = null
                val viaje = r.datos
                when {
                    r.exito && aceptar && viaje != null -> vista.irAViaje(viaje.idViaje)
                    r.exito -> vista.ofertaTerminada(null)
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    else -> vista.ofertaTerminada(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarCargando(false)
                oferta = null
                vista.ofertaTerminada("Error de conexión: " + e.localizedMessage)
            } finally {
                respondiendo = false
            }
        }
    }

    fun ofertaVencida() {
        if (oferta == null || respondiendo) return
        oferta = null
        vista.ofertaTerminada(VENCIDA)
    }

    fun pausar() = detenerConsultaOfertas()

    fun destruir() {
        detenerConsultaOfertas()
        alcance.cancel()
    }
}
