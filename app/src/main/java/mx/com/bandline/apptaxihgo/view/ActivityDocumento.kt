package mx.com.bandline.apptaxihgo.view

import android.app.DatePickerDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.dataDocumento
import mx.com.bandline.apptaxihgo.presenter.DocumentoPresenter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** C04 · Documento: número/folio, vigencia y foto (cámara o galería) · C05 · errores de captura. */
class ActivityDocumento : AppCompatActivity(), DocumentoPresenter.Vista {

    companion object {
        const val EXTRA_DOCUMENTO = "DOCUMENTO"
        private const val ESTADO_VIGENCIA = "vigencia"
        private const val ESTADO_FOTO = "foto"
    }

    private lateinit var presenter: DocumentoPresenter
    private lateinit var doc: dataDocumento
    private lateinit var etFolio: EditText
    private lateinit var tvVigencia: TextView
    private lateinit var ivFoto: ImageView
    private lateinit var btnGuardar: MaterialButton

    private var vigencia = ""          // AAAA-MM-DD
    private var foto: ByteArray? = null
    private var fotoCamara: Uri? = null
    private var archivoCamara: File? = null

    private val tomarFoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = fotoCamara
        if (ok && uri != null) usarFoto(uri)
    }

    private val elegirFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) usarFoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContentView(R.layout.activity_documento)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom)
            WindowInsetsCompat.CONSUMED
        }

        val token = clsNavegacion.token(this)
        val json = intent.getStringExtra(EXTRA_DOCUMENTO)
        if (token.isEmpty()) {
            clsNavegacion.irALogin(this)
            return
        }
        if (json == null) {
            finish()
            return
        }
        doc = Gson().fromJson(json, dataDocumento::class.java)
        presenter = DocumentoPresenter(this, GestionModel(token))

        etFolio = findViewById(R.id.et_folio)
        tvVigencia = findViewById(R.id.et_vigencia)
        ivFoto = findViewById(R.id.iv_foto)
        btnGuardar = findViewById(R.id.btn_guardar)

        findViewById<TextView>(R.id.tv_titulo).text = doc.nombre
        findViewById<TextView>(R.id.tv_titulo_foto).text =
            if (doc.soloImagen) doc.nombre else getString(R.string.foto_de, "tu " + nombreEnFrase(doc.nombre))
        findViewById<TextView>(R.id.tv_etiqueta_folio).setText(if (doc.clave == "TARJETON") R.string.folio_tarjeton else R.string.numero_licencia)
        findViewById<View>(R.id.grupo_folio).visibility = if (doc.pideFolio) View.VISIBLE else View.GONE
        findViewById<View>(R.id.grupo_vigencia).visibility = if (doc.pideVigencia) View.VISIBLE else View.GONE

        val observacion: TextView = findViewById(R.id.tv_observacion)
        if (doc.estado == "RECHAZADO" && !doc.observacion.isNullOrBlank()) {
            observacion.text = doc.observacion
            observacion.visibility = View.VISIBLE
        }

        // Lo que ya tenía guardado (para renovar solo cambia la vigencia y la foto)
        etFolio.setText(doc.folio ?: "")
        vigencia = savedInstanceState?.getString(ESTADO_VIGENCIA) ?: (doc.vigencia ?: "").takeIf { !doc.vencido }.orEmpty()
        mostrarVigencia()
        savedInstanceState?.getByteArray(ESTADO_FOTO)?.let { mostrarFoto(it) }

        etFolio.doAfterTextChanged { marcar("folio", null) }
        tvVigencia.setOnClickListener { elegirFecha() }
        findViewById<MaterialButton>(R.id.btn_camara).setOnClickListener { abrirCamara() }
        findViewById<MaterialButton>(R.id.btn_galeria).setOnClickListener {
            elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        findViewById<MaterialButton>(R.id.btn_regresar).setOnClickListener { finish() }
        btnGuardar.setOnClickListener {
            presenter.guardar(doc, etFolio.text.toString(), vigencia, foto, hoy())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(ESTADO_VIGENCIA, vigencia)
        foto?.let { outState.putByteArray(ESTADO_FOTO, it) }
    }

    private fun nombreEnFrase(nombre: String): String {
        val primera = nombre.substringBefore(" ")
        return if (primera == primera.uppercase()) nombre else nombre.replaceFirstChar { it.lowercase() }
    }

    private fun hoy(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    private fun mostrarVigencia() {
        tvVigencia.text = if (vigencia.isEmpty()) "" else try {
            val f = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(vigencia)
            if (f == null) vigencia else SimpleDateFormat("dd/MM/yyyy", Locale.US).format(f)
        } catch (e: Exception) {
            vigencia
        }
    }

    private fun elegirFecha() {
        val c = Calendar.getInstance()
        if (vigencia.isNotEmpty()) {
            try {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(vigencia)?.let { c.time = it }
            } catch (e: Exception) {
            }
        }
        val dialogo = DatePickerDialog(this, { _, anio, mes, dia ->
            vigencia = String.format(Locale.US, "%04d-%02d-%02d", anio, mes + 1, dia)
            mostrarVigencia()
            marcar("vigencia", null)
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
        dialogo.datePicker.minDate = Calendar.getInstance().timeInMillis - 1000
        dialogo.show()
    }

    private fun abrirCamara() {
        try {
            val carpeta = File(cacheDir, "fotos").apply { mkdirs() }
            val archivo = File(carpeta, "documento_${doc.idTipoDocumento}_${System.currentTimeMillis()}.jpg")
            archivoCamara?.delete()
            archivoCamara = archivo
            val uri = FileProvider.getUriForFile(this, "$packageName.archivos", archivo)
            fotoCamara = uri
            tomarFoto.launch(uri)
        } catch (e: Exception) {
            mostrarError(getString(R.string.sin_camara))
        }
    }

    private fun usarFoto(uri: Uri) {
        btnGuardar.isEnabled = false
        lifecycleScope.launch {
            val bytes = withContext(Dispatchers.Default) { clsFoto.prepararJpg(this@ActivityDocumento, uri) }
            btnGuardar.isEnabled = true
            if (bytes == null) {
                marcar("archivo", "La foto debe ser JPG o PNG de máximo 5 MB.")
                return@launch
            }
            mostrarFoto(bytes)
            marcar("archivo", null)
        }
    }

    private fun mostrarFoto(bytes: ByteArray) {
        foto = bytes
        ivFoto.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        ivFoto.visibility = View.VISIBLE
        findViewById<View>(R.id.grupo_sin_foto).visibility = View.GONE
    }

    override fun mostrarErrores(errores: Map<String, String>) {
        listOf("folio", "vigencia", "archivo").forEach { marcar(it, errores[it]) }
    }

    private fun marcar(clave: String, mensaje: String?) {
        val (campo, error) = when (clave) {
            "folio" -> etFolio to R.id.tv_error_folio
            "vigencia" -> tvVigencia to R.id.tv_error_vigencia
            "archivo" -> findViewById<View>(R.id.marco_foto) to R.id.tv_error_archivo
            else -> return
        }
        campo.setBackgroundResource(if (mensaje == null) R.drawable.bg_campo else R.drawable.bg_campo_error)
        val tv: TextView = findViewById(error)
        tv.text = mensaje ?: ""
        tv.visibility = if (mensaje == null) View.GONE else View.VISIBLE
    }

    override fun mostrarCargando(cargando: Boolean) {
        btnGuardar.isEnabled = !cargando
        btnGuardar.setText(if (cargando) R.string.guardando else R.string.guardar)
    }

    override fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    override fun documentoGuardado(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
        setResult(RESULT_OK)
        finish()
    }

    override fun sesionExpirada() = clsNavegacion.irALogin(this)

    override fun onDestroy() {
        if (::presenter.isInitialized) presenter.destruir()
        if (isFinishing) archivoCamara?.delete()
        super.onDestroy()
    }
}
