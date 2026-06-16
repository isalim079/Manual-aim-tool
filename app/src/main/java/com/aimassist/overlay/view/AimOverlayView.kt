package com.aimassist.overlay.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View
import com.aimassist.overlay.model.AnchorType
import com.aimassist.overlay.model.AimOverlayState
import com.aimassist.overlay.util.GhostBallCalculator
import com.aimassist.overlay.util.GhostBallResult

/**
 * Full-screen transparent overlay that renders three draggable anchor points
 * (Cue Ball, Object Ball, Target Pocket) and the calculated aim geometry.
 *
 * Touch handling is disabled when [locked] is true — the View returns false
 * for every touch so events fall through to the game beneath.  The actual
 * lock/unlock toggle lives in [ControlBubbleView] which runs in a separate
 * small window and is always interactive.
 */
class AimOverlayView(context: Context) : View(context) {

    var state: AimOverlayState = AimOverlayState()
        set(value) {
            field = clampState(value)
            invalidate()
        }

    /** When true all touches are ignored and pass through to the game. */
    var locked: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (value) resetDragState()
                invalidate()
            }
        }

    var onCloseRequested: (() -> Unit)? = null
    var onLockRequested: ((Boolean) -> Unit)? = null

    // ── Geometry ──────────────────────────────────────────────────────────────────
    private val ballRadius = 40f
    private val hitRadius = ballRadius * 1.8f

    // ── Paints ──────────────────────────────────────────────────────────────────
    private val cueFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(200, 255, 255, 255)
    }
    private val cueStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.argb(255, 255, 255, 255)
    }

    private val objectFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(200, 255, 60, 60)
    }
    private val objectStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.argb(255, 255, 60, 60)
    }

    private val pocketFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(200, 60, 220, 60)
    }
    private val pocketStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.argb(255, 60, 220, 60)
    }

    private val aimLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.argb(230, 255, 235, 80)
    }

    private val ghostBallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        pathEffect = DashPathEffect(floatArrayOf(14f, 8f), 0f)
        color = Color.argb(210, 255, 235, 80)
    }

    private val contactDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(255, 255, 200, 40)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 28f
        isFakeBoldText = true
        setShadowLayer(5f, 1f, 1f, Color.BLACK)
    }

    // ── Drag tracking ───────────────────────────────────────────────────────────
    private var activeAnchor: AnchorType? = null
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f

    // ── Auto-lock ───────────────────────────────────────────────────────────────
    private var autoLockRunnable: Runnable? = null
    private val autoLockDelayMs = 5000L

    // ── Touch handling ──────────────────────────────────────────────────────────

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (locked) return false

        val x = event.x
        val y = event.y

        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val handled = handleDown(x, y)
                if (handled) cancelAutoLock()
                handled
            }
            MotionEvent.ACTION_MOVE -> handleMove(x, y)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasDragging = activeAnchor != null
                activeAnchor = null
                if (wasDragging) scheduleAutoLock()
                wasDragging
            }
            else -> false
        }
    }

    private fun handleDown(x: Float, y: Float): Boolean {
        for (anchor in listOf(AnchorType.CUE_BALL, AnchorType.OBJECT_BALL, AnchorType.TARGET_POCKET)) {
            val pos = getAnchorPosition(anchor)
            val dx = x - pos.x
            val dy = y - pos.y
            if ((dx * dx + dy * dy) <= hitRadius * hitRadius) {
                activeAnchor = anchor
                dragOffsetX = pos.x - x
                dragOffsetY = pos.y - y
                return true
            }
        }
        return false
    }

    private fun handleMove(x: Float, y: Float): Boolean {
        val anchor = activeAnchor ?: return false
        val newPos = PointF(x + dragOffsetX, y + dragOffsetY)
        state = when (anchor) {
            AnchorType.CUE_BALL -> state.copy(cueBall = newPos)
            AnchorType.OBJECT_BALL -> state.copy(objectBall = newPos)
            AnchorType.TARGET_POCKET -> state.copy(targetPocket = newPos)
        }
        return true
    }

    // ── Drawing ─────────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!state.visible) return

        val ghostResult = GhostBallCalculator.calculate(
            cueBall = state.cueBall,
            objectBall = state.objectBall,
            targetPocket = state.targetPocket,
            ballRadius = ballRadius
        )

        drawAimLine(canvas, ghostResult)

        canvas.drawCircle(
            ghostResult.ghostBallCenter.x,
            ghostResult.ghostBallCenter.y,
            ballRadius,
            ghostBallPaint
        )

        canvas.drawCircle(
            ghostResult.contactPoint.x,
            ghostResult.contactPoint.y,
            7f,
            contactDotPaint
        )

        canvas.drawLine(
            state.objectBall.x, state.objectBall.y,
            state.targetPocket.x, state.targetPocket.y,
            aimLinePaint
        )

        drawAnchor(canvas, AnchorType.CUE_BALL, cueFillPaint, cueStrokePaint)
        drawAnchor(canvas, AnchorType.OBJECT_BALL, objectFillPaint, objectStrokePaint)
        drawAnchor(canvas, AnchorType.TARGET_POCKET, pocketFillPaint, pocketStrokePaint)
    }

    private fun drawAimLine(canvas: Canvas, result: GhostBallResult) {
        val dir = result.aimDirection
        val start = state.cueBall
        val extendLength = maxOf(width.toFloat(), height.toFloat()) * 2f

        val endX = start.x + dir.x * extendLength
        val endY = start.y + dir.y * extendLength
        val backX = start.x - dir.x * extendLength
        val backY = start.y - dir.y * extendLength
        val ghostCenter = result.ghostBallCenter

        canvas.drawLine(start.x, start.y, ghostCenter.x, ghostCenter.y, aimLinePaint)

        val dashedAim = Paint(aimLinePaint).apply {
            pathEffect = DashPathEffect(floatArrayOf(18f, 10f), 0f)
        }
        canvas.drawLine(ghostCenter.x, ghostCenter.y, endX, endY, dashedAim)

        val faintPaint = Paint(aimLinePaint).apply { alpha = 70 }
        canvas.drawLine(backX, backY, start.x, start.y, faintPaint)
    }

    private fun drawAnchor(
        canvas: Canvas,
        type: AnchorType,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val pos = getAnchorPosition(type)
        canvas.drawCircle(pos.x, pos.y, ballRadius, fillPaint)
        canvas.drawCircle(pos.x, pos.y, ballRadius, strokePaint)

        val label = when (type) {
            AnchorType.CUE_BALL -> "CB"
            AnchorType.OBJECT_BALL -> "OB"
            AnchorType.TARGET_POCKET -> "P"
        }
        val textWidth = labelPaint.measureText(label)
        canvas.drawText(label, pos.x - textWidth / 2f, pos.y + 10f, labelPaint)
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────

    private fun getAnchorPosition(type: AnchorType): PointF = when (type) {
        AnchorType.CUE_BALL -> state.cueBall
        AnchorType.OBJECT_BALL -> state.objectBall
        AnchorType.TARGET_POCKET -> state.targetPocket
    }

    private fun clampState(s: AimOverlayState): AimOverlayState {
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        return s.copy(
            cueBall = clampPoint(s.cueBall, w, h),
            objectBall = clampPoint(s.objectBall, w, h),
            targetPocket = clampPoint(s.targetPocket, w, h)
        )
    }

    private fun clampPoint(p: PointF, w: Float, h: Float): PointF =
        PointF(p.x.coerceIn(ballRadius, w - ballRadius), p.y.coerceIn(ballRadius, h - ballRadius))

    private fun scheduleAutoLock() {
        autoLockRunnable?.let { removeCallbacks(it) }
        autoLockRunnable = Runnable { onLockRequested?.invoke(true) }
        postDelayed(autoLockRunnable, autoLockDelayMs)
    }

    private fun cancelAutoLock() {
        autoLockRunnable?.let { removeCallbacks(it) }
        autoLockRunnable = null
    }

    private fun resetDragState() {
        activeAnchor = null
        cancelAutoLock()
    }
}
