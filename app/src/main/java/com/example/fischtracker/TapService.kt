package com.example.fischtracker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.content.Intent
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.*
import kotlin.math.max
import kotlin.math.min

class TapService : AccessibilityService() {
    companion object {
        @Volatile var inst: TapService? = null
        private const val SEG = 100L
        fun hold(on: Boolean) {
            val s = inst ?: return
            s.main.post { s.setHold(on) }
        }
    }
    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var want = false
    private var busy = false
    private var cur: StrokeDescription? = null

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        inst = this
        Cfg.load(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildPanel()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        inst = null
        try { wm.removeView(panel) } catch (_: Exception) {}
        return super.onUnbind(intent)
    }

    private fun setHold(on: Boolean) { want = on; pump() }

    private fun pump() {
        if (busy) return
        val path = Path().apply { moveTo(Cfg.holdX.toFloat(), Cfg.holdY.toFloat()) }
        val c = cur
        val next: StrokeDescription
        if (want) {
            next = if (c == null) StrokeDescription(path, 0, SEG, true) else c.continueStroke(path, 0, SEG, true)
            cur = next
        } else if (c != null) {
            next = c.continueStroke(path, 0, 10, false)
            cur = null
        } else return
        busy = true
        val ok = dispatchGesture(GestureDescription.Builder().addStroke(next).build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) { busy = false; pump() }
                override fun onCancelled(g: GestureDescription?) { busy = false; cur = null; pump() }
            }, main)
        if (!ok) { busy = false; cur = null }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun tv(t: String) = TextView(this).apply {
        text = t; textSize = 22f; setTextColor(Color.WHITE)
        setBackgroundColor(0xAA000000.toInt()); gravity = Gravity.CENTER
        setPadding(28, 16, 28, 16)
    }

    private fun buildPanel() {
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 30; y = 120 }
        val p = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val handle = tv("≡"); val play = tv("▶"); val cal = tv("⚙")
        p.addView(handle); p.addView(play); p.addView(cal)
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = ox + (e.rawX - sx).toInt(); lp.y = oy + (e.rawY - sy).toInt()
                    wm.updateViewLayout(p, lp)
                }
            }
            true
        }
        play.setOnClickListener {
            if (!CaptureService.running) { toast("Primero inicia la captura en la app."); return@setOnClickListener }
            if (!Cfg.ready) { toast("Primero calibra con el boton ⚙."); return@setOnClickListener }
            Cfg.tracking = !Cfg.tracking
            play.text = if (Cfg.tracking) "■" else "▶"
            if (!Cfg.tracking) setHold(false)
        }
        cal.setOnClickListener { calibrate() }
        panel = p
        wm.addView(p, lp)
    }

    private fun calibrate() {
        val orig = CaptureService.snapshot()
        if (orig == null) { toast("Inicia la captura en la app y vuelve a intentarlo."); return }
        val shown = orig.copy(Bitmap.Config.ARGB_8888, true)!!
        val canvas = Canvas(shown)
        val paint = Paint().apply { color = Color.RED; style = Paint.Style.STROKE; strokeWidth = 5f }
        val iv = ImageView(this).apply { setImageBitmap(shown); scaleType = ImageView.ScaleType.FIT_XY }
        val steps = listOf(
            "1/5: toca la ESQUINA SUPERIOR IZQUIERDA de la zona de la barra",
            "2/5: toca la ESQUINA INFERIOR DERECHA de la zona",
            "3/5: toca TU BARRA (la que controlas)",
            "4/5: toca el icono del PEZ",
            "5/5: toca donde pondras el dedo para mantener pulsado"
        )
        val pts = ArrayList<Pair<Int, Int>>()
        toast("Pantalla congelada. " + steps[0])
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT)
        iv.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) {
                val x = e.rawX.toInt().coerceIn(0, orig.width - 1)
                val y = e.rawY.toInt().coerceIn(0, orig.height - 1)
                pts.add(x to y)
                canvas.drawCircle(x.toFloat(), y.toFloat(), 16f, paint)
                iv.invalidate()
                if (pts.size < 5) toast(steps[pts.size]) else {
                    Cfg.left = min(pts[0].first, pts[1].first)
                    Cfg.right = max(pts[0].first, pts[1].first)
                    Cfg.top = min(pts[0].second, pts[1].second)
                    Cfg.bottom = max(pts[0].second, pts[1].second) + 1
                    Cfg.bar = orig.getPixel(pts[2].first, pts[2].second)
                    Cfg.fish = orig.getPixel(pts[3].first, pts[3].second)
                    Cfg.holdX = pts[4].first; Cfg.holdY = pts[4].second
                    Cfg.save(this)
                    wm.removeView(iv)
                    toast("Calibrado. Pulsa ▶ cuando salga el minijuego.")
                }
            }
            true
        }
        wm.addView(iv, lp)
    }
}