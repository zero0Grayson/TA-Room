package com.aistudio.occollection.shimeji

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.drawJellyOcPlaceholder
import com.aistudio.occollection.core.jelly.drawJellySphere
import com.aistudio.occollection.core.juice.RetroWindowPanel
import com.aistudio.occollection.core.juice.StyleA
import com.aistudio.occollection.core.juice.StyleC
import com.aistudio.occollection.core.juice.StyleD
import com.aistudio.occollection.core.juice.TactileLabelButton
import com.aistudio.occollection.core.model.CustomOcRoleSpec
import com.aistudio.occollection.core.model.CustomShimejiIdleAction
import com.aistudio.occollection.core.model.ShimejiSettings
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Shimeji animation states & PC-style playback rules:
 * - WALK / HANG_CLIMB: continuous 1-2-3-4-1-2-3-4 loop
 * - PEEK_SIDE: single peek pose held for several seconds
 * - JUMP / FALL / LAND: jump upward, fall downward, 2-frame landing buffer
 * - SLEEP / SIT_SWING_LEGS / IDLE_SPIN: idle loops repeated 2-3 cycles
 * - PICK_UP / STRUGGLE: 1-2-3-4 struggle loop while dragged/held
 */
enum class ShimejiAnimState(
    val frameCount: Int,
    val folderKey: String,
    val chineseFolderKey: String,
) {
    APPEAR(10, "appear", "出场"),
    WALK(4, "walk", "走路"),
    STAND(4, "stand", "站立"),
    CRAWL(4, "crawl", "爬行"),
    WALL_CLIMB(4, "wall_climb", "侧爬墙"),
    HANG(1, "hang", "悬挂"),
    HANG_CLIMB(4, "hang_climb", "悬挂爬动"),
    HANG_IDLE(1, "hang_idle", "悬挂爬动悬停"),
    PEEK_SIDE(1, "peek_side", "侧边探头"),
    PEEK_BOTTOM(1, "peek_bottom", "下方探头"),
    SIT(1, "sit", "坐下"),
    SIT_SWING_LEGS(4, "sit_swing_legs", "坐下晃腿"),
    IDLE_SPIN(6, "idle_spin", "转棍子"),
    SLEEP(4, "sleep", "趴下睡觉"),
    JUMP(1, "jump", "起跳"),
    FALL(1, "fall", "下落"),
    LAND(2, "land", "落地"),
    PICK_UP(1, "pick_up", "提起"),
    STRUGGLE(4, "struggle", "提起挣扎"),
    INTERACT_WAIT(1, "interact_wait", "等待互动"),
    APPROACH_TARGET(2, "approach_target", "跑来互动"),
    HUG(2, "hug", "拥抱互动"),
}

enum class ShimejiAnchor {
    FLOOR,
    LEFT_WALL,
    RIGHT_WALL,
    CEILING,
    AIRBORNE,
    DRAGGED,
}

enum class ShimejiPendingAction {
    NONE,
    WALK_TO_PEEK_SIDE,
    CLIMB_TO_PEEK_SIDE,
    JUMP_TO_HANG,
}

data class ShimejiSimulationState(
    val xPx: Float = 160f,
    val yPx: Float = 400f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val facingRight: Boolean = false,
    val animState: ShimejiAnimState = ShimejiAnimState.APPEAR,
    val frameIndex: Int = 0,
    val anchor: ShimejiAnchor = ShimejiAnchor.AIRBORNE,
    val stateTimerSec: Float = 0f,
    val cycleCount: Int = 0,
    val targetIdleCycles: Int = 2,
    val holdPeekSec: Float = 3.2f,
    val justAppeared: Boolean = false,
    val partnerRoleId: String? = null,
    val interactTargetX: Float = 0f,
    val interactTargetY: Float = 0f,
    val hideForCombinedHug: Boolean = false,
    val isHugRenderer: Boolean = false,
    val wallLatchCooldownSec: Float = 0f,
    val ceilingLatchCooldownSec: Float = 0f,
    val anchorDwellSec: Float = 0f,
    val facingFlipCooldownSec: Float = 0f,
    val edgeContactFrames: Int = 0,
    val edgeContactKind: ShimejiAnchor? = null,
    val pendingAction: ShimejiPendingAction = ShimejiPendingAction.NONE,
    val pendingTargetEdge: ShimejiAnchor? = null,
    val pendingTargetY: Float = 0f,
    val pendingLockAfterArrival: Boolean = false,
    val pendingFloorAnimState: ShimejiAnimState? = null,
    val pendingCustomIdleId: String? = null,
    val activeCustomIdleId: String? = null,
)

/**
 * Shared edge-detection debounce constants and helpers to eliminate wall/ceiling/corner jitter.
 */
object ShimejiEdgeDebounce {
    /** Minimum time spent on a wall/ceiling anchor before another edge-triggered anchor switch is allowed. */
    const val MIN_ANCHOR_DWELL_SEC = 0.24f

    /** Minimum cooldown between consecutive horizontal mirror flips to stop rapid sprite twitching. */
    const val MIN_FACING_FLIP_COOLDOWN_SEC = 0.20f

    /** Consecutive simulation ticks an edge contact must hold before triggering latch/detach transitions. */
    const val EDGE_CONFIRM_FRAMES = 2

    /** Minimum vertical clearance from the top edge before a falling pet may latch a side wall. */
    const val TOP_CORNER_WALL_DEADZONE_PX = 28f

    /** Horizontal safety margin away from left/right corners when transitioning onto or releasing along ceiling. */
    const val CEILING_CORNER_PAD_PX = 22f

    fun clearEdge(sim: ShimejiSimulationState): ShimejiSimulationState =
        if (sim.edgeContactFrames == 0 && sim.edgeContactKind == null) {
            sim
        } else {
            sim.copy(edgeContactFrames = 0, edgeContactKind = null)
        }

    fun recordEdgeContact(
        sim: ShimejiSimulationState,
        edge: ShimejiAnchor,
    ): Pair<ShimejiSimulationState, Boolean> {
        val nextFrames = if (sim.edgeContactKind == edge) sim.edgeContactFrames + 1 else 1
        val nextSim = sim.copy(edgeContactFrames = nextFrames, edgeContactKind = edge)
        return nextSim to (nextFrames >= EDGE_CONFIRM_FRAMES)
    }

    fun onAnchorChanged(
        sim: ShimejiSimulationState,
        newAnchor: ShimejiAnchor,
        flipCooldown: Float = MIN_FACING_FLIP_COOLDOWN_SEC,
    ): ShimejiSimulationState =
        sim.copy(
            anchor = newAnchor,
            anchorDwellSec = 0f,
            edgeContactFrames = 0,
            edgeContactKind = null,
            facingFlipCooldownSec = maxOf(sim.facingFlipCooldownSec, flipCooldown),
        )
}

class ShimejiStepper {
    companion object {
        const val GRAVITY = 1020f
    }

    private var animAccumSec = 0f
    private var dragHoldSec = 0f
    private var seedCounter = 1

    fun step(
        sim: ShimejiSimulationState,
        dt: Float,
        cfg: ShimejiSettings,
        maxX: Float,
        topSafeMargin: Float,
        bottomSafeFloor: Float,
        minX: Float = 0f,
        loadedFrameCountFor: (ShimejiAnimState) -> Int,
        customIdleActionIds: List<String> = emptyList(),
        customIdleFrameCountFor: (String) -> Int = { 0 },
    ): ShimejiSimulationState {
        val speedScale = cfg.speedMultiplier.coerceIn(0.5f, 2.0f)
        val loadedCount =
            if (sim.animState == ShimejiAnimState.STAND && !sim.activeCustomIdleId.isNullOrBlank()) {
                customIdleFrameCountFor(sim.activeCustomIdleId)
            } else {
                loadedFrameCountFor(sim.animState)
            }
        val totalFrames = if (loadedCount > 0) loadedCount else sim.animState.frameCount

        // Advance frame according to PC Shimeji animation playback rules
        animAccumSec += dt * speedScale
        val frameDuration =
            when (sim.animState) {
                ShimejiAnimState.STRUGGLE -> 0.10f
                ShimejiAnimState.APPEAR -> 0.12f
                ShimejiAnimState.WALK,
                ShimejiAnimState.CRAWL,
                ShimejiAnimState.WALL_CLIMB,
                ShimejiAnimState.HANG_CLIMB,
                -> 0.16f
                ShimejiAnimState.IDLE_SPIN -> 0.15f
                ShimejiAnimState.LAND -> if (sim.frameIndex == 0) 0.12f else 0.22f
                ShimejiAnimState.SLEEP -> 0.36f
                ShimejiAnimState.APPROACH_TARGET -> 0.11f
                ShimejiAnimState.HUG -> 0.42f
                ShimejiAnimState.PEEK_SIDE,
                ShimejiAnimState.PEEK_BOTTOM,
                ShimejiAnimState.INTERACT_WAIT,
                -> 0.25f
                else -> 0.20f
            }

        var nextFrame = sim.frameIndex
        var nextCycles = sim.cycleCount
        if (animAccumSec >= frameDuration) {
            animAccumSec = 0f
            if (sim.animState == ShimejiAnimState.PEEK_SIDE || sim.animState == ShimejiAnimState.PEEK_BOTTOM) {
                // Hold the single peek pose cleanly for several seconds
                val lastIdx = totalFrames - 1
                nextFrame = if (sim.frameIndex < lastIdx) sim.frameIndex + 1 else lastIdx
            } else {
                val rawNext = sim.frameIndex + 1
                if (rawNext >= totalFrames) {
                    nextFrame = 0
                    nextCycles++
                } else {
                    nextFrame = rawNext
                }
            }
        }

        val updatedAnim =
            sim.copy(
                frameIndex = nextFrame,
                cycleCount = nextCycles,
                wallLatchCooldownSec = (sim.wallLatchCooldownSec - dt).coerceAtLeast(0f),
                ceilingLatchCooldownSec = (sim.ceilingLatchCooldownSec - dt).coerceAtLeast(0f),
                anchorDwellSec = sim.anchorDwellSec + dt,
                facingFlipCooldownSec = (sim.facingFlipCooldownSec - dt).coerceAtLeast(0f),
            )
        val cornerPad = minOf(ShimejiEdgeDebounce.CEILING_CORNER_PAD_PX, (maxX - minX) * 0.14f).coerceAtLeast(0f)

        if (updatedAnim.anchor == ShimejiAnchor.DRAGGED) {
            dragHoldSec += dt
            val nextAnim =
                if (dragHoldSec > 0.35f) {
                    ShimejiAnimState.STRUGGLE
                } else {
                    ShimejiAnimState.PICK_UP
                }
            val resetFrame = if (nextAnim != updatedAnim.animState) 0 else updatedAnim.frameIndex
            return updatedAnim.copy(
                animState = nextAnim,
                frameIndex = resetFrame,
                stateTimerSec = updatedAnim.stateTimerSec + dt,
            )
        }

        dragHoldSec = 0f
        val nextTimer = updatedAnim.stateTimerSec + dt

        val lockMode = cfg.poseLockMode
        if (updatedAnim.pendingAction == ShimejiPendingAction.NONE &&
            updatedAnim.pendingFloorAnimState == null &&
            lockMode != ShimejiPoseLockModes.FREE &&
            lockMode != ShimejiPoseLockModes.WALK &&
            updatedAnim.anchor != ShimejiAnchor.AIRBORNE &&
            updatedAnim.animState != ShimejiAnimState.INTERACT_WAIT &&
            updatedAnim.animState != ShimejiAnimState.APPROACH_TARGET &&
            updatedAnim.animState != ShimejiAnimState.HUG
        ) {
            return applyLockedPose(updatedAnim, lockMode, minX, maxX, topSafeMargin, bottomSafeFloor, nextTimer)
        }

        val nextState =
            when (updatedAnim.animState) {
            ShimejiAnimState.APPEAR -> {
                val ny =
                    if (updatedAnim.anchor == ShimejiAnchor.FLOOR) {
                        bottomSafeFloor
                    } else {
                        (updatedAnim.yPx + 420f * dt).coerceAtMost(bottomSafeFloor)
                    }
                val newAnchor = if (ny >= bottomSafeFloor) ShimejiAnchor.FLOOR else ShimejiAnchor.AIRBORNE
                // Play full 1..10 appear sequence immediately before switching to STAND -> WALK
                if (updatedAnim.cycleCount >= 1 && ny >= bottomSafeFloor) {
                    updatedAnim.copy(
                        yPx = bottomSafeFloor,
                        animState = ShimejiAnimState.STAND,
                        frameIndex = 0,
                        cycleCount = 0,
                        anchor = ShimejiAnchor.FLOOR,
                        justAppeared = true,
                        stateTimerSec = 0f,
                    )
                } else {
                    updatedAnim.copy(yPx = ny, anchor = newAnchor, stateTimerSec = nextTimer)
                }
            }

            ShimejiAnimState.LAND -> {
                // Frame 1 (落地) -> Frame 2 (缓冲帧) -> continue pending peek/hang/floor pose or walk/random floor action
                if (nextTimer >= 0.34f) {
                    val pendingFloor = updatedAnim.pendingFloorAnimState
                    when {
                        pendingFloor != null ->
                            updatedAnim.copy(
                                animState = pendingFloor,
                                pendingFloorAnimState = null,
                                pendingAction = ShimejiPendingAction.NONE,
                                activeCustomIdleId = updatedAnim.pendingCustomIdleId,
                                pendingCustomIdleId = null,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            )
                        updatedAnim.pendingAction == ShimejiPendingAction.WALK_TO_PEEK_SIDE -> {
                            val edge = updatedAnim.pendingTargetEdge ?: ShimejiAnchor.RIGHT_WALL
                            val goRight = edge == ShimejiAnchor.RIGHT_WALL
                            updatedAnim.copy(
                                animState = ShimejiAnimState.WALK,
                                facingRight = goRight,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            )
                        }
                        updatedAnim.pendingAction == ShimejiPendingAction.JUMP_TO_HANG ->
                            createCeilingJump(
                                current = updatedAnim,
                                minX = minX,
                                maxX = maxX,
                                topSafeMargin = topSafeMargin,
                                bottomSafeFloor = bottomSafeFloor,
                            ).copy(
                                pendingAction = ShimejiPendingAction.JUMP_TO_HANG,
                                pendingLockAfterArrival = updatedAnim.pendingLockAfterArrival,
                            )
                        else ->
                            if (Random(seedCounter++).nextFloat() < 0.55f) {
                                updatedAnim.copy(
                                    animState = ShimejiAnimState.WALK,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    stateTimerSec = 0f,
                                )
                            } else {
                                pickNextFloorBehavior(updatedAnim, cfg, minX, maxX, topSafeMargin, bottomSafeFloor, customIdleActionIds)
                            }
                    }
                } else {
                    updatedAnim.copy(stateTimerSec = nextTimer)
                }
            }

            ShimejiAnimState.FALL,
            ShimejiAnimState.JUMP,
            -> {
                val newVy = updatedAnim.vy + GRAVITY * dt
                val rawNx = updatedAnim.xPx + updatedAnim.vx * dt
                val rawNy = updatedAnim.yPx + newVy * dt
                val canSwitchEdge = updatedAnim.anchorDwellSec >= ShimejiEdgeDebounce.MIN_ANCHOR_DWELL_SEC

                when {
                    // Landing on floor (always honored immediately so pet never falls through screen bottom)
                    rawNy >= bottomSafeFloor -> {
                        ShimejiEdgeDebounce.onAnchorChanged(
                            updatedAnim.copy(
                                xPx = rawNx.coerceIn(minX, maxX),
                                yPx = bottomSafeFloor,
                                vx = 0f,
                                vy = 0f,
                                animState = ShimejiAnimState.LAND,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            ),
                            ShimejiAnchor.FLOOR,
                            flipCooldown = 0.08f,
                        )
                    }
                    // Ceiling hit — respect dwell + cooldown + sustained-edge debounce (always honor JUMP_TO_HANG)
                    rawNy <= topSafeMargin + 4f &&
                        newVy <= 220f &&
                        (updatedAnim.pendingAction == ShimejiPendingAction.JUMP_TO_HANG ||
                            (canSwitchEdge && updatedAnim.ceilingLatchCooldownSec <= 0f)) -> {
                        val isExplicitHang = updatedAnim.pendingAction == ShimejiPendingAction.JUMP_TO_HANG
                        val (debounced, confirmed) = ShimejiEdgeDebounce.recordEdgeContact(updatedAnim, ShimejiAnchor.CEILING)
                        if (isExplicitHang || confirmed || rawNy <= topSafeMargin - 1f) {
                            val safeX = rawNx.coerceIn(minX + cornerPad, maxX - cornerPad)
                            val crawlRight =
                                when {
                                    safeX >= maxX - cornerPad - 24f -> false
                                    safeX <= minX + cornerPad + 24f -> true
                                    else -> updatedAnim.vx >= 0f
                                }
                            ShimejiEdgeDebounce.onAnchorChanged(
                                debounced.copy(
                                    xPx = safeX,
                                    yPx = topSafeMargin,
                                    vx = 0f,
                                    vy = 0f,
                                    animState = if (isExplicitHang) ShimejiAnimState.HANG_IDLE else ShimejiAnimState.HANG_CLIMB,
                                    facingRight = crawlRight,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    wallLatchCooldownSec = 0.65f,
                                    stateTimerSec = 0f,
                                    pendingAction = ShimejiPendingAction.NONE,
                                    pendingLockAfterArrival = false,
                                ),
                                ShimejiAnchor.CEILING,
                            )
                        } else {
                            debounced.copy(
                                xPx = rawNx.coerceIn(minX, maxX),
                                yPx = topSafeMargin,
                                vy = newVy.coerceAtLeast(0f),
                                animState = ShimejiAnimState.JUMP,
                                stateTimerSec = nextTimer,
                            )
                        }
                    }
                    // Left wall collision while airborne — deadzone near top corner + dwell + cooldown + debounce
                    rawNx <= minX &&
                        rawNy < bottomSafeFloor - 18f &&
                        rawNy > topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX &&
                        canSwitchEdge &&
                        updatedAnim.wallLatchCooldownSec <= 0f -> {
                        val (debounced, confirmed) = ShimejiEdgeDebounce.recordEdgeContact(updatedAnim, ShimejiAnchor.LEFT_WALL)
                        if (confirmed || rawNx <= minX - 4f) {
                            ShimejiEdgeDebounce.onAnchorChanged(
                                debounced.copy(
                                    xPx = minX,
                                    yPx = rawNy.coerceIn(topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX, bottomSafeFloor),
                                    vx = 0f,
                                    vy = 0f,
                                    facingRight = false,
                                    animState = ShimejiAnimState.WALL_CLIMB,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    ceilingLatchCooldownSec = 0.22f,
                                    stateTimerSec = 0f,
                                ),
                                ShimejiAnchor.LEFT_WALL,
                            )
                        } else {
                            debounced.copy(
                                xPx = minX,
                                yPx = rawNy,
                                vy = newVy,
                                animState = if (newVy < 0f) ShimejiAnimState.JUMP else ShimejiAnimState.FALL,
                                stateTimerSec = nextTimer,
                            )
                        }
                    }
                    // Right wall collision while airborne — deadzone near top corner + dwell + cooldown + debounce
                    rawNx >= maxX &&
                        rawNy < bottomSafeFloor - 18f &&
                        rawNy > topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX &&
                        canSwitchEdge &&
                        updatedAnim.wallLatchCooldownSec <= 0f -> {
                        val (debounced, confirmed) = ShimejiEdgeDebounce.recordEdgeContact(updatedAnim, ShimejiAnchor.RIGHT_WALL)
                        if (confirmed || rawNx >= maxX + 4f) {
                            ShimejiEdgeDebounce.onAnchorChanged(
                                debounced.copy(
                                    xPx = maxX,
                                    yPx = rawNy.coerceIn(topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX, bottomSafeFloor),
                                    vx = 0f,
                                    vy = 0f,
                                    facingRight = true,
                                    animState = ShimejiAnimState.WALL_CLIMB,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    ceilingLatchCooldownSec = 0.22f,
                                    stateTimerSec = 0f,
                                ),
                                ShimejiAnchor.RIGHT_WALL,
                            )
                        } else {
                            debounced.copy(
                                xPx = maxX,
                                yPx = rawNy,
                                vy = newVy,
                                animState = if (newVy < 0f) ShimejiAnimState.JUMP else ShimejiAnimState.FALL,
                                stateTimerSec = nextTimer,
                            )
                        }
                    }
                    else -> {
                        ShimejiEdgeDebounce.clearEdge(
                            updatedAnim.copy(
                                xPx = rawNx.coerceIn(minX, maxX),
                                yPx = rawNy,
                                vy = newVy,
                                animState = if (newVy < 0f) ShimejiAnimState.JUMP else ShimejiAnimState.FALL,
                                anchor = ShimejiAnchor.AIRBORNE,
                                stateTimerSec = nextTimer,
                            ),
                        )
                    }
                }
            }

            ShimejiAnimState.WALK -> {
                val walkSpeed = (if (updatedAnim.pendingAction == ShimejiPendingAction.WALK_TO_PEEK_SIDE) 118f else 76f) * speedScale
                val targetPeekEdge =
                    if (updatedAnim.pendingAction == ShimejiPendingAction.WALK_TO_PEEK_SIDE) {
                        updatedAnim.pendingTargetEdge ?: ShimejiAnchor.RIGHT_WALL
                    } else {
                        null
                    }
                val facing =
                    when (targetPeekEdge) {
                        ShimejiAnchor.LEFT_WALL -> false
                        ShimejiAnchor.RIGHT_WALL -> true
                        else -> updatedAnim.facingRight
                    }
                val dir = if (facing) 1f else -1f
                val nx = updatedAnim.xPx + dir * walkSpeed * dt
                val canFlipOrClimb = updatedAnim.anchorDwellSec >= ShimejiEdgeDebounce.MIN_ANCHOR_DWELL_SEC

                // Explicit WALK_TO_PEEK_SIDE prerequisite: walk to the chosen edge, then climb wall before peeking.
                if (targetPeekEdge == ShimejiAnchor.LEFT_WALL && nx <= minX + 1f) {
                    ShimejiEdgeDebounce.onAnchorChanged(
                        updatedAnim.copy(
                            xPx = minX,
                            yPx = bottomSafeFloor,
                            facingRight = false,
                            animState = ShimejiAnimState.WALL_CLIMB,
                            pendingAction = ShimejiPendingAction.CLIMB_TO_PEEK_SIDE,
                            frameIndex = 0,
                            cycleCount = 0,
                            stateTimerSec = 0f,
                        ),
                        ShimejiAnchor.LEFT_WALL,
                    )
                } else if (targetPeekEdge == ShimejiAnchor.RIGHT_WALL && nx >= maxX - 1f) {
                    ShimejiEdgeDebounce.onAnchorChanged(
                        updatedAnim.copy(
                            xPx = maxX,
                            yPx = bottomSafeFloor,
                            facingRight = true,
                            animState = ShimejiAnimState.WALL_CLIMB,
                            pendingAction = ShimejiPendingAction.CLIMB_TO_PEEK_SIDE,
                            frameIndex = 0,
                            cycleCount = 0,
                            stateTimerSec = 0f,
                        ),
                        ShimejiAnchor.RIGHT_WALL,
                    )
                } else if (targetPeekEdge != null) {
                    ShimejiEdgeDebounce.clearEdge(
                        updatedAnim.copy(
                            xPx = nx.coerceIn(minX, maxX),
                            facingRight = facing,
                            stateTimerSec = nextTimer,
                        ),
                    )
                } else if (nx <= minX && !facing) {
                    val (debounced, confirmed) = ShimejiEdgeDebounce.recordEdgeContact(updatedAnim, ShimejiAnchor.LEFT_WALL)
                    if (confirmed && canFlipOrClimb && updatedAnim.wallLatchCooldownSec <= 0f) {
                        val climb = Random(seedCounter++).nextFloat() < (cfg.climbProbability + 0.15f)
                        if (climb) {
                            ShimejiEdgeDebounce.onAnchorChanged(
                                debounced.copy(
                                    xPx = minX,
                                    facingRight = false,
                                    animState = ShimejiAnimState.WALL_CLIMB,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    stateTimerSec = 0f,
                                ),
                                ShimejiAnchor.LEFT_WALL,
                            )
                        } else if (updatedAnim.facingFlipCooldownSec <= 0f) {
                            ShimejiEdgeDebounce.clearEdge(
                                debounced.copy(
                                    xPx = minX + 1f,
                                    facingRight = true,
                                    facingFlipCooldownSec = ShimejiEdgeDebounce.MIN_FACING_FLIP_COOLDOWN_SEC,
                                    stateTimerSec = nextTimer,
                                ),
                            )
                        } else {
                            debounced.copy(xPx = minX, stateTimerSec = nextTimer)
                        }
                    } else {
                        debounced.copy(xPx = minX, stateTimerSec = nextTimer)
                    }
                } else if (nx >= maxX && facing) {
                    val (debounced, confirmed) = ShimejiEdgeDebounce.recordEdgeContact(updatedAnim, ShimejiAnchor.RIGHT_WALL)
                    if (confirmed && canFlipOrClimb && updatedAnim.wallLatchCooldownSec <= 0f) {
                        val climb = Random(seedCounter++).nextFloat() < (cfg.climbProbability + 0.15f)
                        if (climb) {
                            ShimejiEdgeDebounce.onAnchorChanged(
                                debounced.copy(
                                    xPx = maxX,
                                    facingRight = true,
                                    animState = ShimejiAnimState.WALL_CLIMB,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    stateTimerSec = 0f,
                                ),
                                ShimejiAnchor.RIGHT_WALL,
                            )
                        } else if (updatedAnim.facingFlipCooldownSec <= 0f) {
                            ShimejiEdgeDebounce.clearEdge(
                                debounced.copy(
                                    xPx = maxX - 1f,
                                    facingRight = false,
                                    facingFlipCooldownSec = ShimejiEdgeDebounce.MIN_FACING_FLIP_COOLDOWN_SEC,
                                    stateTimerSec = nextTimer,
                                ),
                            )
                        } else {
                            debounced.copy(xPx = maxX, stateTimerSec = nextTimer)
                        }
                    } else {
                        debounced.copy(xPx = maxX, stateTimerSec = nextTimer)
                    }
                } else if (nextTimer >= 3.2f && cfg.poseLockMode != ShimejiPoseLockModes.WALK) {
                    pickNextFloorBehavior(ShimejiEdgeDebounce.clearEdge(updatedAnim), cfg, minX, maxX, topSafeMargin, bottomSafeFloor, customIdleActionIds)
                } else {
                    ShimejiEdgeDebounce.clearEdge(updatedAnim.copy(xPx = nx.coerceIn(minX, maxX), stateTimerSec = nextTimer))
                }
            }

            ShimejiAnimState.CRAWL -> {
                val crawlSpeed = 46f * speedScale
                val dir = if (updatedAnim.facingRight) 1f else -1f
                val nx = (updatedAnim.xPx + dir * crawlSpeed * dt).coerceIn(minX, maxX)
                var bounced = updatedAnim.facingRight
                var flipCd = updatedAnim.facingFlipCooldownSec
                if (nx <= minX && !updatedAnim.facingRight && flipCd <= 0f) {
                    bounced = true
                    flipCd = ShimejiEdgeDebounce.MIN_FACING_FLIP_COOLDOWN_SEC
                } else if (nx >= maxX && updatedAnim.facingRight && flipCd <= 0f) {
                    bounced = false
                    flipCd = ShimejiEdgeDebounce.MIN_FACING_FLIP_COOLDOWN_SEC
                }
                if (nextTimer >= 3.2f) {
                    pickNextFloorBehavior(
                        updatedAnim.copy(xPx = nx, facingRight = bounced, facingFlipCooldownSec = flipCd),
                        cfg,
                        minX,
                        maxX,
                        topSafeMargin,
                        bottomSafeFloor,
                        customIdleActionIds,
                    )
                } else {
                    updatedAnim.copy(xPx = nx, facingRight = bounced, facingFlipCooldownSec = flipCd, stateTimerSec = nextTimer)
                }
            }

            ShimejiAnimState.WALL_CLIMB,
            ShimejiAnimState.HANG_CLIMB,
            ShimejiAnimState.HANG,
            ShimejiAnimState.HANG_IDLE,
            -> {
                when (updatedAnim.anchor) {
                    ShimejiAnchor.LEFT_WALL,
                    ShimejiAnchor.RIGHT_WALL,
                    -> {
                        val climbSpeed =
                            if (updatedAnim.pendingAction == ShimejiPendingAction.CLIMB_TO_PEEK_SIDE) 96f else 64f
                        val ny = updatedAnim.yPx - climbSpeed * speedScale * dt
                        val fromLeft = updatedAnim.anchor == ShimejiAnchor.LEFT_WALL
                        val fixedX = if (fromLeft) minX else maxX
                        val arenaH = (bottomSafeFloor - topSafeMargin).coerceAtLeast(120f)
                        val defaultTargetWallY = topSafeMargin + arenaH * 0.45f
                        val targetWallY =
                            if (updatedAnim.pendingTargetY > topSafeMargin + 20f) {
                                updatedAnim.pendingTargetY.coerceIn(
                                    topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX + 8f,
                                    (bottomSafeFloor - arenaH * 0.22f).coerceAtLeast(topSafeMargin + 40f),
                                )
                            } else {
                                defaultTargetWallY
                            }

                        if (updatedAnim.pendingAction == ShimejiPendingAction.CLIMB_TO_PEEK_SIDE &&
                            ny <= targetWallY
                        ) {
                            ShimejiEdgeDebounce.clearEdge(
                                updatedAnim.copy(
                                    xPx = fixedX,
                                    yPx = targetWallY,
                                    animState = ShimejiAnimState.PEEK_SIDE,
                                    facingRight = !fromLeft,
                                    holdPeekSec = 3.4f,
                                    frameIndex = 0,
                                    cycleCount = 0,
                                    stateTimerSec = 0f,
                                    pendingAction = ShimejiPendingAction.NONE,
                                    pendingTargetEdge = null,
                                    pendingLockAfterArrival = false,
                                ),
                            )
                        } else if (ny <= topSafeMargin + 2f && updatedAnim.anchorDwellSec >= ShimejiEdgeDebounce.MIN_ANCHOR_DWELL_SEC * 0.5f) {
                            val (debounced, confirmed) = ShimejiEdgeDebounce.recordEdgeContact(updatedAnim, ShimejiAnchor.CEILING)
                            if (confirmed) {
                                ShimejiEdgeDebounce.onAnchorChanged(
                                    debounced.copy(
                                        xPx = if (fromLeft) minX + cornerPad else maxX - cornerPad,
                                        yPx = topSafeMargin,
                                        animState = ShimejiAnimState.HANG_CLIMB,
                                        facingRight = fromLeft,
                                        frameIndex = 0,
                                        cycleCount = 0,
                                        wallLatchCooldownSec = 0.70f,
                                        stateTimerSec = 0f,
                                        pendingAction = ShimejiPendingAction.NONE,
                                    ),
                                    ShimejiAnchor.CEILING,
                                )
                            } else {
                                debounced.copy(
                                    xPx = fixedX,
                                    yPx = topSafeMargin + 2f,
                                    stateTimerSec = nextTimer,
                                )
                            }
                        } else if (nextTimer >= 4.8f && updatedAnim.pendingAction != ShimejiPendingAction.CLIMB_TO_PEEK_SIDE) {
                            ShimejiEdgeDebounce.onAnchorChanged(
                                updatedAnim.copy(
                                    xPx = if (fromLeft) minX + cornerPad else maxX - cornerPad,
                                    animState = ShimejiAnimState.FALL,
                                    vx = if (fromLeft) 135f else -135f,
                                    vy = 90f,
                                    facingRight = fromLeft,
                                    wallLatchCooldownSec = 0.85f,
                                    ceilingLatchCooldownSec = 0.65f,
                                    frameIndex = 0,
                                    stateTimerSec = 0f,
                                ),
                                ShimejiAnchor.AIRBORNE,
                            )
                        } else {
                            ShimejiEdgeDebounce.clearEdge(updatedAnim.copy(xPx = fixedX, yPx = ny, stateTimerSec = nextTimer))
                        }
                    }

                    ShimejiAnchor.CEILING -> {
                        val crawlSpeed = if (updatedAnim.animState == ShimejiAnimState.HANG_IDLE) 0f else 54f * speedScale
                        val dir = if (updatedAnim.facingRight) 1f else -1f
                        val minCeilX = minX + cornerPad
                        val maxCeilX = (maxX - cornerPad).coerceAtLeast(minCeilX)
                        val nx = (updatedAnim.xPx + dir * crawlSpeed * dt).coerceIn(minCeilX, maxCeilX)
                        val hitLeft = !updatedAnim.facingRight && nx <= minCeilX + 0.5f
                        val hitRight = updatedAnim.facingRight && nx >= maxCeilX - 0.5f
                        val hitEdge = hitLeft || hitRight
                        if (hitEdge && updatedAnim.anchorDwellSec >= ShimejiEdgeDebounce.MIN_ANCHOR_DWELL_SEC) {
                            val edgeAnchor = if (hitLeft) ShimejiAnchor.LEFT_WALL else ShimejiAnchor.RIGHT_WALL
                            val (debounced, confirmed) = ShimejiEdgeDebounce.recordEdgeContact(updatedAnim, edgeAnchor)
                            if (confirmed) {
                                val pushRight = hitLeft
                                val dropX =
                                    if (hitLeft) {
                                        (minCeilX + 10f).coerceAtMost(maxCeilX)
                                    } else {
                                        (maxCeilX - 10f).coerceAtLeast(minCeilX)
                                    }
                                ShimejiEdgeDebounce.onAnchorChanged(
                                    debounced.copy(
                                        xPx = dropX,
                                        yPx = (topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX + 4f).coerceAtMost(bottomSafeFloor),
                                        animState = ShimejiAnimState.FALL,
                                        vx = if (pushRight) 140f else -140f,
                                        vy = 120f,
                                        facingRight = pushRight,
                                        wallLatchCooldownSec = 0.90f,
                                        ceilingLatchCooldownSec = 1.00f,
                                        frameIndex = 0,
                                        stateTimerSec = 0f,
                                    ),
                                    ShimejiAnchor.AIRBORNE,
                                )
                            } else {
                                debounced.copy(xPx = nx, stateTimerSec = nextTimer)
                            }
                        } else if (nextTimer >= 5.5f) {
                            val pushRight = !updatedAnim.facingRight
                            ShimejiEdgeDebounce.onAnchorChanged(
                                updatedAnim.copy(
                                    xPx = nx,
                                    yPx = (topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX + 4f).coerceAtMost(bottomSafeFloor),
                                    animState = ShimejiAnimState.FALL,
                                    vx = if (pushRight) 130f else -130f,
                                    vy = 115f,
                                    facingRight = pushRight,
                                    wallLatchCooldownSec = 0.85f,
                                    ceilingLatchCooldownSec = 0.95f,
                                    frameIndex = 0,
                                    stateTimerSec = 0f,
                                ),
                                ShimejiAnchor.AIRBORNE,
                            )
                        } else {
                            val toggleIdle =
                                if (nextTimer > 2.4f && updatedAnim.animState == ShimejiAnimState.HANG_CLIMB) {
                                    ShimejiAnimState.HANG_IDLE
                                } else {
                                    updatedAnim.animState
                                }
                            ShimejiEdgeDebounce.clearEdge(updatedAnim.copy(xPx = nx, animState = toggleIdle, stateTimerSec = nextTimer))
                        }
                    }

                    else -> {
                        ShimejiEdgeDebounce.onAnchorChanged(
                            updatedAnim.copy(
                                animState = ShimejiAnimState.FALL,
                                frameIndex = 0,
                                stateTimerSec = 0f,
                            ),
                            ShimejiAnchor.AIRBORNE,
                        )
                    }
                }
            }

            ShimejiAnimState.PEEK_SIDE,
            ShimejiAnimState.PEEK_BOTTOM,
            -> {
                // Never leave PEEK_SIDE playing flat on the floor — transition cleanly to walk-to-wall if unlocked
                if (updatedAnim.animState == ShimejiAnimState.PEEK_SIDE &&
                    updatedAnim.anchor == ShimejiAnchor.FLOOR
                ) {
                    beginWalkToPeekSide(
                        current = updatedAnim,
                        minX = minX,
                        maxX = maxX,
                        topSafeMargin = topSafeMargin,
                        bottomSafeFloor = bottomSafeFloor,
                        random = Random(seedCounter++),
                    )
                } else if (nextTimer >= updatedAnim.holdPeekSec) {
                    if (updatedAnim.animState == ShimejiAnimState.PEEK_SIDE &&
                        (updatedAnim.anchor == ShimejiAnchor.LEFT_WALL || updatedAnim.anchor == ShimejiAnchor.RIGHT_WALL)
                    ) {
                        val pushRight = updatedAnim.anchor == ShimejiAnchor.LEFT_WALL
                        ShimejiEdgeDebounce.onAnchorChanged(
                            updatedAnim.copy(
                                xPx = if (pushRight) minX + cornerPad else maxX - cornerPad,
                                animState = ShimejiAnimState.FALL,
                                vx = if (pushRight) 125f else -125f,
                                vy = 85f,
                                facingRight = pushRight,
                                wallLatchCooldownSec = 0.8f,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            ),
                            ShimejiAnchor.AIRBORNE,
                        )
                    } else {
                        updatedAnim.copy(
                            animState = ShimejiAnimState.WALK,
                            facingRight = updatedAnim.facingRight,
                            frameIndex = 0,
                            cycleCount = 0,
                            stateTimerSec = 0f,
                        )
                    }
                } else {
                    updatedAnim.copy(stateTimerSec = nextTimer)
                }
            }

            ShimejiAnimState.SLEEP,
            ShimejiAnimState.IDLE_SPIN,
            ShimejiAnimState.SIT_SWING_LEGS,
            -> {
                // Idle animations loop 2-3 cycles cleanly (123456 123456 ... or 1234 1234 ...)
                if (updatedAnim.cycleCount >= updatedAnim.targetIdleCycles && nextTimer >= 1.5f) {
                    pickNextFloorBehavior(updatedAnim, cfg, minX, maxX, topSafeMargin, bottomSafeFloor, customIdleActionIds)
                } else {
                    updatedAnim.copy(stateTimerSec = nextTimer)
                }
            }

            ShimejiAnimState.STAND,
            ShimejiAnimState.SIT,
            -> {
                if (updatedAnim.justAppeared && nextTimer >= 1.3f) {
                    updatedAnim.copy(
                        animState = ShimejiAnimState.WALK,
                        justAppeared = false,
                        activeCustomIdleId = null,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else if (!updatedAnim.activeCustomIdleId.isNullOrBlank()) {
                    if (updatedAnim.cycleCount >= updatedAnim.targetIdleCycles && nextTimer >= 1.5f) {
                        pickNextFloorBehavior(
                            updatedAnim.copy(activeCustomIdleId = null),
                            cfg,
                            minX,
                            maxX,
                            topSafeMargin,
                            bottomSafeFloor,
                            customIdleActionIds,
                        )
                    } else {
                        updatedAnim.copy(stateTimerSec = nextTimer)
                    }
                } else if (nextTimer >= 1.8f) {
                    pickNextFloorBehavior(updatedAnim.copy(justAppeared = false), cfg, minX, maxX, topSafeMargin, bottomSafeFloor, customIdleActionIds)
                } else {
                    updatedAnim.copy(stateTimerSec = nextTimer)
                }
            }

            ShimejiAnimState.PICK_UP,
            ShimejiAnimState.STRUGGLE,
            -> {
                updatedAnim.copy(
                    animState = ShimejiAnimState.FALL,
                    anchor = ShimejiAnchor.AIRBORNE,
                    frameIndex = 0,
                    stateTimerSec = 0f,
                    partnerRoleId = null,
                    hideForCombinedHug = false,
                )
            }

            ShimejiAnimState.INTERACT_WAIT -> {
                // Initiator stays in place facing partner while waiting for responder to run over.
                if (nextTimer >= 7.5f) {
                    updatedAnim.copy(
                        animState = ShimejiAnimState.WALK,
                        partnerRoleId = null,
                        hideForCombinedHug = false,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else {
                    updatedAnim.copy(
                        yPx = bottomSafeFloor,
                        anchor = ShimejiAnchor.FLOOR,
                        facingRight = updatedAnim.interactTargetX >= updatedAnim.xPx,
                        stateTimerSec = nextTimer,
                    )
                }
            }

            ShimejiAnimState.APPROACH_TARGET -> {
                // Responder runs swiftly along floor toward initiator's targeted coordinates.
                val dx = updatedAnim.interactTargetX - updatedAnim.xPx
                val runSpeed = 148f * speedScale
                if (kotlin.math.abs(dx) <= 44f) {
                    updatedAnim.copy(
                        xPx = updatedAnim.interactTargetX.coerceIn(minX, maxX),
                        yPx = bottomSafeFloor,
                        anchor = ShimejiAnchor.FLOOR,
                        animState = ShimejiAnimState.HUG,
                        hideForCombinedHug = true,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else if (nextTimer >= 7.0f) {
                    updatedAnim.copy(
                        animState = ShimejiAnimState.WALK,
                        partnerRoleId = null,
                        hideForCombinedHug = false,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else {
                    val stepDist = kotlin.math.min(runSpeed * dt, kotlin.math.abs(dx))
                    val dir = if (dx >= 0f) 1f else -1f
                    updatedAnim.copy(
                        xPx = (updatedAnim.xPx + dir * stepDist).coerceIn(minX, maxX),
                        yPx = bottomSafeFloor,
                        anchor = ShimejiAnchor.FLOOR,
                        facingRight = dir > 0f,
                        stateTimerSec = nextTimer,
                    )
                }
            }

            ShimejiAnimState.HUG -> {
                // Hold warm hug pose for ~3.2s, then separate peacefully back to wandering.
                if (nextTimer >= 3.2f) {
                    updatedAnim.copy(
                        animState = ShimejiAnimState.STAND,
                        partnerRoleId = null,
                        hideForCombinedHug = false,
                        isHugRenderer = false,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else {
                    updatedAnim.copy(
                        yPx = bottomSafeFloor,
                        anchor = ShimejiAnchor.FLOOR,
                        stateTimerSec = nextTimer,
                    )
                }
            }
        }
        return if (nextState.anchor == ShimejiAnchor.FLOOR) {
            nextState.copy(
                xPx = nextState.xPx.coerceIn(minX, maxX),
                yPx = bottomSafeFloor,
            )
        } else {
            nextState.copy(
                xPx = nextState.xPx.coerceIn(minX, maxX),
                yPx = nextState.yPx.coerceIn(topSafeMargin, bottomSafeFloor),
            )
        }
    }

    /**
     * Begins a realistic prerequisite walk -> wall-climb -> peek sequence on a random side wall.
     */
    fun beginWalkToPeekSide(
        current: ShimejiSimulationState,
        minX: Float,
        maxX: Float,
        topSafeMargin: Float,
        bottomSafeFloor: Float,
        random: Random = Random(seedCounter++),
        lockAfterArrival: Boolean = false,
    ): ShimejiSimulationState {
        val arenaH = (bottomSafeFloor - topSafeMargin).coerceAtLeast(120f)
        val wallTargetY =
            (topSafeMargin + arenaH * (0.30f + random.nextFloat() * 0.34f))
                .coerceIn(
                    topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX + 8f,
                    (bottomSafeFloor - arenaH * 0.22f).coerceAtLeast(topSafeMargin + 40f),
                )

        // If already hugging a side wall above floor clearance, peek right away without walking again!
        if ((current.anchor == ShimejiAnchor.LEFT_WALL || current.anchor == ShimejiAnchor.RIGHT_WALL) &&
            current.yPx < bottomSafeFloor - arenaH * 0.18f
        ) {
            val onLeft = current.anchor == ShimejiAnchor.LEFT_WALL
            return current.copy(
                xPx = if (onLeft) minX else maxX,
                animState = ShimejiAnimState.PEEK_SIDE,
                facingRight = !onLeft,
                holdPeekSec = 3.4f,
                pendingAction = ShimejiPendingAction.NONE,
                pendingTargetEdge = null,
                pendingLockAfterArrival = lockAfterArrival,
                frameIndex = 0,
                cycleCount = 0,
                stateTimerSec = 0f,
            )
        }

        val targetEdge = if (random.nextBoolean()) ShimejiAnchor.LEFT_WALL else ShimejiAnchor.RIGHT_WALL
        val goRight = targetEdge == ShimejiAnchor.RIGHT_WALL
        val isOnWall = current.anchor == ShimejiAnchor.LEFT_WALL || current.anchor == ShimejiAnchor.RIGHT_WALL
        val isOnSameWall = current.anchor == targetEdge

        if (isOnSameWall) {
            return current.copy(
                xPx = if (goRight) maxX else minX,
                animState = ShimejiAnimState.WALL_CLIMB,
                facingRight = goRight,
                pendingAction = ShimejiPendingAction.CLIMB_TO_PEEK_SIDE,
                pendingTargetEdge = targetEdge,
                pendingTargetY = wallTargetY,
                pendingLockAfterArrival = lockAfterArrival,
                frameIndex = 0,
                cycleCount = 0,
                stateTimerSec = 0f,
            )
        }

        if (current.anchor == ShimejiAnchor.CEILING || isOnWall) {
            val dropDir = if (current.xPx <= (minX + maxX) * 0.5f) 1f else -1f
            return ShimejiEdgeDebounce.onAnchorChanged(
                current.copy(
                    animState = ShimejiAnimState.FALL,
                    vx = dropDir * 90f,
                    vy = 110f,
                    facingRight = goRight,
                    pendingAction = ShimejiPendingAction.WALK_TO_PEEK_SIDE,
                    pendingTargetEdge = targetEdge,
                    pendingTargetY = wallTargetY,
                    pendingLockAfterArrival = lockAfterArrival,
                    wallLatchCooldownSec = 0.65f,
                    ceilingLatchCooldownSec = 0.65f,
                    frameIndex = 0,
                    cycleCount = 0,
                    stateTimerSec = 0f,
                ),
                ShimejiAnchor.AIRBORNE,
            )
        }

        return current.copy(
            anchor = ShimejiAnchor.FLOOR,
            yPx = bottomSafeFloor,
            vx = 0f,
            vy = 0f,
            animState = ShimejiAnimState.WALK,
            facingRight = goRight,
            pendingAction = ShimejiPendingAction.WALK_TO_PEEK_SIDE,
            pendingTargetEdge = targetEdge,
            pendingTargetY = wallTargetY,
            pendingLockAfterArrival = lockAfterArrival,
            justAppeared = false,
            frameIndex = 0,
            cycleCount = 0,
            stateTimerSec = 0f,
        )
    }

    /**
     * Begins a realistic jump -> ceiling hang prerequisite sequence (no teleporting).
     */
    fun beginJumpToHang(
        current: ShimejiSimulationState,
        minX: Float,
        maxX: Float,
        topSafeMargin: Float,
        bottomSafeFloor: Float,
        lockAfterArrival: Boolean = false,
    ): ShimejiSimulationState {
        if (current.anchor == ShimejiAnchor.CEILING) {
            return current.copy(
                yPx = topSafeMargin,
                vx = 0f,
                vy = 0f,
                animState = ShimejiAnimState.HANG_IDLE,
                pendingAction = ShimejiPendingAction.NONE,
                pendingLockAfterArrival = lockAfterArrival,
                frameIndex = 0,
                cycleCount = 0,
                stateTimerSec = 0f,
            )
        }
        val drift =
            when {
                current.xPx <= minX + 40f -> 0.20f
                current.xPx >= maxX - 40f -> -0.20f
                else -> 0f
            }
        return createCeilingJump(
            current = current.copy(
                pendingAction = ShimejiPendingAction.JUMP_TO_HANG,
                pendingLockAfterArrival = lockAfterArrival,
                ceilingLatchCooldownSec = 0f,
                anchorDwellSec = ShimejiEdgeDebounce.MIN_ANCHOR_DWELL_SEC,
            ),
            minX = minX,
            maxX = maxX,
            topSafeMargin = topSafeMargin,
            bottomSafeFloor = bottomSafeFloor,
            horizontalDriftFraction = drift,
        )
    }

    /**
     * Executes a single-role menu action with smooth physical transitions (never teleports off walls/ceilings).
     */
    fun triggerMenuAction(
        current: ShimejiSimulationState,
        actionMode: String,
        minX: Float,
        maxX: Float,
        topSafeMargin: Float,
        bottomSafeFloor: Float,
        random: Random = Random(seedCounter++),
    ): ShimejiSimulationState {
        val cleared =
            current.copy(
                partnerRoleId = null,
                hideForCombinedHug = false,
                isHugRenderer = false,
                justAppeared = false,
                pendingAction = ShimejiPendingAction.NONE,
                pendingTargetEdge = null,
                pendingLockAfterArrival = false,
                pendingFloorAnimState = null,
                pendingCustomIdleId = null,
                activeCustomIdleId = null,
            )
        val releaseVx =
            when (cleared.anchor) {
                ShimejiAnchor.LEFT_WALL -> 105f
                ShimejiAnchor.RIGHT_WALL -> -105f
                else -> 0f
            }
        return when (actionMode) {
            ShimejiPoseLockModes.PEEK_SIDE ->
                beginWalkToPeekSide(cleared, minX, maxX, topSafeMargin, bottomSafeFloor, random, lockAfterArrival = true)
            ShimejiPoseLockModes.HANG ->
                beginJumpToHang(cleared, minX, maxX, topSafeMargin, bottomSafeFloor, lockAfterArrival = true)
            ShimejiPoseLockModes.WALK,
            ShimejiPoseLockModes.FREE,
            ->
                if (cleared.anchor == ShimejiAnchor.FLOOR) {
                    cleared.copy(
                        animState = ShimejiAnimState.WALK,
                        yPx = bottomSafeFloor,
                        vx = 0f,
                        vy = 0f,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else {
                    ShimejiEdgeDebounce.onAnchorChanged(
                        cleared.copy(
                            animState = ShimejiAnimState.FALL,
                            vx = releaseVx,
                            vy = 95f,
                            wallLatchCooldownSec = 0.85f,
                            ceilingLatchCooldownSec = 0.75f,
                            pendingFloorAnimState = ShimejiAnimState.WALK,
                            frameIndex = 0,
                            cycleCount = 0,
                            stateTimerSec = 0f,
                        ),
                        ShimejiAnchor.AIRBORNE,
                    )
                }
            ShimejiPoseLockModes.APPEAR,
            ShimejiPoseLockModes.SIT,
            ShimejiPoseLockModes.SIT_SWING_LEGS,
            ShimejiPoseLockModes.SLEEP,
            ShimejiPoseLockModes.IDLE_SPIN,
            ShimejiPoseLockModes.PEEK_BOTTOM,
            -> {
                val targetAnim =
                    when (actionMode) {
                        ShimejiPoseLockModes.APPEAR -> ShimejiAnimState.APPEAR
                        ShimejiPoseLockModes.SIT -> ShimejiAnimState.SIT
                        ShimejiPoseLockModes.SIT_SWING_LEGS -> ShimejiAnimState.SIT_SWING_LEGS
                        ShimejiPoseLockModes.SLEEP -> ShimejiAnimState.SLEEP
                        ShimejiPoseLockModes.IDLE_SPIN -> ShimejiAnimState.IDLE_SPIN
                        else -> ShimejiAnimState.PEEK_BOTTOM
                    }
                if (cleared.anchor == ShimejiAnchor.FLOOR) {
                    cleared.copy(
                        xPx = cleared.xPx.coerceIn(minX, maxX),
                        yPx = bottomSafeFloor,
                        vx = 0f,
                        vy = 0f,
                        anchor = ShimejiAnchor.FLOOR,
                        animState = targetAnim,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else {
                    // Smooth fall-and-land transition off wall/ceiling before settling into the floor pose
                    ShimejiEdgeDebounce.onAnchorChanged(
                        cleared.copy(
                            animState = ShimejiAnimState.FALL,
                            vx = releaseVx,
                            vy = 95f,
                            wallLatchCooldownSec = 0.85f,
                            ceilingLatchCooldownSec = 0.75f,
                            pendingFloorAnimState = targetAnim,
                            frameIndex = 0,
                            cycleCount = 0,
                            stateTimerSec = 0f,
                        ),
                        ShimejiAnchor.AIRBORNE,
                    )
                }
            }
            else -> {
                val customId = ShimejiPoseLockModes.parseCustomId(actionMode)
                if (customId != null) {
                    if (cleared.anchor == ShimejiAnchor.FLOOR) {
                        cleared.copy(
                            xPx = cleared.xPx.coerceIn(minX, maxX),
                            yPx = bottomSafeFloor,
                            vx = 0f,
                            vy = 0f,
                            anchor = ShimejiAnchor.FLOOR,
                            animState = ShimejiAnimState.STAND,
                            activeCustomIdleId = customId,
                            pendingCustomIdleId = null,
                            frameIndex = 0,
                            cycleCount = 0,
                            stateTimerSec = 0f,
                        )
                    } else {
                        ShimejiEdgeDebounce.onAnchorChanged(
                            cleared.copy(
                                animState = ShimejiAnimState.FALL,
                                vx = releaseVx,
                                vy = 95f,
                                wallLatchCooldownSec = 0.85f,
                                ceilingLatchCooldownSec = 0.75f,
                                pendingFloorAnimState = ShimejiAnimState.STAND,
                                pendingCustomIdleId = customId,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            ),
                            ShimejiAnchor.AIRBORNE,
                        )
                    }
                } else {
                    cleared
                }
            }
        }
    }

    private fun applyLockedPose(
        sim: ShimejiSimulationState,
        lockMode: String,
        minX: Float,
        maxX: Float,
        topSafeMargin: Float,
        bottomSafeFloor: Float,
        nextTimer: Float,
    ): ShimejiSimulationState {
        // Never teleport directly into PEEK_SIDE or HANG; run prerequisite animation first!
        if (lockMode == ShimejiPoseLockModes.PEEK_SIDE &&
            (sim.anchor == ShimejiAnchor.FLOOR || sim.anchor == ShimejiAnchor.CEILING)
        ) {
            return beginWalkToPeekSide(
                current = sim,
                minX = minX,
                maxX = maxX,
                topSafeMargin = topSafeMargin,
                bottomSafeFloor = bottomSafeFloor,
                random = Random(seedCounter++),
                lockAfterArrival = true,
            )
        }
        if (lockMode == ShimejiPoseLockModes.HANG && sim.anchor != ShimejiAnchor.CEILING) {
            return beginJumpToHang(
                current = sim,
                minX = minX,
                maxX = maxX,
                topSafeMargin = topSafeMargin,
                bottomSafeFloor = bottomSafeFloor,
                lockAfterArrival = true,
            )
        }

        // If a floor pose is locked while still clinging to wall/ceiling, drop down cleanly first!
        val customIdleId = ShimejiPoseLockModes.parseCustomId(lockMode)
        val lockedFloorTarget =
            when {
                customIdleId != null -> ShimejiAnimState.STAND
                lockMode == ShimejiPoseLockModes.APPEAR -> ShimejiAnimState.APPEAR
                lockMode == ShimejiPoseLockModes.SIT -> ShimejiAnimState.SIT
                lockMode == ShimejiPoseLockModes.SIT_SWING_LEGS -> ShimejiAnimState.SIT_SWING_LEGS
                lockMode == ShimejiPoseLockModes.SLEEP -> ShimejiAnimState.SLEEP
                lockMode == ShimejiPoseLockModes.IDLE_SPIN -> ShimejiAnimState.IDLE_SPIN
                lockMode == ShimejiPoseLockModes.PEEK_BOTTOM -> ShimejiAnimState.PEEK_BOTTOM
                else -> null
            }
        if (lockedFloorTarget != null && sim.anchor != ShimejiAnchor.FLOOR) {
            val releaseVx =
                when (sim.anchor) {
                    ShimejiAnchor.LEFT_WALL -> 105f
                    ShimejiAnchor.RIGHT_WALL -> -105f
                    else -> 0f
                }
            return ShimejiEdgeDebounce.onAnchorChanged(
                sim.copy(
                    animState = ShimejiAnimState.FALL,
                    vx = releaseVx,
                    vy = 95f,
                    wallLatchCooldownSec = 0.85f,
                    ceilingLatchCooldownSec = 0.75f,
                    pendingFloorAnimState = lockedFloorTarget,
                    pendingCustomIdleId = customIdleId,
                    activeCustomIdleId = null,
                    frameIndex = 0,
                    cycleCount = 0,
                    stateTimerSec = 0f,
                ),
                ShimejiAnchor.AIRBORNE,
            )
        }

        if (customIdleId != null) {
            val resetFrame =
                if (sim.animState != ShimejiAnimState.STAND || sim.activeCustomIdleId != customIdleId) {
                    0
                } else {
                    sim.frameIndex
                }
            return sim.copy(
                xPx = sim.xPx.coerceIn(minX, maxX),
                yPx = bottomSafeFloor,
                vx = 0f,
                vy = 0f,
                animState = ShimejiAnimState.STAND,
                anchor = ShimejiAnchor.FLOOR,
                activeCustomIdleId = customIdleId,
                pendingCustomIdleId = null,
                frameIndex = resetFrame,
                justAppeared = false,
                stateTimerSec = nextTimer,
            )
        }

        val midX = (minX + maxX) * 0.5f
        val (targetAnim, targetAnchor, targetX, targetY, targetFacing) =
            when (lockMode) {
                ShimejiPoseLockModes.APPEAR ->
                    LockedPoseSpec(ShimejiAnimState.APPEAR, ShimejiAnchor.FLOOR, sim.xPx.coerceIn(minX, maxX), bottomSafeFloor, sim.facingRight)
                ShimejiPoseLockModes.SIT ->
                    LockedPoseSpec(ShimejiAnimState.SIT, ShimejiAnchor.FLOOR, sim.xPx.coerceIn(minX, maxX), bottomSafeFloor, sim.facingRight)
                ShimejiPoseLockModes.SIT_SWING_LEGS ->
                    LockedPoseSpec(ShimejiAnimState.SIT_SWING_LEGS, ShimejiAnchor.FLOOR, sim.xPx.coerceIn(minX, maxX), bottomSafeFloor, sim.facingRight)
                ShimejiPoseLockModes.SLEEP ->
                    LockedPoseSpec(ShimejiAnimState.SLEEP, ShimejiAnchor.FLOOR, sim.xPx.coerceIn(minX, maxX), bottomSafeFloor, sim.facingRight)
                ShimejiPoseLockModes.IDLE_SPIN ->
                    LockedPoseSpec(ShimejiAnimState.IDLE_SPIN, ShimejiAnchor.FLOOR, sim.xPx.coerceIn(minX, maxX), bottomSafeFloor, sim.facingRight)
                ShimejiPoseLockModes.PEEK_BOTTOM ->
                    LockedPoseSpec(ShimejiAnimState.PEEK_BOTTOM, ShimejiAnchor.FLOOR, sim.xPx.coerceIn(minX, maxX), bottomSafeFloor, sim.facingRight)
                ShimejiPoseLockModes.PEEK_SIDE -> {
                    val onLeft = sim.anchor == ShimejiAnchor.LEFT_WALL || (sim.anchor != ShimejiAnchor.RIGHT_WALL && sim.xPx <= midX)
                    val arenaH = (bottomSafeFloor - topSafeMargin).coerceAtLeast(120f)
                    val safeWallY =
                        sim.yPx.coerceIn(
                            topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX + 8f,
                            (bottomSafeFloor - arenaH * 0.16f).coerceAtLeast(topSafeMargin + 40f),
                        )
                    LockedPoseSpec(
                        ShimejiAnimState.PEEK_SIDE,
                        if (onLeft) ShimejiAnchor.LEFT_WALL else ShimejiAnchor.RIGHT_WALL,
                        if (onLeft) minX else maxX,
                        safeWallY,
                        !onLeft,
                    )
                }
                ShimejiPoseLockModes.HANG ->
                    LockedPoseSpec(ShimejiAnimState.HANG_IDLE, ShimejiAnchor.CEILING, sim.xPx.coerceIn(minX, maxX), topSafeMargin, sim.facingRight)
                else ->
                    LockedPoseSpec(sim.animState, sim.anchor, sim.xPx.coerceIn(minX, maxX), sim.yPx.coerceIn(topSafeMargin, bottomSafeFloor), sim.facingRight)
            }
        val resetFrame = if (sim.animState != targetAnim) 0 else sim.frameIndex
        return sim.copy(
            xPx = targetX,
            yPx = targetY,
            vx = 0f,
            vy = 0f,
            facingRight = targetFacing,
            animState = targetAnim,
            anchor = targetAnchor,
            activeCustomIdleId = null,
            frameIndex = resetFrame,
            justAppeared = false,
            stateTimerSec = nextTimer,
        )
    }

    private data class LockedPoseSpec(
        val anim: ShimejiAnimState,
        val anchor: ShimejiAnchor,
        val x: Float,
        val y: Float,
        val facingRight: Boolean,
    )

    /**
     * Applies a targeted incoming signal addressed strictly to this character.
     */
    fun applyIncomingSignal(
        sim: ShimejiSimulationState,
        signal: ShimejiSignal,
        bottomSafeFloor: Float,
        isPrimaryHugRenderer: Boolean,
    ): ShimejiSimulationState =
        when (signal.type) {
            ShimejiSignalType.REQUEST_HUG -> {
                if (sim.anchor == ShimejiAnchor.FLOOR &&
                    sim.animState != ShimejiAnimState.PICK_UP &&
                    sim.animState != ShimejiAnimState.STRUGGLE &&
                    sim.animState != ShimejiAnimState.HUG &&
                    sim.animState != ShimejiAnimState.INTERACT_WAIT &&
                    sim.animState != ShimejiAnimState.APPROACH_TARGET
                ) {
                    sim.copy(
                        animState = ShimejiAnimState.APPROACH_TARGET,
                        partnerRoleId = signal.fromRoleId,
                        interactTargetX = signal.targetX,
                        interactTargetY = signal.targetY,
                        facingRight = signal.targetX >= sim.xPx,
                        yPx = bottomSafeFloor,
                        hideForCombinedHug = false,
                        isHugRenderer = false,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else {
                    sim
                }
            }
            ShimejiSignalType.ARRIVED_FOR_HUG -> {
                sim.copy(
                    animState = ShimejiAnimState.HUG,
                    partnerRoleId = signal.fromRoleId,
                    yPx = bottomSafeFloor,
                    anchor = ShimejiAnchor.FLOOR,
                    hideForCombinedHug = false,
                    isHugRenderer = true,
                    frameIndex = 0,
                    cycleCount = 0,
                    stateTimerSec = 0f,
                )
            }
            ShimejiSignalType.CANCEL_INTERACTION -> {
                if (sim.animState == ShimejiAnimState.INTERACT_WAIT ||
                    sim.animState == ShimejiAnimState.APPROACH_TARGET ||
                    sim.animState == ShimejiAnimState.HUG
                ) {
                    sim.copy(
                        animState = ShimejiAnimState.STAND,
                        partnerRoleId = null,
                        hideForCombinedHug = false,
                        isHugRenderer = false,
                        frameIndex = 0,
                        cycleCount = 0,
                        stateTimerSec = 0f,
                    )
                } else {
                    sim
                }
            }
        }

    fun createWallJump(
        current: ShimejiSimulationState,
        minX: Float,
        maxX: Float,
        topSafeMargin: Float,
        bottomSafeFloor: Float,
        leapLeft: Boolean,
        targetHeightFraction: Float = 0.58f,
    ): ShimejiSimulationState {
        val arenaH = (bottomSafeFloor - topSafeMargin).coerceAtLeast(120f)
        val targetRise = (arenaH * targetHeightFraction.coerceIn(0.32f, 0.85f)).coerceAtLeast(120f)
        val jumpVy = -sqrt(2f * GRAVITY * targetRise)
        val dist = (if (leapLeft) current.xPx - minX else maxX - current.xPx).coerceAtLeast(48f)
        val timeToApex = (-jumpVy / GRAVITY).coerceAtLeast(0.22f)
        // Reach the wall right around apex/early descent so wall-latch reliably fires on any screen size.
        val jumpSpeedX = (dist / (timeToApex * 0.92f)).coerceIn(220f, 2200f)
        val jumpVx = if (leapLeft) -jumpSpeedX else jumpSpeedX
        return current.copy(
            animState = ShimejiAnimState.JUMP,
            vx = jumpVx,
            vy = jumpVy,
            facingRight = !leapLeft,
            anchor = ShimejiAnchor.AIRBORNE,
            frameIndex = 0,
            cycleCount = 0,
            stateTimerSec = 0f,
        )
    }

    fun createCeilingJump(
        current: ShimejiSimulationState,
        minX: Float,
        maxX: Float,
        topSafeMargin: Float,
        bottomSafeFloor: Float,
        horizontalDriftFraction: Float = 0f,
    ): ShimejiSimulationState {
        val arenaW = (maxX - minX).coerceAtLeast(100f)
        val arenaH = (bottomSafeFloor - topSafeMargin).coerceAtLeast(120f)
        // 1.12x arenaH guarantees the arc cleanly reaches topSafeMargin on any phone height.
        val targetRise = arenaH * 1.12f
        val ceilingVy = -sqrt(2f * GRAVITY * targetRise)
        val ceilingVx = horizontalDriftFraction.coerceIn(-0.5f, 0.5f) * arenaW.coerceAtMost(480f)
        return current.copy(
            animState = ShimejiAnimState.JUMP,
            vx = ceilingVx,
            vy = ceilingVy,
            facingRight = ceilingVx >= 0f,
            anchor = ShimejiAnchor.AIRBORNE,
            frameIndex = 0,
            cycleCount = 0,
            stateTimerSec = 0f,
        )
    }

    private fun pickNextFloorBehavior(
        current: ShimejiSimulationState,
        cfg: ShimejiSettings,
        minX: Float = 0f,
        maxX: Float,
        topSafeMargin: Float = 48f,
        bottomSafeFloor: Float = 800f,
        customIdleActionIds: List<String> = emptyList(),
    ): ShimejiSimulationState {
        val rng = Random(seedCounter++)
        val roll = rng.nextFloat()
        val nearLeft = current.xPx <= minX + 36f
        val nearRight = current.xPx >= maxX - 36f
        val nearEdge = nearLeft || nearRight
        val cycles = rng.nextInt(2, 4) // 2 or 3 loops

        val wallJumpThreshold = (cfg.climbProbability * 0.72f).coerceIn(0.20f, 0.48f)
        val ceilingJumpThreshold = wallJumpThreshold + (cfg.climbProbability * 0.40f).coerceIn(0.10f, 0.24f)

        return when {
            customIdleActionIds.isNotEmpty() && rng.nextFloat() < 0.18f -> {
                val chosenCustom = customIdleActionIds[rng.nextInt(customIdleActionIds.size)]
                current.copy(
                    animState = ShimejiAnimState.STAND,
                    activeCustomIdleId = chosenCustom,
                    frameIndex = 0,
                    cycleCount = 0,
                    targetIdleCycles = cycles,
                    stateTimerSec = 0f,
                )
            }
            nearEdge && roll < cfg.peekProbability ->
                beginWalkToPeekSide(
                    current = current,
                    minX = minX,
                    maxX = maxX,
                    topSafeMargin = topSafeMargin,
                    bottomSafeFloor = bottomSafeFloor,
                    random = rng,
                    lockAfterArrival = false,
                )
            roll < wallJumpThreshold -> {
                val leapLeft =
                    when {
                        nearLeft -> false
                        nearRight -> true
                        current.xPx < (minX + maxX) * 0.5f -> rng.nextFloat() < 0.75f
                        else -> rng.nextFloat() < 0.25f
                    }
                createWallJump(
                    current = current,
                    minX = minX,
                    maxX = maxX,
                    topSafeMargin = topSafeMargin,
                    bottomSafeFloor = bottomSafeFloor,
                    leapLeft = leapLeft,
                    targetHeightFraction = 0.45f + rng.nextFloat() * 0.32f,
                )
            }
            roll < ceilingJumpThreshold -> {
                createCeilingJump(
                    current = current,
                    minX = minX,
                    maxX = maxX,
                    topSafeMargin = topSafeMargin,
                    bottomSafeFloor = bottomSafeFloor,
                    horizontalDriftFraction = (rng.nextFloat() - 0.5f) * 0.5f,
                )
            }
            roll < ceilingJumpThreshold + 0.10f -> {
                current.copy(
                    animState = ShimejiAnimState.PEEK_BOTTOM,
                    activeCustomIdleId = null,
                    frameIndex = 0,
                    cycleCount = 0,
                    holdPeekSec = 2.6f + rng.nextFloat() * 1.8f,
                    stateTimerSec = 0f,
                )
            }
            roll < ceilingJumpThreshold + 0.10f + cfg.sleepProbability * 0.6f -> {
                current.copy(
                    animState = ShimejiAnimState.SLEEP,
                    activeCustomIdleId = null,
                    frameIndex = 0,
                    cycleCount = 0,
                    targetIdleCycles = cycles,
                    stateTimerSec = 0f,
                )
            }
            roll < ceilingJumpThreshold + 0.22f + cfg.sleepProbability * 0.6f -> {
                current.copy(
                    animState = ShimejiAnimState.IDLE_SPIN,
                    activeCustomIdleId = null,
                    frameIndex = 0,
                    cycleCount = 0,
                    targetIdleCycles = cycles,
                    stateTimerSec = 0f,
                )
            }
            roll < ceilingJumpThreshold + 0.32f + cfg.sleepProbability * 0.6f -> {
                current.copy(
                    animState = ShimejiAnimState.SIT_SWING_LEGS,
                    activeCustomIdleId = null,
                    frameIndex = 0,
                    cycleCount = 0,
                    targetIdleCycles = cycles,
                    stateTimerSec = 0f,
                )
            }
            roll < ceilingJumpThreshold + 0.40f + cfg.sleepProbability * 0.6f -> {
                current.copy(
                    animState = ShimejiAnimState.CRAWL,
                    activeCustomIdleId = null,
                    facingRight = if (current.xPx <= minX + 8f) true else if (current.xPx >= maxX - 8f) false else rng.nextBoolean(),
                    frameIndex = 0,
                    cycleCount = 0,
                    stateTimerSec = 0f,
                )
            }
            else -> {
                current.copy(
                    animState = ShimejiAnimState.WALK,
                    activeCustomIdleId = null,
                    facingRight = if (current.xPx <= minX + 8f) true else if (current.xPx >= maxX - 8f) false else rng.nextBoolean(),
                    frameIndex = 0,
                    cycleCount = 0,
                    stateTimerSec = 0f,
                )
            }
        }
    }
}

/**
 * Compact command event dispatched from the unified role menu to a single Shimeji actor.
 */
internal data class ShimejiRoleCommand(
    val seq: Long,
    val actionMode: String,
)

/**
 * Shared dropdown bar composable matching the desktop overlay's 「当前操作角色」 switcher style.
 */
@Composable
internal fun PetMenuRoleDropdown(
    prefixLabel: String,
    activeRoles: List<String>,
    selectedRoleId: String,
    accentColor: Color,
    onSelectRole: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            border = BorderStroke(2.dp, StyleC.Black),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { expanded = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$prefixLabel${ShimejiRoleIds.displayName(selectedRoleId)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = StyleC.Black,
                    maxLines = 1,
                )
                Text(
                    text = if (expanded) "▴" else "▾",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = StyleC.Black,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Color.White,
        ) {
            activeRoles.forEach { rid ->
                val isSelected = rid == selectedRoleId
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isSelected) "✓ ${ShimejiRoleIds.displayName(rid)}" else ShimejiRoleIds.displayName(rid),
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = StyleC.Black,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectRole(rid)
                    },
                    modifier = if (isSelected) Modifier.background(accentColor.copy(alpha = 0.45f)) else Modifier,
                )
            }
        }
    }
}

/**
 * In-app Shimeji preview overlay (supports simultaneous roles with independent settings,
 * unified top role dropdown, prerequisite peek/hang transitions, and dual-role hug picker).
 */
@Composable
fun ShimejiOverlay(
    settings: ShimejiSettings,
    roleBPresent: Boolean,
    roleCPresent: Boolean = false,
    roleDPresent: Boolean = false,
    customRoles: List<CustomOcRoleSpec> = emptyList(),
    customIdleActions: List<CustomShimejiIdleAction> = emptyList(),
    primaryColor: Color = JellyPalette.BerrySoft,
    hairColor: Color = JellyPalette.BerryPink,
    accentColor: Color = JellyPalette.LemonJelly,
    onUpdateSettings: (((ShimejiSettings) -> ShimejiSettings) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!settings.enabled) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val currentSettings by rememberUpdatedState(settings)

    val activeRoles =
        remember(
            settings.roleAEnabled,
            settings.roleBEnabled,
            settings.roleCEnabled,
            settings.roleDEnabled,
            settings.extraEnabledRoles,
            roleBPresent,
            roleCPresent,
            roleDPresent,
            customRoles,
        ) {
            buildList {
                if (settings.roleAEnabled) add(ShimejiRoleIds.ROLE_A)
                if (settings.roleBEnabled && roleBPresent) add(ShimejiRoleIds.ROLE_B)
                if (settings.roleCEnabled && roleCPresent) add(ShimejiRoleIds.ROLE_C)
                if (settings.roleDEnabled && roleDPresent) add(ShimejiRoleIds.ROLE_D)
                customRoles.forEach { c ->
                    if (c.hasShimeji && settings.isRoleEnabled(c.id)) add(c.id)
                }
            }
        }
    if (activeRoles.isEmpty()) return

    val signalBus = remember { ShimejiSignalBus() }
    val coordinator = remember(signalBus) { ShimejiDuoCoordinator(signalBus) }
    LaunchedEffect(activeRoles) {
        signalBus.setActiveRoles(activeRoles)
    }

    // Lazy shared cache: only decodes bitmaps for roles currently summoned
    var showMenu by remember { mutableStateOf(false) }
    var menuRoleId by remember { mutableStateOf(ShimejiRoleIds.ROLE_A) }
    var showHugPicker by remember { mutableStateOf(false) }
    var hugInitiator by remember { mutableStateOf(ShimejiRoleIds.ROLE_A) }
    var hugReceiver by remember { mutableStateOf(ShimejiRoleIds.ROLE_B) }
    var commandSeq by remember { mutableStateOf(0L) }
    var roleCommands by remember { mutableStateOf<Map<String, ShimejiRoleCommand>>(emptyMap()) }
    var forcedHugSignalSeq by remember { mutableStateOf(0L) }
    var forcedHugInitiator by remember { mutableStateOf<Triple<Long, String, String>?>(null) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val maxAllowedSizePx = minOf(maxW * 0.45f, maxH * 0.40f).coerceAtLeast(48f)
        val topSafeMargin = with(density) { 42.dp.toPx() }

        val spawnFractions = remember { listOf(0.76f, 0.22f, 0.50f, 0.08f, 0.88f, 0.36f, 0.64f, 0.14f) }
        val roleColors =
            remember(primaryColor, hairColor, accentColor, customRoles) {
                buildMap {
                    put(ShimejiRoleIds.ROLE_A, Triple(primaryColor, hairColor, accentColor))
                    put(ShimejiRoleIds.ROLE_B, Triple(JellyPalette.MintJelly, Color(0xFF42322F), JellyPalette.LemonJelly))
                    put(ShimejiRoleIds.ROLE_C, Triple(Color(0xFF93C5FD), Color(0xFFC4B5FD), Color(0xFFFDE047)))
                    put(ShimejiRoleIds.ROLE_D, Triple(Color(0xFFFCA5A5), Color(0xFFFBBF24), Color(0xFFFEF3C7)))
                    customRoles.forEach { c ->
                        put(c.id, Triple(Color(c.primaryColorHex), Color(c.hairColorHex), Color(c.accentColorHex)))
                    }
                }
            }

        activeRoles.forEachIndexed { idx, roleId ->
            val palette = roleColors[roleId] ?: Triple(primaryColor, hairColor, accentColor)
            val roleCfg = settings.configFor(roleId)
            val petSizePx = with(density) { roleCfg.sizeDp.dp.toPx() }.coerceIn(48f, maxAllowedSizePx)
            val bottomSafeFloor = (maxH - petSizePx).coerceAtLeast(topSafeMargin)
            val maxX = (maxW - petSizePx).coerceAtLeast(0f)
            val candidates = activeRoles.filter { it != roleId }
            val repo = remember(context, roleId) { ShimejiFrameRepositoryCache.get(context, roleId) }
            ShimejiInAppActor(
                roleId = roleId,
                candidateTargetRoleIds = candidates,
                activeRoleCount = activeRoles.size,
                initialXFraction = spawnFractions.getOrElse(idx) { 0.5f },
                frameRepo = repo,
                signalBus = signalBus,
                coordinator = coordinator,
                settings = currentSettings,
                roleConfig = roleCfg,
                pendingCommand = roleCommands[roleId],
                forcedHugTrigger = forcedHugInitiator?.takeIf { it.second == roleId },
                petSizePx = petSizePx,
                maxW = maxW,
                maxH = maxH,
                maxX = maxX,
                topSafeMargin = topSafeMargin,
                bottomSafeFloor = bottomSafeFloor,
                primaryColor = palette.first,
                hairColor = palette.second,
                accentColor = palette.third,
                onDoubleTap = { tappedRoleId ->
                    menuRoleId = tappedRoleId
                    hugInitiator = tappedRoleId
                    hugReceiver = activeRoles.firstOrNull { it != tappedRoleId } ?: ""
                    showHugPicker = false
                    showMenu = true
                },
            )
        }

        if (showMenu && onUpdateSettings != null) {
            val effectiveRoleId = if (menuRoleId in activeRoles) menuRoleId else activeRoles.first()
            val selectedCfg = settings.configFor(effectiveRoleId)
            var menuOffset by remember(showMenu) { mutableStateOf(Offset.Zero) }
            var actionPage by remember(showMenu, effectiveRoleId) { mutableIntStateOf(0) }
            val roleCustomOptions =
                remember(customIdleActions, effectiveRoleId) {
                    customIdleActions
                        .filter { it.roleId == effectiveRoleId }
                        .map { ShimejiPoseLockModes.customMode(it.id) to it.name }
                }
            val allRoleActions = remember(roleCustomOptions) { ShimejiPoseLockModes.allOptions + roleCustomOptions }
            val totalPages = ((allRoleActions.size + 8) / 9).coerceAtLeast(1)
            val safePage = actionPage.coerceIn(0, totalPages - 1)
            val pageActions = allRoleActions.subList(safePage * 9, minOf(allRoleActions.size, (safePage + 1) * 9))

            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                        .pointerInput(Unit) {
                            detectTapGestures { showMenu = false }
                        },
                contentAlignment = Alignment.Center,
            ) {
                RetroWindowPanel(
                    windowTitle = "桌宠动作菜单",
                    headerColor = StyleA.HeaderPink,
                    onCloseClick = { showMenu = false },
                    modifier =
                        Modifier
                            .offset { IntOffset(menuOffset.x.roundToInt(), menuOffset.y.roundToInt()) }
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 330.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    menuOffset += dragAmount
                                }
                            }
                            .pointerInput(Unit) { detectTapGestures { } },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PetMenuRoleDropdown(
                            prefixLabel = "当前操作角色：",
                            activeRoles = activeRoles,
                            selectedRoleId = effectiveRoleId,
                            accentColor = StyleA.HeaderLemon,
                            onSelectRole = { nextRole ->
                                menuRoleId = nextRole
                                actionPage = 0
                                hugInitiator = nextRole
                                if (hugReceiver == nextRole || hugReceiver !in activeRoles) {
                                    hugReceiver = activeRoles.firstOrNull { it != nextRole } ?: ""
                                }
                            },
                        )
                        Text(
                            text = "动作与大小设置仅对当前选中角色生效 · 按住可拖动菜单",
                            fontSize = 10.sp,
                            color = StyleC.Black.copy(alpha = 0.68f),
                        )
                        val rows = pageActions.chunked(3)
                        rows.forEach { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                chunk.forEach { (mode, label) ->
                                    val selected = selectedCfg.poseLockMode == mode
                                    TactileLabelButton(
                                        text = label,
                                        containerColor = if (selected) StyleA.HeaderLemon else Color(0xFFF3F4F6),
                                        contentColor = StyleC.Black,
                                        onClick = {
                                            onUpdateSettings { s -> s.updateRole(effectiveRoleId) { it.copy(poseLockMode = mode) } }
                                            commandSeq += 1L
                                            roleCommands = roleCommands + (effectiveRoleId to ShimejiRoleCommand(commandSeq, mode))
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(3 - chunk.size) {
                                    Box(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        if (totalPages > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TactileLabelButton(
                                    text = "上一页",
                                    containerColor = Color(0xFFF3F4F6),
                                    contentColor = if (safePage > 0) StyleC.Black else Color.Gray,
                                    onClick = { if (safePage > 0) actionPage = safePage - 1 },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${safePage + 1}/$totalPages",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StyleC.Black,
                                )
                                TactileLabelButton(
                                    text = "下一页",
                                    containerColor = Color(0xFFF3F4F6),
                                    contentColor = if (safePage < totalPages - 1) StyleC.Black else Color.Gray,
                                    onClick = { if (safePage < totalPages - 1) actionPage = safePage + 1 },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        if (activeRoles.size >= 2) {
                            TactileLabelButton(
                                text = "发起拥抱",
                                containerColor = StyleC.AcidGreen,
                                contentColor = StyleC.Black,
                                onClick = {
                                    showHugPicker = !showHugPicker
                                    if (showHugPicker) {
                                        hugInitiator = effectiveRoleId
                                        if (hugReceiver == hugInitiator || hugReceiver !in activeRoles) {
                                            hugReceiver = activeRoles.firstOrNull { it != hugInitiator } ?: ""
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (showHugPicker) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFECFDF5),
                                    border = BorderStroke(2.dp, StyleC.Black),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        PetMenuRoleDropdown(
                                            prefixLabel = "发起者：",
                                            activeRoles = activeRoles,
                                            selectedRoleId = hugInitiator,
                                            accentColor = StyleC.AcidGreen,
                                            onSelectRole = { nextInit ->
                                                hugInitiator = nextInit
                                                val others = activeRoles.filter { it != nextInit }
                                                if (hugReceiver !in others && others.isNotEmpty()) {
                                                    hugReceiver = others.first()
                                                }
                                            },
                                        )
                                        val validReceivers = activeRoles.filter { it != hugInitiator }
                                        PetMenuRoleDropdown(
                                            prefixLabel = "接受者：",
                                            activeRoles = validReceivers,
                                            selectedRoleId = if (hugReceiver in validReceivers) hugReceiver else validReceivers.first(),
                                            accentColor = StyleA.HeaderLemon,
                                            onSelectRole = { nextRecv -> hugReceiver = nextRecv },
                                        )
                                        TactileLabelButton(
                                            text = "确认拥抱",
                                            containerColor = StyleA.HeaderLemon,
                                            contentColor = StyleC.Black,
                                            onClick = {
                                                val recv = if (hugReceiver in validReceivers) hugReceiver else validReceivers.firstOrNull()
                                                if (recv != null && recv != hugInitiator) {
                                                    onUpdateSettings { s ->
                                                        s.updateRole(hugInitiator) { it.copy(poseLockMode = ShimejiPoseLockModes.FREE) }
                                                            .updateRole(recv) { it.copy(poseLockMode = ShimejiPoseLockModes.FREE) }
                                                    }
                                                    val initSnap = signalBus.getSnapshot(hugInitiator)
                                                    val targetFloor = initSnap?.yPx ?: (maxH * 0.72f)
                                                    val sig =
                                                        signalBus.tryReserveAndSendHugRequest(
                                                            initiatorRoleId = hugInitiator,
                                                            targetRoleId = recv,
                                                            targetX = initSnap?.xPx ?: (maxW * 0.5f),
                                                            targetY = targetFloor,
                                                            ttlMs = 10_000L,
                                                            requireFloorSnapshots = false,
                                                            activeRoleCountOverride = activeRoles.size,
                                                        )
                                                    if (sig != null) {
                                                        forcedHugSignalSeq += 1L
                                                        forcedHugInitiator = Triple(forcedHugSignalSeq, hugInitiator, recv)
                                                    }
                                                    showHugPicker = false
                                                    showMenu = false
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "桌宠大小 ${selectedCfg.sizeDp.roundToInt()} dp",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StyleC.Black,
                            )
                            Slider(
                                value = selectedCfg.sizeDp.coerceIn(52f, 180f),
                                onValueChange = { nextSize ->
                                    onUpdateSettings { s -> s.updateRole(effectiveRoleId) { it.copy(sizeDp = nextSize) } }
                                },
                                valueRange = 52f..180f,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "透明度 ${(selectedCfg.opacity * 100f).roundToInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StyleC.Black,
                            )
                            Slider(
                                value = selectedCfg.opacity.coerceIn(0.15f, 1f),
                                onValueChange = { nextOp ->
                                    onUpdateSettings { s -> s.updateRole(effectiveRoleId) { it.copy(opacity = nextOp) } }
                                },
                                valueRange = 0.15f..1f,
                            )
                        }

                        TactileLabelButton(
                            text = if (settings.touchPassthrough) "穿透: 开" else "点击穿透",
                            containerColor = if (settings.touchPassthrough) StyleA.HeaderSky else Color(0xFFF3F4F6),
                            contentColor = StyleC.Black,
                            onClick = {
                                onUpdateSettings { it.copy(touchPassthrough = !it.touchPassthrough) }
                                showMenu = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TactileLabelButton(
                                text = "关闭当前",
                                containerColor = StyleA.HeaderLemon,
                                contentColor = StyleC.Black,
                                onClick = {
                                    onUpdateSettings { s ->
                                        val updated = s.withRoleEnabled(effectiveRoleId, false)
                                        val remaining =
                                            buildList {
                                                if (updated.roleAEnabled) add(ShimejiRoleIds.ROLE_A)
                                                if (updated.roleBEnabled && roleBPresent) add(ShimejiRoleIds.ROLE_B)
                                                if (updated.roleCEnabled && roleCPresent) add(ShimejiRoleIds.ROLE_C)
                                                if (updated.roleDEnabled && roleDPresent) add(ShimejiRoleIds.ROLE_D)
                                                customRoles.forEach { c ->
                                                    if (c.hasShimeji && updated.isRoleEnabled(c.id)) add(c.id)
                                                }
                                            }
                                        if (remaining.isEmpty()) updated.copy(enabled = false) else updated
                                    }
                                    showMenu = false
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TactileLabelButton(
                                text = "关闭全部",
                                containerColor = StyleD.NeonMagenta,
                                contentColor = Color.White,
                                onClick = {
                                    onUpdateSettings { it.copy(enabled = false) }
                                    showMenu = false
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShimejiInAppActor(
    roleId: String,
    candidateTargetRoleIds: List<String>,
    activeRoleCount: Int,
    initialXFraction: Float,
    frameRepo: ShimejiFrameRepository,
    signalBus: ShimejiSignalBus,
    coordinator: ShimejiDuoCoordinator,
    settings: ShimejiSettings,
    roleConfig: com.aistudio.occollection.core.model.ShimejiRoleConfig,
    pendingCommand: ShimejiRoleCommand?,
    forcedHugTrigger: Triple<Long, String, String>?,
    petSizePx: Float,
    maxW: Float,
    maxH: Float,
    maxX: Float,
    topSafeMargin: Float,
    bottomSafeFloor: Float,
    primaryColor: Color,
    hairColor: Color,
    accentColor: Color,
    onDoubleTap: (String) -> Unit,
) {
    val density = LocalDensity.current
    val currentSettings by rememberUpdatedState(settings)
    val currentRoleCfg by rememberUpdatedState(roleConfig)
    val effectiveSizeDp = with(density) { petSizePx.toDp() }
    val stepper = remember(roleId) { ShimejiStepper() }
    val imageCache = remember(frameRepo) { HashMap<android.graphics.Bitmap, androidx.compose.ui.graphics.ImageBitmap>() }

    var sim by remember(roleId) {
        mutableStateOf(
            ShimejiSimulationState(
                xPx = (maxX * initialXFraction).coerceIn(0f, maxX),
                yPx = bottomSafeFloor,
                animState = ShimejiAnimState.APPEAR,
                anchor = ShimejiAnchor.FLOOR,
                justAppeared = true,
            ),
        )
    }
    val velocityTracker = remember(roleId) { VelocityTracker() }

    LaunchedEffect(pendingCommand?.seq) {
        val cmd = pendingCommand ?: return@LaunchedEffect
        sim =
            stepper.triggerMenuAction(
                current = sim,
                actionMode = cmd.actionMode,
                minX = 0f,
                maxX = maxX,
                topSafeMargin = topSafeMargin,
                bottomSafeFloor = bottomSafeFloor,
            )
    }

    LaunchedEffect(forcedHugTrigger?.first) {
        val trig = forcedHugTrigger ?: return@LaunchedEffect
        val partnerId = trig.third
        val partnerSnap = signalBus.getSnapshot(partnerId)
        sim =
            sim.copy(
                anchor = ShimejiAnchor.FLOOR,
                yPx = bottomSafeFloor,
                animState = ShimejiAnimState.INTERACT_WAIT,
                partnerRoleId = partnerId,
                interactTargetX = partnerSnap?.xPx ?: sim.xPx,
                interactTargetY = bottomSafeFloor,
                facingRight = (partnerSnap?.xPx ?: sim.xPx) >= sim.xPx,
                isHugRenderer = true,
                hideForCombinedHug = false,
                pendingAction = ShimejiPendingAction.NONE,
                frameIndex = 0,
                cycleCount = 0,
                stateTimerSec = 0f,
            )
    }

    LaunchedEffect(petSizePx, maxX, bottomSafeFloor) {
        sim =
            sim.copy(
                xPx =
                    when (sim.anchor) {
                        ShimejiAnchor.LEFT_WALL -> 0f
                        ShimejiAnchor.RIGHT_WALL -> maxX
                        else -> sim.xPx.coerceIn(0f, maxX)
                    },
                yPx =
                    when (sim.anchor) {
                        ShimejiAnchor.FLOOR -> bottomSafeFloor
                        ShimejiAnchor.CEILING -> topSafeMargin
                        else -> sim.yPx.coerceIn(topSafeMargin, bottomSafeFloor)
                    },
            )
    }

    LaunchedEffect(maxW, maxH, petSizePx, settings.enabled, candidateTargetRoleIds, activeRoleCount) {
        frameRepo.ensureLoaded()
        var lastNanos = 0L
        var accumDt = 0f
        var lastSnapX = Float.NaN
        var lastSnapY = Float.NaN
        var lastSnapAnchor: ShimejiAnchor? = null
        var lastSnapAnim: ShimejiAnimState? = null
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                    return@withFrameNanos
                }
                val rawDt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                accumDt += rawDt

                // Thermal frame pacing for in-app overlay pets:
                // 60Hz only during drag/airborne/approach run; ~30Hz walking/climbing; ~10Hz idle/sleeping
                val targetStepSec =
                    when {
                        sim.anchor == ShimejiAnchor.DRAGGED ||
                            sim.anchor == ShimejiAnchor.AIRBORNE ||
                            sim.animState == ShimejiAnimState.APPROACH_TARGET -> 0.015f
                        sim.animState == ShimejiAnimState.SLEEP ||
                            sim.animState == ShimejiAnimState.SIT ||
                            sim.animState == ShimejiAnimState.PEEK_SIDE ||
                            sim.animState == ShimejiAnimState.PEEK_BOTTOM ||
                            sim.animState == ShimejiAnimState.HANG_IDLE ||
                            sim.animState == ShimejiAnimState.INTERACT_WAIT -> 0.095f
                        else -> 0.032f
                    }
                if (accumDt < targetStepSec) return@withFrameNanos
                val dt = accumDt.coerceAtMost(0.08f)
                accumDt = 0f

                // Poll ONLY signals addressed specifically to this roleId
                val incoming = signalBus.pollNextFor(roleId)
                if (incoming != null) {
                    val prev = sim
                    sim = stepper.applyIncomingSignal(sim, incoming, bottomSafeFloor, isPrimaryHugRenderer = false)
                    if (incoming.type == ShimejiSignalType.CANCEL_INTERACTION) {
                        signalBus.releasePairFor(roleId)
                    } else if (incoming.type == ShimejiSignalType.REQUEST_HUG &&
                        prev.animState == sim.animState &&
                        sim.partnerRoleId != incoming.fromRoleId
                    ) {
                        signalBus.send(
                            fromRoleId = roleId,
                            targetRoleId = incoming.fromRoleId,
                            type = ShimejiSignalType.CANCEL_INTERACTION,
                        )
                    }
                }

                // Every free character can bidirectionally initiate toward another free character
                if (candidateTargetRoleIds.isNotEmpty() && currentRoleCfg.poseLockMode == ShimejiPoseLockModes.FREE) {
                    val chosenTarget =
                        coordinator.tickInitiatorCheck(
                            dt = dt,
                            initiatorRoleId = roleId,
                            candidateTargetRoleIds = candidateTargetRoleIds,
                            activeRoleCount = activeRoleCount,
                            hugProbability = currentSettings.hugProbability,
                            minDistancePx = petSizePx * 0.55f,
                            maxDistancePx = maxX.coerceAtLeast(petSizePx * 2f),
                        )
                    if (chosenTarget != null) {
                        val partnerSnap = signalBus.getSnapshot(chosenTarget)
                        sim =
                            sim.copy(
                                animState = ShimejiAnimState.INTERACT_WAIT,
                                partnerRoleId = chosenTarget,
                                interactTargetX = partnerSnap?.xPx ?: sim.xPx,
                                interactTargetY = bottomSafeFloor,
                                facingRight = (partnerSnap?.xPx ?: sim.xPx) >= sim.xPx,
                                isHugRenderer = true,
                                hideForCombinedHug = false,
                                pendingAction = ShimejiPendingAction.NONE,
                                frameIndex = 0,
                                cycleCount = 0,
                                stateTimerSec = 0f,
                            )
                    }
                }

                val prevState = sim.animState
                val prevPartner = sim.partnerRoleId
                val perRoleSettings =
                    currentSettings.copy(
                        poseLockMode = currentRoleCfg.poseLockMode,
                        sizeDp = currentRoleCfg.sizeDp,
                        opacity = currentRoleCfg.opacity,
                    )
                val customIds = frameRepo.getAvailableCustomIdleIds()
                val nextSim =
                    stepper.step(
                        sim = sim,
                        dt = dt,
                        cfg = perRoleSettings,
                        maxX = maxX,
                        topSafeMargin = topSafeMargin,
                        bottomSafeFloor = bottomSafeFloor,
                        minX = 0f,
                        loadedFrameCountFor = { st ->
                            when (st) {
                                ShimejiAnimState.HUG -> frameRepo.getPairHugFrames(sim.partnerRoleId).size
                                ShimejiAnimState.INTERACT_WAIT -> frameRepo.getPairPhaseFrames(sim.partnerRoleId, "wait", st).size
                                ShimejiAnimState.APPROACH_TARGET ->
                                    frameRepo.getSpriteFrames(ShimejiAnimState.WALK).ifEmpty {
                                        frameRepo.getSpriteFrames(ShimejiAnimState.APPROACH_TARGET)
                                    }.size
                                else -> frameRepo.getSpriteFrames(st).size
                            }
                        },
                        customIdleActionIds = customIds,
                        customIdleFrameCountFor = { cid -> frameRepo.getCustomIdleFrames(cid).size },
                    )
                if (nextSim != sim) {
                    sim = nextSim
                }

                // Notify initiator when responder arrives and transitions into HUG
                if (prevState == ShimejiAnimState.APPROACH_TARGET &&
                    sim.animState == ShimejiAnimState.HUG &&
                    sim.partnerRoleId != null
                ) {
                    signalBus.send(
                        fromRoleId = roleId,
                        targetRoleId = sim.partnerRoleId!!,
                        type = ShimejiSignalType.ARRIVED_FOR_HUG,
                        targetX = sim.xPx,
                        targetY = sim.yPx,
                    )
                }

                // Release mutual-exclusion pair lock when hug finishes or times out
                if (prevPartner != null && sim.partnerRoleId == null) {
                    signalBus.releasePairFor(roleId)
                }

                // Only update synchronized bus snapshot when meaningfully moved or state changed
                if (lastSnapX.isNaN() ||
                    kotlin.math.abs(sim.xPx - lastSnapX) > 1.5f ||
                    kotlin.math.abs(sim.yPx - lastSnapY) > 1.5f ||
                    sim.anchor != lastSnapAnchor ||
                    sim.animState != lastSnapAnim
                ) {
                    lastSnapX = sim.xPx
                    lastSnapY = sim.yPx
                    lastSnapAnchor = sim.anchor
                    lastSnapAnim = sim.animState
                    signalBus.updateSnapshot(
                        ShimejiRoleSnapshot(
                            roleId = roleId,
                            xPx = sim.xPx,
                            yPx = sim.yPx,
                            anchor = sim.anchor,
                            animState = sim.animState,
                        ),
                    )
                }
            }
        }
    }

    if (sim.hideForCombinedHug) return

    val touchMod =
        if (settings.touchPassthrough) {
            Modifier
        } else {
            Modifier
                .pointerInput(roleId) {
                    detectTapGestures(onDoubleTap = { onDoubleTap(roleId) })
                }.pointerInput(maxW, maxH, petSizePx, roleId) {
                    detectDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        val partner = sim.partnerRoleId
                        if (partner != null) {
                            signalBus.send(
                                fromRoleId = roleId,
                                targetRoleId = partner,
                                type = ShimejiSignalType.CANCEL_INTERACTION,
                            )
                        }
                        sim =
                            sim.copy(
                                anchor = ShimejiAnchor.DRAGGED,
                                animState = ShimejiAnimState.PICK_UP,
                                vx = 0f,
                                vy = 0f,
                                partnerRoleId = null,
                                hideForCombinedHug = false,
                                pendingAction = ShimejiPendingAction.NONE,
                                frameIndex = 0,
                                stateTimerSec = 0f,
                            )
                    },
                    onDragEnd = {
                        val vel = velocityTracker.calculateVelocity()
                        val rawVx = vel.x
                        val rawVy = vel.y
                        val snapDist = with(density) { 40.dp.toPx() }
                        val isNearLeftWall = sim.xPx <= snapDist
                        val isNearRightWall = sim.xPx >= maxX - snapDist
                        val isNearCeiling = sim.yPx <= topSafeMargin + snapDist
                        val isNearFloor = sim.yPx >= bottomSafeFloor - with(density) { 28.dp.toPx() }
                        val hasFling = hypot(rawVx.toDouble(), rawVy.toDouble()) > 220.0
                        val isThrownLeft = rawVx < -240f
                        val isThrownRight = rawVx > 240f
                        val isThrownUp = rawVy < -240f

                        sim =
                            when {
                                isNearCeiling -> {
                                    val cornerPad = minOf(16f, maxX * 0.12f).coerceAtLeast(0f)
                                    val safeX = sim.xPx.coerceIn(cornerPad, (maxX - cornerPad).coerceAtLeast(cornerPad))
                                    val crawlRight =
                                        when {
                                            isNearRightWall -> false
                                            isNearLeftWall -> true
                                            else -> rawVx >= 0f
                                        }
                                    ShimejiEdgeDebounce.onAnchorChanged(
                                        sim.copy(
                                            animState = ShimejiAnimState.HANG_CLIMB,
                                            facingRight = crawlRight,
                                            xPx = safeX,
                                            yPx = topSafeMargin,
                                            vx = 0f,
                                            vy = 0f,
                                            wallLatchCooldownSec = 0.65f,
                                            frameIndex = 0,
                                            cycleCount = 0,
                                            stateTimerSec = 0f,
                                        ),
                                        ShimejiAnchor.CEILING,
                                    )
                                }
                                isNearLeftWall && !isNearFloor ->
                                    ShimejiEdgeDebounce.onAnchorChanged(
                                        sim.copy(
                                            animState = ShimejiAnimState.WALL_CLIMB,
                                            facingRight = false,
                                            xPx = 0f,
                                            yPx = sim.yPx.coerceIn(topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX, bottomSafeFloor),
                                            vx = 0f,
                                            vy = 0f,
                                            ceilingLatchCooldownSec = 0.25f,
                                            frameIndex = 0,
                                            cycleCount = 0,
                                            stateTimerSec = 0f,
                                        ),
                                        ShimejiAnchor.LEFT_WALL,
                                    )
                                isNearRightWall && !isNearFloor ->
                                    ShimejiEdgeDebounce.onAnchorChanged(
                                        sim.copy(
                                            animState = ShimejiAnimState.WALL_CLIMB,
                                            facingRight = true,
                                            xPx = maxX,
                                            yPx = sim.yPx.coerceIn(topSafeMargin + ShimejiEdgeDebounce.TOP_CORNER_WALL_DEADZONE_PX, bottomSafeFloor),
                                            vx = 0f,
                                            vy = 0f,
                                            ceilingLatchCooldownSec = 0.25f,
                                            frameIndex = 0,
                                            cycleCount = 0,
                                            stateTimerSec = 0f,
                                        ),
                                        ShimejiAnchor.RIGHT_WALL,
                                    )
                                hasFling && (isThrownUp || isThrownLeft || isThrownRight) -> {
                                    val hFromTop = (sim.yPx - topSafeMargin).coerceAtLeast(80f)
                                    val boostVy =
                                        if (isThrownUp) {
                                            val minCeilVy = -sqrt(2f * ShimejiStepper.GRAVITY * (hFromTop * 0.95f))
                                            minOf(rawVy * 1.2f, minCeilVy).coerceIn(-2800f, -600f)
                                        } else {
                                            rawVy.coerceIn(-1800f, 800f)
                                        }
                                    val boostVx =
                                        when {
                                            isThrownLeft -> minOf(rawVx * 1.2f, -680f).coerceIn(-2200f, -320f)
                                            isThrownRight -> maxOf(rawVx * 1.2f, 680f).coerceIn(320f, 2200f)
                                            else -> rawVx.coerceIn(-1400f, 1400f)
                                        }
                                    sim.copy(
                                        anchor = ShimejiAnchor.AIRBORNE,
                                        animState = if (boostVy < 0f) ShimejiAnimState.JUMP else ShimejiAnimState.FALL,
                                        vx = boostVx,
                                        vy = boostVy,
                                        facingRight = if (boostVx > 10f) true else if (boostVx < -10f) false else sim.facingRight,
                                        frameIndex = 0,
                                        cycleCount = 0,
                                        stateTimerSec = 0f,
                                    )
                                }
                                isNearFloor ->
                                    sim.copy(
                                        anchor = ShimejiAnchor.FLOOR,
                                        animState = ShimejiAnimState.LAND,
                                        yPx = bottomSafeFloor,
                                        vx = 0f,
                                        vy = 0f,
                                        frameIndex = 0,
                                        cycleCount = 0,
                                        stateTimerSec = 0f,
                                    )
                                else ->
                                    sim.copy(
                                        anchor = ShimejiAnchor.AIRBORNE,
                                        animState = if (rawVy < 0f) ShimejiAnimState.JUMP else ShimejiAnimState.FALL,
                                        vx = rawVx.coerceIn(-1200f, 1200f),
                                        vy = rawVy.coerceIn(-1600f, 900f),
                                        facingRight = if (rawVx > 10f) true else if (rawVx < -10f) false else sim.facingRight,
                                        frameIndex = 0,
                                        cycleCount = 0,
                                        stateTimerSec = 0f,
                                    )
                            }
                        velocityTracker.resetTracking()
                    },
                    onDragCancel = {
                        velocityTracker.resetTracking()
                        sim = sim.copy(anchor = ShimejiAnchor.AIRBORNE, animState = ShimejiAnimState.FALL)
                    },
                ) { change, dragAmount ->
                    change.consume()
                    val nx = (sim.xPx + dragAmount.x).coerceIn(0f, maxX)
                    val ny = (sim.yPx + dragAmount.y).coerceIn(topSafeMargin, bottomSafeFloor)
                    velocityTracker.addPosition(change.uptimeMillis, Offset(nx, ny))
                    sim =
                        sim.copy(
                            xPx = nx,
                            yPx = ny,
                            facingRight = if (dragAmount.x > 1f) true else if (dragAmount.x < -1f) false else sim.facingRight,
                        )
                }
            }
        }

    // Combined hug sprite slightly wider visually so both characters fit cozily
    val drawSizeDp = if (sim.animState == ShimejiAnimState.HUG) effectiveSizeDp * 1.18f else effectiveSizeDp

    Canvas(
        modifier =
            Modifier
                .offset {
                    val xOff =
                        if (sim.animState == ShimejiAnimState.HUG) {
                            (sim.xPx - petSizePx * 0.09f).coerceIn(0f, (maxW - petSizePx * 1.18f).coerceAtLeast(0f))
                        } else {
                            sim.xPx.coerceIn(0f, maxX)
                        }
                    val yOff =
                        if (sim.animState == ShimejiAnimState.HUG) {
                            (bottomSafeFloor - petSizePx * 0.18f).coerceAtLeast(topSafeMargin)
                        } else {
                            sim.yPx.coerceIn(topSafeMargin, bottomSafeFloor)
                        }
                    IntOffset(xOff.roundToInt(), yOff.roundToInt())
                }.size(drawSizeDp)
                .graphicsLayer {
                    alpha = currentRoleCfg.opacity.coerceIn(0.15f, 1.0f)
                }.then(touchMod),
    ) {
        val customFrames =
            when {
                sim.animState == ShimejiAnimState.HUG -> frameRepo.getPairHugFrames(sim.partnerRoleId)
                sim.animState == ShimejiAnimState.INTERACT_WAIT -> frameRepo.getPairPhaseFrames(sim.partnerRoleId, "wait", ShimejiAnimState.INTERACT_WAIT)
                sim.animState == ShimejiAnimState.APPROACH_TARGET ->
                    frameRepo.getSpriteFrames(ShimejiAnimState.WALK).ifEmpty {
                        frameRepo.getSpriteFrames(ShimejiAnimState.APPROACH_TARGET)
                    }
                sim.animState == ShimejiAnimState.STAND && !sim.activeCustomIdleId.isNullOrBlank() ->
                    frameRepo.getCustomIdleFrames(sim.activeCustomIdleId).ifEmpty { frameRepo.getSpriteFrames(sim.animState) }
                else -> frameRepo.getSpriteFrames(sim.animState)
            }
        if (customFrames.isNotEmpty()) {
            val sprite = customFrames[sim.frameIndex % customFrames.size]
            val bmp = sprite.bitmap
            val rect = sprite.contentRect
            val placement =
                computeFlushSpritePlacement(
                    viewW = size.width,
                    viewH = size.height,
                    bmpW = bmp.width,
                    bmpH = bmp.height,
                    contentLeft = rect.left,
                    contentTop = rect.top,
                    contentRight = rect.right,
                    contentBottom = rect.bottom,
                    facingRight = if (sim.animState == ShimejiAnimState.HUG) false else sim.facingRight,
                    anchor = sim.anchor,
                    animState = sim.animState,
                    isOnLeftEdge = sim.xPx <= maxX * 0.5f,
                )
            val cachedImg = imageCache.getOrPut(bmp) { bmp.asImageBitmap() }
            withTransform(
                transformBlock = {
                    if (sim.facingRight && sim.animState != ShimejiAnimState.HUG) {
                        scale(
                            scaleX = -1f,
                            scaleY = 1f,
                            pivot = Offset(
                                placement.left + placement.width * 0.5f,
                                placement.top + placement.height * 0.5f,
                            ),
                        )
                    }
                },
            ) {
                drawImage(
                    image = cachedImg,
                    dstOffset = IntOffset(placement.left.roundToInt(), placement.top.roundToInt()),
                    dstSize = IntSize(placement.width.roundToInt(), placement.height.roundToInt()),
                )
            }
        } else {
            val center = Offset(size.width / 2f, size.height / 2f)
            withTransform(
                transformBlock = {
                    if (sim.facingRight) {
                        scale(scaleX = -1f, scaleY = 1f, pivot = center)
                    }
                },
            ) {
                drawProceduralShimejiFrame(
                    sim = sim,
                    primaryColor = primaryColor,
                    hairColor = hairColor,
                    accentColor = accentColor,
                )
            }
        }
    }
}


private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawProceduralShimejiFrame(
    sim: ShimejiSimulationState,
    primaryColor: Color,
    hairColor: Color,
    accentColor: Color,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = size.minDimension * 0.34f
    val wave = sin((sim.frameIndex.toFloat() / sim.animState.frameCount.coerceAtLeast(1)) * 2f * PI).toFloat()

    val (sx, sy) =
        when (sim.animState) {
            ShimejiAnimState.LAND -> if (sim.frameIndex == 0) 1.24f to 0.78f else 0.94f to 1.06f
            ShimejiAnimState.JUMP -> 0.88f to 1.14f
            ShimejiAnimState.FALL -> 0.92f to 1.08f
            ShimejiAnimState.STRUGGLE -> (1f + wave * 0.14f) to (1f - wave * 0.12f)
            ShimejiAnimState.SLEEP -> 1.14f to 0.84f
            ShimejiAnimState.IDLE_SPIN -> (1f + wave * 0.08f) to (1f - wave * 0.06f)
            ShimejiAnimState.SIT,
            ShimejiAnimState.SIT_SWING_LEGS,
            -> 1.06f to 0.94f
            ShimejiAnimState.WALK -> (1f + wave * 0.06f) to (1f - wave * 0.06f)
            else -> (1f + wave * 0.03f) to (1f - wave * 0.03f)
        }

    val expr =
        when (sim.animState) {
            ShimejiAnimState.SLEEP -> "sleep"
            ShimejiAnimState.STRUGGLE,
            ShimejiAnimState.PEEK_SIDE,
            ShimejiAnimState.PEEK_BOTTOM,
            -> "surprised"
            else -> "happy"
        }

    val legSwing =
        when (sim.animState) {
            ShimejiAnimState.SIT_SWING_LEGS -> wave * radius * 0.25f
            ShimejiAnimState.WALK,
            ShimejiAnimState.CRAWL,
            ShimejiAnimState.WALL_CLIMB,
            -> wave * radius * 0.22f
            ShimejiAnimState.STRUGGLE -> wave * radius * 0.30f
            else -> 0f
        }
    drawLine(
        color = JellyPalette.InkDeep,
        start = Offset(center.x - radius * 0.25f, center.y + radius * 0.65f),
        end = Offset(center.x - radius * 0.32f + legSwing, center.y + radius * 0.98f),
        strokeWidth = radius * 0.16f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = JellyPalette.InkDeep,
        start = Offset(center.x + radius * 0.22f, center.y + radius * 0.65f),
        end = Offset(center.x + radius * 0.28f - legSwing, center.y + radius * 0.98f),
        strokeWidth = radius * 0.16f,
        cap = StrokeCap.Round,
    )

    val drawCenter =
        if (sim.animState == ShimejiAnimState.PEEK_SIDE) {
            Offset(center.x - radius * 0.28f, center.y)
        } else {
            center
        }

    drawJellyOcPlaceholder(
        center = drawCenter,
        radius = radius,
        bodyColor = primaryColor,
        hairColor = hairColor,
        accentColor = accentColor,
        expressionId = expr,
        facingRight = false,
        squashX = sx,
        squashY = sy,
    )

    // Twirling baton cue for IDLE_SPIN ("转棍子")
    if (sim.animState == ShimejiAnimState.IDLE_SPIN) {
        val angleRad = wave * 1.4f
        val dx = kotlin.math.cos(angleRad.toDouble()).toFloat() * radius * 0.72f
        val dy = kotlin.math.sin(angleRad.toDouble()).toFloat() * radius * 0.72f
        val handCenter = Offset(center.x - radius * 0.58f, center.y + radius * 0.10f)
        drawLine(
            color = JellyPalette.SkyJelly,
            start = Offset(handCenter.x - dx, handCenter.y - dy),
            end = Offset(handCenter.x + dx, handCenter.y + dy),
            strokeWidth = radius * 0.14f,
            cap = StrokeCap.Round,
        )
    }

    if (sim.animState == ShimejiAnimState.SLEEP) {
        drawJellySphere(
            center = Offset(center.x - radius * 0.65f, center.y - radius * (0.95f + 0.15f * wave)),
            radius = radius * 0.13f,
            color = JellyPalette.SkySoft,
            alpha = 0.85f,
        )
    }

    if (sim.anchor == ShimejiAnchor.CEILING) {
        drawArc(
            color = JellyPalette.InkSoft,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.5f, center.y - radius * 1.15f),
            size = Size(radius, radius * 0.5f),
            style = Stroke(width = 3f, cap = StrokeCap.Round),
        )
    }
}
