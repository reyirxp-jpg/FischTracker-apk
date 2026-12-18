package com.example.fischtracker

import android.graphics.Bitmap
import android.media.Image
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local-only OCR helper. It reports visible Fisch UI prompts; it does not tap
 * the screen or make gameplay decisions.
 */
object TrackerAnalyzer {
    @Volatile var status: String = "Esperando imagen del juego"
        private set

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val busy = AtomicBoolean(false)
    @Volatile private var lastFrameAt = 0L

    fun analyze(image: Image) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFrameAt < 450 || !busy.compareAndSet(false, true)) return
        lastFrameAt = now
        var bitmap: Bitmap? = null
        try {
            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val width = image.width
            val height = image.height
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val row = y * rowStride
                for (x in 0 until width) {
                    val i = row + x * pixelStride
                    if (i + 3 < bytes.size) {
                        val r = bytes[i].toInt() and 0xff
                        val g = bytes[i + 1].toInt() and 0xff
                        val b = bytes[i + 2].toInt() and 0xff
                        val a = bytes[i + 3].toInt() and 0xff
                        pixels[y * width + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
            }
            bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    val text = result.text.uppercase()
                    status = when {
                        "SHAKE" in text -> "Botón SHAKE detectado en pantalla"
                        "TAP" in text && "HOLD" in text -> "Minijuego detectado: mantén y suelta según la barra"
                        else -> "Pantalla analizada; esperando SHAKE o minijuego"
                    }
                }
                .addOnFailureListener { status = "No se pudo leer el texto de esta imagen" }
                .addOnCompleteListener {
                    bitmap?.recycle()
                    busy.set(false)
                }
            bitmap = null
        } catch (_: Exception) {
            bitmap?.recycle()
            status = "Error al analizar la imagen"
            busy.set(false)
        }
    }

    fun close() {
        recognizer.close()
    }
}