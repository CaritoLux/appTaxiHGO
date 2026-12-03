package mx.com.bandline.apptaxihgo.model

import com.google.gson.Gson
import mx.com.bandline.apptaxihgo.interfaceapi.ApiConductor
import mx.com.bandline.apptaxihgo.interfaceapi.RetrofitCliente
import mx.com.bandline.apptaxihgo.presenter.InicioConductorContract
import mx.com.bandline.apptaxihgo.presenter.ViajeConductorContract
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Modelo del Módulo 4 (Conductor en servicio).
 * Mismo estilo que ViajeModel (Módulo 5): cada llamada regresa un dataRespuesta y deja el
 * código HTTP en [ultimoCodigo] para que el presentador sepa si fue 401 (sesión), 409, 422...
 */
class ConductorModel(
    private val token: String,
    private val api: ApiConductor = apiPorDefecto
) : InicioConductorContract.Model, ViajeConductorContract.Model {

    companion object {
        // Usa la misma URL que el resto de la app (RetrofitCliente.BASE_URL)
        private val apiPorDefecto: ApiConductor by lazy {
            Retrofit.Builder()
                .baseUrl(RetrofitCliente.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiConductor::class.java)
        }
    }

    override var ultimoCodigo = 0
        private set

    private val bearer get() = "Bearer $token"

    override suspend fun panel(): dataRespuesta<dataPanelConductor> = leer(api.panel(bearer))

    override suspend fun disponibilidad(disponible: Boolean, lat: Double?, lng: Double?): dataRespuesta<dataDisponibilidad> =
        leer(api.disponibilidad(bearer, dataCambioDisponibilidad(disponible, lat, lng)))

    override suspend fun enviarUbicacion(lat: Double, lng: Double): dataRespuesta<dataDisponibilidad> =
        leer(api.ubicacion(bearer, dataUbicacion(lat, lng)))

    override suspend fun ofertas(): dataRespuesta<dataOfertas> = leer(api.ofertas(bearer))

    // Al rechazar, la API responde exito = true con datos = null
    override suspend fun responderOferta(idOferta: Int, aceptar: Boolean): dataRespuesta<dataViaje> =
        leer(api.responderOferta(bearer, dataRespuestaOferta(idOferta, if (aceptar) "ACEPTAR" else "RECHAZAR")))

    override suspend fun viaje(idViaje: Int): dataRespuesta<dataViaje> = leer(api.viajeActivo(bearer, idViaje))

    override suspend fun avanzar(idViaje: Int, accion: String, lat: Double?, lng: Double?, pin: String?): dataRespuesta<dataViaje> =
        leer(api.avanzarViaje(bearer, dataAvance(idViaje, accion, lat, lng, pin)))

    override suspend fun cancelar(peticion: dataCancelar): dataRespuesta<dataViaje> = leer(api.cancelar(bearer, peticion))

    // Si salió bien regresa el cuerpo; si no, saca el mensaje del JSON de error (401, 403, 409, 422...)
    private fun <T> leer(response: Response<dataRespuesta<T>>): dataRespuesta<T> {
        ultimoCodigo = response.code()
        val cuerpo = response.body()
        if (response.isSuccessful && cuerpo != null) {
            return cuerpo
        }
        val errorJson = response.errorBody()?.string()
        if (!errorJson.isNullOrEmpty()) {
            return try {
                val error = Gson().fromJson(errorJson, dataRespuesta::class.java)
                dataRespuesta(exito = false, mensaje = error.mensaje, codigo = error.codigo)
            } catch (e: Exception) {
                dataRespuesta(exito = false, mensaje = "Error al leer respuesta del servidor")
            }
        }
        return dataRespuesta(exito = false, mensaje = "Error de conexión (${response.code()})")
    }
}
