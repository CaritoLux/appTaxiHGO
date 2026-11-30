package mx.com.bandline.apptaxihgo.view

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.ConductorModel
import mx.com.bandline.apptaxihgo.model.clsUbicacion
import mx.com.bandline.apptaxihgo.model.dataOferta
import mx.com.bandline.apptaxihgo.model.dataPanelConductor
import mx.com.bandline.apptaxihgo.model.dataTaxiCercano
import mx.com.bandline.apptaxihgo.presenter.InicioConductorContract
import mx.com.bandline.apptaxihgo.presenter.InicioConductorPresenter
import org.maplibre.android.MapLibre


class ActivityInicioConductor : AppCompatActivity(), InicioConductorContract.View {

    companion object {
        private const val SEGUNDOS_ENTRE_LECTURAS_GPS = 5
    }

    private lateinit var presenter: InicioConductorPresenter
    private lateinit var mapa: clsMapa
    private lateinit var hojaOferta: HojaOferta
    private lateinit var btnDisponibilidad: MaterialButton
    private lateinit var pbCargando: CircularProgressIndicator
    private lateinit var navegacion: BottomNavigationView

    private var token = ""
    private var ultimaLat: Double? = null
    private var ultimaLng: Double? = null
    private var centrado = false
    private var lecturasGps: Job? = null
    private var conectarAlTenerPermiso = false
    private var dialogo: AlertDialog? = null

    private val pedirPermiso = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permisos ->
        val concedido = permisos.values.any { it }
        if (concedido) {
            iniciarGps()
            if (conectarAlTenerPermiso) conectar()
        } else if (conectarAlTenerPermiso) {
            ubicacionNecesaria(getString(R.string.ubicacion_necesaria))
        }
        conectarAlTenerPermiso = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_inicio_conductor)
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

        presenter = InicioConductorPresenter(this, ConductorModel(token))
        mapa = clsMapa(this, findViewById(R.id.mapa), lifecycle)
        hojaOferta = HojaOferta(this, alResponder = { presenter.responder(it) }, alVencer = { presenter.ofertaVencida() })
        btnDisponibilidad = findViewById(R.id.btn_disponibilidad)
        pbCargando = findViewById(R.id.pb_cargando)
        navegacion = findViewById(R.id.navegacion)

        btnDisponibilidad.setOnClickListener {
            if (presenter.estaDisponible()) presenter.desconectar() else conectar()
        }
        findViewById<MaterialButton>(R.id.btn_mi_ubicacion).setOnClickListener {
            val lat = ultimaLat
            val lng = ultimaLng
            if (lat != null && lng != null) mapa.centrar(lat, lng) else pedirPermisoSiFalta()
        }

        navegacion.selectedItemId = R.id.nav_inicio
        navegacion.setOnItemSelectedListener { opcion ->
            when (opcion.itemId) {
                R.id.nav_viajes -> {
                    if (!clsNavegacion.abrir(this, clsNavegacion.MIS_VIAJES)) {
                        mostrarError("La pantalla Mis viajes todavía no está en la app.")
                    }
                    false
                }
                R.id.nav_cuenta -> {
                    startActivity(Intent(this, ActivityCuenta::class.java))
                    false
                }
                R.id.nav_ganancias -> {
                    mostrarError("Tus ganancias de hoy aparecen en esta pantalla (Cobrado hoy).")
                    false
                }
                else -> true
            }
        }
        mostrarDisponibilidad(false)
    }

    override fun onStart() {
        super.onStart()
        if (token.isEmpty()) return
        navegacion.menu.findItem(R.id.nav_inicio).isChecked = true
        presenter.cargarPanel()
        if (clsUbicacion.tienePermiso(this)) iniciarGps() else pedirPermisoSiFalta()
    }

    override fun onStop() {
        if (token.isNotEmpty()) {
            presenter.pausar()
            detenerGps()
            hojaOferta.cerrar()
        }
        super.onStop()
    }


    private fun pedirPermisoSiFalta() {
        if (clsUbicacion.tienePermiso(this)) {
            iniciarGps()
            return
        }
        pedirPermiso.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    private fun iniciarGps() {
        if (lecturasGps?.isActive == true) return
        lecturasGps = CoroutineScope(Dispatchers.Main).launch {
            while (isActive) {
                val lectura = clsUbicacion.obtener(this@ActivityInicioConductor)
                if (lectura != null) nuevaLectura(lectura.latitude, lectura.longitude)
                delay(SEGUNDOS_ENTRE_LECTURAS_GPS * 1000L)
            }
        }
    }

    private fun detenerGps() {
        lecturasGps?.cancel()
        lecturasGps = null
    }

    private fun nuevaLectura(lat: Double, lng: Double) {
        ultimaLat = lat
        ultimaLng = lng
        mapa.ponerTaxis(listOf(dataTaxiCercano(lat = lat, lng = lng)))
        if (!centrado) {
            centrado = true
            mapa.centrar(lat, lng, 15.5)
        }
        presenter.ubicacionNueva(lat, lng)
    }

    private fun conectar() {
        if (!clsUbicacion.tienePermiso(this)) {
            conectarAlTenerPermiso = true
            pedirPermisoSiFalta()
            return
        }
        if (!clsUbicacion.gpsEncendido(this)) {
            ubicacionNecesaria(getString(R.string.ubicacion_necesaria))
            return
        }
        iniciarGps()
        val lat = ultimaLat
        val lng = ultimaLng
        if (lat != null && lng != null) {
            presenter.conectar(lat, lng)
            return
        }
        mostrarCargando(true)
        CoroutineScope(Dispatchers.Main).launch {
            val lectura = clsUbicacion.obtener(this@ActivityInicioConductor)
            mostrarCargando(false)
            presenter.conectar(lectura?.latitude, lectura?.longitude)
        }
    }


    override fun mostrarPanel(panel: dataPanelConductor) {
        findViewById<TextView>(R.id.tv_viajes_hoy).text = panel.hoy.viajes.toString()
        findViewById<TextView>(R.id.tv_total_hoy).text = clsFormatoConductor.moneda(panel.hoy.total)
        findViewById<TextView>(R.id.tv_calificacion).text = clsFormatoConductor.calificacion(panel.promedioCalificacion())
    }

    override fun mostrarDisponibilidad(disponible: Boolean) {
        findViewById<View>(R.id.punto_estado).setBackgroundResource(if (disponible) R.drawable.bg_circulo_exito else R.drawable.bg_circulo_gris)
        findViewById<TextView>(R.id.tv_estado).setText(if (disponible) R.string.disponible else R.string.desconectado)
        findViewById<TextView>(R.id.tv_titulo).setText(if (disponible) R.string.estas_disponible else R.string.estas_desconectado)
        findViewById<TextView>(R.id.tv_mensaje).setText(if (disponible) R.string.esperando_solicitudes else R.string.activa_disponibilidad)
        findViewById<View>(R.id.pb_esperando).visibility = if (disponible) View.VISIBLE else View.GONE
        btnDisponibilidad.setText(if (disponible) R.string.desconectarme else R.string.conectarme)
        // Amarillo solo para la acción principal (conectarse); desconectarse es secundario (gris oscuro)
        btnDisponibilidad.backgroundTintList = if (disponible) {
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.relleno_2))
        } else {
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fondo_boton_principal))
        }
    }

    override fun mostrarCargando(cargando: Boolean) {
        pbCargando.visibility = if (cargando) View.VISIBLE else View.GONE
        btnDisponibilidad.isEnabled = !cargando
        hojaOferta.bloquear(cargando)
    }

    override fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    private fun mostrarDialogo(
        titulo: String, mensaje: String, textoPrincipal: String,
        textoSecundario: String? = null, cancelable: Boolean = true, alPrincipal: (() -> Unit)? = null
    ) {
        if (isFinishing || isDestroyed) return
        dialogo?.dismiss()
        val constructor = AlertDialog.Builder(this)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setCancelable(cancelable)
            .setPositiveButton(textoPrincipal) { _, _ -> alPrincipal?.invoke() }
        if (textoSecundario != null) constructor.setNegativeButton(textoSecundario, null)
        dialogo = constructor.show()
    }

    override fun mostrarAvisoConductor(aviso: String) {
        mostrarDialogo(getString(R.string.aviso_central_titulo), aviso, getString(R.string.entendido))
    }

    override fun cuentaNoAprobada(estadoRevision: String) {
        val mensaje = when (estadoRevision) {
            "EN_REVISION" -> "La central está revisando tus documentos. Te avisaremos cuando tu cuenta esté autorizada."
            "RECHAZADO" -> "La central pidió correcciones en tus documentos. Revísalos en Mis documentos."
            else -> "Captura los datos de tu taxi y sube tus documentos para que la central autorice tu cuenta."
        }
        btnDisponibilidad.isEnabled = false
        mostrarDialogo(
            "Tu cuenta aún no está autorizada", mensaje, getString(R.string.ir_a_mis_documentos),
            textoSecundario = getString(R.string.ahora_no), alPrincipal = { abrirMisDocumentos() }
        )
    }

    override fun mostrarOferta(oferta: dataOferta) {
        hojaOferta.mostrar(oferta)
        mapa.ponerOrigen(oferta.origen.lat, oferta.origen.lng)
        val puntos = mutableListOf(oferta.origen.lat to oferta.origen.lng)
        val lat = ultimaLat
        val lng = ultimaLng
        if (lat != null && lng != null) puntos.add(lat to lng)
        encuadrarMapa(puntos, findViewById(R.id.hoja))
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
        hoja.post { mapa.encuadrar(area, hoja.height + (24 * resources.displayMetrics.density).toInt()) }
    }

    override fun ofertaTerminada(mensaje: String?) {
        hojaOferta.cerrar()
        mapa.ponerOrigen(null, null)
        if (mensaje != null) {
            mostrarDialogo(getString(R.string.solicitud_terminada), mensaje, getString(R.string.entendido))
        }
    }

    override fun documentosVencidos(mensaje: String) {
        mostrarDialogo(
            getString(R.string.documentos_vencidos_titulo), mensaje, getString(R.string.ir_a_mis_documentos),
            textoSecundario = getString(R.string.ahora_no), alPrincipal = { abrirMisDocumentos() }
        )
    }

    override fun ubicacionNecesaria(mensaje: String) {
        mostrarDialogo(
            getString(R.string.ubicacion_necesaria_titulo), mensaje, getString(R.string.abrir_ajustes),
            textoSecundario = getString(R.string.ahora_no),
            alPrincipal = { if (clsUbicacion.tienePermiso(this)) abrirAjustesDeUbicacion() else abrirAjustesDeLaApp() }
        )
    }

    override fun irAViaje(idViaje: Int) {
        hojaOferta.cerrar()
        val intent = Intent(this, ActivityViajeConductor::class.java)
        intent.putExtra(clsNavegacion.EXTRA_ID_VIAJE, idViaje)
        startActivity(intent)
    }

    override fun sesionExpirada() {
        clsNavegacion.irALogin(this)
    }


    private fun abrirMisDocumentos() = clsNavegacion.abrirMisDocumentos(this)

    private fun abrirAjustesDeUbicacion() {
        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    }

    private fun abrirAjustesDeLaApp() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        startActivity(intent)
    }

    override fun onDestroy() {
        dialogo?.dismiss()
        if (token.isNotEmpty()) {
            hojaOferta.cerrar()
            presenter.destruir()
            detenerGps()
        }
        super.onDestroy()
    }
}
