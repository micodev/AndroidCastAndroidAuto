package com.example.carmirror

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.view.Surface
import kotlin.math.min

/**
 * Glue between the phone side and the car side (Surface from Android Auto).
 *
 * Two modes (setting "isolated", read when the car surface appears):
 *  - Isolated: our own public VirtualDisplay, exactly the car screen size. Apps are launched ON it,
 *    so they fill the car screen and the phone's own screen stays free. No screen-capture prompt.
 *  - Mirror: MediaProjection mirror of the phone screen (letterboxed if aspect ratios differ).
 *
 * Everything runs on the main thread.
 */
object MirrorBridge {
    private val main = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var surface: Surface? = null
    private var activeIsolated = false
    private var carW = 0
    private var carH = 0
    private var carDpi = 0

    private var accDx = 0f
    private var accDy = 0f
    private val flushScroll = Runnable {
        val dx = accDx
        val dy = accDy
        accDx = 0f
        accDy = 0f
        swipeFromCenter(-dx, -dy, 120)
    }

    fun isIsolatedPref(ctx: Context): Boolean =
        ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE).getBoolean("isolated", true)

    fun setIsolatedPref(ctx: Context, value: Boolean) {
        ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE).edit().putBoolean("isolated", value).apply()
    }

    /** Id of the car display in isolated mode, or -1 if not ready. */
    fun isolatedDisplayId(): Int = if (activeIsolated) display?.display?.displayId ?: -1 else -1

    // ---- phone side (mirror mode) ----

    fun setProjection(p: MediaProjection?) {
        if (p == null) {
            if (!activeIsolated) {
                display?.release()
                display = null
            }
            projection = null
        } else {
            projection = p
            if (surface != null && !isolatedWanted()) refresh()
        }
    }

    // ---- car side ----

    fun onSurface(ctx: Context, s: Surface, w: Int, h: Int, dpi: Int) {
        appContext = ctx.applicationContext
        surface = s
        carW = w
        carH = h
        carDpi = dpi
        refresh()
    }

    fun onSurfaceDestroyed() {
        surface = null
        display?.surface = null
    }

    private fun isolatedWanted(): Boolean = appContext?.let { isIsolatedPref(it) } ?: true

    private fun refresh() {
        val s = surface ?: return
        val wantIso = isolatedWanted()

        // Mode changed since the display was created: drop the old one.
        if (display != null && activeIsolated != wantIso) {
            display?.release()
            display = null
        }

        val d = display
        if (d != null) {
            d.resize(carW, carH, carDpi)
            d.surface = s
            return
        }

        if (wantIso) {
            val dm = appContext!!.getSystemService(DisplayManager::class.java)
            display = dm.createVirtualDisplay(
                "CarIsolated", carW, carH, carDpi, s,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC or
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            )
            activeIsolated = true
        } else {
            val p = projection ?: return
            // Android 14+: createVirtualDisplay may be called only once per projection.
            display = p.createVirtualDisplay(
                "CarMirror", carW, carH, carDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                s, null, null
            )
            activeIsolated = false
        }
    }

    /** Starts [intent] on the isolated car display. Returns an error message or null on success. */
    fun launchOnDisplay(ctx: Context, intent: Intent): String? {
        val id = isolatedDisplayId()
        if (id < 0) return "Car display not ready. Connect Android Auto and open Car Mirror in the car first."
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            val opts = ActivityOptions.makeBasic().setLaunchDisplayId(id)
            ctx.startActivity(intent, opts.toBundle())
            null
        } catch (e: Exception) {
            "Launch failed on the car display: ${e.message ?: "the phone or Android version rejected it"}"
        }
    }

    fun goBackOnDisplay(): Boolean =
        TouchService.instance?.performBack() == true

    fun goHomeOnDisplay(): Boolean =
        TouchService.instance?.performHome() == true

    // ---- touch from the car -> touch on the phone ----

    /** Mirror mode only: car-surface point -> phone point (mirror is letterboxed, aspect kept). */
    private fun toPhone(x: Float, y: Float, pw: Int, ph: Int): Pair<Float, Float> {
        val s = min(carW.toFloat() / pw, carH.toFloat() / ph)
        val ox = (carW - pw * s) / 2f
        val oy = (carH - ph * s) / 2f
        return Pair(
            ((x - ox) / s).coerceIn(0f, pw - 1f),
            ((y - oy) / s).coerceIn(0f, ph - 1f)
        )
    }

    fun onCarClick(x: Float, y: Float) {
        val svc = TouchService.instance ?: return
        if (activeIsolated) {
            val id = isolatedDisplayId()
            if (id >= 0) svc.tap(x, y, id)
        } else {
            val size = svc.realSize()
            val (px, py) = toPhone(x, y, size.x, size.y)
            svc.tap(px, py, 0)
        }
    }

    fun onCarScroll(dx: Float, dy: Float) {
        accDx += dx
        accDy += dy
        main.removeCallbacks(flushScroll)
        main.postDelayed(flushScroll, 100)
    }

    fun onCarFling(vx: Float, vy: Float) {
        main.removeCallbacks(flushScroll)
        accDx = 0f
        accDy = 0f
        swipeFromCenter(vx * 0.15f, vy * 0.15f, 150)
    }

    /** Swipe starting at the center of the target display, by (dx, dy) in car-surface pixels. */
    private fun swipeFromCenter(dx: Float, dy: Float, durationMs: Long) {
        val svc = TouchService.instance ?: return
        val w: Int
        val h: Int
        val k: Float
        val displayId: Int
        if (activeIsolated) {
            val id = isolatedDisplayId()
            if (id < 0) return
            w = carW; h = carH; k = 1f; displayId = id
        } else {
            val size = svc.realSize()
            w = size.x; h = size.y
            k = min(carW.toFloat() / w, carH.toFloat() / h)
            displayId = 0
        }
        if (k <= 0f) return
        val sx = w / 2f
        val sy = h / 2f
        val ex = (sx + dx / k).coerceIn(0f, w - 1f)
        val ey = (sy + dy / k).coerceIn(0f, h - 1f)
        svc.swipe(sx, sy, ex, ey, durationMs, displayId)
    }
}
