package com.example.fischtracker
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

/** Only taps a SHAKE prompt confirmed by local OCR after the user enables this service. */
class AutomationAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile private var instance: AutomationAccessibilityService? = null
        @Volatile private var lastTapAt = 0L
        fun tapShake(x: Float, y: Float): Boolean {
            val service = instance ?: return false
            val now = SystemClock.elapsedRealtime()
            if (now - lastTapAt < 900L) return false
            lastTapAt = now
            return service.dispatchTap(x, y)
        }
    }
    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    private fun dispatchTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 65)).build()
        return dispatchGesture(gesture, null, null)
    }
    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }
}