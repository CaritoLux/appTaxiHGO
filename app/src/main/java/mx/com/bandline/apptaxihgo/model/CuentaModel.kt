package mx.com.bandline.apptaxihgo.model

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import mx.com.bandline.apptaxihgo.interfaceapi.RetrofitCliente

class CuentaModel {

    suspend fun obtenerPerfil(token: String): dataRespuesta<dataCuenta> {
        val response = RetrofitCliente.apiService.perfil("Bearer $token")

        if (response.isSuccessful && response.body() != null) {
            return response.body()!!
        }

        val errorJson = response.errorBody()?.string()
        if (!errorJson.isNullOrEmpty()) {
            return try {
                val tipo = object : TypeToken<dataRespuesta<dataCuenta>>() {}.type
                Gson().fromJson(errorJson, tipo)
            } catch (e: Exception) {
                dataRespuesta(exito = false, mensaje = "Error al leer respuesta del servidor")
            }
        }

        return dataRespuesta(exito = false, mensaje = "Error de conexión (${response.code()})")
    }
}