package mx.com.bandline.apptaxihgo.view

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.dataTipoIncidente
import mx.com.bandline.apptaxihgo.model.dataViaje
import mx.com.bandline.apptaxihgo.presenter.ReportarPresenter

/** P28 · Reportar incidente, P29 · errores de captura, P30 · reporte enviado (con folio). */
class ActivityReportarIncidente : AppCompatActivity(), ReportarPresenter.Vista {

    private lateinit var presenter: ReportarPresenter
    private lateinit var tvTipo: TextView
    private lateinit var tvErrorTipo: TextView
    private lateinit var etDescripcion: EditText
    private lateinit var tvErrorDescripcion: TextView
    private lateinit var tvContador: TextView
    private lateinit var btnEnviar: MaterialButton

    private var token = ""
    private var idViaje = 0
    private var idTipo = 0
    private var objetoEncontrado = false   // el conductor encontró algo en su taxi
    private var dialogo: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_reportar_incidente)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom)
            WindowInsetsCompat.CONSUMED
        }

        token = clsNavegacion.token(this)
        idViaje = intent.getIntExtra(clsNavegacion.EXTRA_ID_VIAJE, 0)
        if (token.isEmpty()) {
            clsNavegacion.irALogin(this)
            return
        }
        if (idViaje <= 0) {
            finish()
            return
        }

        presenter = ReportarPresenter(this, token)
        tvTipo = findViewById(R.id.tv_tipo)
        tvErrorTipo = findViewById(R.id.tv_error_tipo)
        etDescripcion = findViewById(R.id.et_descripcion)
        tvErrorDescripcion = findViewById(R.id.tv_error_descripcion)
        tvContador = findViewById(R.id.tv_contador)
        btnEnviar = findViewById(R.id.btn_enviar)

        tvContador.text = getString(R.string.contador_500, 0)
        objetoEncontrado = intent.getBooleanExtra(clsNavegacion.EXTRA_OBJETO_ENCONTRADO, false)
        if (objetoEncontrado) {
            findViewById<TextView>(R.id.tv_titulo_reporte).setText(R.string.encontre_objeto)
            etDescripcion.setHint(R.string.objeto_encontrado_hint)
        }
        etDescripcion.doAfterTextChanged {
            tvContador.text = getString(R.string.contador_500, it?.length ?: 0)
            if (tvErrorDescripcion.visibility == View.VISIBLE) marcar(etDescripcion, tvErrorDescripcion, null)
        }
        tvTipo.setOnClickListener { elegirTipo() }
        btnEnviar.setOnClickListener { presenter.enviar(idViaje, idTipo, etDescripcion.text.toString()) }
        findViewById<MaterialButton>(R.id.btn_regresar).setOnClickListener { finish() }

        presenter.cargar(idViaje)
    }

    override fun mostrarViaje(viaje: dataViaje) {
        val fecha = clsFormatoViaje.fechaLista(viaje.fechaSolicitud.ifBlank { null })
        findViewById<TextView>(R.id.tv_viaje).text = getString(R.string.viaje_folio_fecha, viaje.folio, fecha)
    }

    override fun mostrarTipos(tipos: List<dataTipoIncidente>) {
        if (tipos.none { it.idTipoIncidente == idTipo }) {
            idTipo = 0
            tvTipo.text = ""
        }
        // "Encontré un objeto": ya va elegido "Objeto olvidado"
        val objeto = tipos.firstOrNull { it.nombre.equals("Objeto olvidado", ignoreCase = true) }
        if (objetoEncontrado && idTipo == 0 && objeto != null) {
            idTipo = objeto.idTipoIncidente
            tvTipo.text = objeto.nombre
        }
    }

    private fun elegirTipo() {
        val tipos = presenter.tipos
        if (tipos.isEmpty()) {
            presenter.cargar(idViaje)
            return
        }
        val nombres = tipos.map { it.nombre }.toTypedArray()
        val actual = tipos.indexOfFirst { it.idTipoIncidente == idTipo }
        dialogo = AlertDialog.Builder(this)
            .setTitle(getString(R.string.tipo_incidente))
            .setSingleChoiceItems(nombres, actual) { d, i ->
                idTipo = tipos[i].idTipoIncidente
                tvTipo.text = tipos[i].nombre
                marcar(tvTipo, tvErrorTipo, null)
                d.dismiss()
            }
            .show()
    }

    override fun mostrarErrores(tipo: String?, descripcion: String?) {
        marcar(tvTipo, tvErrorTipo, tipo)
        marcar(etDescripcion, tvErrorDescripcion, descripcion)
    }

    private fun marcar(campo: View, error: TextView, mensaje: String?) {
        campo.setBackgroundResource(if (mensaje == null) R.drawable.bg_campo else R.drawable.bg_campo_error)
        error.text = mensaje ?: ""
        error.visibility = if (mensaje == null) {
            if (error.id == R.id.tv_error_descripcion) View.INVISIBLE else View.GONE
        } else {
            View.VISIBLE
        }
    }

    override fun mostrarCargando(cargando: Boolean) {
        btnEnviar.isEnabled = !cargando
        btnEnviar.setText(if (cargando) R.string.enviando else R.string.enviar_reporte)
    }

    override fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    // P30 · Reporte enviado: muestra el folio y regresa al detalle del viaje
    override fun reporteEnviado(mensaje: String) {
        if (isFinishing || isDestroyed) return
        dialogo?.dismiss()
        dialogo = AlertDialog.Builder(this)
            .setTitle(getString(R.string.reporte_enviado))
            .setMessage(mensaje)
            .setCancelable(false)
            .setPositiveButton(getString(R.string.entendido)) { _, _ -> finish() }
            .show()
    }

    override fun sesionExpirada() = clsNavegacion.irALogin(this)

    override fun onDestroy() {
        dialogo?.dismiss()
        if (::presenter.isInitialized) presenter.destruir()
        super.onDestroy()
    }
}
