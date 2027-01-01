package com.aistudio.occollection.ui.ocroom

import androidx.compose.ui.geometry.Offset
import com.aistudio.occollection.shimeji.ShimejiAnimState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Autonomous & user-steered behavior states for the transparent OC character
 * living inside the interactive Stardew-style room world.
 */
enum class LivingRoomBehavior {
    IDLE_BREATHE,
    STROLL,
    SIT_CHILL,
    HAPPY_HOP,
    SPIN_PLAY,
    CUSTOM_IDLE,
}

data class LivingRoomMascotState(
    val xFrac: Float = 0.48f,
    val yFrac: Float = 0.72f,
    val targetXFrac: Float = 0.48f,
    val targetYFrac: Float = 0.72f,
    val facingRight: Boolean = true,
    val behavior: LivingRoomBehavior = LivingRoomBehavior.IDLE_BREATHE,
    val animTimerSec: Float = 0f,
    val behaviorTimerSec: Float = 3.2f,
    val hopOffsetNorm: Float = 0f, // 0 = standing on floor, >0 = airborne height fraction
    val hopVelNorm: Float = 0f,
    val landSquash: Float = 0f, // brief squash intensity after landing
    val bubbleSymbol: String? = null, // minimal floating symbol: "♪", "...", "❤"
    val bubbleTimerSec: Float = 0f,
    val floorRipplePos: Offset? = null,
    val floorRippleAgeSec: Float = 1f,
    val pendingSnackId: String? = null,
    val pendingFurnitureId: String? = null,
    val activeCustomIdleId: String? = null,
    val arrivedSnackId: String? = null,
    val arrivedFurnitureId: String? = null,
) {
    val mappedShimejiState: ShimejiAnimState
        get() =
            when (behavior) {
                LivingRoomBehavior.STROLL -> ShimejiAnimState.WALK
                LivingRoomBehavior.SIT_CHILL -> ShimejiAnimState.SIT_SWING_LEGS
                LivingRoomBehavior.HAPPY_HOP ->
                    if (hopOffsetNorm > 0.015f) ShimejiAnimState.JUMP else ShimejiAnimState.LAND
                LivingRoomBehavior.SPIN_PLAY -> ShimejiAnimState.IDLE_SPIN
                LivingRoomBehavior.IDLE_BREATHE,
                LivingRoomBehavior.CUSTOM_IDLE,
                -> ShimejiAnimState.STAND
            }
}

/**
 * Pure simulation stepper for the living-room OC mascot inside the larger virtual room world.
 * Keeps floor bounds inside the walkable cottage floor zone and supports 360-degree joystick steering
 * as well as walking to floor spots, table snacks, and room furniture.
 */
object LivingRoomMascotStepper {
    const val MIN_X_FRAC = 0.08f
    const val MAX_X_FRAC = 0.92f
    const val MIN_Y_FRAC = 0.50f
    const val MAX_Y_FRAC = 0.92f
    private const val WALK_SPEED_FRAC = 0.22f
    private const val JOYSTICK_SPEED_FRAC = 0.28f
    private const val HOP_GRAVITY = 2.65f
    private const val HOP_IMPULSE = 0.74f

    fun step(
        state: LivingRoomMascotState,
        dt: Float,
        customIdleIds: List<String> = emptyList(),
        joystickDir: Offset = Offset.Zero,
        random: Random = Random.Default,
    ): LivingRoomMascotState {
        var s =
            state.copy(
                animTimerSec = state.animTimerSec + dt,
                behaviorTimerSec = state.behaviorTimerSec - dt,
                bubbleTimerSec = (state.bubbleTimerSec - dt).coerceAtLeast(0f),
                floorRippleAgeSec = state.floorRippleAgeSec + dt,
                landSquash = (state.landSquash - dt * 3.8f).coerceAtLeast(0f),
                arrivedSnackId = null,
                arrivedFurnitureId = null,
            )

        if (s.bubbleTimerSec <= 0f && s.bubbleSymbol != null) {
            s = s.copy(bubbleSymbol = null)
        }
        if (s.floorRippleAgeSec > 0.65f && s.floorRipplePos != null) {
            s = s.copy(floorRipplePos = null)
        }

        val joyMag = hypot(joystickDir.x.toDouble(), joystickDir.y.toDouble()).toFloat()
        if (joyMag > 0.08f) {
            return moveByJoystick(s, joystickDir.x, joystickDir.y, dt)
        }

        when (s.behavior) {
            LivingRoomBehavior.STROLL -> {
                val dx = s.targetXFrac - s.xFrac
                val dy = s.targetYFrac - s.yFrac
                val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (dist <= 0.02f) {
                    val arrivedSnack = s.pendingSnackId
                    val arrivedFurn = s.pendingFurnitureId
                    val arriveBubble =
                        when {
                            arrivedSnack != null -> "❤"
                            arrivedFurn != null -> "✨"
                            random.nextFloat() < 0.35f -> "♪"
                            else -> null
                        }
                    s =
                        s.copy(
                            xFrac = s.targetXFrac.coerceIn(MIN_X_FRAC, MAX_X_FRAC),
                            yFrac = s.targetYFrac.coerceIn(MIN_Y_FRAC, MAX_Y_FRAC),
                            behavior = LivingRoomBehavior.IDLE_BREATHE,
                            behaviorTimerSec = 3.8f + random.nextFloat() * 3.4f,
                            bubbleSymbol = arriveBubble ?: s.bubbleSymbol,
                            bubbleTimerSec = if (arriveBubble != null) 2.2f else s.bubbleTimerSec,
                            pendingSnackId = null,
                            pendingFurnitureId = null,
                            arrivedSnackId = arrivedSnack,
                            arrivedFurnitureId = arrivedFurn,
                            activeCustomIdleId = null,
                        )
                } else {
                    val stepDist = (WALK_SPEED_FRAC * dt).coerceAtMost(dist)
                    val nx = (s.xFrac + (dx / dist) * stepDist).coerceIn(MIN_X_FRAC, MAX_X_FRAC)
                    val ny = (s.yFrac + (dy / dist) * stepDist).coerceIn(MIN_Y_FRAC, MAX_Y_FRAC)
                    val nextFacing = if (abs(dx) > 0.006f) dx > 0f else s.facingRight
                    s = s.copy(xFrac = nx, yFrac = ny, facingRight = nextFacing)
                }
            }
            LivingRoomBehavior.HAPPY_HOP -> {
                var nextH = s.hopOffsetNorm + s.hopVelNorm * dt
                var nextV = s.hopVelNorm - HOP_GRAVITY * dt
                if (nextH <= 0f) {
                    nextH = 0f
                    nextV = 0f
                    s =
                        s.copy(
                            hopOffsetNorm = 0f,
                            hopVelNorm = 0f,
                            landSquash = 1f,
                            behavior = LivingRoomBehavior.IDLE_BREATHE,
                            behaviorTimerSec = 4.2f + random.nextFloat() * 3.0f,
                            activeCustomIdleId = null,
                        )
                } else {
                    s = s.copy(hopOffsetNorm = nextH, hopVelNorm = nextV)
                }
            }
            LivingRoomBehavior.IDLE_BREATHE,
            LivingRoomBehavior.SIT_CHILL,
            LivingRoomBehavior.SPIN_PLAY,
            LivingRoomBehavior.CUSTOM_IDLE,
            -> {
                if (s.behaviorTimerSec <= 0f) {
                    s = chooseNextAutonomousBehavior(s, customIdleIds, random)
                }
            }
        }
        return s
    }

    fun moveByJoystick(
        state: LivingRoomMascotState,
        dirX: Float,
        dirY: Float,
        dt: Float,
    ): LivingRoomMascotState {
        val mag = hypot(dirX.toDouble(), dirY.toDouble()).toFloat().coerceAtLeast(1e-4f)
        val clampedMag = mag.coerceAtMost(1f)
        val nx = (state.xFrac + (dirX / mag) * clampedMag * JOYSTICK_SPEED_FRAC * dt).coerceIn(MIN_X_FRAC, MAX_X_FRAC)
        val ny = (state.yFrac + (dirY / mag) * clampedMag * JOYSTICK_SPEED_FRAC * dt).coerceIn(MIN_Y_FRAC, MAX_Y_FRAC)
        val nextFacing = if (abs(dirX) > 0.06f) dirX > 0f else state.facingRight
        return state.copy(
            xFrac = nx,
            yFrac = ny,
            targetXFrac = nx,
            targetYFrac = ny,
            facingRight = nextFacing,
            behavior = LivingRoomBehavior.STROLL,
            behaviorTimerSec = 2.6f,
            hopOffsetNorm = 0f,
            hopVelNorm = 0f,
            pendingSnackId = null,
            pendingFurnitureId = null,
            activeCustomIdleId = null,
        )
    }

    fun walkToFloorPoint(
        state: LivingRoomMascotState,
        xFrac: Float,
        yFrac: Float,
        snackId: String? = null,
        furnitureId: String? = null,
    ): LivingRoomMascotState {
        val tx = xFrac.coerceIn(MIN_X_FRAC, MAX_X_FRAC)
        val ty = yFrac.coerceIn(MIN_Y_FRAC, MAX_Y_FRAC)
        return state.copy(
            targetXFrac = tx,
            targetYFrac = ty,
            facingRight = if (abs(tx - state.xFrac) > 0.01f) tx > state.xFrac else state.facingRight,
            behavior = LivingRoomBehavior.STROLL,
            hopOffsetNorm = 0f,
            hopVelNorm = 0f,
            floorRipplePos = if (furnitureId == null) Offset(tx, ty) else null,
            floorRippleAgeSec = 0f,
            pendingSnackId = snackId,
            pendingFurnitureId = furnitureId,
            activeCustomIdleId = null,
        )
    }

    fun triggerHappyHop(
        state: LivingRoomMascotState,
        symbol: String = "❤",
    ): LivingRoomMascotState =
        state.copy(
            behavior = LivingRoomBehavior.HAPPY_HOP,
            hopOffsetNorm = maxOf(state.hopOffsetNorm, 0.005f),
            hopVelNorm = HOP_IMPULSE,
            bubbleSymbol = symbol,
            bubbleTimerSec = 2.0f,
            pendingSnackId = null,
            pendingFurnitureId = null,
            activeCustomIdleId = null,
        )

    private fun chooseNextAutonomousBehavior(
        s: LivingRoomMascotState,
        customIdleIds: List<String>,
        random: Random,
    ): LivingRoomMascotState {
        val roll = random.nextFloat()
        if (customIdleIds.isNotEmpty() && roll < 0.28f) {
            val picked = customIdleIds.random(random)
            return s.copy(
                behavior = LivingRoomBehavior.CUSTOM_IDLE,
                behaviorTimerSec = 4.0f + random.nextFloat() * 2.6f,
                activeCustomIdleId = picked,
                bubbleSymbol = "✨",
                bubbleTimerSec = 2.0f,
            )
        }
        return when {
            roll < 0.45f -> {
                val spots = listOf(0.18f, 0.36f, 0.54f, 0.72f, 0.85f)
                val pickedX = spots.filter { abs(it - s.xFrac) > 0.14f }.randomOrNull(random) ?: 0.50f
                val pickedY = MIN_Y_FRAC + random.nextFloat() * (MAX_Y_FRAC - MIN_Y_FRAC)
                s.copy(
                    targetXFrac = pickedX,
                    targetYFrac = pickedY,
                    facingRight = pickedX > s.xFrac,
                    behavior = LivingRoomBehavior.STROLL,
                    behaviorTimerSec = 6.0f,
                    activeCustomIdleId = null,
                )
            }
            roll < 0.68f -> {
                s.copy(
                    behavior = LivingRoomBehavior.SIT_CHILL,
                    behaviorTimerSec = 4.6f + random.nextFloat() * 3.0f,
                    bubbleSymbol = "...",
                    bubbleTimerSec = 2.4f,
                    activeCustomIdleId = null,
                )
            }
            roll < 0.86f -> {
                triggerHappyHop(s, symbol = if (random.nextBoolean()) "♪" else "❤")
            }
            else -> {
                s.copy(
                    behavior = LivingRoomBehavior.SPIN_PLAY,
                    behaviorTimerSec = 3.2f,
                    bubbleSymbol = "♪",
                    bubbleTimerSec = 2.5f,
                    activeCustomIdleId = null,
                )
            }
        }
    }
}
