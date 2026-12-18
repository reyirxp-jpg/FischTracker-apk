package com.example.fischtracker

import android.graphics.Bitmap
import android.media.Image
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Local-only OCR helper. Finds the random SHAKE prompt and the reel prompt.
 * It reports approximate screen coordinates for diagnostics; it never taps.
 */
object TrackerAnalyzer {
    @Volatile var status: String = "Esperando imagen del juego"
        private set

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val busy = AtomicBoolean(false)
    @Volatile private var lastFrameAt = 0L

    fun analyze(image: Image) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFrameAt < 500 || !busy.compareAndSet(false, true)) return
        lastFrameAt = now
        var frameBitmap: Bitmap? = null
        try {
            val plane = image.planes.firstOrNull() ?: run {
                busy.set(false)
                return
            }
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
            frameBitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
            val bitmap = frameBitmap ?: run {
                busy.set(false)
                return
            }
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    val shake = result.textBlocks.flatMap { it.lines }
                        .firstOrNull { it.text.contains("SHAKE", ignoreCase = true) }
                    val reel = result.textBlocks.flatMap { it.lines }
                        .firstOrNull {
                            val t = it.text.uppercase()
                            "TAP" in t && "HOLD" in t
                        }
                    status = when {
                        shake != null -> {
                            val box = shake.boundingBox
                            if (box != null) {
                                val cx = (box.centerX().toFloat() / width * 100).roundToInt()
                                val cy = (box.centerY().toFloat() / height * 100).roundToInt()
                                "SHAKE detectado · centro aprox. $cx% X, $cy% Y"
                            } else "Botón SHAKE detectado"
                        }
                        reel != null -> {
                            val promptTop = reel.boundingBox?.top
                            val visual = VisualBarDetector.detect(bitmap, promptTop)
                            "Minijuego detectado · ${visual.description} · confianza ${visual.confidence}%"
                        }
                        else -> "Pantalla analizada · esperando SHAKE o minijuego"
                    }
                }
                .addOnFailureListener {
                    status = "No se pudo leer el texto de esta imagen"
                }
                .addOnCompleteListener {
                    frameBitmap?.recycle()
                    frameBitmap = null
                    busy.set(false)
                }
        } catch (_: Exception) {
            frameBitmap?.recycle()
            frameBitmap = null
            status = "Error al analizar la imagen"
            busy.set(false)
        }
    }

    fun close() {
        recognizer.close()
    }
}
