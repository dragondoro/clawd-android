package dev.voomix.clawd.pet

import kotlin.math.abs
import kotlin.math.hypot

class PetPhysics(
    startX: Float,
    startY: Float,
    private val density: Float,
) {
    var x: Float = startX
        private set
    var y: Float = startY
        private set
    var velocityX: Float = 0f
        private set
    var velocityY: Float = 0f
        private set
    var isDragging: Boolean = false
        private set

    val isMoving: Boolean
        get() = !isDragging && (abs(velocityX) > STOP_SPEED || abs(velocityY) > STOP_SPEED)

    fun beginDrag() {
        isDragging = true
        velocityX = 0f
        velocityY = 0f
    }

    fun dragTo(newX: Float, newY: Float, maxX: Float, maxY: Float) {
        x = newX.coerceIn(0f, maxX.coerceAtLeast(0f))
        y = newY.coerceIn(0f, maxY.coerceAtLeast(0f))
    }

    fun fling(xVelocity: Float, yVelocity: Float) {
        isDragging = false
        val maximum = MAX_SPEED_DP * density
        val magnitude = hypot(xVelocity.toDouble(), yVelocity.toDouble()).toFloat()
        val scale = if (magnitude > maximum) maximum / magnitude else 1f
        velocityX = xVelocity * scale
        velocityY = yVelocity * scale
    }

    fun stopDrag() {
        isDragging = false
        velocityX = 0f
        velocityY = 0f
    }

    fun advance(elapsedSeconds: Float, maxX: Float, maxY: Float): Boolean {
        if (!isMoving || elapsedSeconds <= 0f) return isMoving

        val dt = elapsedSeconds.coerceAtMost(MAX_STEP_SECONDS)
        val right = maxX.coerceAtLeast(0f)
        val bottom = maxY.coerceAtLeast(0f)
        velocityY += GRAVITY_DP * density * dt
        x += velocityX * dt
        y += velocityY * dt

        if (x < 0f) {
            x = 0f
            velocityX = abs(velocityX) * BOUNCE_DAMPING
        } else if (x > right) {
            x = right
            velocityX = -abs(velocityX) * BOUNCE_DAMPING
        }

        if (y < 0f) {
            y = 0f
            velocityY = abs(velocityY) * BOUNCE_DAMPING
        } else if (y > bottom) {
            y = bottom
            velocityY = -abs(velocityY) * BOUNCE_DAMPING
        }

        if (y == bottom && abs(velocityY) < RESTING_VERTICAL_SPEED) {
            velocityY = 0f
        }
        if (y == bottom && velocityY == 0f) {
            velocityX *= GROUND_FRICTION
        }
        if (abs(velocityX) < STOP_SPEED) velocityX = 0f
        if (abs(velocityY) < STOP_SPEED) velocityY = 0f
        return isMoving
    }

    private companion object {
        const val BOUNCE_DAMPING = 0.58f
        const val GRAVITY_DP = 1_600f
        const val GROUND_FRICTION = 0.82f
        const val MAX_SPEED_DP = 2_400f
        const val MAX_STEP_SECONDS = 0.05f
        const val RESTING_VERTICAL_SPEED = 90f
        const val STOP_SPEED = 8f
    }
}
