package mx.com.bandline.apptaxihgo.view

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mx.com.bandline.apptaxihgo.R
import mx.com.bandline.apptaxihgo.model.GestionModel
import mx.com.bandline.apptaxihgo.model.dataAviso
import mx.com.bandline.apptaxihgo.model.clsUbicacion

/**
 * Avisos de la base dentro de la app (objeto encontrado, reporte en atención…).
 * Mientras la pantalla de inicio está visible revisa cada 30 s: pone el punto rojo en "Cuenta"
 * y muestra una notificación del teléfono por cada aviso nuevo.
 */
object clsAvisos {

    private const val CANAL = "avisos_base"
    private const val PREFS = "avisos_taxihgo"
    private const val ULTIMO = "ultimo_aviso_notificado"
    private const val CADA_MS = 30_000L
    private const val PIDE_PERMISO = 4101

    private var vigilancia: Job? = null
    private var permisoPedido = false

    fun vigilar(activity: AppCompatActivity, navegacion: BottomNavigationView) {
        vigilancia?.cancel()
        val token = clsNavegacion.token(activity)
        if (token.isEmpty()) return
        vigilancia = CoroutineScope(Dispatchers.Main).launch {
            while (isActive) {
                revisar(activity, token, navegacion)
                delay(CADA_MS)
            }
        }
    }

    fun detener() {
        vigilancia?.cancel()
        vigilancia = null
    }

    /** Android 13+: pide permiso para notificaciones (una vez; si lo niega, los avisos siguen en Cuenta). */
    fun pedirPermiso(activity: AppCompatActivity) {
        // Primero la ubicación (la pide la pantalla de inicio); dos permisos a la vez se estorban
        if (permisoPedido || !clsUbicacion.tienePermiso(activity)) return
        permisoPedido = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), PIDE_PERMISO)
        }
    }

    private suspend fun revisar(contexto: Context, token: String, navegacion: BottomNavigationView) {
        try {
            val respuesta = GestionModel(token).avisos()
            val datos = respuesta.datos ?: return
            if (!respuesta.exito) return
            pintarPunto(navegacion, datos.noLeidos)
            notificarNuevos(contexto, datos.avisos.filter { !it.leido })
        } catch (e: Exception) {
            // sin red: se intenta en la siguiente vuelta
        }
    }

    fun pintarPunto(navegacion: BottomNavigationView, noLeidos: Int) {
        if (noLeidos > 0) {
            val punto = navegacion.getOrCreateBadge(R.id.nav_cuenta)
            punto.number = noLeidos
            punto.backgroundColor = ContextCompat.getColor(navegacion.context, R.color.peligro)
            punto.isVisible = true
        } else {
            navegacion.removeBadge(R.id.nav_cuenta)
        }
    }

    private fun notificarNuevos(contexto: Context, noLeidos: List<dataAviso>) {
        val prefs = contexto.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ultimo = prefs.getInt(ULTIMO, 0)
        val nuevos = noLeidos.filter { it.idAviso > ultimo }.sortedBy { it.idAviso }
        if (nuevos.isEmpty()) return
        prefs.edit().putInt(ULTIMO, nuevos.maxOf { it.idAviso }).apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        crearCanal(contexto)

        val abrir = Intent(contexto, ActivityAvisos::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val alTocar = PendingIntent.getActivity(contexto, 0, abrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val gestor = NotificationManagerCompat.from(contexto)
        for (a in nuevos) {
            val n = NotificationCompat.Builder(contexto, CANAL)
                .setSmallIcon(R.drawable.ic_notificacion)
                .setContentTitle(a.titulo)
                .setContentText(a.mensaje)
                .setStyle(NotificationCompat.BigTextStyle().bigText(a.mensaje))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(alTocar)
                .build()
            try {
                gestor.notify(a.idAviso, n)
            } catch (e: SecurityException) {
                // permiso retirado mientras tanto
            }
        }
    }

    private fun crearCanal(contexto: Context) {
        val canal = NotificationChannel(CANAL, "Avisos de la base", NotificationManager.IMPORTANCE_HIGH)
        canal.description = "Objetos encontrados y respuestas a tus reportes"
        contexto.getSystemService(NotificationManager::class.java)?.createNotificationChannel(canal)
    }
}
