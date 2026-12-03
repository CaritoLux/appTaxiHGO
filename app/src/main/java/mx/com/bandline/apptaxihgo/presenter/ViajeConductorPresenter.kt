package mx.com.bandline.apptaxihgo.presenter

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.model.dataCancelar
import mx.com.bandline.apptaxihgo.model.dataViaje
import kotlin.coroutines.CoroutineContext

class ViajeConductorPresenter(
    private val vista: ViajeConductorContract.View,
    private val modelo: ViajeConductorContract.Model,
    contexto: CoroutineContext = Dispatchers.Main,
    private val reloj: () -> Long = { System.currentTimeMillis() }
) {

    companion object {
        val MOTIVOS = listOf("El pasajero no se presentó", "Problema con el vehículo", "Otro")
        /** Solo se permite 5 minutos después de marcar Llegué (regla de la app; el servidor no la revisa). */
        const val NO_SE_PRESENTO = "El pasajero no se presentó"
        const val ESPERA_NO_SE_PRESENTO_S = 300
        const val SEGUNDOS_ENTRE_CONSULTAS = 4
        const val SEGUNDOS_ENTRE_UBICACIONES = 5
        private val PIN_VALIDO = Regex("^[0-9]{4}$")
    }

    private val alcance = CoroutineScope(SupervisorJob() + contexto)
    private var consulta: Job? = null

    private var id = 0
    private var ultimo: dataViaje? = null
    private var cancelando = false
    private var lat: Double? = null
    private var lng: Double? = null
    private var ultimoEnvio = 0L
    private var ocupado = false

    private var llegada: Long? = null

    fun iniciar(idViaje: Int) {
        id = idViaje
    }

    fun reanudar() {
        consulta?.cancel()
        consulta = alcance.launch {
            var seguir = true
            while (seguir) {
                seguir = consultar()
                if (seguir) delay(SEGUNDOS_ENTRE_CONSULTAS * 1000L)
            }
        }
    }

    fun pausar() {
        consulta?.cancel()
        consulta = null
    }

    fun segundosEsperando(): Int? {
        val l = llegada ?: return null
        return ((reloj() - l) / 1000).toInt().coerceAtLeast(0)
    }

    private suspend fun consultar(): Boolean {
        if (ocupado) return true
        try {
            val r = modelo.viaje(id)
            val v = r.datos
            if (r.exito && v != null) {
                vista.mostrarSinConexion(false)
                return mostrar(v)
            }
            return when (modelo.ultimoCodigo) {
                401 -> { vista.sesionExpirada(); false }
                403, 404 -> { vista.viajeCancelado(r.mensaje); false }
                else -> { vista.mostrarSinConexion(true); true }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            vista.mostrarSinConexion(true)
            return true
        }
    }

    private fun mostrar(v: dataViaje): Boolean {
        ultimo = v
        if (v.idViaje > 0) id = v.idViaje
        if (v.estado == "EN_ORIGEN" && llegada == null) llegada = reloj()
        if (v.estado != "EN_ORIGEN") llegada = null
        return when (v.estado) {
            "FINALIZADO" -> { pausar(); vista.viajeFinalizado(v); false }
            "CANCELADO" -> { pausar(); vista.viajeCancelado(v.mensaje, v); false }
            else -> { vista.mostrarViaje(v); true }
        }
    }

    fun ubicacionNueva(lat: Double, lng: Double) {
        this.lat = lat
        this.lng = lng
        if (reloj() - ultimoEnvio < SEGUNDOS_ENTRE_UBICACIONES * 1000L) return
        ultimoEnvio = reloj()
        alcance.launch {
            try {
                modelo.enviarUbicacion(lat, lng)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

            }
        }
    }

    fun llegue() = avanzar("LLEGUE")

    /**
     * Botón "Iniciar viaje" (C17 → C18). Si el servidor pide PIN de abordaje se abre el cuadro del PIN;
     * si no (servidor sin la migración del PIN), solo se confirma que el pasajero ya abordó.
     */
    fun pedirIniciar() {
        val v = ultimo ?: return
        if (v.estado != "EN_ORIGEN") return
        if (v.pinRequerido) vista.pedirPin(v.pinIntentosRestantes) else vista.confirmarInicio()
    }

    /** Sin PIN: el conductor ya confirmó en el cuadro "¿El pasajero ya abordó?". */
    fun iniciarViaje() = avanzar("INICIAR")

    fun validarPin(pin: String): String? =
        if (PIN_VALIDO.matches(pin.trim())) null else "Escribe el PIN de 4 dígitos que el pasajero ve en su app."

    /** Con PIN: el servidor lo compara y cuenta los intentos (máximo 5). */
    fun iniciarConPin(pin: String) {
        val error = validarPin(pin)
        if (error != null) {
            vista.mostrarErrorPin(error, false)
            return
        }
        avanzar("INICIAR", pin.trim())
    }

    fun finalizar() = avanzar("FINALIZAR")

    private fun avanzar(accion: String, pin: String? = null) {
        if (ocupado) return
        ocupado = true
        alcance.launch {
            try {
                cargando(true, pin != null)
                val r = modelo.avanzar(id, accion, lat, lng, pin)
                cargando(false, pin != null)
                val v = r.datos
                val codigo = modelo.ultimoCodigo
                when {
                    r.exito && v != null -> mostrar(v)
                    codigo == 401 -> vista.sesionExpirada()
                    codigo == 409 && r.mensaje.contains("cancel") -> vista.viajeCancelado(r.mensaje)
                    pin != null && (codigo == 422 || codigo == 429) -> vista.mostrarErrorPin(r.mensaje, codigo == 429)
                    else -> vista.mostrarError(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cargando(false, pin != null)
                val mensaje = "Error de conexión: " + e.localizedMessage
                if (pin != null) vista.mostrarErrorPin(mensaje, false) else vista.mostrarError(mensaje)
            } finally {
                ocupado = false
            }
        }
    }

    private fun cargando(cargando: Boolean, conPin: Boolean) {
        vista.mostrarCargando(cargando)
        if (conPin) vista.mostrarCargandoPin(cargando)
    }

    fun pedirCancelar() {
        val v = ultimo ?: return
        if (!v.activo || !v.puedeCancelar) return
        val espera = segundosEsperando()
        val faltan = if (espera == null) null else (ESPERA_NO_SE_PRESENTO_S - espera).coerceAtLeast(0)
        vista.mostrarMotivos(MOTIVOS, faltan)
    }

    fun validarCancelacion(motivo: String?, comentario: String): String? {
        val texto = comentario.trim()
        if (motivo.isNullOrEmpty() || motivo !in MOTIVOS) return "Elige un motivo de cancelación."
        if (motivo == "Otro" && texto.isEmpty()) return "Cuéntanos el motivo."
        if (texto.length > 150) return "El comentario puede tener hasta 150 caracteres."
        if (motivo == NO_SE_PRESENTO) {
            val espera = segundosEsperando()
            if (ultimo?.estado != "EN_ORIGEN" || espera == null || espera < ESPERA_NO_SE_PRESENTO_S) {
                return "Espera 5 minutos desde tu llegada para usar esta opción."
            }
        }
        return null
    }

    fun cancelar(motivo: String?, comentario: String) {
        val error = validarCancelacion(motivo, comentario)
        if (error != null) {
            vista.mostrarErrorCancelar(error)
            return
        }
        if (motivo == null || cancelando) return
        cancelando = true
        ocupado = true
        alcance.launch {
            try {
                vista.mostrarCargandoCancelar(true)
                val r = modelo.cancelar(dataCancelar(id, motivo, comentario.trim()))
                vista.mostrarCargandoCancelar(false)
                when {
                    r.exito -> {
                        pausar()
                        vista.cancelasteViaje(r.mensaje)
                    }
                    modelo.ultimoCodigo == 401 -> vista.sesionExpirada()
                    else -> vista.mostrarErrorCancelar(r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vista.mostrarCargandoCancelar(false)
                vista.mostrarErrorCancelar("Error de red: " + e.localizedMessage)
            } finally {
                cancelando = false
                ocupado = false
            }
        }
    }

    fun destruir() {
        pausar()
        alcance.cancel()
    }
}
