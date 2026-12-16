package com.example.carmirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Point
import android.os.Build
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/** Debug-only: performs taps/swipes for touches coming from the car screen. */
class TouchService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: TouchService? = null
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    @Suppress("DEPRECATION")
    fun realSize(): Point {
        val p = Point()
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealSize(p)
        return p
    }

    /** [displayId] 0 = the phone's own screen; other ids target the isolated car display (API 30+). */
    fun tap(x: Float, y: Float, displayId: Int) {
        val path = Path().apply { moveTo(x, y) }
        dispatch(path, 50, displayId)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long, displayId: Int) {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        dispatch(path, durationMs, displayId)
    }

    fun performBack(): Boolean = performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)

    fun performHome(): Boolean = performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)

    private fun dispatch(path: Path, durationMs: Long, displayId: Int) {
        val b = GestureDescription.Builder()
        if (displayId > 0 && Build.VERSION.SDK_INT >= 30) b.setDisplayId(displayId)
        b.addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
        dispatchGesture(b.build(), null, null)
    }
}
