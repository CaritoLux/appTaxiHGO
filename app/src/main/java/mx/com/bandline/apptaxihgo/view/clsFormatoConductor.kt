package mx.com.bandline.apptaxihgo.view

import java.util.Locale

object clsFormatoConductor {

    fun moneda(cantidad: Double): String = clsFormatoViaje.moneda(Math.round(cantidad).toInt())

    fun calificacion(valor: Double?): String =
        if (valor == null || valor <= 0.0) "★ —" else "★ " + String.format(Locale.US, "%.1f", valor)

    fun calificacionSinIcono(valor: Double?): String =
        if (valor == null || valor <= 0.0) "—" else String.format(Locale.US, "%.1f", valor)

    fun km(km: Double): String = String.format(Locale.US, "%.1f km", km)

    fun minutos(minutos: Int): String = "${minutos.coerceAtLeast(1)} min"

    fun metros(metros: Int): String =
        if (metros >= 1000) String.format(Locale.US, "%.1f km", metros / 1000.0) else "$metros m"

    fun cronometro(segundos: Int): String {
        val s = segundos.coerceAtLeast(0)
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }
}
