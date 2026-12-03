package mx.com.bandline.apptaxihgo.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream

/**
 * Prepara la foto de un documento para subirla: la reduce a 1600 px por lado y la guarda como JPG
 * de menos de 5 MB (lo que acepta subir_documento.php). En Android 9+ ImageDecoder respeta la
 * orientación con la que se tomó la foto.
 */
object clsFoto {

    private const val LADO_MAXIMO = 1600
    private const val LIMITE = 5 * 1024 * 1024 - 64 * 1024

    fun prepararJpg(contexto: Context, uri: Uri): ByteArray? {
        val bitmap = leer(contexto, uri) ?: return null
        try {
            var calidad = 85
            while (true) {
                val salida = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
                val bytes = salida.toByteArray()
                if (bytes.size <= LIMITE || calidad <= 40) return if (bytes.size <= LIMITE) bytes else null
                calidad -= 15
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun leer(contexto: Context, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val fuente = ImageDecoder.createSource(contexto.contentResolver, uri)
            ImageDecoder.decodeBitmap(fuente) { decodificador, info, _ ->
                val ancho = info.size.width
                val alto = info.size.height
                val mayor = maxOf(ancho, alto)
                if (mayor > LADO_MAXIMO) {
                    val escala = LADO_MAXIMO.toFloat() / mayor
                    decodificador.setTargetSize((ancho * escala).toInt().coerceAtLeast(1), (alto * escala).toInt().coerceAtLeast(1))
                }
                decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contexto.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
            var muestra = 1
            while (maxOf(limites.outWidth, limites.outHeight) / (muestra * 2) >= LADO_MAXIMO) muestra *= 2
            val opciones = BitmapFactory.Options().apply { inSampleSize = muestra }
            contexto.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) }
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}
