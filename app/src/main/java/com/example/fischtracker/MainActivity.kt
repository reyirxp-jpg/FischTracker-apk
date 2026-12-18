package com.example.fischtracker

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView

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
        label("Asistente manual de pesca")
        label("La captura de pantalla se utiliza únicamente mientras tú la autorizas. Esta versión no realiza toques ni gestos automáticos y no envía la imagen a ningún servidor.")
        label("1. Pulsa iniciar y acepta el permiso de captura de Android.")
        button("Iniciar captura de pantalla") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), 1)
        }
        button("Detener captura") {
            stopService(Intent(this, CaptureService::class.java))
            refresh()
        }
        status = TextView(this).apply { textSize = 18f; setPadding(0, 24, 0, 0) }
        root.addView(status)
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
            window.decorView.postDelayed({ refresh() }, 800)
        }
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) refresh() }

    private fun refresh() {
        if (::status.isInitialized) {
            status.text = "Captura: " + if (CaptureService.running) "activa" else "detenida"
        }
    }
}