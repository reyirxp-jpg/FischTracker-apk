package com.example.fischtracker

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlin.math.abs

class CaptureService : Service() {
    companion object {
        @Volatile var running = false
        private val lock = Any()
        private var last: Image? = null
        fun snapshot(): Bitmap? {
            synchronized(lock) {
                val img = last ?: return null
                val p = img.planes[0]
                p.buffer.rewind()
                val full = Bitmap.createBitmap(p.rowStride / p.pixelStride, img.height, Bitmap.Config.ARGB_8888)
                full.copyPixelsFromBuffer(p.buffer)
                return Bitmap.createBitmap(full, 0, 0, img.width, img.height)
            }
        }
    }
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var lastHold: Boolean? = null
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("cap", "Captura", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "cap").setContentTitle("Fisch Tracker activo")
            .setSmallIcon(android.R.drawable.ic_menu_camera).build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(1, n)
        val code = intent?.getIntExtra("code", 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent?.getParcelableExtra("data", Intent::class.java)
        else @Suppress("DEPRECATION") intent?.getParcelableExtra("data")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        Cfg.load(this)
        startCapture(code, data)
        return START_NOT_STICKY
    }

    private fun startCapture(code: Int, data: Intent) {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mpm.getMediaProjection(code, data)
        projection = proj
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, Handler(Looper.getMainLooper()))
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(dm)
        thread = HandlerThread("cap").also { it.start() }
        val handler = Handler(thread!!.looper)
        val r = ImageReader.newInstance(dm.widthPixels, dm.heightPixels, PixelFormat.RGBA_8888, 3)
        reader = r
        r.setOnImageAvailableListener({ rd ->
            val img = rd.acquireLatestImage() ?: return@setOnImageAvailableListener
            synchronized(lock) { last?.close(); last = img }
            track(img)
        }, handler)
        display = proj.createVirtualDisplay("fisch", dm.widthPixels, dm.heightPixels, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler)
        running = true
    }

    private fun near(r: Int, g: Int, b: Int, c: Int, t: Int) =
        abs(r - Color.red(c)) <= t && abs(g - Color.green(c)) <= t && abs(b - Color.blue(c)) <= t
    private fun setHold(on: Boolean) {
        if (lastHold == on) return
        lastHold = on
        TapService.hold(on)
    }

    private fun track(img: Image) {
        if (!Cfg.tracking || !Cfg.ready) { setHold(false); return }
        val p = img.planes[0]
        val buf = p.buffer
        val rs = p.rowStride
        val ps = p.pixelStride
        val l = Cfg.left.coerceIn(0, img.width - 1)
        val rr = Cfg.right.coerceIn(l + 1, img.width)
        val t = Cfg.top.coerceIn(0, img.height - 1)
        val bb = Cfg.bottom.coerceIn(t + 1, img.height)
        val tol = Cfg.tol
        var bs = 0L; var bn = 0; var fs = 0L; var fn = 0
        var y = t
        while (y < bb) {
            for (x in l until rr) {
                val o = y * rs + x * ps
                val red = buf.get(o).toInt() and 0xFF
                val green = buf.get(o + 1).toInt() and 0xFF
                val blue = buf.get(o + 2).toInt() and 0xFF
                if (near(red, green, blue, Cfg.bar, tol)) { bs += x; bn++ }
                if (near(red, green, blue, Cfg.fish, tol)) { fs += x; fn++ }
            }
            y += 2
        }
        if (bn < 2 || fn < 2) { setHold(false); return }
        val err = fs.toDouble() / fn - bs.toDouble() / bn
        when {
            err > Cfg.dead -> setHold(!Cfg.invert)
            err < -Cfg.dead -> setHold(Cfg.invert)
        }
    }

    override fun onDestroy() {
        running = false
        Cfg.tracking = false
        TapService.hold(false)
        display?.release()
        reader?.close()
        projection?.stop()
        synchronized(lock) { last?.close(); last = null }
        thread?.quitSafely()
        super.onDestroy()
    }
}