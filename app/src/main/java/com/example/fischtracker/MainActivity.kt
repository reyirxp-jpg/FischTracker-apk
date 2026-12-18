package com.example.fischtracker

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Cfg.load(this)
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 32, 48, 32) }
        fun text(t: String, size: Float = 15f) = TextView(this).apply { text = t; textSize = size }.also { root.addView(it) }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }.also { root.addView(it) }
        fun slider(label: String, min: Int, max: Int, init: Int, onChange: (Int) -> Unit) {
            val tv = text("$label: $init")
            val sb = SeekBar(this)
            sb.max = max - min; sb.progress = init - min
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    val v = p + min; tv.text = "$label: $v"; onChange(v); Cfg.save(this@MainActivity)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            root.addView(sb)
        }

        text("Fisch Tracker", 24f)
        text("1) Activa la accesibilidad  2) Inicia la captura  3) Abre Roblox: usa el panel flotante (⚙ calibrar, ▶ iniciar).")
        btn("1. Activar servicio de accesibilidad") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        btn("2. Iniciar captura de pantalla") {
            val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(mpm.createScreenCaptureIntent(), 1)
        }
        btn("Detener captura") { stopService(Intent(this, CaptureService::class.java)); refresh() }
        slider("Tolerancia de color", 5, 100, Cfg.tol) { Cfg.tol = it }
        slider("Zona muerta (px)", 0, 40, Cfg.dead) { Cfg.dead = it }
        root.addView(Switch(this).apply {
            text = "Invertir (mantener pulsado = mover a la izquierda)"
            isChecked = Cfg.invert
            setOnCheckedChangeListener { _, c -> Cfg.invert = c; Cfg.save(this@MainActivity) }
        })
        status = text("")
        setContentView(ScrollView(this).apply { addView(root) })
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 1 && res == RESULT_OK && data != null) {
            startForegroundService(Intent(this, CaptureService::class.java)
                .putExtra("code", res).putExtra("data", data))
            window.decorView.postDelayed({ refresh() }, 800)
        }
    }

    override fun onResume() { super.onResume(); refresh() }

    private fun refresh() {
        status.text = "Accesibilidad: " + (if (TapService.inst != null) "activa" else "NO activa") +
            "\nCaptura: " + (if (CaptureService.running) "activa" else "detenida")
    }
}