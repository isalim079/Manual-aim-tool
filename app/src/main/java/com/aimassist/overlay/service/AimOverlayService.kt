package com.aimassist.overlay.service

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import com.aimassist.overlay.view.AimOverlayView
import com.aimassist.overlay.view.ControlBubbleView

/**
 * Foreground service managing two overlay windows:
 *
 * 1. **Main overlay** — full-screen, transparent, shows anchors + aim lines.
 *    Touchable when unlocked; [FLAG_NOT_TOUCHABLE] when locked so every touch
 *    passes through to the game beneath.
 *
 * 2. **Control bubble** — small floating icon (~96dp), always touchable,
 *    draggable anywhere. Single-tap toggles lock/unlock. Lives in its own
 *    small window so it never loses interactivity.
 *
 * This two-window pattern is the only robust way to build overlay apps
 * that need to be both interactive and pass-through at different times.
 */
class AimOverlayService : Service() {

    private lateinit var windowManager: WindowManager

    // ── Main overlay ────────────────────────────────────────────────────────────
    private var overlayView: AimOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var isOverlayAttached = false

    // ── Control bubble ──────────────────────────────────────────────────────────
    private var bubbleView: ControlBubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var isBubbleAttached = false

    private var isLocked = false

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                tearDown()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_LOCK -> {
                setLocked(!isLocked)
                return START_STICKY
            }
        }

        startForeground(
            NotificationHelper.NOTIFICATION_ID,
            NotificationHelper.buildNotification(this, isLocked)
        )

        attachWindows()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tearDown()
        super.onDestroy()
    }

    // ── Window management ───────────────────────────────────────────────────────

    private fun attachWindows() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        attachOverlay()
        attachBubble()
    }

    private fun attachOverlay() {
        if (isOverlayAttached) return

        overlayView = AimOverlayView(this).apply {
            onCloseRequested = {
                tearDown()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                .or(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
                .or(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP.or(Gravity.START)
            x = 0
            y = 0
        }

        overlayParams = params
        windowManager.addView(overlayView, params)
        isOverlayAttached = true
    }

    private fun attachBubble() {
        if (isBubbleAttached) return

        bubbleView = ControlBubbleView(this).apply {
            locked = isLocked
            onToggleLock = { setLocked(!isLocked) }
            onCloseRequested = {
                tearDown()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            onPositionChanged = { dx, dy ->
                val params = bubbleParams
                if (params != null) {
                    params.x += dx.toInt()
                    params.y += dy.toInt()
                    clampBubble(params)
                    try {
                        windowManager.updateViewLayout(this, params)
                    } catch (_: IllegalArgumentException) {
                    }
                }
            }
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                .or(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
                .or(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                .or(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP.or(Gravity.START)
            x = 24
            y = 200
        }

        bubbleParams = params
        windowManager.addView(bubbleView, params)
        isBubbleAttached = true
    }

    private fun tearDown() {
        removeOverlay()
        removeBubble()
    }

    private fun removeOverlay() {
        overlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: IllegalArgumentException) {
            }
        }
        overlayView = null
        overlayParams = null
        isOverlayAttached = false
    }

    private fun removeBubble() {
        bubbleView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: IllegalArgumentException) {
            }
        }
        bubbleView = null
        bubbleParams = null
        isBubbleAttached = false
    }

    // ── Lock / unlock ───────────────────────────────────────────────────────────

    private fun setLocked(locked: Boolean) {
        if (isLocked == locked) return
        isLocked = locked

        bubbleView?.locked = locked

        // Main overlay: touchable when unlocked, NOT_TOUCHABLE when locked
        val params = overlayParams ?: return
        if (locked) {
            params.flags = params.flags.or(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        } else {
            params.flags = params.flags.and(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv())
        }

        if (isOverlayAttached) {
            try {
                windowManager.updateViewLayout(overlayView, params)
            } catch (_: IllegalArgumentException) {
            }
        }

        updateNotification()
    }

    private fun updateNotification() {
        val notification = NotificationHelper.buildNotification(this, isLocked)
        startForeground(NotificationHelper.NOTIFICATION_ID, notification)
    }

    private fun clampBubble(params: WindowManager.LayoutParams) {
        val metrics = resources.displayMetrics
        val maxX = metrics.widthPixels - 120
        val maxY = metrics.heightPixels - 120
        params.x = params.x.coerceIn(0, maxX)
        params.y = params.y.coerceIn(0, maxY)
    }

    companion object {
        const val ACTION_STOP = "com.aimassist.overlay.action.STOP"
        const val ACTION_TOGGLE_LOCK = "com.aimassist.overlay.action.TOGGLE_LOCK"
    }
}
