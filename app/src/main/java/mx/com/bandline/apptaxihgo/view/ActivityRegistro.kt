package mx.com.bandline.apptaxihgo.view

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.textfield.TextInputLayout
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.dataRegistro
import mx.com.bandline.apptaxihgo.presenter.RegistroPresenter

class ActivityRegistro : AppCompatActivity() {

    private lateinit var presenter: RegistroPresenter
    private lateinit var cardPasajero: MaterialCardView
    private lateinit var cardConductor: MaterialCardView
    private lateinit var tilNombre: TextInputLayout
    private lateinit var tilPaterno: TextInputLayout
    private lateinit var tilMaterno: TextInputLayout
    private lateinit var tilTelefono: TextInputLayout
    private lateinit var tilCodigoPostal: TextInputLayout
    private lateinit var tilColonia: TextInputLayout
    private lateinit var tilCalle: TextInputLayout
    private lateinit var tilCorreo: TextInputLayout
    private lateinit var tilContrasena: TextInputLayout
    private lateinit var tilConfirmar: TextInputLayout
    private lateinit var cbAviso: MaterialCheckBox
    private lateinit var btnRegistrarme: MaterialButton
    private lateinit var btnRegresar: MaterialButton

    private var tipoCuenta: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro)

        presenter = RegistroPresenter(this)

        cardPasajero = findViewById(R.id.card_pasajero)
        cardConductor = findViewById(R.id.card_conductor)
        tilNombre = findViewById(R.id.til_nombre)
        tilPaterno = findViewById(R.id.til_apellido_paterno)
        tilMaterno = findViewById(R.id.til_apellido_materno)
        tilTelefono = findViewById(R.id.til_telefono)
        tilCodigoPostal = findViewById(R.id.til_codigo_postal)
        tilColonia = findViewById(R.id.til_colonia)
        tilCalle = findViewById(R.id.til_calle)
        tilCorreo = findViewById(R.id.til_correo)
        tilContrasena = findViewById(R.id.til_contrasena)
        tilConfirmar = findViewById(R.id.til_confirmar_contrasena)
        cbAviso = findViewById(R.id.cb_aviso_privacidad)
        btnRegistrarme = findViewById(R.id.btn_registrarme)
        btnRegresar = findViewById(R.id.btn_regresar)

        actualizarEstiloRoles()

        cardPasajero.setOnClickListener {
            tipoCuenta = "PASAJERO"
            actualizarEstiloRoles()
        }

        cardConductor.setOnClickListener {
            tipoCuenta = "CONDUCTOR"
            actualizarEstiloRoles()
        }

        btnRegresar.setOnClickListener {
            finish()
        }

        // El aviso de privacidad vive en la web (politicas.php): se abre en el navegador
        findViewById<MaterialButton>(R.id.btn_leer_aviso).setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.url_aviso_privacidad))))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, "No hay un navegador para abrir el aviso de privacidad.", Toast.LENGTH_LONG).show()
            }
        }

        btnRegistrarme.setOnClickListener {
            val peticion = dataRegistro(
                tipoCuenta = tipoCuenta,
                nombre = tilNombre.editText?.text.toString().trim(),
                apellidoPaterno = tilPaterno.editText?.text.toString().trim(),
                apellidoMaterno = tilMaterno.editText?.text.toString().trim(),
                telefono = tilTelefono.editText?.text.toString().trim(),
                codigoPostal = tilCodigoPostal.editText?.text.toString().trim(),
                colonia = tilColonia.editText?.text.toString().trim(),
                calle = tilCalle.editText?.text.toString().trim(),
                correo = tilCorreo.editText?.text.toString().trim(),
                contrasena = tilContrasena.editText?.text.toString(),
                confirmarContrasena = tilConfirmar.editText?.text.toString(),
                aceptaAviso = cbAviso.isChecked
            )
            presenter.registrarUsuario(peticion)
        }
    }

    private fun actualizarEstiloRoles() {
        val colorActivo = Color.parseColor("#111111")
        val colorInactivo = Color.parseColor("#CCCCCC")
        val fondoBlanco = ColorStateList.valueOf(Color.WHITE)
        val stroke2dp = (2 * resources.displayMetrics.density).toInt()
        val stroke1dp = (1 * resources.displayMetrics.density).toInt()

        cardPasajero.isChecked = false
        cardConductor.isChecked = false
        cardPasajero.setCardBackgroundColor(fondoBlanco)
        cardConductor.setCardBackgroundColor(fondoBlanco)
        cardPasajero.checkedIcon = null
        cardConductor.checkedIcon = null

        if (tipoCuenta == "PASAJERO") {
            cardPasajero.strokeColor = colorActivo
            cardPasajero.strokeWidth = stroke2dp
            cardConductor.strokeColor = colorInactivo
            cardConductor.strokeWidth = stroke1dp
        } else if (tipoCuenta == "CONDUCTOR") {
            cardConductor.strokeColor = colorActivo
            cardConductor.strokeWidth = stroke2dp
            cardPasajero.strokeColor = colorInactivo
            cardPasajero.strokeWidth = stroke1dp
        } else {
            cardPasajero.strokeColor = colorActivo
            cardPasajero.strokeWidth = stroke1dp
            cardConductor.strokeColor = colorInactivo
            cardConductor.strokeWidth = stroke1dp
        }
    }

    fun mostrarCargando(cargando: Boolean) {
        btnRegistrarme.isEnabled = !cargando
        btnRegistrarme.text = if (cargando) "Registrando..." else "Registrarme"
    }

    fun registroExitoso(mensaje: String, correo: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
        val intent = Intent(this, ActivityLogin::class.java)
        intent.putExtra("CORREO", correo)
        startActivity(intent)
        finish()
    }

    fun limpiarErrores() {
        tilNombre.error = null
        tilPaterno.error = null
        tilTelefono.error = null
        tilCodigoPostal.error = null
        tilColonia.error = null
        tilCalle.error = null
        tilCorreo.error = null
        tilContrasena.error = null
        tilConfirmar.error = null
    }

    fun mostrarErrorNombre(msj: String) { tilNombre.error = msj }
    fun mostrarErrorPaterno(msj: String) { tilPaterno.error = msj }
    fun mostrarErrorTelefono(msj: String) { tilTelefono.error = msj }
    fun mostrarErrorCodigoPostal(msj: String) { tilCodigoPostal.error = msj }
    fun mostrarErrorColonia(msj: String) { tilColonia.error = msj }
    fun mostrarErrorCalle(msj: String) { tilCalle.error = msj }
    fun mostrarErrorCorreo(msj: String) { tilCorreo.error = msj }
    fun mostrarErrorContrasena(msj: String) { tilContrasena.error = msj }
    fun mostrarErrorConfirmar(msj: String) { tilConfirmar.error = msj }

    fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }
}