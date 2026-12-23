package dev.voomix.clawd.pet

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class PetAction {
    RESTING,
    LOOKING_LEFT,
    LOOKING_RIGHT,
    HOPPING,
    SLEEPING,
    CELEBRATING,
}

data class PetPose(
    val action: PetAction,
    val blink: Float,
    val gazeX: Float,
    val gazeY: Float,
    val hop: Float,
    val tilt: Float,
)

class PetAnimationEngine(
    private val random: Random = Random.Default,
) {
    private var action = PetAction.RESTING
    private var actionStartedAt = 0L
    private var actionEndsAt = Long.MAX_VALUE
    private var nextActionAt = 0L
    private var blinkStartedAt = Long.MIN_VALUE
    private var nextBlinkAt = 0L
    private var initialized = false
    private var manualGazeX = 0f
    private var manualGazeY = 0f
    private var manualGazeUntil = 0L

    fun lookAt(x: Float, y: Float, nowMs: Long) {
        manualGazeX = x.coerceIn(-MAX_GAZE, MAX_GAZE)
        manualGazeY = y.coerceIn(-MAX_GAZE, MAX_GAZE)
        manualGazeUntil = nowMs + MANUAL_GAZE_DURATION_MS
    }

    fun celebrate(nowMs: Long) {
        startAction(PetAction.CELEBRATING, nowMs, CELEBRATION_DURATION_MS)
        nextActionAt = actionEndsAt + random.nextLong(MIN_IDLE_DELAY_MS, MAX_IDLE_DELAY_MS)
    }

    fun poseAt(nowMs: Long, moving: Boolean = false): PetPose {
        if (!initialized) {
            initialized = true
            nextActionAt = nowMs + FIRST_ACTION_DELAY_MS
            nextBlinkAt = nowMs + FIRST_BLINK_DELAY_MS
        }
        if (nowMs >= nextBlinkAt) {
            blinkStartedAt = nextBlinkAt
            nextBlinkAt = nowMs + random.nextLong(MIN_BLINK_DELAY_MS, MAX_BLINK_DELAY_MS)
        }

        if (action != PetAction.RESTING && nowMs >= actionEndsAt) {
            action = PetAction.RESTING
            nextActionAt = nowMs + random.nextLong(MIN_IDLE_DELAY_MS, MAX_IDLE_DELAY_MS)
        }
        if (!moving && action == PetAction.RESTING && nowMs >= nextActionAt) {
            startAutonomousAction(nowMs)
        }

        val blinkProgress = (nowMs - blinkStartedAt).toFloat() / BLINK_DURATION_MS.toFloat()
        val blink = when {
            action == PetAction.SLEEPING -> 1f
            blinkProgress !in 0f..1f -> 0f
            blinkProgress < 0.5f -> blinkProgress * 2f
            else -> (1f - blinkProgress) * 2f
        }
        val actionProgress = if (actionEndsAt == Long.MAX_VALUE) 0f else {
            ((nowMs - actionStartedAt).toFloat() / (actionEndsAt - actionStartedAt).toFloat())
                .coerceIn(0f, 1f)
        }
        val behaviorGaze = when (action) {
            PetAction.LOOKING_LEFT -> -0.65f
            PetAction.LOOKING_RIGHT -> 0.65f
            else -> 0f
        }
        val gazeOverrideActive = nowMs < manualGazeUntil
        val hop = if (action == PetAction.HOPPING || action == PetAction.CELEBRATING) {
            sin(actionProgress.toDouble() * PI).toFloat()
        } else {
            0f
        }

        return PetPose(
            action = action,
            blink = blink.coerceIn(0f, 1f),
            gazeX = if (gazeOverrideActive) manualGazeX else behaviorGaze,
            gazeY = if (gazeOverrideActive) manualGazeY else 0f,
            hop = hop,
            tilt = when (action) {
                PetAction.LOOKING_LEFT -> -4f
                PetAction.LOOKING_RIGHT -> 4f
                PetAction.CELEBRATING -> sin(actionProgress.toDouble() * 2.0 * PI).toFloat() * 7f
                else -> 0f
            },
        )
    }

    fun nextUpdateDelayMs(nowMs: Long, moving: Boolean): Long {
        val blinkActive = nowMs - blinkStartedAt in 0 until BLINK_DURATION_MS
        if (moving || action == PetAction.HOPPING || action == PetAction.CELEBRATING || blinkActive) {
            return FRAME_INTERVAL_MS
        }

        val nextEvent = minOf(
            nextBlinkAt,
            if (action == PetAction.RESTING) nextActionAt else actionEndsAt,
            if (nowMs < manualGazeUntil) manualGazeUntil else Long.MAX_VALUE,
        )
        return (nextEvent - nowMs).coerceAtLeast(1L)
    }

    private fun startAutonomousAction(nowMs: Long) {
        when (random.nextInt(4)) {
            0 -> startAction(PetAction.LOOKING_LEFT, nowMs, LOOK_DURATION_MS)
            1 -> startAction(PetAction.LOOKING_RIGHT, nowMs, LOOK_DURATION_MS)
            2 -> startAction(PetAction.HOPPING, nowMs, HOP_DURATION_MS)
            else -> startAction(PetAction.SLEEPING, nowMs, SLEEP_DURATION_MS)
        }
    }

    private fun startAction(action: PetAction, nowMs: Long, durationMs: Long) {
        this.action = action
        actionStartedAt = nowMs
        actionEndsAt = nowMs + durationMs
    }

    private companion object {
        const val BLINK_DURATION_MS = 190L
        const val CELEBRATION_DURATION_MS = 900L
        const val FIRST_ACTION_DELAY_MS = 5_000L
        const val FIRST_BLINK_DELAY_MS = 1_200L
        const val FRAME_INTERVAL_MS = 16L
        const val HOP_DURATION_MS = 560L
        const val LOOK_DURATION_MS = 850L
        const val MANUAL_GAZE_DURATION_MS = 1_400L
        const val MAX_GAZE = 0.8f
        const val MAX_IDLE_DELAY_MS = 12_000L
        const val MAX_BLINK_DELAY_MS = 5_600L
        const val MIN_IDLE_DELAY_MS = 4_000L
        const val MIN_BLINK_DELAY_MS = 3_000L
        const val SLEEP_DURATION_MS = 4_000L
    }
}
