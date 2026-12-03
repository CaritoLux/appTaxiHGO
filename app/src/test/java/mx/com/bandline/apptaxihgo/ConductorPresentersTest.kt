package mx.com.bandline.apptaxihgo

import kotlinx.coroutines.Dispatchers
import mx.com.bandline.apptaxihgo.model.dataCancelar
import mx.com.bandline.apptaxihgo.model.dataDisponibilidad
import mx.com.bandline.apptaxihgo.model.dataOferta
import mx.com.bandline.apptaxihgo.model.dataOfertas
import mx.com.bandline.apptaxihgo.model.dataPanelConductor
import mx.com.bandline.apptaxihgo.model.dataRespuesta
import mx.com.bandline.apptaxihgo.model.dataViaje
import mx.com.bandline.apptaxihgo.presenter.InicioConductorContract
import mx.com.bandline.apptaxihgo.presenter.InicioConductorPresenter
import mx.com.bandline.apptaxihgo.presenter.ViajeConductorContract
import mx.com.bandline.apptaxihgo.presenter.ViajeConductorPresenter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas del Módulo 4 sin teléfono ni internet: el modelo es falso y las corrutinas corren al instante. */
class ConductorPresentersTest {

    // ------------------------------------------------------------ Dobles de prueba

    private class VistaInicio : InicioConductorContract.View {
        val eventos = mutableListOf<String>()
        override fun mostrarPanel(panel: dataPanelConductor) { eventos += "panel" }
        override fun mostrarDisponibilidad(disponible: Boolean) { eventos += "disponible=$disponible" }
        override fun mostrarCargando(cargando: Boolean) {}
        override fun mostrarError(mensaje: String) { eventos += "error:$mensaje" }
        override fun mostrarAvisoConductor(aviso: String) { eventos += "aviso:$aviso" }
        override fun cuentaNoAprobada(estadoRevision: String) { eventos += "noAprobada:$estadoRevision" }
        override fun mostrarOferta(oferta: dataOferta) { eventos += "oferta:${oferta.idOferta}" }
        override fun ofertaTerminada(mensaje: String?) { eventos += "terminada:$mensaje" }
        override fun documentosVencidos(mensaje: String) { eventos += "vencidos" }
        override fun ubicacionNecesaria(mensaje: String) { eventos += "ubicacion" }
        override fun irAViaje(idViaje: Int) { eventos += "viaje:$idViaje" }
        override fun sesionExpirada() { eventos += "sesion" }
    }

    private class ModeloInicio : InicioConductorContract.Model {
        override var ultimoCodigo = 200
        var panel = dataRespuesta(exito = true, datos = dataPanelConductor(estadoRevision = "APROBADO"))
        var disponibilidad: Pair<Int, dataRespuesta<dataDisponibilidad>> =
            200 to dataRespuesta(exito = true, datos = dataDisponibilidad("DISPONIBLE"))
        var ofertas = dataRespuesta(exito = true, datos = dataOfertas(disponibilidad = "DISPONIBLE"))
        var respuestaOferta: dataRespuesta<dataViaje> = dataRespuesta(exito = true, datos = dataViaje(idViaje = 42))

        override suspend fun panel() = panel.also { ultimoCodigo = 200 }
        override suspend fun disponibilidad(disponible: Boolean, lat: Double?, lng: Double?) =
            disponibilidad.second.also { ultimoCodigo = disponibilidad.first }
        override suspend fun enviarUbicacion(lat: Double, lng: Double) = dataRespuesta(exito = true, datos = dataDisponibilidad("DISPONIBLE"))
        override suspend fun ofertas() = ofertas.also { ultimoCodigo = 200 }
        override suspend fun responderOferta(idOferta: Int, aceptar: Boolean) = respuestaOferta.also { ultimoCodigo = 200 }
    }

    private class VistaViaje : ViajeConductorContract.View {
        val eventos = mutableListOf<String>()
        override fun mostrarViaje(viaje: dataViaje) { eventos += "viaje:${viaje.estado}" }
        override fun viajeFinalizado(viaje: dataViaje) { eventos += "finalizado" }
        override fun viajeCancelado(mensaje: String, viaje: dataViaje?) { eventos += "cancelado" }
        override fun mostrarSinConexion(sinConexion: Boolean) {}
        override fun mostrarCargando(cargando: Boolean) {}
        override fun mostrarError(mensaje: String) { eventos += "error:$mensaje" }
        override fun mostrarMotivos(motivos: List<String>, segundosParaNoSePresento: Int?) { eventos += "motivos:$segundosParaNoSePresento" }
        override fun mostrarErrorCancelar(mensaje: String) { eventos += "errorCancelar:$mensaje" }
        override fun mostrarCargandoCancelar(cargando: Boolean) {}
        override fun cancelasteViaje(mensaje: String) { eventos += "cancelaste" }
        override fun sesionExpirada() { eventos += "sesion" }
        override fun confirmarInicio() { eventos += "confirmar" }
        override fun pedirPin(intentosRestantes: Int?) { eventos += "pin:$intentosRestantes" }
        override fun mostrarErrorPin(mensaje: String, bloqueado: Boolean) { eventos += "errorPin:$bloqueado:$mensaje" }
        override fun mostrarCargandoPin(cargando: Boolean) {}
    }

    private class ModeloViaje : ViajeConductorContract.Model {
        override var ultimoCodigo = 200
        var avance: Pair<Int, dataRespuesta<dataViaje>> = 200 to dataRespuesta(exito = true, datos = viaje("EN_ORIGEN"))
        var cancelaciones = 0
        var pinesEnviados = mutableListOf<String?>()
        override suspend fun viaje(idViaje: Int) = dataRespuesta(exito = true, datos = viaje("ASIGNADO")).also { ultimoCodigo = 200 }
        override suspend fun avanzar(idViaje: Int, accion: String, lat: Double?, lng: Double?, pin: String?): dataRespuesta<dataViaje> {
            pinesEnviados += pin
            ultimoCodigo = avance.first
            return avance.second
        }
        override suspend fun enviarUbicacion(lat: Double, lng: Double) = dataRespuesta(exito = true, datos = dataDisponibilidad("OCUPADO"))
        override suspend fun cancelar(peticion: dataCancelar): dataRespuesta<dataViaje> {
            cancelaciones++
            ultimoCodigo = 200
            return dataRespuesta(exito = true, mensaje = "Cancelaste el viaje.", datos = viaje("CANCELADO"))
        }
    }

    companion object {
        fun viaje(estado: String) = dataViaje(idViaje = 7, estado = estado, activo = estado in listOf("ASIGNADO", "EN_ORIGEN", "EN_CURSO"), puedeCancelar = true)
    }

    private var reloj = 0L
    private val presentadores = mutableListOf<() -> Unit>()

    @After
    fun limpiar() = presentadores.forEach { it() }

    private fun inicio(vista: VistaInicio, modelo: ModeloInicio) =
        InicioConductorPresenter(vista, modelo, Dispatchers.Unconfined) { reloj }.also { p -> presentadores += { p.destruir() } }

    private fun viajeP(vista: VistaViaje, modelo: ModeloViaje) =
        ViajeConductorPresenter(vista, modelo, Dispatchers.Unconfined) { reloj }.also { p -> presentadores += { p.destruir() } }

    // ------------------------------------------------------------ Inicio del conductor

    @Test
    fun conductorNoAprobado_noPuedeConectarse() {
        val vista = VistaInicio()
        val modelo = ModeloInicio().apply { panel = dataRespuesta(exito = true, datos = dataPanelConductor(estadoRevision = "EN_REVISION")) }
        inicio(vista, modelo).cargarPanel()
        assertTrue(vista.eventos.contains("noAprobada:EN_REVISION"))
        assertTrue(vista.eventos.none { it.startsWith("disponible=true") })
    }

    @Test
    fun panelConViajeActivo_abreElViaje() {
        val vista = VistaInicio()
        val modelo = ModeloInicio().apply { panel = dataRespuesta(exito = true, datos = dataPanelConductor(estadoRevision = "APROBADO", viajeActivo = 9)) }
        inicio(vista, modelo).cargarPanel()
        assertEquals("viaje:9", vista.eventos.last())
    }

    @Test
    fun conectarSinUbicacion_avisaConLa422() {
        val vista = VistaInicio()
        val modelo = ModeloInicio().apply { disponibilidad = 422 to dataRespuesta(exito = false, mensaje = "Necesita tu ubicación") }
        inicio(vista, modelo).conectar(null, null)
        assertTrue(vista.eventos.contains("ubicacion"))
    }

    @Test
    fun conectarConDocumentosVencidos_avisa() {
        val vista = VistaInicio()
        val modelo = ModeloInicio().apply { disponibilidad = 409 to dataRespuesta(exito = false, mensaje = "Tu licencia o tu tarjetón vencieron.") }
        inicio(vista, modelo).conectar(21.14, -98.41)
        assertTrue(vista.eventos.contains("vencidos"))
    }

    @Test
    fun llegaOferta_yAlAceptarAbreElViaje() {
        val vista = VistaInicio()
        val modelo = ModeloInicio().apply {
            ofertas = dataRespuesta(exito = true, datos = dataOfertas(disponibilidad = "DISPONIBLE", oferta = dataOferta(idOferta = 3, segundosRestantes = 20)))
        }
        val p = inicio(vista, modelo)
        p.conectar(21.14, -98.41)
        assertTrue(vista.eventos.contains("oferta:3"))
        p.responder(true)
        assertEquals("viaje:42", vista.eventos.last())
    }

    @Test
    fun ofertaVencida_avisaElTiempoTerminado() {
        val vista = VistaInicio()
        val modelo = ModeloInicio().apply {
            ofertas = dataRespuesta(exito = true, datos = dataOfertas(disponibilidad = "DISPONIBLE", oferta = dataOferta(idOferta = 3, segundosRestantes = 20)))
        }
        val p = inicio(vista, modelo)
        p.conectar(21.14, -98.41)
        p.ofertaVencida()
        assertEquals("terminada:" + InicioConductorPresenter.VENCIDA, vista.eventos.last())
    }

    // ------------------------------------------------------------ Viaje del conductor

    @Test
    fun llegueLejos_muestraElMensajeDeLaApi() {
        val vista = VistaViaje()
        val modelo = ModeloViaje().apply { avance = 409 to dataRespuesta(exito = false, mensaje = "Aún estás a 320 m del punto de recogida.") }
        val p = viajeP(vista, modelo)
        p.iniciar(7)
        p.llegue()
        assertEquals("error:Aún estás a 320 m del punto de recogida.", vista.eventos.last())
    }

    @Test
    fun cancelarSinMotivo_noLlamaALaApi() {
        val vista = VistaViaje()
        val modelo = ModeloViaje()
        val p = viajeP(vista, modelo)
        p.cancelar(null, "")
        assertEquals("errorCancelar:Elige un motivo de cancelación.", vista.eventos.last())
        assertEquals(0, modelo.cancelaciones)
    }

    @Test
    fun noSePresento_soloDespuesDe5Minutos() {
        val vista = VistaViaje()
        val modelo = ModeloViaje()
        val p = viajeP(vista, modelo)
        p.iniciar(7)
        p.llegue() // la API responde EN_ORIGEN: empieza a contar la espera
        assertEquals(0, p.segundosEsperando())

        reloj += 60_000 // 1 minuto
        assertTrue(p.validarCancelacion(ViajeConductorPresenter.NO_SE_PRESENTO, "")!!.startsWith("Espera 5 minutos"))

        reloj += 240_000 // ya van 5 minutos
        assertNull(p.validarCancelacion(ViajeConductorPresenter.NO_SE_PRESENTO, ""))
        p.cancelar(ViajeConductorPresenter.NO_SE_PRESENTO, "")
        assertEquals(1, modelo.cancelaciones)
        assertEquals("cancelaste", vista.eventos.last())
    }

    @Test
    fun otroSinComentario_pideElMotivo() {
        val p = viajeP(VistaViaje(), ModeloViaje())
        assertEquals("Cuéntanos el motivo.", p.validarCancelacion("Otro", "  "))
    }

    // ------------------------------------------------------------ PIN de abordaje (C18)

    private fun enOrigen(vista: VistaViaje, modelo: ModeloViaje, pinRequerido: Boolean, restantes: Int? = 5): ViajeConductorPresenter {
        modelo.avance = 200 to dataRespuesta(exito = true, datos = viaje("EN_ORIGEN").copy(pinRequerido = pinRequerido, pinIntentosRestantes = restantes))
        val p = viajeP(vista, modelo)
        p.iniciar(7)
        p.llegue()
        return p
    }

    @Test
    fun iniciarConPin_abreElCuadroDelPin() {
        val vista = VistaViaje()
        val p = enOrigen(vista, ModeloViaje(), pinRequerido = true, restantes = 3)
        p.pedirIniciar()
        assertEquals("pin:3", vista.eventos.last())
    }

    @Test
    fun iniciarSinPin_soloConfirma() {
        val vista = VistaViaje()
        val p = enOrigen(vista, ModeloViaje(), pinRequerido = false)
        p.pedirIniciar()
        assertEquals("confirmar", vista.eventos.last())
    }

    @Test
    fun pinIncompleto_noLlamaALaApi() {
        val vista = VistaViaje()
        val modelo = ModeloViaje()
        val p = enOrigen(vista, modelo, pinRequerido = true)
        val llamadas = modelo.pinesEnviados.size
        p.iniciarConPin("12a")
        assertEquals("errorPin:false:Escribe el PIN de 4 dígitos que el pasajero ve en su app.", vista.eventos.last())
        assertEquals(llamadas, modelo.pinesEnviados.size)
    }

    @Test
    fun pinIncorrecto_muestraLosIntentosQueQuedan() {
        val vista = VistaViaje()
        val modelo = ModeloViaje()
        val p = enOrigen(vista, modelo, pinRequerido = true)
        modelo.avance = 422 to dataRespuesta(exito = false, mensaje = "El PIN no coincide. Te quedan 4 intentos.", codigo = "PIN_INCORRECTO")
        p.iniciarConPin(" 0000 ")
        assertEquals("0000", modelo.pinesEnviados.last())
        assertEquals("errorPin:false:El PIN no coincide. Te quedan 4 intentos.", vista.eventos.last())
    }

    @Test
    fun sinIntentos_bloqueaElPin() {
        val vista = VistaViaje()
        val modelo = ModeloViaje()
        val p = enOrigen(vista, modelo, pinRequerido = true)
        modelo.avance = 429 to dataRespuesta(exito = false, mensaje = "Superaste los intentos del PIN.")
        p.iniciarConPin("1111")
        assertTrue(vista.eventos.last().startsWith("errorPin:true:"))
    }

    @Test
    fun pinCorrecto_iniciaElViaje() {
        val vista = VistaViaje()
        val modelo = ModeloViaje()
        val p = enOrigen(vista, modelo, pinRequerido = true)
        modelo.avance = 200 to dataRespuesta(exito = true, datos = viaje("EN_CURSO"))
        p.iniciarConPin("3864")
        assertEquals("3864", modelo.pinesEnviados.last())
        assertEquals("viaje:EN_CURSO", vista.eventos.last())
    }
}