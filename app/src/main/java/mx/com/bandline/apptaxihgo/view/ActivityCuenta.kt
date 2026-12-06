package mx.com.bandline.apptaxihgo.view

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.dataCuenta
import mx.com.bandline.apptaxihgo.presenter.CuentaPresenter

class ActivityCuenta : AppCompatActivity() {

    private lateinit var presenter: CuentaPresenter
    private lateinit var tvIniciales: TextView
    private lateinit var tvNombreCompleto: TextView
    private lateinit var tvRol: TextView
    private lateinit var tvCalificacion: TextView
    private lateinit var tvCorreo: TextView
    private lateinit var tvTelefono: TextView
    private lateinit var tvDireccion: TextView
    private lateinit var btnDocumentos: MaterialButton
    private lateinit var btnCambiarContrasena: MaterialButton
    private lateinit var btnCerrarSesion: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cuenta)

        presenter = CuentaPresenter(this)

        tvIniciales = findViewById(R.id.tv_iniciales)
        tvNombreCompleto = findViewById(R.id.tv_nombre_completo)
        tvRol = findViewById(R.id.tv_rol)
        tvCalificacion = findViewById(R.id.tv_calificacion)
        tvCorreo = findViewById(R.id.tv_correo)
        tvTelefono = findViewById(R.id.tv_telefono)
        tvDireccion = findViewById(R.id.tv_direccion)
        btnDocumentos = findViewById(R.id.btn_mis_documentos)
        btnCambiarContrasena = findViewById(R.id.btn_cambiar_contrasena)
        btnCerrarSesion = findViewById(R.id.btn_cerrar_sesion)

        val prefs = getSharedPreferences("sesion_taxihgo", Context.MODE_PRIVATE)
        val token = prefs.getString("token", "") ?: ""
        presenter.cargarPerfil(token)

        btnCambiarContrasena.setOnClickListener {
            startActivity(Intent(this, ActivityRecuperar::class.java))
        }

        btnDocumentos.setOnClickListener { clsNavegacion.abrirMisDocumentos(this) }

        findViewById<MaterialButton>(R.id.btn_avisos).setOnClickListener {
            startActivity(Intent(this, ActivityAvisos::class.java))
        }

        // Revoca el token en el servidor (y desconecta al conductor) antes de salir
        btnCerrarSesion.setOnClickListener { clsSesion.cerrar(this) }
    }

    // "Avisos (2)" mientras haya avisos sin leer
    override fun onResume() {
        super.onResume()
        val token = clsNavegacion.token(this)
        if (token.isEmpty()) return
        val boton = findViewById<MaterialButton>(R.id.btn_avisos)
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val n = GestionModel(token).avisos().datos?.noLeidos ?: 0
                boton.text = if (n > 0) getString(R.string.avisos_con_numero, n) else getString(R.string.avisos)
                boton.setTextColor(ContextCompat.getColor(this@ActivityCuenta, if (n > 0) R.color.peligro else R.color.tinta))
            } catch (e: Exception) {
                // sin red: se queda "Avisos"
            }
        }
    }

    fun mostrarPerfil(perfil: dataCuenta) {
        val nombreCompleto = listOfNotNull(
            perfil.nombre.trim(),
            perfil.apellidoPaterno.trim(),
            perfil.apellidoMaterno?.trim()
        ).filter { it.isNotEmpty() }.joinToString(" ")

        tvNombreCompleto.text = nombreCompleto
        tvCorreo.text = perfil.correo
        tvTelefono.text = perfil.telefono

        val cpTexto = if (perfil.codigoPostal.isNotBlank()) ", C.P. ${perfil.codigoPostal}" else ""
        tvDireccion.text = "${perfil.calle}, Col. ${perfil.colonia}$cpTexto"

        val letra1 = perfil.nombre.trim().firstOrNull()?.uppercaseChar() ?: 'U'
        val letra2 = perfil.apellidoPaterno.trim().firstOrNull()?.uppercaseChar() ?: 'S'
        tvIniciales.text = "$letra1$letra2"

        if (perfil.rol == "CONDUCTOR") {
            // C27 · "Conductor · taxi 461"
            tvRol.text = if (perfil.numeroEconomico.isNullOrBlank()) "Conductor" else getString(R.string.conductor_taxi, perfil.numeroEconomico)
            tvCalificacion.text = clsFormatoConductor.calificacion(perfil.calificacion)
            tvCalificacion.visibility = View.VISIBLE
            btnDocumentos.visibility = View.VISIBLE
        } else {
            tvRol.text = "Pasajero"
            tvCalificacion.visibility = View.GONE
            btnDocumentos.visibility = View.GONE
        }
    }

    fun sesionCerrada() {
        val intent = Intent(this, ActivityLogin::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }
}