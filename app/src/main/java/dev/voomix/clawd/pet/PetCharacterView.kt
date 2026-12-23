package dev.voomix.clawd.pet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.hypot
import kotlin.math.roundToInt

class PetCharacterView(
    context: Context,
    private val windowManager: WindowManager,
    startX: Int,
    startY: Int,
    sizeDp: Int,
    private val onOpenSettings: () -> Unit,
) : View(context) {
    private val density = resources.displayMetrics.density
    private var widthDp = sizeDp
    private var heightDp = (sizeDp * 1.12f).roundToInt()
    private val physics = PetPhysics(startX.toFloat(), startY.toFloat(), density)
    private val animation = PetAnimationEngine()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodyGradient = LinearGradient(
        32f,
        26f,
        72f,
        100f,
        BODY_HIGHLIGHT,
        BODY_SHADOW,
        Shader.TileMode.CLAMP,
    )
    private val path = Path()
    private var velocityTracker: VelocityTracker? = null
    private var downRawX = 0f
    private var downRawY = 0f
    private var startWindowX = 0
    private var startWindowY = 0
    private var hasDragged = false
    private var lastFrameAt = SystemClock.uptimeMillis()
    private var frameScheduled = false
    private var pose = animation.poseAt(lastFrameAt)

    private val frameRunnable = object : Runnable {
        override fun run() {
            frameScheduled = false
            val now = SystemClock.uptimeMillis()
            val elapsed = (now - lastFrameAt).coerceAtLeast(0L).toFloat() / 1_000f
            lastFrameAt = now
            if (physics.isMoving) {
                physics.advance(elapsed, maximumX(), maximumY())
                updateWindowPosition()
            }
            pose = animation.poseAt(now, physics.isMoving)
            invalidate()
            scheduleFrame(now)
        }
    }

    init {
        layoutParams = WindowManager.LayoutParams(
            dp(widthDp),
            dp(heightDp),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            x = startX
            y = startY
        }
        isClickable = true
        contentDescription = "Floating Clawd pet. Drag to move, tap to open settings."
        scheduleFrame(lastFrameAt)
    }

    fun celebrate() {
        val now = SystemClock.uptimeMillis()
        animation.celebrate(now)
        pose = animation.poseAt(now, physics.isMoving)
        invalidate()
        scheduleFrame(now)
    }

    fun resize(sizeDp: Int) {
        widthDp = sizeDp
        heightDp = (sizeDp * 1.12f).roundToInt()
        params.width = dp(widthDp)
        params.height = dp(heightDp)
        requestLayout()
        windowManager.updateViewLayout(this, params)
        post {
            physics.dragTo(physics.x, physics.y, maximumX(), maximumY())
            updateWindowPosition()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scaleX = width / CANVAS_WIDTH
        val scaleY = height / CANVAS_HEIGHT
        canvas.save()
        canvas.scale(scaleX, scaleY)
        canvas.translate(0f, pose.hop * -10f)
        canvas.rotate(pose.tilt, 50f, 66f)
        drawPet(canvas, pose)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downRawX = event.rawX
                downRawY = event.rawY
                startWindowX = params.x
                startWindowY = params.y
                hasDragged = false
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().also { it.addMovement(event) }
                updateGaze(event.x, event.y)
                scheduleFrame(SystemClock.uptimeMillis())
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                updateGaze(event.x, event.y)
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!hasDragged && hypot(dx.toDouble(), dy.toDouble()) > touchSlop.toDouble()) {
                    hasDragged = true
                    physics.beginDrag()
                }
                if (hasDragged) {
                    physics.dragTo(
                        startWindowX + dx,
                        startWindowY + dy,
                        maximumX(),
                        maximumY(),
                    )
                    updateWindowPosition()
                }
                scheduleFrame(SystemClock.uptimeMillis())
                return true
            }

            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(event)
                if (hasDragged) {
                    velocityTracker?.computeCurrentVelocity(1_000, MAX_FLING_SPEED * density)
                    val tracker = velocityTracker
                    physics.fling(
                        tracker?.xVelocity ?: 0f,
                        tracker?.yVelocity ?: 0f,
                    )
                    lastFrameAt = SystemClock.uptimeMillis()
                    scheduleFrame(lastFrameAt)
                } else {
                    performClick()
                }
                recycleVelocityTracker()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                physics.stopDrag()
                recycleVelocityTracker()
                scheduleFrame(SystemClock.uptimeMillis())
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        onOpenSettings()
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(frameRunnable)
        frameScheduled = false
        recycleVelocityTracker()
        super.onDetachedFromWindow()
    }

    private val params: WindowManager.LayoutParams
        get() = layoutParams as WindowManager.LayoutParams

    private fun updateGaze(touchX: Float, touchY: Float) {
        animation.lookAt(
            x = (touchX / width.coerceAtLeast(1) - 0.5f) * 1.5f,
            y = (touchY / height.coerceAtLeast(1) - 0.5f) * 1.5f,
            nowMs = SystemClock.uptimeMillis(),
        )
        pose = animation.poseAt(SystemClock.uptimeMillis(), physics.isMoving)
        invalidate()
    }

    private fun scheduleFrame(now: Long) {
        if (frameScheduled) removeCallbacks(frameRunnable)
        val delay = animation.nextUpdateDelayMs(now, physics.isMoving)
        frameScheduled = true
        postDelayed(frameRunnable, delay)
    }

    private fun maximumX(): Float = (screenWidth() - width).coerceAtLeast(0).toFloat()

    private fun maximumY(): Float = (screenHeight() - height).coerceAtLeast(0).toFloat()

    private fun screenWidth(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowManager.currentWindowMetrics.bounds.width()
    } else {
        resources.displayMetrics.widthPixels
    }

    private fun screenHeight(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowManager.currentWindowMetrics.bounds.height()
    } else {
        resources.displayMetrics.heightPixels
    }

    private fun updateWindowPosition() {
        params.x = physics.x.roundToInt()
        params.y = physics.y.roundToInt()
        windowManager.updateViewLayout(this, params)
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun drawPet(canvas: Canvas, currentPose: PetPose) {
        bodyPaint.color = Color.argb(45, 28, 20, 19)
        canvas.drawOval(13f, 99f, 87f, 108f, bodyPaint)

        path.reset()
        path.moveTo(20f, 72f)
        path.cubicTo(5f, 63f, 11f, 49f, 23f, 58f)
        bodyPaint.color = TAIL_COLOR
        bodyPaint.style = Paint.Style.STROKE
        bodyPaint.strokeWidth = 6f
        bodyPaint.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(path, bodyPaint)
        bodyPaint.style = Paint.Style.FILL

        path.reset()
        path.moveTo(24f, 39f)
        path.cubicTo(20f, 15f, 34f, 21f, 41f, 31f)
        path.cubicTo(47f, 28f, 54f, 28f, 60f, 31f)
        path.cubicTo(72f, 14f, 84f, 18f, 77f, 43f)
        path.cubicTo(92f, 66f, 82f, 94f, 66f, 98f)
        path.cubicTo(50f, 103f, 28f, 98f, 20f, 86f)
        path.cubicTo(12f, 73f, 15f, 53f, 24f, 39f)
        path.close()
        bodyPaint.shader = bodyGradient
        canvas.drawPath(path, bodyPaint)
        bodyPaint.shader = null

        drawFace(canvas, currentPose)
        if (currentPose.action == PetAction.CELEBRATING) drawSparkles(canvas)
    }

    private fun drawFace(canvas: Canvas, currentPose: PetPose) {
        val eyeY = 59f - currentPose.hop * 1.5f
        val leftEyeX = 38f
        val rightEyeX = 62f
        val eyeOffsetX = currentPose.gazeX * 3.5f
        val eyeOffsetY = currentPose.gazeY * 2.5f
        val isSleeping = currentPose.action == PetAction.SLEEPING

        detailPaint.color = CHEEK_COLOR
        canvas.drawOval(23f, 68f, 35f, 73f, detailPaint)
        canvas.drawOval(65f, 68f, 77f, 73f, detailPaint)

        if (isSleeping || currentPose.blink > 0.82f) {
            detailPaint.color = FACE_COLOR
            detailPaint.style = Paint.Style.STROKE
            detailPaint.strokeWidth = 2.8f
            detailPaint.strokeCap = Paint.Cap.ROUND
            canvas.drawArc(leftEyeX - 5f, eyeY - 2f, leftEyeX + 5f, eyeY + 4f, 10f, 160f, false, detailPaint)
            canvas.drawArc(rightEyeX - 5f, eyeY - 2f, rightEyeX + 5f, eyeY + 4f, 10f, 160f, false, detailPaint)
            detailPaint.style = Paint.Style.FILL
        } else {
            val eyeScale = 1f - currentPose.blink.coerceIn(0f, 1f)
            detailPaint.color = Color.WHITE
            canvas.drawOval(leftEyeX - 5.2f, eyeY - 6f, leftEyeX + 5.2f, eyeY + 6f * eyeScale, detailPaint)
            canvas.drawOval(rightEyeX - 5.2f, eyeY - 6f, rightEyeX + 5.2f, eyeY + 6f * eyeScale, detailPaint)

            detailPaint.color = PUPIL_COLOR
            canvas.drawCircle(leftEyeX + eyeOffsetX, eyeY + eyeOffsetY, 3.3f, detailPaint)
            canvas.drawCircle(rightEyeX + eyeOffsetX, eyeY + eyeOffsetY, 3.3f, detailPaint)
            detailPaint.color = Color.WHITE
            canvas.drawCircle(leftEyeX + eyeOffsetX - 1f, eyeY + eyeOffsetY - 1f, 1f, detailPaint)
            canvas.drawCircle(rightEyeX + eyeOffsetX - 1f, eyeY + eyeOffsetY - 1f, 1f, detailPaint)
        }

        detailPaint.color = FACE_COLOR
        canvas.drawCircle(49f, 69f, 2.1f, detailPaint)
        detailPaint.style = Paint.Style.STROKE
        detailPaint.strokeWidth = 1.8f
        detailPaint.strokeCap = Paint.Cap.ROUND
        path.reset()
        path.moveTo(49f, 71f)
        path.quadTo(50f, 75f, 53f, 72f)
        canvas.drawPath(path, detailPaint)
        detailPaint.style = Paint.Style.FILL
    }

    private fun drawSparkles(canvas: Canvas) {
        detailPaint.color = SPARKLE_COLOR
        canvas.drawCircle(14f, 38f, 2.4f, detailPaint)
        canvas.drawCircle(86f, 49f, 2f, detailPaint)
        canvas.drawCircle(81f, 25f, 1.5f, detailPaint)
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private companion object {
        const val CANVAS_HEIGHT = 112f
        const val CANVAS_WIDTH = 100f
        const val MAX_FLING_SPEED = 2_400f
        const val BODY_HIGHLIGHT = 0xFFE88B65.toInt()
        const val BODY_SHADOW = 0xFFC65348.toInt()
        const val CHEEK_COLOR = 0x66F58D83
        const val FACE_COLOR = 0xFF3D2927.toInt()
        const val PUPIL_COLOR = 0xFF2C1C1B.toInt()
        const val SPARKLE_COLOR = 0xFFFFD693.toInt()
        const val TAIL_COLOR = 0xFFC95D4E.toInt()
    }
}
