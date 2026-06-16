package com.aimassist.overlay.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

/**
 * A small, draggable floating bubble — always touchable, always on top.
 *
 * Single-tap toggles lock/unlock.  Drag to reposition anywhere on screen.
 * This lives in its own small WindowManager window so it remains
 * interactive even when the main overlay is locked (FLAG_NOT_TOUCHABLE).
 */
class ControlBubbleView(context: Context) : View(context) {

    var locked: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var onToggleLock: (() -> Unit)? = null
    var onCloseRequested: (() -> Unit)? = null

    private val bubbleSize = 96f
    private val hitPadding = 24f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(80, 0, 0, 0)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.argb(120, 255, 255, 255)
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 48f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val lockedIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(255, 255, 80, 80)
        textSize = 48f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }

    private var isDragging = false
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private val touchSlop = 12f

    var onPositionChanged: ((Float, Float) -> Unit)? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(bubbleSize.toInt(), bubbleSize.toInt())
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isDragging = false
                dragOffsetX = x
                dragOffsetY = y
                lastTouchX = x
                lastTouchY = y
                parent?.requestDisallowInterceptTouchEvent(true)
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = x - lastTouchX
                val dy = y - lastTouchY
                if (!isDragging && (kotlin.math.abs(dx) > touchSlop || kotlin.math.abs(dy) > touchSlop)) {
                    isDragging = true
                }
                if (isDragging) {
                    onPositionChanged?.invoke(dx, dy)
                }
                lastTouchX = x
                lastTouchY = y
                true
            }
            MotionEvent.ACTION_UP -> {
                if (!isDragging) {
                    // Single tap — toggle lock
                    onToggleLock?.invoke()
                }
                isDragging = false
                true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                true
            }
            else -> false
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = bubbleSize / 2f - 4f

        canvas.drawCircle(cx, cy, radius, bgPaint)
        canvas.drawCircle(cx, cy, radius, borderPaint)

        val icon = if (locked) "🔓" else "🔒"
        val paint = if (locked) lockedIconPaint else iconPaint
        val textBounds = RectF()
        paint.getTextBounds(icon, 0, icon.length, android.graphics.Rect())
        val textHeight = paint.fontMetrics.descent - paint.fontMetrics.ascent
        canvas.drawText(icon, cx, cy + textHeight / 4f, paint)
    }
}
