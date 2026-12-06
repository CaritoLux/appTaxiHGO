package mx.com.bandline.apptaxihgo.view

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.dataIncidente
import mx.com.bandline.apptaxihgo.model.dataViaje
import mx.com.bandline.apptaxihgo.presenter.DetalleViajePresenter


class ActivityDetalleViaje : AppCompatActivity() {

    private lateinit var presenter: DetalleViajePresenter
    private lateinit var pbCargando: ProgressBar
    private lateinit var tvFolio: TextView
    private lateinit var tvEstado: TextView
    private lateinit var tvFecha: TextView
    private lateinit var tvOrigen: TextView
    private lateinit var tvDestino: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvTarifa: TextView
    private lateinit var tvEtiquetaPersona: TextView
    private lateinit var tvPersona: TextView
    private lateinit var tvMiCalificacion: TextView
    private lateinit var tvMiComentario: TextView
    private lateinit var tvMotivo: TextView
    private lateinit var btnCalificar: MaterialButton
    private lateinit var btnReportar: MaterialButton
    private lateinit var btnRegresar: MaterialButton
    private lateinit var btnEncontreObjeto: MaterialButton
    private lateinit var llReportes: LinearLayout
    private lateinit var tvTituloReportes: TextView
    private var dialogo: AlertDialog? = null

    private var token = ""
    private var idViaje = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detalle_viaje)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        pbCargando = findViewById(R.id.pb_cargando)
        tvFolio = findViewById(R.id.tv_folio)
        tvEstado = findViewById(R.id.tv_estado)
        tvFecha = findViewById(R.id.tv_fecha)
        tvOrigen = findViewById(R.id.tv_origen)
        tvDestino = findViewById(R.id.tv_destino)
        tvDistancia = findViewById(R.id.tv_distancia)
        tvTarifa = findViewById(R.id.tv_tarifa)
        tvEtiquetaPersona = findViewById(R.id.tv_etiqueta_persona)
        tvPersona = findViewById(R.id.tv_persona)
        tvMiCalificacion = findViewById(R.id.tv_mi_calificacion)
        tvMiComentario = findViewById(R.id.tv_mi_comentario)
        tvMotivo = findViewById(R.id.tv_motivo)
        btnCalificar = findViewById(R.id.btn_calificar)
        btnReportar = findViewById(R.id.btn_reportar)
        btnRegresar = findViewById(R.id.btn_regresar)
        btnEncontreObjeto = findViewById(R.id.btn_encontre_objeto)
        llReportes = findViewById(R.id.ll_reportes)
        tvTituloReportes = findViewById(R.id.tv_titulo_reportes)

        btnRegresar.setOnClickListener { finish() }
        btnCalificar.setOnClickListener { clsNavegacion.irACalificar(this, idViaje) } // Módulo 3
        btnReportar.setOnClickListener { clsNavegacion.irAReportar(this, idViaje) }   // Módulo 2
        btnEncontreObjeto.setOnClickListener { clsNavegacion.irAReportar(this, idViaje, objetoEncontrado = true) }

        token = clsNavegacion.token(this)
        idViaje = intent.getIntExtra(clsNavegacion.EXTRA_ID_VIAJE, 0)
        if (token.isEmpty()) {
            clsNavegacion.irALogin(this)
            return
        }
        presenter = DetalleViajePresenter(this)
    }

    override fun onStart() {
        super.onStart()
        if (token.isNotEmpty()) {
            presenter.cargar(token, idViaje)
        }
    }

    fun mostrarDetalle(v: dataViaje) {
        tvFolio.text = v.folio
        clsFormatoViaje.pintarEstado(tvEstado, v.estado, v.estadoTexto)

        val inicio = clsFormatoViaje.fechaLarga(v.fechaInicio ?: v.fechaSolicitud)
        val fin = clsFormatoViaje.hora(v.fechaFin)
        tvFecha.text = if (fin.isEmpty()) inicio else "$inicio a $fin"

        tvOrigen.text = v.origen.direccion
        tvDestino.text = v.destino.direccion
        tvDistancia.text = "" + v.distanciaKm + " km"
        tvTarifa.text = if (v.estado == "FINALIZADO") clsFormatoViaje.moneda(v.tarifa) else "—"

        if (clsNavegacion.rol(this) == "CONDUCTOR") {
            tvEtiquetaPersona.text = "Pasajero"
            tvPersona.text = v.pasajero?.nombre ?: "—"
        } else {
            tvEtiquetaPersona.text = "Conductor"
            val c = v.conductor
            tvPersona.text = if (c == null) "—" else c.nombre + " · taxi " + (c.numeroEconomico ?: "")
        }

        tvMiCalificacion.text = if (v.miCalificacion == null) "Sin calificar" else clsFormatoViaje.estrellas(v.miCalificacion)
        if (v.miComentario.isNullOrBlank()) {
            tvMiComentario.visibility = View.GONE
        } else {
            tvMiComentario.text = "“" + v.miComentario.trim() + "”"
            tvMiComentario.visibility = View.VISIBLE
        }

        if (v.motivoCancelacion.isNullOrEmpty()) {
            tvMotivo.visibility = View.GONE
        } else {
            tvMotivo.visibility = View.VISIBLE
            tvMotivo.text = "Motivo de cancelación: " + v.motivoCancelacion
        }

        btnCalificar.visibility = if (v.puedeCalificar) View.VISIBLE else View.GONE
        btnReportar.visibility = if (v.puedeReportar) View.VISIBLE else View.GONE
        val esConductor = clsNavegacion.rol(this) == "CONDUCTOR"
        btnEncontreObjeto.visibility = if (esConductor && v.puedeReportar) View.VISIBLE else View.GONE
    }

    // Tarjetas con el seguimiento de cada reporte del viaje
    fun mostrarReportes(reportes: List<dataIncidente>) {
        if (isFinishing || isDestroyed) return
        llReportes.removeAllViews()
        tvTituloReportes.visibility = if (reportes.isEmpty()) View.GONE else View.VISIBLE
        for (r in reportes) {
            val tarjeta = layoutInflater.inflate(R.layout.item_incidente, llReportes, false)
            tarjeta.findViewById<TextView>(R.id.tv_tipo).text = r.tipo
            val chip = tarjeta.findViewById<TextView>(R.id.tv_estado)
            chip.text = r.estadoTexto
            val (fondo, color) = when {
                r.estado == "CERRADO" -> R.drawable.bg_chip_exito to R.color.exito
                r.estado == "POR_CONFIRMAR" || r.objetoEstado == "ENCONTRADO" -> R.drawable.bg_chip_marca to R.color.tinta
                else -> R.drawable.bg_pildora_blanca to R.color.tinta_2
            }
            chip.setBackgroundResource(fondo)
            chip.setTextColor(ContextCompat.getColor(this, color))
            val quien = when {
                r.reportadoPorMi -> ""
                r.reportadoPor == "PASAJERO" -> " · lo reportó el pasajero"
                r.reportadoPor == "CONDUCTOR" -> " · lo reportó el conductor"
                else -> " · lo registró la base"
            }
            tarjeta.findViewById<TextView>(R.id.tv_folio).text =
                "Folio " + r.folio + " · " + clsFormatoViaje.fechaLista(r.fechaReporte) + quien
            tarjeta.findViewById<TextView>(R.id.tv_seguimiento).text = r.seguimiento

            val mensajeBase = r.mensajeBase
            if (!mensajeBase.isNullOrBlank()) {
                tarjeta.findViewById<View>(R.id.grupo_mensaje_base).visibility = View.VISIBLE
                tarjeta.findViewById<TextView>(R.id.tv_mensaje_base).text = mensajeBase
            }
            val resolucion = r.resolucion
            if (!resolucion.isNullOrBlank()) {
                val tv = tarjeta.findViewById<TextView>(R.id.tv_resolucion)
                tv.text = "Resolución: " + resolucion
                tv.visibility = View.VISIBLE
            }
            val legal = r.avisoLegal
            if (!legal.isNullOrBlank()) {
                val tv = tarjeta.findViewById<TextView>(R.id.tv_aviso_legal)
                tv.text = legal
                tv.visibility = View.VISIBLE
            }
            if (r.puedeConfirmar) {
                val boton = tarjeta.findViewById<MaterialButton>(R.id.btn_confirmar)
                boton.text = r.textoConfirmar ?: "Confirmar"
                boton.visibility = View.VISIBLE
                boton.setOnClickListener { preguntarConfirmar(r) }
            }
            llReportes.addView(tarjeta)
        }
    }

    private fun preguntarConfirmar(r: dataIncidente) {
        dialogo?.dismiss()
        dialogo = AlertDialog.Builder(this)
            .setTitle(if (r.esObjeto) R.string.confirmar_objeto_titulo else R.string.confirmar_solucion_titulo)
            .setMessage(if (r.esObjeto) R.string.confirmar_objeto_mensaje else R.string.confirmar_solucion_mensaje)
            .setNegativeButton("Todavía no", null)
            .setPositiveButton(r.textoConfirmar ?: "Confirmar") { _, _ -> presenter.confirmar(token, idViaje, r.idIncidente) }
            .show()
    }

    override fun onDestroy() {
        dialogo?.dismiss()
        super.onDestroy()
    }

    fun mostrarCargando(cargando: Boolean) {
        pbCargando.visibility = if (cargando) View.VISIBLE else View.GONE
    }

    fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    fun sesionExpirada() {
        clsNavegacion.irALogin(this)
    }
}
