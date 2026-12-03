package mx.com.bandline.apptaxihgo.view

import android.app.Activity
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mx.com.bandline.apptaxihgo.model.GestionModel

object clsSesion {

    // Fuera de la pantalla: la petición sigue aunque la actividad se cierre
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Cerrar sesión: revoca el token en el servidor (cerrar_sesion.php, que también desconecta
     * al conductor disponible), borra la sesión del teléfono y regresa al inicio de sesión.
     * Si no hay internet el token vence solo; el teléfono queda sin sesión igual.
     */
    fun cerrar(activity: Activity) {
        val token = clsNavegacion.token(activity)
        if (token.isNotEmpty()) {
            alcance.launch {
                try {
                    withTimeoutOrNull(5000L) { GestionModel(token).cerrarSesion() }
                } catch (e: Exception) {
                    // Sin conexión: no pasa nada, el token vence en el servidor
                }
            }
        }
        activity.getSharedPreferences("sesion_taxihgo", Context.MODE_PRIVATE).edit().clear().apply()
        val intent = Intent(activity, ActivityLogin::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        activity.startActivity(intent)
        activity.finish()
    }
}
