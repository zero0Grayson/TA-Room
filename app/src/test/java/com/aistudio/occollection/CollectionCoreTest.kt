package com.aistudio.occollection

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.occollection.core.assets.AssetPipeline
import com.aistudio.occollection.core.model.AssetStatus
import com.aistudio.occollection.core.model.ShimejiSettings
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.ShimejiAnchor
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.ShimejiFrameRepository
import com.aistudio.occollection.shimeji.ShimejiSimulationState
import com.aistudio.occollection.shimeji.ShimejiStepper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CollectionCoreTest {
    @Test
    fun `registry contains 26 unique games and preserves night patrol style`() {
        val games = GameRegistry.allGames
        assertEquals(26, games.size)
        assertEquals(26, games.map { it.id }.toSet().size)

        val nightPatrol = GameRegistry.findById(GameRegistry.GAME_NIGHT_PATROL)!!
        assertFalse(nightPatrol.usesJellyStyle)
        assertTrue(nightPatrol.status.isPlayable)

        val others = games.filter { it.id != GameRegistry.GAME_NIGHT_PATROL }
        assertTrue(others.all { it.usesJellyStyle })
    }

    @Test
    fun `shimeji loads all bundled official PNG frames for all 22 animation states`() {
        assertEquals(22, ShimejiAnimState.entries.size)
        assertEquals(10, ShimejiAnimState.APPEAR.frameCount)
        assertEquals(4, ShimejiAnimState.STRUGGLE.frameCount)
        assertEquals(6, ShimejiAnimState.IDLE_SPIN.frameCount)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val pipeline = AssetPipeline(context)
        assertTrue(pipeline.hasShimejiRoleBAssets())

        val repoA = ShimejiFrameRepository(context, com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A).apply { reload() }
        assertEquals(10, repoA.frameCountFor(ShimejiAnimState.APPEAR))
        assertEquals(4, repoA.frameCountFor(ShimejiAnimState.WALK))
        assertEquals(4, repoA.frameCountFor(ShimejiAnimState.STAND))
        assertEquals(4, repoA.frameCountFor(ShimejiAnimState.CRAWL))
        assertEquals(4, repoA.frameCountFor(ShimejiAnimState.WALL_CLIMB))
        assertEquals(4, repoA.frameCountFor(ShimejiAnimState.HANG_CLIMB))
        assertEquals(1, repoA.frameCountFor(ShimejiAnimState.PEEK_SIDE))
        assertEquals(1, repoA.frameCountFor(ShimejiAnimState.PEEK_BOTTOM))
        assertEquals(6, repoA.frameCountFor(ShimejiAnimState.IDLE_SPIN))
        assertEquals(4, repoA.frameCountFor(ShimejiAnimState.SLEEP))
        assertEquals(2, repoA.frameCountFor(ShimejiAnimState.LAND))
        assertEquals(4, repoA.frameCountFor(ShimejiAnimState.STRUGGLE))
        assertTrue(repoA.frameCountFor(ShimejiAnimState.HUG) >= 1)

        val repoB = ShimejiFrameRepository(context, com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B).apply { reload() }
        assertTrue(repoB.frameCountFor(ShimejiAnimState.STAND) >= 1)
        assertTrue(repoB.frameCountFor(ShimejiAnimState.WALK) >= 1)
        assertTrue(repoB.frameCountFor(ShimejiAnimState.SLEEP) >= 1)
    }

    @Test
    fun `shimeji plays full 1-to-10 appear frames on summon before stand then walk`() {
        val stepper = ShimejiStepper()
        val cfg = ShimejiSettings()
        var sim =
            ShimejiSimulationState(
                xPx = 200f,
                yPx = 800f,
                animState = ShimejiAnimState.APPEAR,
                anchor = ShimejiAnchor.FLOOR,
                justAppeared = true,
            )

        var sawStand = false
        var sawWalk = false
        var maxAppearFrame = 0

        repeat(240) {
            sim =
                stepper.step(
                    sim = sim,
                    dt = 0.02f,
                    cfg = cfg,
                    maxX = 600f,
                    topSafeMargin = 40f,
                    bottomSafeFloor = 800f,
                    loadedFrameCountFor = { st -> st.frameCount },
                )
            if (sim.animState == ShimejiAnimState.APPEAR) {
                maxAppearFrame = maxOf(maxAppearFrame, sim.frameIndex)
            } else if (sim.animState == ShimejiAnimState.STAND) {
                sawStand = true
            } else if (sim.animState == ShimejiAnimState.WALK) {
                sawWalk = true
            }
        }

        assertEquals(9, maxAppearFrame)
        assertTrue(sawStand)
        assertTrue(sawWalk)
    }

    @Test
    fun `all 26 minigames are completed and playable`() {
        assertEquals(26, GameRegistry.allGames.size)
        assertTrue(GameRegistry.allGames.all { it.status.isPlayable })
    }

    @Test
    fun `desktop screen bounds strictly clamps pet size inside visible display`() {
        val bounds =
            com.aistudio.occollection.shimeji.DesktopScreenBounds(
                widthPx = 1080f,
                heightPx = 2400f,
                leftInsetPx = 0f,
                topInsetPx = 90f,
                rightInsetPx = 0f,
                bottomInsetPx = 120f,
                density = 3f,
            )
        // Even if user passes a huge px request, pet size stays bounded inside screen
        val oversized = bounds.clampPetPx(requestedPx = 1800f)
        assertTrue(oversized <= (1080f * 0.45f).toInt() + 1)
        assertTrue(oversized >= 72)

        // Tiny request also respects minimum size
        val tiny = bounds.clampPetPx(requestedPx = 10f)
        assertTrue(tiny >= 72)
    }

    @Test
    fun `singing pet stays stationary by default while reacting to music and blinking`() {
        val stepper = com.aistudio.occollection.shimeji.SingingPetStepper()
        val settings =
            com.aistudio.occollection.core.model.SingingPetSettings(
                enabled = true,
                autoWander = false,
                opacity = 0.65f,
                touchPassthrough = true,
            )
        var sim = com.aistudio.occollection.shimeji.SingingPetSimulationState(xPx = 300f, yPx = 500f)
        val singingSample =
            com.aistudio.occollection.shimeji.MusicLipSyncMonitor.LipSyncSample(
                vowel = com.aistudio.occollection.shimeji.VowelShape.A,
                intensity = 0.8f,
                musicDetected = true,
                usingFft = false,
            )
        repeat(60) {
            sim =
                stepper.step(
                    sim = sim,
                    dt = 0.05f,
                    settings = settings,
                    sample = singingSample,
                    minX = 0f,
                    maxX = 800f,
                    topMargin = 50f,
                    bottomFloor = 1800f,
                )
        }
        // Stationary when autoWander is false (draggable anytime)
        assertEquals(300f, sim.xPx, 0.01f)
        assertEquals(500f, sim.yPx, 0.01f)
        assertEquals(com.aistudio.occollection.shimeji.VowelShape.A, sim.vowel)
    }

    @Test
    fun `repository persists opacity and touch passthrough for both desktop pets`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = com.aistudio.occollection.core.data.CollectionRepository(context)
            repo.updateShimejiSettings {
                ShimejiSettings(
                    enabled = true,
                    opacity = 0.45f,
                    touchPassthrough = true,
                    roleBEnabled = false,
                    hugProbability = 0.62f,
                )
            }
            repo.updateSingingPetSettings {
                com.aistudio.occollection.core.model.SingingPetSettings(
                    enabled = true,
                    autoWander = false,
                    opacity = 0.55f,
                    touchPassthrough = true,
                )
            }

            val restored = repo.stateFlow.first()
            assertEquals(0.45f, restored.shimejiSettings.opacity, 0.01f)
            assertTrue(restored.shimejiSettings.touchPassthrough)
            assertFalse(restored.shimejiSettings.roleBEnabled)
            assertEquals(0.62f, restored.shimejiSettings.hugProbability, 0.01f)
            assertEquals(0.55f, restored.singingPetSettings.opacity, 0.01f)
            assertTrue(restored.singingPetSettings.touchPassthrough)
            assertFalse(restored.singingPetSettings.autoWander)
        }

    @Test
    fun `missing official art resolves to placeholder for playable jelly games`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pipeline = AssetPipeline(context)
        val suikaAssets = pipeline.resolveGameAssets(GameRegistry.GAME_SUIKA_MERGE)
        assertTrue(suikaAssets.isNotEmpty())
        assertTrue(suikaAssets.all { it.status == AssetStatus.PLACEHOLDER })
    }

    @Test
    fun `shimeji flush bounds sit tightly at physical screen edges`() {
        val bounds =
            com.aistudio.occollection.shimeji.DesktopScreenBounds(
                widthPx = 1080f,
                heightPx = 2400f,
                leftInsetPx = 0f,
                topInsetPx = 96f,
                rightInsetPx = 0f,
                bottomInsetPx = 144f,
                density = 3f,
            )
        assertEquals(0f, bounds.flushMinX(), 0.001f)
        assertEquals(816f, bounds.flushMaxX(264f), 0.001f)
        assertEquals(0f, bounds.flushTop(), 0.001f)
        assertEquals(2136f, bounds.flushBottom(264f), 0.001f)
    }

    @Test
    fun `flush sprite placement aligns opaque pixels strictly against every edge even when mirrored`() {
        // 200x200 sprite with transparent padding around opaque box [40, 20, 170, 180]
        val viewSize = 100f
        val scale = viewSize / 200f // 0.5f

        val floorNormal =
            com.aistudio.occollection.shimeji.computeFlushSpritePlacement(
                viewW = viewSize, viewH = viewSize,
                bmpW = 200, bmpH = 200,
                contentLeft = 40, contentTop = 20, contentRight = 170, contentBottom = 180,
                facingRight = false, anchor = ShimejiAnchor.FLOOR,
                animState = ShimejiAnimState.WALK, isOnLeftEdge = false,
            )
        // Opaque bottom edge sits strictly at y = viewSize (100f)
        assertEquals(viewSize, floorNormal.top + 180f * scale, 0.01f)

        val ceilNormal =
            com.aistudio.occollection.shimeji.computeFlushSpritePlacement(
                viewW = viewSize, viewH = viewSize,
                bmpW = 200, bmpH = 200,
                contentLeft = 40, contentTop = 20, contentRight = 170, contentBottom = 180,
                facingRight = false, anchor = ShimejiAnchor.CEILING,
                animState = ShimejiAnimState.HANG_CLIMB, isOnLeftEdge = false,
            )
        // Opaque top edge sits strictly at y = 0f
        assertEquals(0f, ceilNormal.top + 20f * scale, 0.01f)

        val leftWallMirrored =
            com.aistudio.occollection.shimeji.computeFlushSpritePlacement(
                viewW = viewSize, viewH = viewSize,
                bmpW = 200, bmpH = 200,
                contentLeft = 40, contentTop = 20, contentRight = 170, contentBottom = 180,
                facingRight = true, anchor = ShimejiAnchor.LEFT_WALL,
                animState = ShimejiAnimState.WALL_CLIMB, isOnLeftEdge = true,
            )
        // When mirrored, original right edge (170) maps to (200 - 170) * scale = 15f inside bitmap
        assertEquals(0f, leftWallMirrored.left + (200f - 170f) * scale, 0.01f)

        val rightWallMirrored =
            com.aistudio.occollection.shimeji.computeFlushSpritePlacement(
                viewW = viewSize, viewH = viewSize,
                bmpW = 200, bmpH = 200,
                contentLeft = 40, contentTop = 20, contentRight = 170, contentBottom = 180,
                facingRight = true, anchor = ShimejiAnchor.RIGHT_WALL,
                animState = ShimejiAnimState.WALL_CLIMB, isOnLeftEdge = false,
            )
        // When mirrored, original left edge (40) maps to (200 - 40) * scale = 80f inside bitmap
        assertEquals(viewSize, rightWallMirrored.left + (200f - 40f) * scale, 0.01f)
    }

    @Test
    fun `shimeji dynamic jumps reach real 1080x2400 side wall and ceiling`() {
        val cfg = ShimejiSettings()
        val maxX = 816f
        val top = 0f
        val floor = 2136f

        // Test wall jump reaching RIGHT_WALL
        val wallStepper = ShimejiStepper()
        var wallSim =
            wallStepper.createWallJump(
                current = ShimejiSimulationState(xPx = 400f, yPx = floor, anchor = ShimejiAnchor.FLOOR, animState = ShimejiAnimState.WALK),
                minX = 0f,
                maxX = maxX,
                topSafeMargin = top,
                bottomSafeFloor = floor,
                leapLeft = false,
                targetHeightFraction = 0.6f,
            )
        var latchedRightWall = false
        repeat(150) {
            wallSim = wallStepper.step(wallSim, 0.016f, cfg, maxX, top, floor, 0f, loadedFrameCountFor = { it.frameCount })
            if (wallSim.anchor == ShimejiAnchor.RIGHT_WALL) latchedRightWall = true
        }
        assertTrue("Expected dynamic wall jump to latch onto RIGHT_WALL on 1080x2400 arena", latchedRightWall)

        // Test ceiling jump reaching CEILING
        val ceilStepper = ShimejiStepper()
        var ceilSim =
            ceilStepper.createCeilingJump(
                current = ShimejiSimulationState(xPx = 400f, yPx = floor, anchor = ShimejiAnchor.FLOOR, animState = ShimejiAnimState.WALK),
                minX = 0f,
                maxX = maxX,
                topSafeMargin = top,
                bottomSafeFloor = floor,
            )
        var latchedCeiling = false
        repeat(200) {
            ceilSim = ceilStepper.step(ceilSim, 0.016f, cfg, maxX, top, floor, 0f, loadedFrameCountFor = { it.frameCount })
            if (ceilSim.anchor == ShimejiAnchor.CEILING) latchedCeiling = true
        }
        assertTrue("Expected dynamic ceiling jump to latch onto CEILING on 1080x2400 arena", latchedCeiling)
    }

    @Test
    fun `vocal fft analyzer rejects silence bass instrumentals and flat noise but detects vocal formants`() {
        val sampleRateMilliHz = 44_100_000
        val fftSize = 512

        // 1. Empty / silent buffer
        val silent = ByteArray(fftSize)
        val silentSample =
            com.aistudio.occollection.shimeji.analyzeVocalFft(
                fft = silent,
                samplingRateMilliHz = sampleRateMilliHz,
                sensitivity = 1.0f,
            )
        assertEquals(com.aistudio.occollection.shimeji.VowelShape.CLOSED, silentSample.vowel)
        assertFalse(silentSample.musicDetected)

        // 2. Bass-heavy / drum-only instrumental (< 180 Hz dominates)
        val bassOnly = ByteArray(fftSize)
        bassOnly[2 * 1] = 110
        bassOnly[2 * 2] = 95
        bassOnly[2 * 8] = 20 // faint bleed in vocal band
        val bassSample =
            com.aistudio.occollection.shimeji.analyzeVocalFft(
                fft = bassOnly,
                samplingRateMilliHz = sampleRateMilliHz,
                sensitivity = 1.0f,
            )
        assertEquals(com.aistudio.occollection.shimeji.VowelShape.CLOSED, bassSample.vowel)

        // 3. Flat broadband noise (low crest factor in vocal band)
        val flatNoise = ByteArray(fftSize)
        for (k in 1 until fftSize / 2) {
            flatNoise[2 * k] = 18
        }
        val noiseSample =
            com.aistudio.occollection.shimeji.analyzeVocalFft(
                fft = flatNoise,
                samplingRateMilliHz = sampleRateMilliHz,
                sensitivity = 1.0f,
            )
        assertEquals(com.aistudio.occollection.shimeji.VowelShape.CLOSED, noiseSample.vowel)

        // 4. Clear vocal F1 + F2 formant peaks (~689 Hz + ~1206 Hz -> vowel A)
        val vocal = ByteArray(fftSize)
        vocal[2 * 8] = 105 // ~689 Hz (F1)
        vocal[2 * 14] = 98 // ~1206 Hz (F2)
        val vocalSample =
            com.aistudio.occollection.shimeji.analyzeVocalFft(
                fft = vocal,
                samplingRateMilliHz = sampleRateMilliHz,
                sensitivity = 1.0f,
            )
        assertEquals(com.aistudio.occollection.shimeji.VowelShape.A, vocalSample.vowel)
        assertTrue(vocalSample.musicDetected)
        assertTrue(vocalSample.intensity >= 0.14f)
    }

    @Test
    fun `singing pet autoWander drifts freely in both X and Y within bounds`() {
        val stepper = com.aistudio.occollection.shimeji.SingingPetStepper()
        val settings =
            com.aistudio.occollection.core.model.SingingPetSettings(
                enabled = true,
                autoWander = true,
            )
        val minX = 0f
        val maxX = 800f
        val topMargin = 50f
        val bottomFloor = 1800f

        var sim =
            com.aistudio.occollection.shimeji.SingingPetSimulationState(
                xPx = 400f,
                yPx = 900f,
                strollTimerSec = 0.01f, // trigger immediate random direction pick
            )
        val idleSample =
            com.aistudio.occollection.shimeji.MusicLipSyncMonitor.LipSyncSample(
                vowel = com.aistudio.occollection.shimeji.VowelShape.CLOSED,
                intensity = 0f,
                musicDetected = false,
                usingFft = true,
            )

        var minSeenX = sim.xPx
        var maxSeenX = sim.xPx
        var minSeenY = sim.yPx
        var maxSeenY = sim.yPx

        repeat(400) {
            sim =
                stepper.step(
                    sim = sim,
                    dt = 0.05f,
                    settings = settings,
                    sample = idleSample,
                    minX = minX,
                    maxX = maxX,
                    topMargin = topMargin,
                    bottomFloor = bottomFloor,
                )
            assertTrue("xPx out of bounds: ${sim.xPx}", sim.xPx in minX..maxX)
            assertTrue("yPx out of bounds: ${sim.yPx}", sim.yPx in topMargin..bottomFloor)
            minSeenX = minOf(minSeenX, sim.xPx)
            maxSeenX = maxOf(maxSeenX, sim.xPx)
            minSeenY = minOf(minSeenY, sim.yPx)
            maxSeenY = maxOf(maxSeenY, sim.yPx)
        }

        assertTrue("Expected horizontal movement during autoWander", (maxSeenX - minSeenX) > 20f)
        assertTrue("Expected vertical movement during autoWander", (maxSeenY - minSeenY) > 20f)
    }

    @Test
    fun `shimeji signal bus delivers targeted signals only to specified recipient role`() {
        val bus = com.aistudio.occollection.shimeji.ShimejiSignalBus()
        val futureRoleC = "role_c"

        bus.send(
            fromRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A,
            targetRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
            type = com.aistudio.occollection.shimeji.ShimejiSignalType.REQUEST_HUG,
            targetX = 240f,
            targetY = 900f,
            ttlMs = 5_000L,
            nowMs = 1_000L,
        )

        assertEquals(0, bus.pendingCountFor(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A))
        assertEquals(0, bus.pendingCountFor(futureRoleC))
        assertEquals(1, bus.pendingCountFor(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B))

        val receivedForA = bus.pollNextFor(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A, nowMs = 1_500L)
        val receivedForC = bus.pollNextFor(futureRoleC, nowMs = 1_500L)
        val receivedForB = bus.pollNextFor(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B, nowMs = 1_500L)

        assertEquals(null, receivedForA)
        assertEquals(null, receivedForC)
        assertEquals(com.aistudio.occollection.shimeji.ShimejiSignalType.REQUEST_HUG, receivedForB?.type)
        assertEquals(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A, receivedForB?.fromRoleId)
        assertEquals(240f, receivedForB?.targetX ?: -1f, 0.01f)
    }

    @Test
    fun `duo hug coordinator triggers targeted request approach hug and cancel cleanly`() {
        val bus = com.aistudio.occollection.shimeji.ShimejiSignalBus()
        val coordinator =
            com.aistudio.occollection.shimeji.ShimejiDuoCoordinator(
                bus = bus,
                random = kotlin.random.Random(1),
            )
        coordinator.resetCooldown(seconds = 0f)

        val floor = 900f
        bus.updateSnapshot(
            com.aistudio.occollection.shimeji.ShimejiRoleSnapshot(
                roleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A,
                xPx = 220f,
                yPx = floor,
                anchor = ShimejiAnchor.FLOOR,
                animState = ShimejiAnimState.STAND,
            ),
        )
        bus.updateSnapshot(
            com.aistudio.occollection.shimeji.ShimejiRoleSnapshot(
                roleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
                xPx = 460f,
                yPx = floor,
                anchor = ShimejiAnchor.FLOOR,
                animState = ShimejiAnimState.WALK,
            ),
        )

        val initiated =
            coordinator.tickInitiatorCheck(
                dt = 3.0f,
                initiatorRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A,
                targetRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
                hugProbability = 1.0f,
                minDistancePx = 80f,
                maxDistancePx = 600f,
                nowMs = 1_000L,
            )
        assertTrue(initiated)

        val requestSignal = bus.pollNextFor(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B, nowMs = 1_050L)
        assertEquals(com.aistudio.occollection.shimeji.ShimejiSignalType.REQUEST_HUG, requestSignal?.type)

        val stepperA = ShimejiStepper()
        val stepperB = ShimejiStepper()
        val cfg = ShimejiSettings()

        var simA =
            ShimejiSimulationState(
                xPx = 220f,
                yPx = floor,
                anchor = ShimejiAnchor.FLOOR,
                animState = ShimejiAnimState.INTERACT_WAIT,
                partnerRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
                interactTargetX = 460f,
                interactTargetY = floor,
            )
        var simB =
            ShimejiSimulationState(
                xPx = 460f,
                yPx = floor,
                anchor = ShimejiAnchor.FLOOR,
                animState = ShimejiAnimState.WALK,
            )

        simB = stepperB.applyIncomingSignal(simB, requestSignal!!, floor, isPrimaryHugRenderer = false)
        assertEquals(ShimejiAnimState.APPROACH_TARGET, simB.animState)
        assertEquals(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A, simB.partnerRoleId)

        var arrived = false
        repeat(150) {
            val prevB = simB.animState
            simA = stepperA.step(simA, 0.02f, cfg, 800f, 0f, floor, 0f, loadedFrameCountFor = { it.frameCount })
            simB = stepperB.step(simB, 0.02f, cfg, 800f, 0f, floor, 0f, loadedFrameCountFor = { it.frameCount })
            assertEquals("Role A must stay stationary while waiting", 220f, simA.xPx, 0.01f)
            if (prevB == ShimejiAnimState.APPROACH_TARGET && simB.animState == ShimejiAnimState.HUG) {
                arrived = true
                bus.send(
                    fromRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
                    targetRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A,
                    type = com.aistudio.occollection.shimeji.ShimejiSignalType.ARRIVED_FOR_HUG,
                    targetX = simA.xPx,
                    targetY = simA.yPx,
                    nowMs = 2_000L,
                )
            }
        }
        assertTrue("Expected Role B to run over and enter HUG", arrived)
        assertTrue(simB.hideForCombinedHug)

        val arrivedSignal = bus.pollNextFor(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A, nowMs = 2_050L)
        assertEquals(com.aistudio.occollection.shimeji.ShimejiSignalType.ARRIVED_FOR_HUG, arrivedSignal?.type)
        simA = stepperA.applyIncomingSignal(simA, arrivedSignal!!, floor, isPrimaryHugRenderer = true)
        assertEquals(ShimejiAnimState.HUG, simA.animState)
        assertFalse(simA.hideForCombinedHug)

        // Cancelling interaction (e.g., user grabs Role B) clears Role A cleanly back to STAND
        val cancelSignal =
            bus.send(
                fromRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
                targetRoleId = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A,
                type = com.aistudio.occollection.shimeji.ShimejiSignalType.CANCEL_INTERACTION,
                nowMs = 2_100L,
            )
        simA = stepperA.applyIncomingSignal(simA, cancelSignal, floor, isPrimaryHugRenderer = true)
        assertEquals(ShimejiAnimState.STAND, simA.animState)
        assertEquals(null, simA.partnerRoleId)
        assertFalse(simA.hideForCombinedHug)
    }

    @Test
    fun `shimeji poseLockMode persists and keeps pet locked in pose without wandering`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = com.aistudio.occollection.core.data.CollectionRepository(context)
            repo.updateShimejiSettings {
                it.copy(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.PEEK_SIDE)
            }
            val restored = repo.stateFlow.first()
            assertEquals(
                com.aistudio.occollection.shimeji.ShimejiPoseLockModes.PEEK_SIDE,
                restored.shimejiSettings.poseLockMode,
            )

            val stepper = ShimejiStepper()
            // SIT stays anchored at exact X on floor
            var sitSim =
                ShimejiSimulationState(
                    xPx = 320f,
                    yPx = 1800f,
                    anchor = ShimejiAnchor.FLOOR,
                    animState = ShimejiAnimState.WALK,
                )
            val sitCfg = ShimejiSettings(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.SIT)
            repeat(120) {
                sitSim = stepper.step(sitSim, 0.03f, sitCfg, 800f, 0f, 1800f, 0f, loadedFrameCountFor = { it.frameCount })
            }
            assertEquals(ShimejiAnimState.SIT, sitSim.animState)
            assertEquals(ShimejiAnchor.FLOOR, sitSim.anchor)
            assertEquals(320f, sitSim.xPx, 0.01f)
            assertEquals(1800f, sitSim.yPx, 0.01f)

            // PEEK_SIDE must NOT teleport or play directly on the floor; it walks to edge, climbs up, then peeks
            var peekSim =
                ShimejiSimulationState(
                    xPx = 140f,
                    yPx = 1800f,
                    anchor = ShimejiAnchor.FLOOR,
                    animState = ShimejiAnimState.STAND,
                )
            val peekCfg = ShimejiSettings(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.PEEK_SIDE)
            var sawWalk = false
            var sawClimb = false
            repeat(500) {
                peekSim = stepper.step(peekSim, 0.03f, peekCfg, 800f, 0f, 1800f, 0f, loadedFrameCountFor = { it.frameCount })
                if (peekSim.animState == ShimejiAnimState.PEEK_SIDE) {
                    assertTrue(
                        "PEEK_SIDE must be anchored on a side wall, got ${peekSim.anchor}",
                        peekSim.anchor == ShimejiAnchor.LEFT_WALL || peekSim.anchor == ShimejiAnchor.RIGHT_WALL,
                    )
                }
                if (peekSim.animState == ShimejiAnimState.WALK) sawWalk = true
                if (peekSim.animState == ShimejiAnimState.WALL_CLIMB) sawClimb = true
            }
            assertTrue("Expected walk step before PEEK_SIDE", sawWalk)
            assertTrue("Expected wall climb step before PEEK_SIDE", sawClimb)
            assertEquals(ShimejiAnimState.PEEK_SIDE, peekSim.animState)
            assertTrue(peekSim.anchor == ShimejiAnchor.LEFT_WALL || peekSim.anchor == ShimejiAnchor.RIGHT_WALL)

            // PEEK_BOTTOM stays in PEEK_BOTTOM at exact X on floor
            var bottomSim =
                ShimejiSimulationState(
                    xPx = 410f,
                    yPx = 1800f,
                    anchor = ShimejiAnchor.FLOOR,
                    animState = ShimejiAnimState.WALK,
                )
            val bottomCfg = ShimejiSettings(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.PEEK_BOTTOM)
            repeat(60) {
                bottomSim = stepper.step(bottomSim, 0.03f, bottomCfg, 800f, 0f, 1800f, 0f, loadedFrameCountFor = { it.frameCount })
            }
            assertEquals(ShimejiAnimState.PEEK_BOTTOM, bottomSim.animState)
            assertEquals(ShimejiAnchor.FLOOR, bottomSim.anchor)
            assertEquals(410f, bottomSim.xPx, 0.01f)
            assertEquals(1800f, bottomSim.yPx, 0.01f)
        }

    @Test
    fun `role c and role d plus all 6 pair hug sprites load cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pipeline = AssetPipeline(context)
        assertTrue(pipeline.hasShimejiRoleAssets(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A))
        assertTrue(pipeline.hasShimejiRoleAssets(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B))
        assertTrue(pipeline.hasShimejiRoleAssets(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_C))
        assertTrue(pipeline.hasShimejiRoleAssets(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D))

        val repoA = ShimejiFrameRepository(context, com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A).apply { reload() }
        val repoB = ShimejiFrameRepository(context, com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B).apply { reload() }
        val repoC = ShimejiFrameRepository(context, com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_C).apply { reload() }
        val repoD = ShimejiFrameRepository(context, com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D).apply { reload() }

        assertTrue(repoC.frameCountFor(ShimejiAnimState.STAND) >= 1)
        assertTrue(repoC.frameCountFor(ShimejiAnimState.WALK) >= 1)
        assertTrue(repoC.frameCountFor(ShimejiAnimState.WALL_CLIMB) >= 1)
        assertTrue(repoD.frameCountFor(ShimejiAnimState.STAND) >= 1)
        assertTrue(repoD.frameCountFor(ShimejiAnimState.WALK) >= 1)
        assertTrue(repoD.frameCountFor(ShimejiAnimState.WALL_CLIMB) >= 1)

        // All 6 unordered pairs resolve bidirectionally to non-empty hug frames
        assertTrue(repoA.getPairHugFrames(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B).isNotEmpty())
        assertTrue(repoA.getPairHugFrames(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_C).isNotEmpty())
        assertTrue(repoA.getPairHugFrames(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D).isNotEmpty())
        assertTrue(repoB.getPairHugFrames(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_C).isNotEmpty())
        assertTrue(repoB.getPairHugFrames(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D).isNotEmpty())
        assertTrue(repoC.getPairHugFrames(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D).isNotEmpty())
        assertTrue(repoD.getPairHugFrames(com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A).isNotEmpty())
    }

    @Test
    fun `max concurrent hug initiators strictly follows floor N over 2`() {
        assertEquals(0, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(0))
        assertEquals(0, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(1))
        assertEquals(1, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(2))
        assertEquals(1, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(3))
        assertEquals(2, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(4))
        assertEquals(2, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(5))
        assertEquals(3, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(6))
        assertEquals(3, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(7))
        assertEquals(4, com.aistudio.occollection.shimeji.maxConcurrentHugInitiators(8))
    }

    @Test
    fun `multi role hug bus enforces mutual exclusion and bidirectional pairing`() {
        val bus = com.aistudio.occollection.shimeji.ShimejiSignalBus()
        val r1 = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A
        val r2 = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B
        val r3 = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_C
        val r4 = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D
        val r5 = "role_e"
        val r6 = "role_f"

        fun floorSnap(id: String, x: Float) =
            com.aistudio.occollection.shimeji.ShimejiRoleSnapshot(
                roleId = id,
                xPx = x,
                yPx = 1000f,
                anchor = ShimejiAnchor.FLOOR,
                animState = ShimejiAnimState.STAND,
            )

        // Scenario A: 3 active roles -> cap is 1 pair
        bus.setActiveRoles(listOf(r1, r2, r3))
        bus.updateSnapshot(floorSnap(r1, 100f))
        bus.updateSnapshot(floorSnap(r2, 260f))
        bus.updateSnapshot(floorSnap(r3, 420f))

        // Bidirectional: r2 initiates toward r1
        val sig21 = bus.tryReserveAndSendHugRequest(r2, r1, 260f, 1000f, nowMs = 1_000L)
        assertTrue(sig21 != null)
        assertEquals(1, bus.activePairCount(nowMs = 1_050L))
        // r3 cannot initiate toward r1, r2, or even r4 while r1<->r2 occupies the only slot for 3 roles
        assertEquals(null, bus.tryReserveAndSendHugRequest(r3, r1, 420f, 1000f, nowMs = 1_100L))
        assertEquals(null, bus.tryReserveAndSendHugRequest(r3, r2, 420f, 1000f, nowMs = 1_100L))
        assertEquals(null, bus.tryReserveAndSendHugRequest(r1, r3, 100f, 1000f, nowMs = 1_100L))

        // Scenario B: 4 active roles -> cap becomes 2 pairs; r3 STILL cannot target r1 or r2, MUST pair with r4
        bus.setActiveRoles(listOf(r1, r2, r3, r4))
        bus.updateSnapshot(floorSnap(r4, 580f))
        assertEquals(null, bus.tryReserveAndSendHugRequest(r3, r1, 420f, 1000f, nowMs = 1_200L))
        assertEquals(null, bus.tryReserveAndSendHugRequest(r3, r2, 420f, 1000f, nowMs = 1_200L))
        val sig43 = bus.tryReserveAndSendHugRequest(r4, r3, 580f, 1000f, nowMs = 1_250L)
        assertTrue(sig43 != null)
        assertEquals(2, bus.activePairCount(nowMs = 1_300L))

        // Release r1 frees both r1 and r2
        bus.releasePairFor(r1)
        assertEquals(1, bus.activePairCount(nowMs = 1_350L))
        assertFalse(bus.isRoleReserved(r1, nowMs = 1_350L))
        assertFalse(bus.isRoleReserved(r2, nowMs = 1_350L))
        assertTrue(bus.isRoleReserved(r3, nowMs = 1_350L))
        assertTrue(bus.isRoleReserved(r4, nowMs = 1_350L))

        // Scenario C: 6 active roles -> cap is 3 pairs
        bus.setActiveRoles(listOf(r1, r2, r3, r4, r5, r6))
        bus.updateSnapshot(floorSnap(r5, 650f))
        bus.updateSnapshot(floorSnap(r6, 720f))
        assertTrue(bus.tryReserveAndSendHugRequest(r1, r5, 100f, 1000f, nowMs = 1_400L) != null)
        assertTrue(bus.tryReserveAndSendHugRequest(r6, r2, 720f, 1000f, nowMs = 1_450L) != null)
        assertEquals(3, bus.activePairCount(nowMs = 1_500L))
    }

    @Test
    fun `top right corner wall climb to ceiling transitions inward without flickering`() {
        val stepper = ShimejiStepper()
        val cfg = ShimejiSettings()
        val maxX = 816f
        val top = 0f
        val floor = 2136f

        var sim =
            ShimejiSimulationState(
                xPx = maxX,
                yPx = top + 2f,
                anchor = ShimejiAnchor.RIGHT_WALL,
                animState = ShimejiAnimState.WALL_CLIMB,
                facingRight = true,
            )

        var reachedCeiling = false
        var anchorFlips = 0
        var prevAnchor = sim.anchor

        repeat(45) {
            sim = stepper.step(sim, 0.016f, cfg, maxX, top, floor, 0f, loadedFrameCountFor = { it.frameCount })
            if (sim.anchor == ShimejiAnchor.CEILING && !reachedCeiling) {
                reachedCeiling = true
                // Must step inward away from the right corner and face LEFT
                assertTrue("Expected xPx strictly away from maxX on ceiling transition, got ${sim.xPx}", sim.xPx < maxX - 5f)
                assertFalse("Expected facingRight=false moving away from right corner", sim.facingRight)
            }
            if (sim.anchor != prevAnchor) {
                anchorFlips++
                prevAnchor = sim.anchor
            }
        }

        assertTrue("Expected pet climbing RIGHT_WALL to transition onto CEILING", reachedCeiling)
        assertTrue("Expected no corner oscillation/flicker loop, got $anchorFlips flips", anchorFlips <= 2)
    }

    @Test
    fun `singing pet sprite repository loads all 4 matching roles and shares bitmap cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.aistudio.occollection.shimeji.SingingPetSpriteRepository
        repo.clearCache()

        val roles =
            listOf(
                com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A,
                com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
                com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_C,
                com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D,
            )

        roles.forEach { roleId ->
            assertTrue("Missing asset for $roleId", repo.hasSpriteAsset(context, roleId))
            val bmp1 = repo.getBaseBitmap(context, roleId)
            val bmp2 = repo.getBaseBitmap(context, roleId)
            assertTrue("Failed to decode bitmap for $roleId", bmp1 != null)
            assertTrue("Expected cached bitmap instance reuse for $roleId", bmp1 === bmp2)
        }
        assertEquals(4, repo.cachedRoleCount())
    }

    @Test
    fun `singing pet multi role flags persist and respect enabled helper`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = com.aistudio.occollection.core.data.CollectionRepository(context)
            repo.updateSingingPetSettings {
                it.copy(
                    enabled = true,
                    roleAEnabled = true,
                    roleBEnabled = true,
                    roleCEnabled = false,
                    roleDEnabled = true,
                )
            }
            val restored = repo.stateFlow.first().singingPetSettings
            assertTrue(restored.roleAEnabled)
            assertTrue(restored.roleBEnabled)
            assertFalse(restored.roleCEnabled)
            assertTrue(restored.roleDEnabled)

            val enabledList = com.aistudio.occollection.shimeji.enabledSingingRolesFrom(restored)
            assertEquals(
                listOf(
                    com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A,
                    com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B,
                    com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_D,
                ),
                enabledList,
            )
        }

    @Test
    fun `shimeji edge debounce requires sustained frames and resets on anchor change`() {
        val debounce = com.aistudio.occollection.shimeji.ShimejiEdgeDebounce
        val initial =
            ShimejiSimulationState(
                xPx = 800f,
                yPx = 100f,
                anchor = ShimejiAnchor.AIRBORNE,
            )

        // Single edge frame must NOT trigger transition yet
        val (after1, confirmed1) = debounce.recordEdgeContact(initial, ShimejiAnchor.RIGHT_WALL)
        assertFalse(confirmed1)
        assertEquals(1, after1.edgeContactFrames)

        // Second consecutive frame on the same edge confirms contact
        val (after2, confirmed2) = debounce.recordEdgeContact(after1, ShimejiAnchor.RIGHT_WALL)
        assertTrue(confirmed2)
        assertEquals(2, after2.edgeContactFrames)

        // Switching edge kind resets streak to 1
        val (afterOther, confirmedOther) = debounce.recordEdgeContact(after2, ShimejiAnchor.CEILING)
        assertFalse(confirmedOther)
        assertEquals(1, afterOther.edgeContactFrames)

        // onAnchorChanged resets dwell, edge streak, and arms flip cooldown
        val changed = debounce.onAnchorChanged(after2, ShimejiAnchor.CEILING)
        assertEquals(ShimejiAnchor.CEILING, changed.anchor)
        assertEquals(0f, changed.anchorDwellSec, 0.0001f)
        assertEquals(0, changed.edgeContactFrames)
        assertEquals(null, changed.edgeContactKind)
        assertTrue(changed.facingFlipCooldownSec >= debounce.MIN_FACING_FLIP_COOLDOWN_SEC)
    }

    @Test
    fun `shared lip sync hub reference counts safely across 4 summoned pets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val hub = com.aistudio.occollection.shimeji.SharedLipSyncHub
        hub.resetForTest()

        assertEquals(0, hub.activeRefCount())
        assertFalse(hub.isMonitorActive())

        // Acquire for 4 simultaneous singing pets -> only 1 underlying monitor
        repeat(4) { hub.acquire(context) }
        assertEquals(4, hub.activeRefCount())
        assertTrue(hub.isMonitorActive())

        // Releasing 3 keeps monitor active for the last remaining pet
        repeat(3) { hub.release() }
        assertEquals(1, hub.activeRefCount())
        assertTrue(hub.isMonitorActive())

        // Final release stops and cleans up cleanly
        hub.release()
        assertEquals(0, hub.activeRefCount())
        assertFalse(hub.isMonitorActive())

        // Extra defensive release never underflows or throws
        hub.release()
        assertEquals(0, hub.activeRefCount())
    }

    @Test
    fun `per role settings isolate shimeji and singing pet configs and persist bounceStrength`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = com.aistudio.occollection.core.data.CollectionRepository(context)
            val roleA = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_A
            val roleB = com.aistudio.occollection.shimeji.ShimejiRoleIds.ROLE_B

            repo.updateShimejiSettings { base ->
                base
                    .updateRole(roleA) { it.copy(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.SLEEP, sizeDp = 120f, opacity = 0.7f) }
                    .updateRole(roleB) { it.copy(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.SIT, sizeDp = 68f, opacity = 0.95f) }
            }
            repo.updateSingingPetSettings { base ->
                base
                    .updateRole(roleA) { it.copy(syncWithMusic = false, autoWander = true, bounceStrength = 0f, sizeDp = 140f, opacity = 0.8f, sensitivity = 1.6f) }
                    .updateRole(roleB) { it.copy(syncWithMusic = true, autoWander = false, bounceStrength = 0.85f, sizeDp = 72f, opacity = 0.6f, sensitivity = 0.8f) }
            }

            val restored = repo.stateFlow.first()
            val shA = restored.shimejiSettings.configFor(roleA)
            val shB = restored.shimejiSettings.configFor(roleB)
            assertEquals(com.aistudio.occollection.shimeji.ShimejiPoseLockModes.SLEEP, shA.poseLockMode)
            assertEquals(120f, shA.sizeDp, 0.01f)
            assertEquals(com.aistudio.occollection.shimeji.ShimejiPoseLockModes.SIT, shB.poseLockMode)
            assertEquals(68f, shB.sizeDp, 0.01f)

            val sgA = restored.singingPetSettings.configFor(roleA)
            val sgB = restored.singingPetSettings.configFor(roleB)
            assertFalse(sgA.syncWithMusic)
            assertTrue(sgA.autoWander)
            assertEquals(0f, sgA.bounceStrength, 0.001f)
            assertEquals(140f, sgA.sizeDp, 0.01f)
            assertTrue(sgB.syncWithMusic)
            assertFalse(sgB.autoWander)
            assertEquals(0.85f, sgB.bounceStrength, 0.001f)
            assertEquals(72f, sgB.sizeDp, 0.01f)

            // Visualizer needed only if at least one active role has syncWithMusic == true
            assertFalse(restored.singingPetSettings.anyRoleNeedsLipSync(listOf(roleA)))
            assertTrue(restored.singingPetSettings.anyRoleNeedsLipSync(listOf(roleA, roleB)))
        }

    @Test
    fun `triggerMenuAction hang jumps upward to ceiling instead of teleporting`() {
        val stepper = ShimejiStepper()
        val floor = 1800f
        val top = 0f
        val maxX = 800f
        var sim =
            ShimejiSimulationState(
                xPx = 400f,
                yPx = floor,
                anchor = ShimejiAnchor.FLOOR,
                animState = ShimejiAnimState.STAND,
            )
        sim =
            stepper.triggerMenuAction(
                current = sim,
                actionMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.HANG,
                minX = 0f,
                maxX = maxX,
                topSafeMargin = top,
                bottomSafeFloor = floor,
            )
        // Must jump from floor, never teleport straight to ceiling
        assertEquals(ShimejiAnchor.AIRBORNE, sim.anchor)
        assertEquals(ShimejiAnimState.JUMP, sim.animState)
        assertEquals(floor, sim.yPx, 1f)
        assertEquals(com.aistudio.occollection.shimeji.ShimejiPendingAction.JUMP_TO_HANG, sim.pendingAction)

        val hangCfg = ShimejiSettings(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.HANG)
        var reachedHang = false
        var sawAirborneMidway = false
        repeat(180) {
            sim = stepper.step(sim, 0.016f, hangCfg, maxX, top, floor, 0f, loadedFrameCountFor = { it.frameCount })
            if (sim.anchor == ShimejiAnchor.AIRBORNE && sim.yPx in 200f..1600f) {
                sawAirborneMidway = true
            }
            if (sim.anchor == ShimejiAnchor.CEILING && sim.animState == ShimejiAnimState.HANG_IDLE) {
                reachedHang = true
            }
        }
        assertTrue("Expected smooth upward airborne arc before HANG", sawAirborneMidway)
        assertTrue("Expected pet to reach CEILING HANG_IDLE after jump", reachedHang)
    }

    @Test
    fun `registry default characters avoid stale snack naming and merge custom roles and names`() {
        assertFalse(GameRegistry.ocCharacters.any { it.name.contains("小鱼干") })
        val custom =
            com.aistudio.occollection.core.model.CustomOcRoleSpec(
                id = "role_5",
                name = "小星星",
                primaryColorHex = 0xFFFFD166,
                accentColorHex = 0xFF06D6A0,
                hairColorHex = 0xFF1E293B,
            )
        val state =
            com.aistudio.occollection.core.model.CollectionState(
                customOcRoles = listOf(custom),
                roleCustomNames =
                    mapOf(
                        "role_a" to "夜巡小凛",
                        "role_5" to "银河星",
                    ),
            )
        val all = GameRegistry.allCharacters(state)
        assertEquals(5, all.size)
        assertEquals("夜巡小凛", GameRegistry.findCharacter(state, "role_a").name)
        assertEquals("银河星", GameRegistry.findCharacter(state, "role_5").name)
    }

    @Test
    fun `repository creates renames deletes custom roles and persists quotes idle actions and star tokens`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = com.aistudio.occollection.core.data.CollectionRepository(context)

            val created =
                repo.createCustomRole(
                    name = "新角色五",
                    enableShimeji = true,
                    enableSingingPet = true,
                    primaryColorHex = 0xFFA5F3FC,
                    accentColorHex = 0xFF0EA5E9,
                    hairColorHex = 0xFF334155,
                )
            assertEquals("role_5", created.id)

            var state = repo.stateFlow.first()
            assertTrue(state.customOcRoles.any { it.id == "role_5" })
            assertTrue(state.shimejiSettings.isRoleEnabled("role_5"))
            assertTrue(state.singingPetSettings.isRoleEnabled("role_5"))
            assertTrue("role_5" in com.aistudio.occollection.shimeji.enabledSingingRolesFrom(state.singingPetSettings))
            assertEquals("新角色五", com.aistudio.occollection.shimeji.ShimejiRoleIds.displayName("role_5"))

            repo.renameRole("role_5", "绒绒兔")
            repo.renameRole("role_a", "主角色一")
            repo.updateOcRoom { room ->
                room.copy(customQuotesByRole = room.customQuotesByRole + ("role_5" to listOf("一起唱歌吧！")))
            }
            repo.upsertCustomIdleAction(
                com.aistudio.occollection.core.model.CustomShimejiIdleAction(
                    id = "custom_wave",
                    roleId = "role_5",
                    name = "挥手打招呼",
                ),
            )
            val starsBefore = repo.stateFlow.first().ocRoomState.starCount
            repo.submitGameResult(
                gameId = GameRegistry.GAME_2048,
                runId = "test_star_reward_${System.currentTimeMillis()}",
                score = 200,
                pointsEarned = 20,
            )

            state = repo.stateFlow.first()
            assertEquals("绒绒兔", state.roleCustomNames["role_5"])
            assertEquals("主角色一", state.roleCustomNames["role_a"])
            assertEquals("绒绒兔", com.aistudio.occollection.shimeji.ShimejiRoleIds.displayName("role_5"))
            assertEquals(listOf("一起唱歌吧！"), state.ocRoomState.customQuotesByRole["role_5"])
            assertTrue(state.customShimejiIdleActions.any { it.id == "custom_wave" && it.roleId == "role_5" })
            assertEquals(starsBefore + 10, state.ocRoomState.starCount)

            repo.deleteCustomRole("role_5")
            state = repo.stateFlow.first()
            assertFalse(state.customOcRoles.any { it.id == "role_5" })
            assertFalse(state.shimejiSettings.isRoleEnabled("role_5"))
            assertFalse(state.singingPetSettings.isRoleEnabled("role_5"))
            assertFalse("role_5" in com.aistudio.occollection.shimeji.enabledSingingRolesFrom(state.singingPetSettings))
        }

    @Test
    fun `triggerMenuAction sit while clinging to wall falls and lands smoothly before sitting`() {
        val stepper = ShimejiStepper()
        val floor = 1800f
        val top = 0f
        val maxX = 800f
        var sim =
            ShimejiSimulationState(
                xPx = 0f,
                yPx = 420f,
                anchor = ShimejiAnchor.LEFT_WALL,
                animState = ShimejiAnimState.WALL_CLIMB,
                facingRight = false,
            )

        sim =
            stepper.triggerMenuAction(
                current = sim,
                actionMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.SIT,
                minX = 0f,
                maxX = maxX,
                topSafeMargin = top,
                bottomSafeFloor = floor,
            )

        // Must NOT teleport straight onto the floor
        assertEquals(ShimejiAnchor.AIRBORNE, sim.anchor)
        assertEquals(ShimejiAnimState.FALL, sim.animState)
        assertEquals(ShimejiAnimState.SIT, sim.pendingFloorAnimState)
        assertTrue(sim.yPx < floor - 100f)

        val sitCfg = ShimejiSettings(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.SIT)
        var sawLand = false
        var reachedSit = false
        repeat(240) {
            sim = stepper.step(sim, 0.016f, sitCfg, maxX, top, floor, 0f, loadedFrameCountFor = { it.frameCount })
            if (sim.animState == ShimejiAnimState.LAND) sawLand = true
            if (sim.anchor == ShimejiAnchor.FLOOR && sim.animState == ShimejiAnimState.SIT) reachedSit = true
        }
        assertTrue("Expected LAND transition buffer before settling into SIT", sawLand)
        assertTrue("Expected pet to finish smoothly in FLOOR SIT state", reachedSit)
        assertEquals(null, sim.pendingFloorAnimState)
    }

    @Test
    fun `action menu fixes spin typo, includes appear action, and drops smoothly into custom idle`() {
        val labels = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.allOptions.map { it.second }
        assertTrue("Expected 转棍子 in action menu", "转棍子" in labels)
        assertFalse("Typo 撞棍子 must not appear in action menu", labels.any { it.contains("撞棍子") })
        assertTrue("Expected 出场 in action menu", "出场" in labels)
        assertEquals("转棍子", ShimejiAnimState.IDLE_SPIN.chineseFolderKey)

        val stepper = ShimejiStepper()
        val floor = 1800f
        val top = 0f
        val maxX = 800f

        // Triggering 出场 while on ceiling drops smoothly to FLOOR and plays APPEAR
        var appearSim =
            ShimejiSimulationState(
                xPx = 400f,
                yPx = top,
                anchor = ShimejiAnchor.CEILING,
                animState = ShimejiAnimState.HANG_IDLE,
            )
        appearSim =
            stepper.triggerMenuAction(
                current = appearSim,
                actionMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.APPEAR,
                minX = 0f,
                maxX = maxX,
                topSafeMargin = top,
                bottomSafeFloor = floor,
            )
        assertEquals(ShimejiAnchor.AIRBORNE, appearSim.anchor)
        assertEquals(ShimejiAnimState.FALL, appearSim.animState)
        assertEquals(ShimejiAnimState.APPEAR, appearSim.pendingFloorAnimState)

        val appearCfg = ShimejiSettings(poseLockMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.APPEAR)
        repeat(240) {
            appearSim = stepper.step(appearSim, 0.016f, appearCfg, maxX, top, floor, 0f, loadedFrameCountFor = { it.frameCount })
        }
        assertEquals(ShimejiAnchor.FLOOR, appearSim.anchor)
        assertEquals(ShimejiAnimState.APPEAR, appearSim.animState)

        // Triggering CUSTOM:<id> while on ceiling drops smoothly before playing custom idle
        val customMode = com.aistudio.occollection.shimeji.ShimejiPoseLockModes.customMode("idle_yawn")
        assertEquals("idle_yawn", com.aistudio.occollection.shimeji.ShimejiPoseLockModes.parseCustomId(customMode))
        var customSim =
            ShimejiSimulationState(
                xPx = 350f,
                yPx = top,
                anchor = ShimejiAnchor.CEILING,
                animState = ShimejiAnimState.HANG_IDLE,
            )
        customSim =
            stepper.triggerMenuAction(
                current = customSim,
                actionMode = customMode,
                minX = 0f,
                maxX = maxX,
                topSafeMargin = top,
                bottomSafeFloor = floor,
            )
        assertEquals(ShimejiAnchor.AIRBORNE, customSim.anchor)
        assertEquals("idle_yawn", customSim.pendingCustomIdleId)
        val customCfg = ShimejiSettings(poseLockMode = customMode)
        repeat(240) {
            customSim = stepper.step(customSim, 0.016f, customCfg, maxX, top, floor, 0f, loadedFrameCountFor = { it.frameCount })
        }
        assertEquals(ShimejiAnchor.FLOOR, customSim.anchor)
        assertEquals(ShimejiAnimState.STAND, customSim.animState)
        assertEquals("idle_yawn", customSim.activeCustomIdleId)
    }

    @Test
    fun `room mascot style persists and joystick steers living room mascot cleanly`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = com.aistudio.occollection.core.data.CollectionRepository(context)
            repo.updateOcRoom { it.copy(roomMascotStyle = "singing") }
            assertEquals("singing", repo.stateFlow.first().ocRoomState.roomMascotStyle)
            repo.updateOcRoom { it.copy(roomMascotStyle = "shimeji") }
            assertEquals("shimeji", repo.stateFlow.first().ocRoomState.roomMascotStyle)

            val initial = com.aistudio.occollection.ui.ocroom.LivingRoomMascotState(xFrac = 0.5f, yFrac = 0.8f)
            val moved = com.aistudio.occollection.ui.ocroom.LivingRoomMascotStepper.moveByJoystick(initial, 1f, -0.5f, 0.2f)
            assertTrue("Expected joystick to move X positive", moved.xFrac > initial.xFrac)
            assertTrue("Expected joystick to move Y negative", moved.yFrac < initial.yFrac)
            assertTrue(moved.facingRight)
        }

    @Test
    fun `shimeji filename auto classifier matches chinese, english, and shime numbering`() {
        assertEquals(ShimejiAnimState.WALK, AssetPipeline.classifyShimejiFilename("走路_01.png"))
        assertEquals(ShimejiAnimState.IDLE_SPIN, AssetPipeline.classifyShimejiFilename("role_转棍子_3.png"))
        assertEquals(ShimejiAnimState.HANG_IDLE, AssetPipeline.classifyShimejiFilename("悬挂爬动悬停.png"))
        assertEquals(ShimejiAnimState.SIT_SWING_LEGS, AssetPipeline.classifyShimejiFilename("sit_swing_legs_02.webp"))
        assertEquals(ShimejiAnimState.STAND, AssetPipeline.classifyShimejiFilename("shime1.png"))
        assertEquals(ShimejiAnimState.STRUGGLE, AssetPipeline.classifyShimejiFilename("shime7.png"))
        assertEquals(ShimejiAnimState.WALL_CLIMB, AssetPipeline.classifyShimejiFilename("shime12.png"))
        assertEquals(ShimejiAnimState.PEEK_SIDE, AssetPipeline.classifyShimejiFilename("shime31.png"))
        assertEquals(ShimejiAnimState.APPEAR, AssetPipeline.classifyShimejiFilename("shime46.png"))
        assertEquals(null, AssetPipeline.classifyShimejiFilename("random_wallpaper_bg.png"))
    }

    @Test
    fun `microphone lip-sync persists and enforces mutual exclusivity with music singing`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = com.aistudio.occollection.core.data.CollectionRepository(context)

            repo.updateSingingPetSettings { cur ->
                cur.copy(
                    syncWithMusic = true,
                    useMicLipSync = false,
                )
            }
            var s = repo.stateFlow.first().singingPetSettings
            assertTrue(s.syncWithMusic)
            assertFalse(s.useMicLipSync)

            repo.updateSingingPetSettings { cur ->
                cur.copy(
                    useMicLipSync = true,
                    syncWithMusic = true,
                )
            }
            s = repo.stateFlow.first().singingPetSettings
            assertTrue("Expected useMicLipSync to persist as true", s.useMicLipSync)
            assertFalse("Expected syncWithMusic to be disabled when useMicLipSync is enabled", s.syncWithMusic)

            val roleCfg =
                com.aistudio.occollection.core.model.SingingPetRoleConfig(
                    useMicLipSync = true,
                    syncWithMusic = true,
                )
            repo.updateSingingPetSettings { cur ->
                cur.copy(perRoleConfigs = cur.perRoleConfigs + ("role_b" to roleCfg))
            }
            val resolvedRoleCfg = repo.stateFlow.first().singingPetSettings.configFor("role_b")
            assertTrue(resolvedRoleCfg.useMicLipSync)
            assertFalse(resolvedRoleCfg.syncWithMusic)
        }
}
