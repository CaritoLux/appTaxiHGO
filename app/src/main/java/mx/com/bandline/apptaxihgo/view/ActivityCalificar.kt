package mx.com.bandline.apptaxihgo.view

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.dataViaje
import mx.com.bandline.apptaxihgo.presenter.CalificarPresenter

/**
 * C21 · El conductor califica al pasajero al terminar el viaje.
 * P22 / P23 · El pasajero califica al conductor (también desde el detalle del viaje).
 * Enviar u Omitir regresan al inicio de cada quien.
 */
class ActivityCalificar : AppCompatActivity(), CalificarPresenter.Vista {

    private lateinit var presenter: CalificarPresenter
    private lateinit var etComentario: EditText
    private lateinit var tvContador: TextView
    private lateinit var tvErrorEstrellas: TextView
    private lateinit var btnEnviar: MaterialButton
    private val estrellas = mutableListOf<ImageView>()

    private var token = ""
    private var rol = ""
    private var idViaje = 0
    private var elegidas = 0
    private var alTerminar = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_calificar)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom)
            WindowInsetsCompat.CONSUMED
        }

        token = clsNavegacion.token(this)
        rol = clsNavegacion.rol(this)
        idViaje = intent.getIntExtra(clsNavegacion.EXTRA_ID_VIAJE, 0)
        alTerminar = intent.getBooleanExtra(clsNavegacion.EXTRA_AL_TERMINAR, false)
        if (token.isEmpty()) {
            clsNavegacion.irALogin(this)
            return
        }
        if (idViaje <= 0) {
            finish()
            return
        }

        presenter = CalificarPresenter(this, token)
        etComentario = findViewById(R.id.et_comentario)
        tvContador = findViewById(R.id.tv_contador)
        tvErrorEstrellas = findViewById(R.id.tv_error_estrellas)
        btnEnviar = findViewById(R.id.btn_enviar)

        crearEstrellas()
        etComentario.doAfterTextChanged {
            tvContador.text = getString(R.string.contador_200, it?.length ?: 0)
            etComentario.setBackgroundResource(R.drawable.bg_campo)
        }
        tvContador.text = getString(R.string.contador_200, 0)

        btnEnviar.setOnClickListener { presenter.enviar(idViaje, elegidas, etComentario.text.toString()) }
        findViewById<MaterialButton>(R.id.btn_omitir).setOnClickListener { salir(null) }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = salir(null)
        })

        presenter.cargar(idViaje)
    }

    private fun crearEstrellas() {
        val grupo: LinearLayout = findViewById(R.id.grupo_estrellas)
        val tam = (48 * resources.displayMetrics.density).toInt()
        val margen = (4 * resources.displayMetrics.density).toInt()
        for (n in 1..5) {
            val estrella = ImageView(this)
            val params = LinearLayout.LayoutParams(tam, tam)
            params.marginStart = margen
            params.marginEnd = margen
            estrella.layoutParams = params
            estrella.setImageResource(R.drawable.ic_estrella)
            estrella.contentDescription = getString(R.string.estrella_n, n)
            estrella.isClickable = true
            estrella.isFocusable = true
            estrella.setOnClickListener { elegir(n) }
            grupo.addView(estrella)
            estrellas.add(estrella)
        }
        pintarEstrellas()
    }

    private fun elegir(n: Int) {
        elegidas = n
        tvErrorEstrellas.visibility = View.GONE
        pintarEstrellas()
    }

    private fun pintarEstrellas() {
        val llena = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.marca))
        val vacia = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.relleno_2))
        estrellas.forEachIndexed { i, e -> e.imageTintList = if (i < elegidas) llena else vacia }
    }

    override fun mostrarViaje(viaje: dataViaje) {
        val conductor = rol == "CONDUCTOR"
        val aviso: TextView = findViewById(R.id.tv_aviso)
        val tarifa = clsFormatoViaje.moneda(viaje.tarifa)
        aviso.text = if (conductor) "Viaje finalizado. Cobra $tarifa en efectivo." else "Llegaste a tu destino. Paga $tarifa en efectivo."
        findViewById<View>(R.id.grupo_aviso).visibility = if (viaje.tarifa > 0) View.VISIBLE else View.GONE

        val nombre: String
        val detalle: String
        if (conductor) {
            val p = viaje.pasajero
            nombre = p?.nombre ?: ""
            detalle = "Pasajero · " + clsFormatoConductor.calificacionSinIcono(p?.calificacion)
        } else {
            val c = viaje.conductor
            nombre = c?.nombre ?: ""
            detalle = listOfNotNull(c?.numeroEconomico?.let { "Taxi $it" }, c?.vehiculo).joinToString(" · ")
        }
        findViewById<TextView>(R.id.tv_nombre).text = nombre
        findViewById<TextView>(R.id.tv_detalle).text = detalle
        findViewById<TextView>(R.id.tv_iniciales).text = clsFormatoViaje.iniciales(nombre)
    }

    override fun mostrarErrorEstrellas(mostrar: Boolean) {
        tvErrorEstrellas.visibility = if (mostrar) View.VISIBLE else View.GONE
    }

    override fun mostrarErrorComentario(mensaje: String?) {
        etComentario.setBackgroundResource(if (mensaje == null) R.drawable.bg_campo else R.drawable.bg_campo_error)
        if (mensaje != null) etComentario.error = mensaje
    }

    override fun mostrarCargando(cargando: Boolean) {
        btnEnviar.isEnabled = !cargando
        btnEnviar.setText(if (cargando) R.string.enviando else R.string.enviar)
    }

    override fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    override fun calificacionEnviada(mensaje: String) = salir(mensaje)

    override fun sesionExpirada() = clsNavegacion.irALogin(this)

    /** Regresa al inicio del conductor o del pasajero (P24 muestra "Gracias por calificar."). */
    private fun salir(mensaje: String?) {
        if (mensaje != null) Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
        if (!alTerminar) {
            // Desde el detalle del viaje: solo regresa
            if (mensaje != null) setResult(RESULT_OK)
            finish()
        } else if (rol == "CONDUCTOR") {
            val intent = Intent(this, ActivityInicioConductor::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startActivity(intent)
            finish()
        } else {
            clsNavegacion.irAlInicio(this)
        }
    }

    override fun onDestroy() {
        if (::presenter.isInitialized) presenter.destruir()
        super.onDestroy()
    }
}
