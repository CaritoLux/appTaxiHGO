package mx.com.bandline.apptaxihgo.interfaceapi

import com.google.gson.JsonElement
import mx.com.bandline.apptaxihgo.model.dataAvisos
import mx.com.bandline.apptaxihgo.model.dataCalificar
import mx.com.bandline.apptaxihgo.model.dataConfirmarIncidente
import mx.com.bandline.apptaxihgo.model.dataIncidente
import mx.com.bandline.apptaxihgo.model.dataIncidentes
import mx.com.bandline.apptaxihgo.model.dataMarcarAvisos
import mx.com.bandline.apptaxihgo.model.dataCapturaVehiculo
import mx.com.bandline.apptaxihgo.model.dataDocumentos
import mx.com.bandline.apptaxihgo.model.dataFolio
import mx.com.bandline.apptaxihgo.model.dataReporte
import mx.com.bandline.apptaxihgo.model.dataRespuesta
import mx.com.bandline.apptaxihgo.model.dataTiposIncidente
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/** Calificar, reportar incidentes, documentos del conductor y cerrar sesión. */
interface ApiGestion {
    @POST("calificar_viaje.php")
    suspend fun calificar(@Header("Authorization") token: String, @Body datos: dataCalificar): Response<dataRespuesta<JsonElement>>

    @GET("obtener_tipos_incidente.php")
    suspend fun tiposIncidente(@Header("Authorization") token: String): Response<dataRespuesta<dataTiposIncidente>>

    @POST("reportar_incidente.php")
    suspend fun reportar(@Header("Authorization") token: String, @Body datos: dataReporte): Response<dataRespuesta<dataFolio>>

    @GET("obtener_incidentes.php")
    suspend fun incidentes(@Header("Authorization") token: String, @Query("id_viaje") idViaje: Int): Response<dataRespuesta<dataIncidentes>>

    @POST("confirmar_incidente.php")
    suspend fun confirmarIncidente(@Header("Authorization") token: String, @Body datos: dataConfirmarIncidente): Response<dataRespuesta<dataIncidente>>

    @GET("obtener_avisos.php")
    suspend fun avisos(@Header("Authorization") token: String): Response<dataRespuesta<dataAvisos>>

    @POST("marcar_avisos.php")
    suspend fun marcarAvisos(@Header("Authorization") token: String, @Body datos: dataMarcarAvisos): Response<dataRespuesta<JsonElement>>

    @GET("obtener_documentos.php")
    suspend fun documentos(@Header("Authorization") token: String): Response<dataRespuesta<dataDocumentos>>

    @POST("guardar_vehiculo.php")
    suspend fun guardarVehiculo(@Header("Authorization") token: String, @Body datos: dataCapturaVehiculo): Response<dataRespuesta<dataDocumentos>>

    @Multipart
    @POST("subir_documento.php")
    suspend fun subirDocumento(
        @Header("Authorization") token: String,
        @Part("id_tipo_documento") idTipoDocumento: RequestBody,
        @Part("folio") folio: RequestBody,
        @Part("vigencia") vigencia: RequestBody,
        @Part archivo: MultipartBody.Part
    ): Response<dataRespuesta<dataDocumentos>>

    @POST("enviar_documentos.php")
    suspend fun enviarDocumentos(@Header("Authorization") token: String): Response<dataRespuesta<dataDocumentos>>

    @POST("cerrar_sesion.php")
    suspend fun cerrarSesion(@Header("Authorization") token: String): Response<dataRespuesta<JsonElement>>
}
