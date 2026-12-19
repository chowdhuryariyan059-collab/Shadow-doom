package com.example.game.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Kotlin equivalent of Unity's CharacterController-based PlayerMovement script,
 * adapted for Shadow arhan MAX's native OpenGL ES 2.0 3D engine.
 *
 * Includes:
 * - Forward/right basis movement from camera yaw
 * - Diagonal input normalization so strafing + forward isn't faster
 * - Realistic gravity (-9.81f * gravityScale) with proper ground velocity reset
 * - Collision resolution against world buildings, rocks, and energy shields
 */
class PlayerMovementController(
    var speed: Float = 5.0f,
    var gravity: Float = -9.81f,
    var gravityScale: Float = 2.0f,
    var jumpHeight: Float = 1.9f,
    var capsuleRadius: Float = 0.72f
) {
    var velocityY: Float = 0f
        private set
    var isGrounded: Boolean = true
        private set

    private val collisionScratch = FloatArray(2)

    fun resetVerticalVelocity() {
        velocityY = 0f
        isGrounded = true
    }

    fun tryJump(): Boolean {
        if (!isGrounded) return false
        val effectiveGravity = kotlin.math.abs(gravity * gravityScale)
        velocityY = sqrt(2f * effectiveGravity * jumpHeight)
        isGrounded = false
        return true
    }

    /**
     * Advances player position along horizontal move vector and vertical gravity,
     * resolving terrain height and world collisions in-place.
     */
    fun move(
        fighter: Fighter,
        world: IslandWorld,
        inputRight: Float,
        inputForward: Float,
        yawRad: Float,
        speedMultiplier: Float,
        dt: Float
    ): Float {
        // Transform input into camera-relative horizontal basis (mirrors transform.right * x + transform.forward * z)
        val fwdX = -sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        var mx = rightX * inputRight + fwdX * inputForward
        var mz = rightZ * inputRight + fwdZ * inputForward
        val rawMag = sqrt(mx * mx + mz * mz)
        if (rawMag > 1f) {
            mx /= rawMag
            mz /= rawMag
        }

        val currentSpeed = speed * speedMultiplier
        val targetX = fighter.x + mx * currentSpeed * dt
        val targetZ = fighter.z + mz * currentSpeed * dt

        world.resolveCollision(targetX, targetZ, fighter.y, capsuleRadius, collisionScratch)
        fighter.x = collisionScratch[0]
        fighter.z = collisionScratch[1]
        fighter.yawRad = yawRad

        // Apply gravity and reset velocity when grounded to prevent infinite downward accumulation
        val groundY = world.terrainHeight(fighter.x, fighter.z)
        if (isGrounded && velocityY < 0f) {
            velocityY = -2f
        }
        velocityY += (gravity * gravityScale) * dt
        fighter.y += velocityY * dt

        if (fighter.y <= groundY) {
            fighter.y = groundY
            velocityY = 0f
            isGrounded = true
        } else {
            isGrounded = false
        }
        fighter.vy = velocityY

        return rawMag.coerceAtMost(1f)
    }
}
