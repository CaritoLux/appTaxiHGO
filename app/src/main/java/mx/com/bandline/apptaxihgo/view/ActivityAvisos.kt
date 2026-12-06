package mx.com.bandline.apptaxihgo.view

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.dataAviso

/** Cuenta > Avisos: lo que la base le avisa al usuario. Al tocar uno se abre el detalle del viaje. */
class ActivityAvisos : AppCompatActivity() {

    private lateinit var lista: LinearLayout
    private lateinit var pbCargando: ProgressBar
    private lateinit var tvVacio: TextView
    private var token = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_avisos)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(v.paddingLeft, barras.top, v.paddingRight, barras.bottom)
            insets
        }
        token = clsNavegacion.token(this)
        if (token.isEmpty()) {
            clsNavegacion.irALogin(this)
            return
        }
        lista = findViewById(R.id.ll_avisos)
        pbCargando = findViewById(R.id.pb_cargando)
        tvVacio = findViewById(R.id.tv_vacio)
        findViewById<MaterialButton>(R.id.btn_regresar).setOnClickListener { finish() }
    }

    override fun onStart() {
        super.onStart()
        if (token.isNotEmpty()) cargar()
    }

    private fun cargar() {
        val modelo = GestionModel(token)
        CoroutineScope(Dispatchers.Main).launch {
            pbCargando.visibility = View.VISIBLE
            try {
                val respuesta = modelo.avisos()
                pbCargando.visibility = View.GONE
                if (modelo.ultimoCodigo == 401) {
                    clsNavegacion.irALogin(this@ActivityAvisos)
                    return@launch
                }
                val avisos = respuesta.datos?.avisos.orEmpty()
                if (!respuesta.exito) {
                    Toast.makeText(this@ActivityAvisos, respuesta.mensaje, Toast.LENGTH_LONG).show()
                    return@launch
                }
                pintar(avisos)
                // Ya los vio: se quitan el punto rojo y la marca de nuevos la próxima vez
                if (avisos.any { !it.leido }) modelo.marcarTodosLeidos()
            } catch (e: Exception) {
                pbCargando.visibility = View.GONE
                Toast.makeText(this@ActivityAvisos, "Sin conexión. Intenta de nuevo.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun pintar(avisos: List<dataAviso>) {
        lista.removeAllViews()
        tvVacio.visibility = if (avisos.isEmpty()) View.VISIBLE else View.GONE
        for (a in avisos) {
            val fila = layoutInflater.inflate(R.layout.item_aviso, lista, false)
            fila.findViewById<TextView>(R.id.tv_titulo).text = a.titulo
            fila.findViewById<TextView>(R.id.tv_mensaje).text = a.mensaje
            fila.findViewById<TextView>(R.id.tv_fecha).text = clsFormatoViaje.fechaLista(a.fecha)
            fila.findViewById<View>(R.id.punto_nuevo).visibility = if (a.leido) View.GONE else View.VISIBLE
            val idViaje = a.idViaje
            if (idViaje != null && idViaje > 0) {
                fila.setOnClickListener {
                    val detalle = Intent(this, ActivityDetalleViaje::class.java)
                    detalle.putExtra(clsNavegacion.EXTRA_ID_VIAJE, idViaje)
                    startActivity(detalle)
                }
            }
            lista.addView(fila)
        }
    }
}
