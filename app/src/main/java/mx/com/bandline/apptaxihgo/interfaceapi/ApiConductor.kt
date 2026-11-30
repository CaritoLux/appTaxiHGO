package mx.com.bandline.apptaxihgo.interfaceapi

import mx.com.bandline.apptaxihgo.model.dataAvance
import mx.com.bandline.apptaxihgo.model.dataCambioDisponibilidad
import mx.com.bandline.apptaxihgo.model.dataCancelar
import mx.com.bandline.apptaxihgo.model.dataDisponibilidad
import mx.com.bandline.apptaxihgo.model.dataOfertas
import mx.com.bandline.apptaxihgo.model.dataPanelConductor
import mx.com.bandline.apptaxihgo.model.dataRespuesta
import mx.com.bandline.apptaxihgo.model.dataRespuestaOferta
import mx.com.bandline.apptaxihgo.model.dataUbicacion
import mx.com.bandline.apptaxihgo.model.dataViaje
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * Módulo 4 · Conductor en servicio. Un archivo PHP por acción.
 * El token va en cada llamada ("Bearer <token>"), igual que en ApiService (módulos 1, 3 y 5).
 */
interface ApiConductor {
    @GET("obtener_panel_conductor.php")
    suspend fun panel(@Header("Authorization") token: String): Response<dataRespuesta<dataPanelConductor>>

    @POST("cambiar_disponibilidad.php")
    suspend fun disponibilidad(@Header("Authorization") token: String, @Body peticion: dataCambioDisponibilidad): Response<dataRespuesta<dataDisponibilidad>>

    @POST("actualizar_ubicacion.php")
    suspend fun ubicacion(@Header("Authorization") token: String, @Body peticion: dataUbicacion): Response<dataRespuesta<dataDisponibilidad>>

    @GET("obtener_ofertas.php")
    suspend fun ofertas(@Header("Authorization") token: String): Response<dataRespuesta<dataOfertas>>

    /** ACEPTAR devuelve el viaje; RECHAZAR devuelve datos = null. */
    @POST("responder_oferta.php")
    suspend fun responderOferta(@Header("Authorization") token: String, @Body peticion: dataRespuestaOferta): Response<dataRespuesta<dataViaje>>

    @GET("obtener_viaje_conductor.php")
    suspend fun viajeActivo(@Header("Authorization") token: String, @Query("id_viaje") idViaje: Int?): Response<dataRespuesta<dataViaje>>

    @POST("avanzar_viaje.php")
    suspend fun avanzarViaje(@Header("Authorization") token: String, @Body peticion: dataAvance): Response<dataRespuesta<dataViaje>>

    @POST("cancelar_viaje_conductor.php")
    suspend fun cancelar(@Header("Authorization") token: String, @Body peticion: dataCancelar): Response<dataRespuesta<dataViaje>>
}
