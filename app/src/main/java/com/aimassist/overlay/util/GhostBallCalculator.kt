package com.aimassist.overlay.util

import android.graphics.PointF
import kotlin.math.sqrt

/**
 * Represents the result of a ghost-ball pool physics calculation.
 *
 * @param ghostBallCenter  Where the cue ball must pass through to strike the object ball correctly.
 * @param contactPoint     Exact point on the object ball where the cue ball makes contact.
 * @param aimDirection     Normalized vector from cue ball toward the ghost ball.
 */
data class GhostBallResult(
    val ghostBallCenter: PointF,
    val contactPoint: PointF,
    val aimDirection: PointF
)

/**
 * Calculates the ghost-ball position and contact point using standard pool-physics geometry.
 *
 * ## Geometry overview
 * ```
 *   CB ────→ GB ──→ OB ──→ TP
 *                  (contact)
 * ```
 * The ghost ball (GB) sits 2*R behind the object ball (OB) on the line TP→OB.
 * When the cue ball (CB) rolls through GB's position, it strikes OB at the contact
 * point and sends OB toward the target pocket (TP).
 */
object GhostBallCalculator {

    /** Default ball radius in screen pixels — proportionally sized for typical phone displays. */
    private const val DEFAULT_BALL_RADIUS = 28f

    /**
     * Compute ghost-ball position from three movable anchor points.
     *
     * @param cueBall     Position of the cue ball anchor.
     * @param objectBall  Position of the object ball anchor.
     * @param targetPocket Position of the target pocket anchor.
     * @param ballRadius   Radius of the balls in screen pixels.
     * @return [GhostBallResult] with the ghost-ball center, contact point, and aim direction.
     */
    fun calculate(
        cueBall: PointF,
        objectBall: PointF,
        targetPocket: PointF,
        ballRadius: Float = DEFAULT_BALL_RADIUS
    ): GhostBallResult {
        // Direction from object ball to target pocket
        val dxToPocket = targetPocket.x - objectBall.x
        val dyToPocket = targetPocket.y - objectBall.y
        val distToPocket = sqrt(dxToPocket * dxToPocket + dyToPocket * dyToPocket)

        // If the pocket is placed on top of the object ball, fall back to a default direction.
        val (dirX, dirY) = if (distToPocket < 0.001f) {
            1f to 0f
        } else {
            dxToPocket / distToPocket to dyToPocket / distToPocket
        }

        // Contact point on the object ball: opposite to the pocket direction.
        val contactPoint = PointF(
            objectBall.x - dirX * ballRadius,
            objectBall.y - dirY * ballRadius
        )

        // Ghost ball center: 2 * ballRadius behind the object ball.
        val ghostBallCenter = PointF(
            objectBall.x - dirX * ballRadius * 2f,
            objectBall.y - dirY * ballRadius * 2f
        )

        // Aim direction from cue ball toward ghost ball.
        val aimDx = ghostBallCenter.x - cueBall.x
        val aimDy = ghostBallCenter.y - cueBall.y
        val aimDist = sqrt(aimDx * aimDx + aimDy * aimDy)

        val aimDirection = if (aimDist < 0.001f) {
            PointF(1f, 0f)
        } else {
            PointF(aimDx / aimDist, aimDy / aimDist)
        }

        return GhostBallResult(
            ghostBallCenter = ghostBallCenter,
            contactPoint = contactPoint,
            aimDirection = aimDirection
        )
    }
}
