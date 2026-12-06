package mx.com.bandline.apptaxihgo.model

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import mx.com.bandline.apptaxihgo.interfaceapi.ApiGestion
import mx.com.bandline.apptaxihgo.interfaceapi.RetrofitCliente
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Modelo de las pantallas que faltaban: calificar, reportar incidente, documentos del conductor
 * y cerrar sesión. Igual que ConductorModel, deja el código HTTP en [ultimoCodigo] y además
 * regresa los errores de captura (422) por campo en dataRespuesta.errores.
 */
class GestionModel(
    private val token: String,
    private val api: ApiGestion = apiPorDefecto
) {

    companion object {
        private val apiPorDefecto: ApiGestion by lazy {
            Retrofit.Builder()
                .baseUrl(RetrofitCliente.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiGestion::class.java)
        }
    }

    var ultimoCodigo = 0
        private set

    private val bearer get() = "Bearer $token"

    suspend fun calificar(idViaje: Int, estrellas: Int, comentario: String): dataRespuesta<JsonElement> =
        leer(api.calificar(bearer, dataCalificar(idViaje, estrellas, comentario)))

    suspend fun tiposIncidente(): dataRespuesta<dataTiposIncidente> = leer(api.tiposIncidente(bearer))

    suspend fun reportar(idViaje: Int, idTipo: Int, descripcion: String): dataRespuesta<dataFolio> =
        leer(api.reportar(bearer, dataReporte(idViaje, idTipo, descripcion)))

    /** Reportes del usuario; [idViaje] = 0 para todos. */
    suspend fun incidentes(idViaje: Int): dataRespuesta<dataIncidentes> = leer(api.incidentes(bearer, idViaje))

    suspend fun confirmarIncidente(idIncidente: Int): dataRespuesta<dataIncidente> =
        leer(api.confirmarIncidente(bearer, dataConfirmarIncidente(idIncidente)))

    suspend fun avisos(): dataRespuesta<dataAvisos> = leer(api.avisos(bearer))

    suspend fun marcarAviso(idAviso: Int): dataRespuesta<JsonElement> = leer(api.marcarAvisos(bearer, dataMarcarAvisos(idAviso = idAviso)))

    suspend fun marcarTodosLeidos(): dataRespuesta<JsonElement> = leer(api.marcarAvisos(bearer, dataMarcarAvisos(todos = true)))

    suspend fun documentos(): dataRespuesta<dataDocumentos> = leer(api.documentos(bearer))

    suspend fun guardarVehiculo(datos: dataCapturaVehiculo): dataRespuesta<dataDocumentos> =
        leer(api.guardarVehiculo(bearer, datos))

    /** [foto] ya comprimida en JPG (máximo 5 MB, lo revisa también el servidor). */
    suspend fun subirDocumento(idTipo: Int, folio: String, vigencia: String, foto: ByteArray): dataRespuesta<dataDocumentos> {
        val texto = "text/plain".toMediaType()
        val archivo = MultipartBody.Part.createFormData(
            "archivo", "documento_$idTipo.jpg", foto.toRequestBody("image/jpeg".toMediaType())
        )
        return leer(
            api.subirDocumento(
                bearer, idTipo.toString().toRequestBody(texto), folio.toRequestBody(texto),
                vigencia.toRequestBody(texto), archivo
            )
        )
    }

    suspend fun enviarDocumentos(): dataRespuesta<dataDocumentos> = leer(api.enviarDocumentos(bearer))

    suspend fun cerrarSesion(): dataRespuesta<JsonElement> = leer(api.cerrarSesion(bearer))

    private fun <T> leer(response: Response<dataRespuesta<T>>): dataRespuesta<T> {
        ultimoCodigo = response.code()
        val cuerpo = response.body()
        if (response.isSuccessful && cuerpo != null) {
            return cuerpo
        }
        val errorJson = response.errorBody()?.string()
        if (!errorJson.isNullOrEmpty()) {
            return try {
                val tipo = object : TypeToken<dataRespuesta<JsonElement>>() {}.type
                val error: dataRespuesta<JsonElement> = Gson().fromJson(errorJson, tipo)
                dataRespuesta(exito = false, mensaje = error.mensaje, codigo = error.codigo, errores = error.errores)
            } catch (e: Exception) {
                dataRespuesta(exito = false, mensaje = "Error al leer respuesta del servidor")
            }
        }
        return dataRespuesta(exito = false, mensaje = "Error de conexión (${response.code()})")
    }
}
