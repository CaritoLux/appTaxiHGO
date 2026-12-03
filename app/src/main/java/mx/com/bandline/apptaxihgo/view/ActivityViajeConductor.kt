package mx.com.bandline.apptaxihgo.view

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.media.RingtoneManager
import android.os.Bundle
import android.os.VibratorManager
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.Lifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.ConductorModel
import mx.com.bandline.apptaxihgo.model.clsUbicacion
import mx.com.bandline.apptaxihgo.model.dataTaxiCercano
import mx.com.bandline.apptaxihgo.model.dataViaje
import mx.com.bandline.apptaxihgo.presenter.EmergenciaPresenter
import mx.com.bandline.apptaxihgo.presenter.ViajeConductorContract
import mx.com.bandline.apptaxihgo.presenter.ViajeConductorPresenter
import org.maplibre.android.MapLibre


class ActivityViajeConductor : AppCompatActivity(), ViajeConductorContract.View, EmergenciaPresenter.Vista {

    companion object {
        private const val SEGUNDOS_ENTRE_LECTURAS_GPS = 4
        private const val AVISO_CANCELADO_S = 5
    }

    private lateinit var presenter: ViajeConductorPresenter
    private lateinit var mapa: clsMapa
    private lateinit var hoja: View
    private lateinit var tvEtiqueta: TextView
    private lateinit var tvTitulo: TextView
    private lateinit var btnPrincipal: MaterialButton
    private lateinit var btnCancelar: MaterialButton
    private lateinit var pbCargando: View
    private lateinit var banner: View
    private lateinit var tvBanner: TextView

    private var token = ""
    private var viaje: dataViaje? = null
    private var yoLat: Double? = null
    private var yoLng: Double? = null
    private var estadoMostrado = ""
    private var lecturasGps: Job? = null
    private var dialogo: AlertDialog? = null
    private var dialogoCancelar: AlertDialog? = null
    private var tvErrorCancelar: TextView? = null
    private var dialogoPin: AlertDialog? = null
    private var tilPin: TextInputLayout? = null
    private var tvPinIntentos: TextView? = null
    private var dialogoEmergencia: AlertDialog? = null
    private var botonEmergencia: BotonEmergencia? = null
    private lateinit var presenterEmergencia: EmergenciaPresenter

    private val reloj = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            mostrarEspera()
            reloj.postDelayed(this, 1000)
        }
    }

    // Aviso de viaje cancelado: se cierra solo para que el conductor no tenga que tocar el teléfono mientras maneja
    private var segundosAviso = AVISO_CANCELADO_S
    private val cuentaAviso = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) return
            // Con la app en segundo plano (p. ej. en el navegador) la cuenta espera a que regrese
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                if (segundosAviso <= 0) {
                    irAlInicioConductor()
                    return
                }
                findViewById<MaterialButton>(R.id.btn_cancelado_inicio).text =
                    getString(R.string.cancelado_aviso_boton_cuenta, segundosAviso)
                segundosAviso--
            }
            reloj.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_viaje_conductor)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom)
            WindowInsetsCompat.CONSUMED
        }

        token = clsNavegacion.token(this)
        if (token.isEmpty()) {
            clsNavegacion.irALogin(this)
            return
        }

        presenter = ViajeConductorPresenter(this, ConductorModel(token))
        presenter.iniciar(intent.getIntExtra(clsNavegacion.EXTRA_ID_VIAJE, 0))
        mapa = clsMapa(this, findViewById(R.id.mapa), lifecycle)

        hoja = findViewById(R.id.hoja)
        tvEtiqueta = findViewById(R.id.tv_etiqueta)
        tvTitulo = findViewById(R.id.tv_titulo)
        btnPrincipal = findViewById(R.id.btn_principal)
        btnCancelar = findViewById(R.id.btn_cancelar)
        pbCargando = findViewById(R.id.pb_cargando)
        banner = findViewById(R.id.banner)
        tvBanner = findViewById(R.id.tv_banner)
        banner.visibility = View.GONE

        btnPrincipal.setOnClickListener { accionPrincipal() }
        btnCancelar.setOnClickListener { presenter.pedirCancelar() }
        findViewById<MaterialButton>(R.id.btn_navegar).setOnClickListener { navegar() }
        findViewById<MaterialButton>(R.id.btn_llamar).setOnClickListener { llamar() }
        presenterEmergencia = EmergenciaPresenter(this)
        findViewById<View>(R.id.btn_emergencia).setOnClickListener { mostrarEmergencia() }
    }

    override fun onStart() {
        super.onStart()
        if (token.isEmpty()) return
        presenter.reanudar()
        iniciarGps()
        reloj.post(tic)
    }

    override fun onStop() {
        if (token.isNotEmpty()) {
            presenter.pausar()
            detenerGps()
            reloj.removeCallbacks(tic)
        }
        super.onStop()
    }


    private fun iniciarGps() {
        if (!clsUbicacion.tienePermiso(this) || lecturasGps?.isActive == true) return
        lecturasGps = CoroutineScope(Dispatchers.Main).launch {
            while (isActive) {
                val l = clsUbicacion.obtener(this@ActivityViajeConductor)
                if (l != null) nuevaLectura(l.latitude, l.longitude)
                delay(SEGUNDOS_ENTRE_LECTURAS_GPS * 1000L)
            }
        }
    }

    private fun detenerGps() {
        lecturasGps?.cancel()
        lecturasGps = null
    }

    private fun nuevaLectura(lat: Double, lng: Double) {
        yoLat = lat
        yoLng = lng
        mapa.ponerTaxis(listOf(dataTaxiCercano(lat = lat, lng = lng)))
        presenter.ubicacionNueva(lat, lng)
        if (viaje?.estado == "ASIGNADO") mostrarDistanciaAlOrigen()
    }

    override fun mostrarViaje(viaje: dataViaje) {
        this.viaje = viaje
        val cambio = viaje.estado != estadoMostrado
        if (viaje.estado != "EN_ORIGEN") dialogoPin?.dismiss()
        estadoMostrado = viaje.estado
        val p = viaje.pasajero
        findViewById<TextView>(R.id.tv_pasajero).text = p?.nombre ?: ""
        findViewById<TextView>(R.id.tv_iniciales).text = clsFormatoViaje.iniciales(p?.nombre ?: "")
        findViewById<TextView>(R.id.tv_calificacion).text = clsFormatoConductor.calificacionSinIcono(p?.calificacion)
        findViewById<View>(R.id.btn_llamar).visibility = if (p?.telefono.isNullOrBlank()) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tv_origen).text = viaje.origen.direccion
        findViewById<TextView>(R.id.tv_destino).text = viaje.destino.direccion
        val tvReferencia: TextView = findViewById(R.id.tv_referencia)
        tvReferencia.text = getString(R.string.referencia_de, viaje.referencia ?: "")
        tvReferencia.visibility = if (viaje.referencia.isNullOrBlank() || viaje.estado == "EN_CURSO") View.GONE else View.VISIBLE
        btnCancelar.visibility = if (viaje.puedeCancelar) View.VISIBLE else View.GONE

        when (viaje.estado) {
            "ASIGNADO" -> {
                tvEtiqueta.setText(R.string.etiqueta_ve_por_pasajero)
                mostrarDistanciaAlOrigen()
                btnPrincipal.setText(R.string.llegue)
            }
            "EN_ORIGEN" -> {
                tvEtiqueta.setText(R.string.etiqueta_llegaste)
                mostrarEspera()
                btnPrincipal.setText(R.string.iniciar_viaje)
            }
            else -> {
                tvEtiqueta.text = getString(R.string.etiqueta_cobra, clsFormatoViaje.moneda(viaje.tarifa))
                tvTitulo.text = getString(R.string.hacia, viaje.destino.direccion.substringBefore(","))
                btnPrincipal.setText(R.string.finalizar_viaje)
            }
        }

        val enCurso = viaje.estado == "EN_CURSO"
        mapa.ponerOrigen(viaje.origen.lat, viaje.origen.lng)
        mapa.ponerDestino(if (enCurso) viaje.destino.lat else null, if (enCurso) viaje.destino.lng else null)
        mapa.ponerRuta(if (enCurso) viaje.ruta else emptyList())
        if (cambio) {
            val puntos = mutableListOf<Pair<Double, Double>>()
            val lat = yoLat
            val lng = yoLng
            if (lat != null && lng != null) puntos.add(lat to lng)
            if (enCurso) {
                puntos.add(viaje.destino.lat to viaje.destino.lng)
                viaje.ruta.filter { it.size >= 2 }.forEach { puntos.add(it[1] to it[0]) } // ruta viene [lng, lat]
            } else {
                puntos.add(viaje.origen.lat to viaje.origen.lng)
            }
            encuadrarMapa(puntos, hoja)
        }
    }

    private fun encuadrarMapa(puntos: List<Pair<Double, Double>>, hoja: View) {
        if (puntos.isEmpty()) return
        val lats = puntos.map { it.first }
        val lngs = puntos.map { it.second }
        val area = if (clsUbicacion.distanciaMetros(lats.min(), lngs.min(), lats.max(), lngs.max()) > 250) {
            puntos
        } else {
            val lat = (lats.min() + lats.max()) / 2
            val lng = (lngs.min() + lngs.max()) / 2
            puntos + listOf(lat - 0.0025 to lng - 0.0025, lat + 0.0025 to lng + 0.0025)
        }
        hoja.post { mapa.encuadrar(puntos = area) }
    }

    private fun mostrarDistanciaAlOrigen() {
        val v = viaje ?: return
        val lat = yoLat
        val lng = yoLng
        tvTitulo.text = if (lat == null || lng == null) {
            v.origen.direccion.substringBefore(",")
        } else {
            val metros = clsUbicacion.distanciaMetros(lat, lng, v.origen.lat, v.origen.lng).toInt()
            getString(R.string.a_metros_del_punto, clsFormatoConductor.metros(metros))
        }
    }

    private fun mostrarEspera() {
        val v = viaje ?: return
        if (v.estado != "EN_ORIGEN") return
        val segundos = presenter.segundosEsperando() ?: 0
        tvTitulo.text = getString(R.string.esperando_a, v.pasajero?.nombre ?: "", clsFormatoConductor.cronometro(segundos))
    }

    private fun accionPrincipal() {
        val v = viaje ?: return
        when (v.estado) {
            "ASIGNADO" -> presenter.llegue()
            "EN_ORIGEN" -> presenter.pedirIniciar()
            "EN_CURSO" -> mostrarDialogo(
                getString(R.string.confirmar_fin_titulo), getString(R.string.cobra_efectivo, clsFormatoViaje.moneda(v.tarifa)),
                getString(R.string.finalizar_viaje), getString(R.string.seguir_en_viaje)
            ) { presenter.finalizar() }
        }
    }

    // C18 sin PIN (servidor sin la migración): solo se confirma que el pasajero abordó
    override fun confirmarInicio() {
        mostrarDialogo(
            getString(R.string.confirmar_inicio_titulo), getString(R.string.confirmar_inicio_mensaje),
            getString(R.string.si_iniciar), getString(R.string.todavia_no)
        ) { presenter.iniciarViaje() }
    }

    // C18 con PIN de abordaje: el pasajero lo dicta y el servidor lo compara
    override fun pedirPin(intentosRestantes: Int?) {
        if (isFinishing || isDestroyed) return
        if (dialogoPin?.isShowing == true) return
        val vistaDialogo = layoutInflater.inflate(R.layout.dialog_pin_abordaje, null)
        val til: TextInputLayout = vistaDialogo.findViewById(R.id.til_pin)
        val etPin: TextInputEditText = vistaDialogo.findViewById(R.id.et_pin)
        val tvIntentos: TextView = vistaDialogo.findViewById(R.id.tv_pin_intentos)
        tilPin = til
        tvPinIntentos = tvIntentos
        if (intentosRestantes != null && intentosRestantes < 5) {
            tvIntentos.text = getString(R.string.pin_intentos, intentosRestantes)
            tvIntentos.visibility = View.VISIBLE
        }
        val d = AlertDialog.Builder(this)
            .setTitle(getString(R.string.confirmar_inicio_titulo))
            .setView(vistaDialogo)
            .setPositiveButton(getString(R.string.si_iniciar), null)
            .setNegativeButton(getString(R.string.todavia_no), null)
            .create()
        val enviar = { presenter.iniciarConPin(etPin.text?.toString() ?: "") }
        etPin.setOnEditorActionListener { _, _, _ -> enviar(); true }
        etPin.doOnTextChanged { _, _, _, _ -> til.error = null }
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { enviar() }
            if (intentosRestantes == 0) {
                mostrarErrorPin(getString(R.string.pin_sin_intentos), true)
            } else {
                etPin.requestFocus()
                d.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            }
        }
        d.setOnDismissListener { tilPin = null; tvPinIntentos = null }
        dialogoPin = d
        d.show()
    }

    override fun mostrarErrorPin(mensaje: String, bloqueado: Boolean) {
        val til = tilPin
        if (til == null || dialogoPin?.isShowing != true) {
            mostrarError(mensaje)
            return
        }
        til.error = mensaje
        tvPinIntentos?.visibility = View.GONE
        if (bloqueado) {
            til.isEnabled = false
            dialogoPin?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = false
        }
    }

    override fun mostrarCargandoPin(cargando: Boolean) {
        val boton = dialogoPin?.getButton(AlertDialog.BUTTON_POSITIVE) ?: return
        boton.isEnabled = !cargando
        boton.text = getString(if (cargando) R.string.pin_verificando else R.string.si_iniciar)
    }

    // Emergencia (C15 a C19): botón SOS de 3 s dentro de un cuadro para que no se mande por accidente
    private fun mostrarEmergencia() {
        if (isFinishing || isDestroyed) return
        val vistaDialogo = layoutInflater.inflate(R.layout.dialog_emergencia, null)
        val boton = BotonEmergencia(
            vistaDialogo.findViewById(R.id.fondo_emergencia),
            vistaDialogo.findViewById<ProgressBar>(R.id.pb_emergencia),
            vistaDialogo.findViewById(R.id.tv_emergencia)
        ) {
            val v = viaje
            if (v == null) {
                botonEmergencia?.reiniciar()
            } else {
                val lat = yoLat
                val lng = yoLng
                presenterEmergencia.enviar(token, v.idViaje) { if (lat != null && lng != null) lat to lng else null }
            }
        }
        botonEmergencia = boton
        dialogoEmergencia?.dismiss()
        dialogoEmergencia = AlertDialog.Builder(this)
            .setTitle(getString(R.string.emergencia))
            .setView(vistaDialogo)
            .setPositiveButton(getString(R.string.llamar_911)) { _, _ -> llamar911() }
            .setNegativeButton(getString(R.string.cerrar), null)
            .setOnDismissListener { boton.detener(); botonEmergencia = null }
            .show()
    }

    private fun llamar911() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:911")))
        } catch (e: ActivityNotFoundException) {
            mostrarError(getString(R.string.sin_telefono))
        }
    }

    override fun alertaEnviada(mensaje: String, folio: String) {
        dialogoEmergencia?.dismiss()
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.alerta_enviada))
            .setMessage(mensaje + "\n\nFolio: " + folio)
            .setPositiveButton(getString(R.string.llamar_911)) { _, _ -> llamar911() }
            .setNegativeButton(getString(R.string.cerrar), null)
            .show()
    }

    override fun errorEmergencia(mensaje: String) {
        botonEmergencia?.reiniciar()
        mostrarError(mensaje)
    }

    private fun navegar() {
        val v = viaje ?: return
        val p = if (v.estado == "EN_CURSO") v.destino else v.origen
        val uri = Uri.parse("geo:${p.lat},${p.lng}?q=${p.lat},${p.lng}(" + Uri.encode(p.direccion.substringBefore(",")) + ")")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            mostrarError(getString(R.string.sin_app_mapas))
        }
    }

    private fun llamar() {
        val telefono = viaje?.pasajero?.telefono ?: return
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$telefono")))
        } catch (e: ActivityNotFoundException) {
            mostrarError(getString(R.string.sin_telefono))
        }
    }

    override fun viajeFinalizado(viaje: dataViaje) {
        // Calificar al pasajero (C21) es del Módulo 3; si todavía no está en el proyecto se regresa al inicio
        if (clsNavegacion.irACalificar(this, viaje.idViaje, alTerminar = true)) {
            finish()
        } else {
            Toast.makeText(this, "Viaje finalizado. Cobra " + clsFormatoViaje.moneda(viaje.tarifa) + " en efectivo.", Toast.LENGTH_LONG).show()
            irAlInicioConductor()
        }
    }


    override fun mostrarMotivos(motivos: List<String>, segundosParaNoSePresento: Int?) {
        val vistaDialogo = layoutInflater.inflate(R.layout.dialog_cancelar_viaje, null)
        val rgMotivos: RadioGroup = vistaDialogo.findViewById(R.id.rg_motivos)
        val etComentario: EditText = vistaDialogo.findViewById(R.id.et_comentario)
        tvErrorCancelar = vistaDialogo.findViewById(R.id.tv_error_cancelar)

        // "El pasajero no se presentó" se habilita 5 min después de marcar Llegué (solo lo revisa la app)
        val bloqueado = segundosParaNoSePresento == null || segundosParaNoSePresento > 0
        val ayuda = if (segundosParaNoSePresento == null) getString(R.string.no_se_presento_antes)
        else getString(R.string.no_se_presento_espera, clsFormatoConductor.cronometro(segundosParaNoSePresento))
        for (motivo in motivos) {
            val opcion = RadioButton(this)
            opcion.id = View.generateViewId()
            if (motivo == ViajeConductorPresenter.NO_SE_PRESENTO && bloqueado) {
                opcion.text = "$motivo\n$ayuda"
                opcion.isEnabled = false
            } else {
                opcion.text = motivo
            }
            opcion.tag = motivo
            rgMotivos.addView(opcion)
        }

        val d = AlertDialog.Builder(this)
            .setTitle(getString(R.string.cancelar_viaje))
            .setView(vistaDialogo)
            .setPositiveButton("Sí, cancelar", null)
            .setNegativeButton("No, regresar", null)
            .create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val elegido: RadioButton? = vistaDialogo.findViewById(rgMotivos.checkedRadioButtonId)
                presenter.cancelar(elegido?.tag as String?, etComentario.text.toString())
            }
        }
        dialogoCancelar = d
        d.show()
    }

    override fun mostrarErrorCancelar(mensaje: String) {
        val error = tvErrorCancelar
        if (error != null && dialogoCancelar?.isShowing == true) {
            error.text = mensaje
            error.visibility = View.VISIBLE
        } else {
            mostrarError(mensaje)
        }
    }

    override fun mostrarCargandoCancelar(cargando: Boolean) {
        val boton = dialogoCancelar?.getButton(AlertDialog.BUTTON_POSITIVE) ?: return
        boton.isEnabled = !cargando
        boton.text = if (cargando) "Cancelando…" else "Sí, cancelar"
    }

    override fun cancelasteViaje(mensaje: String) {
        dialogoCancelar?.dismiss()
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
        irAlInicioConductor()
    }

    // Aviso a pantalla completa (no un cuadro pequeño): el conductor debe enterarse aunque vaya manejando.
    // El servidor ya lo dejó DISPONIBLE; al tocar el botón regresa al inicio ("Estás disponible").
    override fun viajeCancelado(mensaje: String, viaje: dataViaje?) {
        if (isFinishing || isDestroyed) return
        dialogoCancelar?.dismiss()
        dialogoPin?.dismiss()
        dialogoEmergencia?.dismiss()
        dialogo?.dismiss()
        detenerGps()
        val aviso: View = findViewById(R.id.aviso_cancelado)
        if (aviso.visibility == View.VISIBLE) return
        val tvMensaje: TextView = findViewById(R.id.tv_cancelado_mensaje)
        val tvMotivo: TextView = findViewById(R.id.tv_cancelado_motivo)
        tvMensaje.text = if (viaje == null || viaje.canceladoPor == null || viaje.canceladoPor == "PASAJERO") {
            getString(R.string.cancelado_aviso_mensaje)
        } else {
            mensaje
        }
        val motivo = viaje?.motivoCancelacion
        if (!motivo.isNullOrBlank()) {
            tvMotivo.text = getString(R.string.cancelado_aviso_motivo, motivo)
            tvMotivo.visibility = View.VISIBLE
        } else {
            tvMotivo.visibility = View.GONE
        }
        findViewById<View>(R.id.btn_cancelado_inicio).setOnClickListener { irAlInicioConductor() }
        aviso.alpha = 0f
        aviso.visibility = View.VISIBLE
        aviso.animate().alpha(1f).setDuration(200).start()
        avisarConVibracionYSonido()
        segundosAviso = AVISO_CANCELADO_S
        reloj.removeCallbacks(cuentaAviso)
        reloj.post(cuentaAviso)
    }

    private fun avisarConVibracionYSonido() {
        try {
            val vibrador = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as? Vibrator
            }
            vibrador?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 200, 500, 200, 500), -1))
        } catch (e: Exception) {
            // sin vibración en este equipo
        }
        try {
            RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
        } catch (e: Exception) {
            // sin sonido
        }
    }

    override fun mostrarSinConexion(sinConexion: Boolean) {
        tvBanner.setText(R.string.sin_conexion_reintentando)
        banner.visibility = if (sinConexion) View.VISIBLE else View.GONE
    }

    override fun mostrarCargando(cargando: Boolean) {
        pbCargando.visibility = if (cargando) View.VISIBLE else View.GONE
        btnPrincipal.isEnabled = !cargando
    }

    override fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    override fun sesionExpirada() {
        clsNavegacion.irALogin(this)
    }


    private fun mostrarDialogo(
        titulo: String, mensaje: String, textoPrincipal: String,
        textoSecundario: String? = null, cancelable: Boolean = true, alPrincipal: () -> Unit
    ) {
        if (isFinishing || isDestroyed) return
        dialogo?.dismiss()
        val constructor = AlertDialog.Builder(this)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setCancelable(cancelable)
            .setPositiveButton(textoPrincipal) { _, _ -> alPrincipal() }
        if (textoSecundario != null) constructor.setNegativeButton(textoSecundario, null)
        dialogo = constructor.show()
    }

    private fun irAlInicioConductor() {
        if (isFinishing) return
        reloj.removeCallbacks(cuentaAviso)
        val intent = Intent(this, ActivityInicioConductor::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        dialogo?.dismiss()
        dialogoCancelar?.dismiss()
        dialogoPin?.dismiss()
        dialogoEmergencia?.dismiss()
        reloj.removeCallbacksAndMessages(null)
        if (token.isNotEmpty()) {
            presenter.destruir()
            presenterEmergencia.destruir()
            detenerGps()
        }
        super.onDestroy()
    }
}
