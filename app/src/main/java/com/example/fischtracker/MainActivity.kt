package com.example.fischtracker

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var analysis: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val refreshTask = object : Runnable {
        override fun run() {
            if (::status.isInitialized) {
                status.text = "Captura: " + if (CaptureService.running) "activa" else "detenida"
                analysis.text = "Detección: " + TrackerAnalyzer.status
                ui.postDelayed(this, 600)
            }
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 36, 40, 36)
        }
        fun label(value: String, size: Float = 17f) {
            root.addView(TextView(this).apply {
                text = value
                textSize = size
                setPadding(0, 12, 0, 12)
            })
        }
        fun button(value: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = value
                setOnClickListener { action() }
            })
        }

        label("Fisch Tracker", 26f)
        label("Detector visual experimental")
        label("Analiza la pantalla localmente para reconocer el texto SHAKE y la instrucción del minijuego. No realiza toques automáticos ni envía imágenes a internet.")
        label("1. Abre Fisch y pulsa iniciar. Android te pedirá permiso para compartir la pantalla.")
        button("Iniciar análisis de pantalla") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), 1)
        }
        button("Detener análisis") {
            stopService(Intent(this, CaptureService::class.java))
            refresh()
        }
        status = TextView(this).apply { textSize = 18f; setPadding(0, 24, 0, 8) }
        analysis = TextView(this).apply { textSize = 16f; setPadding(0, 8, 0, 0) }
        root.addView(status)
        root.addView(analysis)
        setContentView(ScrollView(this).apply { addView(root) })
        refresh()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 1 && res == RESULT_OK && data != null) {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(Intent(this, CaptureService::class.java)
                    .putExtra("code", res).putExtra("data", data))
            } else {
                startService(Intent(this, CaptureService::class.java)
                    .putExtra("code", res).putExtra("data", data))
            }
        }
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) refresh() }
    override fun onPause() { super.onPause(); ui.removeCallbacks(refreshTask) }

    private fun refresh() {
        if (::status.isInitialized) {
            ui.removeCallbacks(refreshTask)
            refreshTask.run()
        }
    }
}