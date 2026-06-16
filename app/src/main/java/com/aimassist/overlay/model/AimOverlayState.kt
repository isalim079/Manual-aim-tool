package com.aimassist.overlay.model

import android.graphics.PointF

/**
 * Immutable snapshot of the 3 anchor positions used for drawing.
 * Updated on every drag event then invalidated on the canvas.
 */
data class AimOverlayState(
    val cueBall: PointF = PointF(300f, 800f),
    val objectBall: PointF = PointF(500f, 400f),
    val targetPocket: PointF = PointF(800f, 200f),
    val visible: Boolean = true
)
