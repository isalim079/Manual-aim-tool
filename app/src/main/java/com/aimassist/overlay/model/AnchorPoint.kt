package com.aimassist.overlay.model

import android.graphics.PointF

/** Identifies the type of a draggable anchor point in the overlay. */
enum class AnchorType(val label: String) {
    CUE_BALL("Cue Ball"),
    OBJECT_BALL("Object Ball"),
    TARGET_POCKET("Pocket")
}

/** Holds position and drag state for one anchor point during touch handling. */
data class AnchorPoint(
    val type: AnchorType,
    val position: PointF,
    val isDragging: Boolean = false,
    val radius: Float = 28f
)
