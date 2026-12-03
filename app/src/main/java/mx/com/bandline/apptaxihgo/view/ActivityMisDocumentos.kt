package mx.com.bandline.apptaxihgo.view

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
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
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.gson.Gson
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.dataCapturaVehiculo
import mx.com.bandline.apptaxihgo.model.dataDocumento
import mx.com.bandline.apptaxihgo.model.dataDocumentos
import mx.com.bandline.apptaxihgo.model.dataOpcion
import mx.com.bandline.apptaxihgo.presenter.MisDocumentosPresenter
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * C01 Mis documentos · C02 errores de captura · C03 solicitud con correcciones · C06 en revisión.
 * Un conductor sin autorizar llega aquí directo (no ve el mapa). Uno autorizado entra desde Cuenta
 * y solo puede renovar la licencia y el tarjetón.
 */
class ActivityMisDocumentos : AppCompatActivity(), MisDocumentosPresenter.Vista {

    private lateinit var presenter: MisDocumentosPresenter
    private lateinit var btnEnviar: MaterialButton
    private lateinit var lista: LinearLayout
    private lateinit var etEconomico: EditText
    private lateinit var etPlacas: EditText
    private lateinit var etModelo: EditText
    private lateinit var etAnio: EditText
    private lateinit var tvMarca: TextView
    private lateinit var tvColor: TextView

    private var token = ""
    private var idMarca = 0
    private var idColor = 0
    private var datosLlenos = false
    private var aprobado = false
    private var comoInicio = false
    private var dialogo: AlertDialog? = null
    private val erroresDocumento = mutableMapOf<Int, String>()

    private val abrirDocumento = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) presenter.cargar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_mis_documentos)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom)
            WindowInsetsCompat.CONSUMED
        }

        token = clsNavegacion.token(this)
        if (token.isEmpty()) {
            clsNavegacion.irALogin(this)
            return
        }
        presenter = MisDocumentosPresenter(this, GestionModel(token))
        comoInicio = intent.getBooleanExtra(clsNavegacion.EXTRA_COMO_INICIO, false)

        btnEnviar = findViewById(R.id.btn_enviar)
        lista = findViewById(R.id.lista_documentos)
        etEconomico = findViewById(R.id.et_numero_economico)
        etPlacas = findViewById(R.id.et_placas)
        etModelo = findViewById(R.id.et_modelo)
        etAnio = findViewById(R.id.et_anio)
        tvMarca = findViewById(R.id.et_marca)
        tvColor = findViewById(R.id.et_color)

        // Al escribir se quita la marca de error de ese campo
        listOf(
            etEconomico to "numero_economico", etPlacas to "placas", etModelo to "modelo", etAnio to "anio"
        ).forEach { (campo, clave) -> campo.doAfterTextChanged { marcar(clave, null) } }
        tvMarca.setOnClickListener { elegir(getString(R.string.marca), presenter.ultimo?.marcas.orEmpty(), idMarca) { o -> idMarca = o.id; tvMarca.text = o.nombre; marcar("id_marca", null) } }
        tvColor.setOnClickListener { elegir(getString(R.string.color), presenter.ultimo?.colores.orEmpty(), idColor) { o -> idColor = o.id; tvColor.text = o.nombre; marcar("id_color", null) } }

        btnEnviar.setOnClickListener {
            if (aprobado) irAlInicio() else presenter.enviar(captura())
        }
        // Si la abrió el conductor autorizado desde Cuenta, puede regresar
        val regresar: MaterialButton = findViewById(R.id.btn_regresar)
        regresar.visibility = if (comoInicio) View.GONE else View.VISIBLE
        regresar.setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btn_cerrar_sesion).setOnClickListener { clsSesion.cerrar(this) }
        findViewById<MaterialButton>(R.id.btn_cerrar_sesion_revision).setOnClickListener { clsSesion.cerrar(this) }
        findViewById<MaterialButton>(R.id.btn_actualizar).setOnClickListener { presenter.cargar() }
    }

    override fun onStart() {
        super.onStart()
        if (token.isNotEmpty()) presenter.cargar()
    }

    private fun captura() = dataCapturaVehiculo(
        numeroEconomico = etEconomico.text.toString().trim().uppercase(),
        placas = etPlacas.text.toString().replace(" ", "").uppercase(),
        idMarca = idMarca,
        modelo = etModelo.text.toString().trim(),
        anio = etAnio.text.toString().toIntOrNull() ?: 0,
        idColor = idColor
    )

    override fun mostrarDocumentos(datos: dataDocumentos, mensaje: String) {
        val enRevision = datos.estadoRevision == "EN_REVISION"
        aprobado = datos.estadoRevision == "APROBADO"
        findViewById<View>(R.id.grupo_revision).visibility = if (enRevision) View.VISIBLE else View.GONE
        findViewById<View>(R.id.grupo_documentos).visibility = if (enRevision) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tv_mensaje_revision).text = mensaje
        if (enRevision) return

        findViewById<TextView>(R.id.tv_mensaje).text = mensaje
        val rechazo = datos.motivoRechazo
        findViewById<View>(R.id.grupo_rechazo).visibility =
            if (datos.estadoRevision == "RECHAZADO" && !rechazo.isNullOrBlank()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tv_rechazo).text = rechazo ?: ""

        findViewById<TextView>(R.id.tv_listos).text = getString(R.string.documentos_listos, datos.listos, datos.total)
        val progreso: LinearProgressIndicator = findViewById(R.id.pb_listos)
        progreso.max = datos.total.coerceAtLeast(1)
        progreso.setProgressCompat(datos.listos, true)

        // Los datos del taxi se llenan una sola vez para no borrar lo que el conductor está escribiendo
        val v = datos.vehiculo
        if (!datosLlenos && v != null) {
            etEconomico.setText(v.numeroEconomico)
            etPlacas.setText(v.placas)
            etModelo.setText(v.modelo)
            etAnio.setText(if (v.anio > 0) v.anio.toString() else "")
            idMarca = v.idMarca
            tvMarca.text = v.marca
            idColor = v.idColor
            tvColor.text = v.color
            listOf("numero_economico", "placas", "modelo", "anio", "id_marca", "id_color").forEach { marcar(it, null) }
        }
        datosLlenos = true
        listOf<View>(etEconomico, etPlacas, etModelo, etAnio, tvMarca, tvColor).forEach {
            it.isEnabled = !aprobado
            it.alpha = if (aprobado) 0.6f else 1f
        }

        pintarDocumentos(datos)

        findViewById<View>(R.id.btn_cerrar_sesion).visibility = if (comoInicio) View.VISIBLE else View.GONE
        // Autorizado: desde Cuenta no hace falta el botón; si llegó aquí al iniciar sesión, lo lleva al inicio
        btnEnviar.visibility = if (aprobado && !comoInicio) View.GONE else View.VISIBLE
        btnEnviar.text = getString(if (aprobado) R.string.ir_al_inicio else R.string.enviar_a_revision)
    }

    private fun pintarDocumentos(datos: dataDocumentos) {
        lista.removeAllViews()
        for (d in datos.documentos) {
            val fila = layoutInflater.inflate(R.layout.item_documento, lista, false)
            val tvNombre: TextView = fila.findViewById(R.id.tv_nombre)
            val tvDetalle: TextView = fila.findViewById(R.id.tv_detalle)
            val tvChip: TextView = fila.findViewById(R.id.tv_chip)
            val icono: ImageView = fila.findViewById(R.id.iv_estado)
            tvNombre.text = d.nombre

            val error = erroresDocumento[d.idTipoDocumento]
            val (detalle, chip) = when {
                error != null -> error to Chip(getString(R.string.doc_falta), R.drawable.bg_chip_error, R.color.peligro)
                d.estado == "RECHAZADO" -> (d.observacion ?: "La central pidió cambiarlo.") to Chip(getString(R.string.doc_rechazado), R.drawable.bg_chip_error, R.color.peligro)
                d.vencido -> "Venció el " + fecha(d.vigencia) + ". Sube el documento actualizado." to Chip(getString(R.string.doc_vencido), R.drawable.bg_chip_error, R.color.peligro)
                !d.cargado -> getString(R.string.toca_para_agregar) to null
                d.estado == "APROBADO" && !d.pideVigencia -> getString(R.string.doc_aceptado) to null
                d.pideVigencia && d.vigencia != null -> getString(R.string.doc_vigente_hasta, fecha(d.vigencia)) to null
                d.estado == "APROBADO" -> getString(R.string.doc_aceptado) to null
                else -> getString(R.string.doc_listo) to null
            }
            tvDetalle.text = detalle
            val conError = chip != null
            tvDetalle.setTextColor(ContextCompat.getColor(this, if (conError) R.color.peligro else R.color.tinta_2))
            if (chip != null) {
                tvChip.text = chip.texto
                tvChip.setBackgroundResource(chip.fondo)
                tvChip.setTextColor(ContextCompat.getColor(this, chip.color))
                tvChip.visibility = View.VISIBLE
            }
            icono.setImageResource(if (d.cargado && !conError) R.drawable.ic_check_circulo else R.drawable.ic_documento)

            // Autorizado: solo se renuevan los que vencen (licencia y tarjetón)
            val editable = datos.puedeEditar && (!aprobado || d.pideVigencia)
            fila.findViewById<View>(R.id.iv_flecha).visibility = if (editable) View.VISIBLE else View.INVISIBLE
            fila.isEnabled = editable
            if (editable) fila.setOnClickListener { abrir(d) }
            lista.addView(fila)
        }
    }

    private data class Chip(val texto: String, val fondo: Int, val color: Int)

    private fun abrir(d: dataDocumento) {
        erroresDocumento.remove(d.idTipoDocumento)
        val intent = Intent(this, ActivityDocumento::class.java)
        intent.putExtra(ActivityDocumento.EXTRA_DOCUMENTO, Gson().toJson(d))
        abrirDocumento.launch(intent)
    }

    private fun fecha(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return try {
            val f = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso) ?: return iso
            SimpleDateFormat("dd/MM/yyyy", Locale.US).format(f)
        } catch (e: Exception) {
            iso
        }
    }

    private fun elegir(titulo: String, opciones: List<dataOpcion>, actual: Int, alElegir: (dataOpcion) -> Unit) {
        if (opciones.isEmpty() || aprobado) return
        dialogo = AlertDialog.Builder(this)
            .setTitle(titulo)
            .setSingleChoiceItems(opciones.map { it.nombre }.toTypedArray(), opciones.indexOfFirst { it.id == actual }) { d, i ->
                alElegir(opciones[i])
                d.dismiss()
            }
            .show()
    }

    // Errores del servidor o de la validación: por campo del taxi y doc_N para cada documento
    override fun mostrarErrores(errores: Map<String, String>) {
        listOf("numero_economico", "placas", "modelo", "anio", "id_marca", "id_color").forEach { marcar(it, errores[it]) }
        val vehiculo = errores["vehiculo"]
        val tvVehiculo: TextView = findViewById(R.id.tv_error_vehiculo)
        tvVehiculo.text = vehiculo ?: ""
        tvVehiculo.visibility = if (vehiculo == null) View.GONE else View.VISIBLE

        erroresDocumento.clear()
        errores.forEach { (clave, mensaje) ->
            if (clave.startsWith("doc_")) clave.removePrefix("doc_").toIntOrNull()?.let { erroresDocumento[it] = mensaje }
        }
        presenter.ultimo?.let { pintarDocumentos(it) }
        if (errores.isNotEmpty()) findViewById<View>(R.id.scroll).scrollTo(0, 0)
    }

    private fun marcar(clave: String, mensaje: String?) {
        val (campo, error) = when (clave) {
            "numero_economico" -> etEconomico to R.id.tv_error_numero_economico
            "placas" -> etPlacas to R.id.tv_error_placas
            "modelo" -> etModelo to R.id.tv_error_modelo
            "anio" -> etAnio to R.id.tv_error_anio
            "id_marca" -> tvMarca to R.id.tv_error_marca
            "id_color" -> tvColor to R.id.tv_error_color
            else -> return
        }
        campo.setBackgroundResource(if (mensaje == null) R.drawable.bg_campo else R.drawable.bg_campo_error)
        val tv: TextView = findViewById(error)
        tv.text = mensaje ?: ""
        tv.visibility = if (mensaje == null) View.GONE else View.VISIBLE
    }

    override fun mostrarCargando(cargando: Boolean) {
        findViewById<View>(R.id.pb_cargando).visibility = if (cargando) View.VISIBLE else View.GONE
        btnEnviar.isEnabled = !cargando
        findViewById<View>(R.id.btn_actualizar).isEnabled = !cargando
    }

    override fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    override fun solicitudEnviada(datos: dataDocumentos, mensaje: String) {
        mostrarDocumentos(datos, mensaje)
    }

    override fun sesionExpirada() = clsNavegacion.irALogin(this)

    private fun irAlInicio() {
        val intent = Intent(this, ActivityInicioConductor::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        dialogo?.dismiss()
        if (::presenter.isInitialized) presenter.destruir()
        super.onDestroy()
    }
}
