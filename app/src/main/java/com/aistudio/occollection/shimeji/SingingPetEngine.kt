package com.aistudio.occollection.shimeji

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.audiofx.Visualizer
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aistudio.occollection.core.juice.RetroWindowPanel
import com.aistudio.occollection.core.juice.StyleA
import com.aistudio.occollection.core.juice.StyleC
import com.aistudio.occollection.core.juice.StyleD
import com.aistudio.occollection.core.juice.TactileLabelButton
import com.aistudio.occollection.core.model.OcOutfitConfig
import com.aistudio.occollection.core.model.SingingPetRoleConfig
import com.aistudio.occollection.core.model.SingingPetSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure FFT vocal-formant analyzer for Android Visualizer(0) output.
 * Rejects silence, heavy bass/drum instrumental loops, high-frequency cymbal hiss,
 * and flat wideband ambient wash; maps clear human-voice F1/F2 formants to A/E/I/O/U.
 */
internal fun analyzeVocalFft(
    fft: ByteArray,
    samplingRateMilliHz: Int,
    sensitivity: Float,
): MusicLipSyncMonitor.LipSyncSample {
    if (fft.size < 16 || samplingRateMilliHz <= 0) {
        return MusicLipSyncMonitor.LipSyncSample(VowelShape.CLOSED, 0f, musicDetected = false, usingFft = true)
    }

    val sampleRateHz = samplingRateMilliHz / 1000f
    val n = fft.size / 2
    val binWidthHz = sampleRateHz / fft.size.toFloat()

    var subBass = 0f
    var f1Low = 0f
    var f1High = 0f
    var f2Low = 0f
    var f2High = 0f
    var airTreble = 0f

    var vocalBinCount = 0
    var vocalMaxMag = 0f
    var f1PeakMag = 0f
    var f1PeakHz = 0f
    var f2PeakMag = 0f
    var f2PeakHz = 0f

    for (k in 1 until n) {
        val freqHz = k * binWidthHz
        if (freqHz > 9000f) break
        val re = fft[2 * k].toFloat()
        val im = fft[2 * k + 1].toFloat()
        val mag = hypot(re, im)

        when {
            freqHz < 180f -> subBass += mag
            freqHz < 480f -> {
                f1Low += mag
                vocalBinCount++
                if (mag > vocalMaxMag) vocalMaxMag = mag
                if (mag > f1PeakMag) {
                    f1PeakMag = mag
                    f1PeakHz = freqHz
                }
            }
            freqHz < 950f -> {
                f1High += mag
                vocalBinCount++
                if (mag > vocalMaxMag) vocalMaxMag = mag
                if (mag > f1PeakMag) {
                    f1PeakMag = mag
                    f1PeakHz = freqHz
                }
            }
            freqHz < 1650f -> {
                f2Low += mag
                vocalBinCount++
                if (mag > vocalMaxMag) vocalMaxMag = mag
                if (mag > f2PeakMag) {
                    f2PeakMag = mag
                    f2PeakHz = freqHz
                }
            }
            freqHz < 3200f -> {
                f2High += mag
                vocalBinCount++
                if (mag > vocalMaxMag) vocalMaxMag = mag
                if (mag > f2PeakMag) {
                    f2PeakMag = mag
                    f2PeakHz = freqHz
                }
            }
            else -> airTreble += mag
        }
    }

    val vocalSum = f1Low + f1High + f2Low + f2High
    val total = subBass + vocalSum + airTreble
    if (total <= 1f || vocalBinCount == 0) {
        return MusicLipSyncMonitor.LipSyncSample(VowelShape.CLOSED, 0f, musicDetected = false, usingFft = true)
    }

    val normEnergy = ((vocalSum * sensitivity) / 360f).coerceIn(0f, 1f)
    val vocalDominance = vocalSum / total
    val vocalMeanMag = vocalSum / vocalBinCount.toFloat()
    val vocalCrest = if (vocalMeanMag > 0.001f) vocalMaxMag / vocalMeanMag else 0f

    // Strict vocal gate: must be loud enough, concentrated in human vocal band,
    // dominate bass/drums & cymbals, and have sharp harmonic formant peaks (not flat noise).
    val isVocalLike =
        normEnergy >= 0.14f &&
            vocalDominance >= 0.50f &&
            vocalSum >= subBass * 1.15f &&
            vocalSum >= airTreble * 1.50f &&
            vocalCrest >= 2.25f

    if (!isVocalLike) {
        return MusicLipSyncMonitor.LipSyncSample(
            vowel = VowelShape.CLOSED,
            intensity = 0f,
            musicDetected = normEnergy >= 0.08f,
            usingFft = true,
        )
    }

    // Map real F1/F2 vocal formant peaks to A / E / I / O / U vowel mouth shapes
    val vowel =
        when {
            f1PeakHz >= 580f && f2PeakHz in 950f..1650f -> VowelShape.A
            f1PeakHz >= 420f && f2PeakHz > 1650f -> VowelShape.E
            f1PeakHz < 420f && f2PeakHz > 1750f -> VowelShape.I
            f1PeakHz >= 380f && f2PeakHz <= 1250f -> VowelShape.O
            else -> VowelShape.U
        }

    return MusicLipSyncMonitor.LipSyncSample(
        vowel = vowel,
        intensity = normEnergy,
        musicDetected = true,
        usingFft = true,
    )
}

/**
 * Monitors active media playback on the device using Android Visualizer(0) FFT spectrum analysis
 * when RECORD_AUDIO is granted. Never fakes lip-sync when silent, paused, or lacking FFT data.
 */
class MusicLipSyncMonitor(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var visualizer: Visualizer? = null
    private val fftLock = Any()
    private var fftBuffer: ByteArray? = null
    @Volatile
    private var lastFftSampleRateMilliHz: Int = 44_100_000
    @Volatile
    private var lastFftTimestampMs: Long = 0L
    @Volatile
    private var visualizerAvailable = false
    @Volatile
    private var captureEnabled = true

    @Volatile
    private var hasMediaUsagePlayback = false

    private val playbackCallback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<android.media.AudioPlaybackConfiguration>?) {
                    hasMediaUsagePlayback =
                        configs?.any { cfg ->
                            val usage = cfg.audioAttributes.usage
                            usage == AudioAttributes.USAGE_MEDIA
                        } == true
                }
            }
        } else {
            null
        }

    fun start() {
        val cb = playbackCallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && cb != null) {
            runCatching {
                audioManager?.registerAudioPlaybackCallback(cb, null)
                hasMediaUsagePlayback =
                    audioManager?.activePlaybackConfigurations?.any { cfg ->
                        cfg.audioAttributes.usage == AudioAttributes.USAGE_MEDIA
                    } == true
            }
        }
        if (captureEnabled) {
            tryAttachVisualizer()
        }
    }

    fun setCaptureEnabled(enabled: Boolean) {
        if (captureEnabled == enabled && (visualizer != null || !enabled)) return
        captureEnabled = enabled
        if (enabled) {
            if (visualizer == null) {
                tryAttachVisualizer()
            } else {
                runCatching { visualizer?.enabled = true }
            }
        } else {
            runCatching { visualizer?.enabled = false }
            synchronized(fftLock) {
                lastFftTimestampMs = 0L
            }
        }
    }

    fun tryAttachVisualizer() {
        if (visualizer != null || !captureEnabled) return
        val hasMic =
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            visualizerAvailable = false
            return
        }
        runCatching {
            val v = Visualizer(0)
            val sizeRange = Visualizer.getCaptureSizeRange()
            v.captureSize = sizeRange[1].coerceAtMost(512)
            v.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int,
                    ) = Unit

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int,
                    ) {
                        if (!captureEnabled || fft == null) return
                        synchronized(fftLock) {
                            val existing = fftBuffer
                            val target =
                                if (existing != null && existing.size == fft.size) {
                                    existing
                                } else {
                                    ByteArray(fft.size).also { fftBuffer = it }
                                }
                            System.arraycopy(fft, 0, target, 0, fft.size)
                            if (samplingRate > 0) lastFftSampleRateMilliHz = samplingRate
                            lastFftTimestampMs = SystemClock.elapsedRealtime()
                        }
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                false,
                true,
            )
            v.enabled = captureEnabled
            visualizer = v
            visualizerAvailable = true
        }.onFailure {
            visualizerAvailable = false
        }
    }

    fun stop() {
        val cb = playbackCallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && cb != null) {
            runCatching { audioManager?.unregisterAudioPlaybackCallback(cb) }
        }
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        visualizerAvailable = false
        synchronized(fftLock) {
            fftBuffer = null
            lastFftTimestampMs = 0L
        }
    }

    data class LipSyncSample(
        val vowel: VowelShape,
        val intensity: Float,
        val musicDetected: Boolean,
        val usingFft: Boolean,
    )

    fun sample(
        timeSec: Float,
        sensitivity: Float,
        syncWithMusic: Boolean,
    ): LipSyncSample {
        if (!syncWithMusic || !captureEnabled) {
            return LipSyncSample(VowelShape.CLOSED, 0f, musicDetected = false, usingFft = false)
        }

        // Strict active media check: requires actual media stream output, NOT UI clicks/notifications.
        val isMusicPlaying =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                (audioManager?.isMusicActive == true) && hasMediaUsagePlayback
            } else {
                audioManager?.isMusicActive == true
            }

        if (!isMusicPlaying) {
            return LipSyncSample(VowelShape.CLOSED, 0f, musicDetected = false, usingFft = visualizerAvailable)
        }

        // Never fake-sing blindly without real FFT spectrum data (prevents lip-syncing pure instrumentals or silence).
        synchronized(fftLock) {
            val fft = fftBuffer
            val nowMs = SystemClock.elapsedRealtime()
            if (!visualizerAvailable || fft == null || (nowMs - lastFftTimestampMs) > 350L) {
                return LipSyncSample(VowelShape.CLOSED, 0f, musicDetected = false, usingFft = false)
            }
            return analyzeVocalFft(
                fft = fft,
                samplingRateMilliHz = lastFftSampleRateMilliHz,
                sensitivity = sensitivity,
            )
        }
    }
}

data class SingingPetSimulationState(
    val xPx: Float = 140f,
    val yPx: Float = 400f,
    val facingRight: Boolean = true,
    val swayPhase: Float = 0f,
    val blinkTimerSec: Float = 2.8f,
    val isBlinking: Boolean = false,
    val vowel: VowelShape = VowelShape.CLOSED,
    val singIntensity: Float = 0f,
    val isDragged: Boolean = false,
    val strollDirection: Int = 0, // legacy horizontal sign (-1, 0, +1)
    val strollDirX: Float = 0f, // normalized 2D wander direction X
    val strollDirY: Float = 0f, // normalized 2D wander direction Y
    val strollTimerSec: Float = 2.2f,
    val timeSec: Float = 0f,
)

class SingingPetStepper {
    private var rngSeed = 17

    fun step(
        sim: SingingPetSimulationState,
        dt: Float,
        settings: SingingPetSettings,
        sample: MusicLipSyncMonitor.LipSyncSample,
        minX: Float,
        maxX: Float,
        topMargin: Float,
        bottomFloor: Float,
    ): SingingPetSimulationState {
        val nextTime = sim.timeSec + dt
        val nextPhase = sim.swayPhase + dt * (if (sample.musicDetected) 6.5f else 2.6f)

        // Natural blinking state machine
        var blinkTimer = sim.blinkTimerSec - dt
        var blinking = sim.isBlinking
        if (blinkTimer <= 0f) {
            if (blinking) {
                blinking = false
                blinkTimer = 2.2f + Random(rngSeed++).nextFloat() * 2.4f
            } else {
                blinking = true
                blinkTimer = 0.14f
            }
        }

        if (sim.isDragged) {
            return sim.copy(
                swayPhase = nextPhase,
                blinkTimerSec = blinkTimer,
                isBlinking = blinking,
                vowel = sample.vowel,
                singIntensity = sample.intensity,
                timeSec = nextTime,
            )
        }

        // Free 2D cozy drifting stroll (up, down, left, right, diagonal) when autoWander is enabled
        var nextX = sim.xPx
        var nextY = sim.yPx
        var nextFacing = sim.facingRight
        var dirX = sim.strollDirX
        var dirY = sim.strollDirY
        var strollTimer = sim.strollTimerSec - dt

        if (settings.autoWander) {
            if (strollTimer <= 0f) {
                val rng = Random(rngSeed++)
                val roll = rng.nextFloat()
                if (roll < 0.30f) {
                    // Brief cozy pause
                    dirX = 0f
                    dirY = 0f
                } else {
                    // Pick any 360-degree 2D angle so it drifts freely up, down, left, right, or diagonally
                    val angle = rng.nextFloat() * (2f * PI.toFloat())
                    dirX = cos(angle.toDouble()).toFloat()
                    dirY = sin(angle.toDouble()).toFloat()
                }
                strollTimer = 1.6f + rng.nextFloat() * 2.4f
            }
            if (dirX != 0f || dirY != 0f) {
                val speed = 42f
                nextX += dirX * speed * dt
                nextY += dirY * speed * dt

                if (nextX <= minX) {
                    nextX = minX
                    dirX = kotlin.math.abs(dirX).coerceAtLeast(0.2f)
                } else if (nextX >= maxX) {
                    nextX = maxX
                    dirX = -kotlin.math.abs(dirX).coerceAtLeast(0.2f)
                }

                if (nextY <= topMargin) {
                    nextY = topMargin
                    dirY = kotlin.math.abs(dirY).coerceAtLeast(0.2f)
                } else if (nextY >= bottomFloor) {
                    nextY = bottomFloor
                    dirY = -kotlin.math.abs(dirY).coerceAtLeast(0.2f)
                }

                if (dirX > 0.15f) {
                    nextFacing = true
                } else if (dirX < -0.15f) {
                    nextFacing = false
                }
            }
        } else {
            dirX = 0f
            dirY = 0f
        }

        val dirSign =
            when {
                dirX > 0.1f -> 1
                dirX < -0.1f -> -1
                else -> 0
            }

        return sim.copy(
            xPx = nextX.coerceIn(minX, maxX),
            yPx = nextY.coerceIn(topMargin, bottomFloor),
            facingRight = nextFacing,
            swayPhase = nextPhase,
            blinkTimerSec = blinkTimer,
            isBlinking = blinking,
            vowel = sample.vowel,
            singIntensity = sample.intensity,
            strollDirection = dirSign,
            strollDirX = dirX,
            strollDirY = dirY,
            strollTimerSec = strollTimer,
            timeSec = nextTime,
        )
    }
}

const val MAX_SIMULTANEOUS_SINGING_PETS = 8

fun enabledSingingRolesFrom(settings: SingingPetSettings): List<String> =
    buildList {
        if (settings.roleAEnabled) add(ShimejiRoleIds.ROLE_A)
        if (settings.roleBEnabled) add(ShimejiRoleIds.ROLE_B)
        if (settings.roleCEnabled) add(ShimejiRoleIds.ROLE_C)
        if (settings.roleDEnabled) add(ShimejiRoleIds.ROLE_D)
        addAll(settings.extraEnabledRoles.sorted())
    }.distinct().take(MAX_SIMULTANEOUS_SINGING_PETS)

/**
 * Crash-safe ref-counted singleton wrapping ONE Android [MusicLipSyncMonitor] / Visualizer(0)
 * across ALL summoned singing desktop pets (in-app and system overlay).
 * Prevents Visualizer initialization crashes and cuts FFT CPU cost when summoning 2-8 pets.
 */
object SharedLipSyncHub {
    private var monitor: MusicLipSyncMonitor? = null
    private var refCount: Int = 0
    private var lastSampleTimeMs: Long = 0L
    private var lastSensitivity: Float = -1f
    private var lastSyncFlag: Boolean = false
    private var cachedSample =
        MusicLipSyncMonitor.LipSyncSample(
            vowel = VowelShape.CLOSED,
            intensity = 0f,
            musicDetected = false,
            usingFft = false,
        )

    @Synchronized
    fun acquire(context: Context) {
        refCount++
        if (monitor == null) {
            runCatching {
                MusicLipSyncMonitor(context.applicationContext).also { it.start() }
            }.onSuccess {
                monitor = it
            }
        }
    }

    @Synchronized
    fun release() {
        if (refCount <= 0) {
            refCount = 0
            return
        }
        refCount--
        if (refCount == 0) {
            runCatching { monitor?.stop() }
            monitor = null
            lastSampleTimeMs = 0L
            lastSensitivity = -1f
            cachedSample =
                MusicLipSyncMonitor.LipSyncSample(
                    vowel = VowelShape.CLOSED,
                    intensity = 0f,
                    musicDetected = false,
                    usingFft = false,
                )
        }
    }

    @Synchronized
    fun tryAttachVisualizer() {
        runCatching { monitor?.tryAttachVisualizer() }
    }

    @Synchronized
    fun setCaptureEnabled(enabled: Boolean) {
        runCatching { monitor?.setCaptureEnabled(enabled) }
        if (!enabled) {
            lastSampleTimeMs = 0L
            lastSyncFlag = false
            cachedSample =
                MusicLipSyncMonitor.LipSyncSample(
                    vowel = VowelShape.CLOSED,
                    intensity = 0f,
                    musicDetected = false,
                    usingFft = false,
                )
        }
    }

    @Synchronized
    fun sample(
        timeSec: Float,
        sensitivity: Float,
        syncWithMusic: Boolean,
        useMicLipSync: Boolean = false,
    ): MusicLipSyncMonitor.LipSyncSample {
        if (useMicLipSync) {
            return MicrophoneLipSyncEngine.sample(sensitivity)
        }
        if (!syncWithMusic) {
            return MusicLipSyncMonitor.LipSyncSample(VowelShape.CLOSED, 0f, musicDetected = false, usingFft = false)
        }
        val activeMonitor = monitor ?: return cachedSample
        val nowMs = SystemClock.elapsedRealtime()
        val cacheTtlMs = if (cachedSample.musicDetected) 45L else 200L
        // Share the computed FFT result across all summoned pets with adaptive TTL to minimize CPU heat
        if (lastSyncFlag == syncWithMusic &&
            kotlin.math.abs(lastSensitivity - sensitivity) < 0.01f &&
            (nowMs - lastSampleTimeMs) in 0L..cacheTtlMs
        ) {
            return cachedSample
        }
        val fresh =
            runCatching {
                activeMonitor.sample(timeSec = timeSec, sensitivity = sensitivity, syncWithMusic = true)
            }.getOrDefault(
                MusicLipSyncMonitor.LipSyncSample(VowelShape.CLOSED, 0f, musicDetected = false, usingFft = false),
            )
        cachedSample = fresh
        lastSampleTimeMs = nowMs
        lastSensitivity = sensitivity
        lastSyncFlag = syncWithMusic
        return fresh
    }

    @Synchronized
    fun activeRefCount(): Int = refCount

    @Synchronized
    fun isMonitorActive(): Boolean = monitor != null

    @Synchronized
    internal fun resetForTest() {
        runCatching { monitor?.stop() }
        monitor = null
        refCount = 0
        lastSampleTimeMs = 0L
        lastSensitivity = -1f
        lastSyncFlag = false
        cachedSample =
            MusicLipSyncMonitor.LipSyncSample(
                vowel = VowelShape.CLOSED,
                intensity = 0f,
                musicDetected = false,
                usingFft = false,
            )
    }
}

/**
 * In-app multi-role Singing Lip-Sync Pet overlay when system overlay permission is not active.
 * Renders all enabled matching-style chibi roles (Roles 1-4) sharing a single [SharedLipSyncHub]
 * and cached [SingingPetSpriteRepository] bitmaps so multi-summon stays silky and crash-free.
 */
@Composable
fun SingingPetOverlay(
    settings: SingingPetSettings,
    activeOcId: String,
    outfit: OcOutfitConfig,
    earStyleId: String = "ears_none",
    onUpdateSettings: (((SingingPetSettings) -> SingingPetSettings) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!settings.enabled) return
    val activeRoles = remember(settings.roleAEnabled, settings.roleBEnabled, settings.roleCEnabled, settings.roleDEnabled, settings.extraEnabledRoles) {
        enabledSingingRolesFrom(settings)
    }
    if (activeRoles.isEmpty()) return

    var showMenu by remember { mutableStateOf(false) }
    var menuRoleId by remember { mutableStateOf(activeRoles.first()) }
    val effectiveMenuRoleId = if (menuRoleId in activeRoles) menuRoleId else activeRoles.first()

    val context = LocalContext.current
    val density = LocalDensity.current
    val currentSettings by rememberUpdatedState(settings)
    val currentAppearance by rememberUpdatedState(OcAppearanceSpec.fromOcId(activeOcId, outfit))

    var pendingMicRoleId by remember { mutableStateOf<String?>(null) }
    val micPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val targetRole = pendingMicRoleId
            pendingMicRoleId = null
            if (granted && targetRole != null && onUpdateSettings != null) {
                onUpdateSettings { s ->
                    s.updateRole(targetRole) { it.copy(useMicLipSync = true, syncWithMusic = false) }
                }
                Toast.makeText(context, "已开启麦克风对口型（已自动关闭音乐对口型）", Toast.LENGTH_SHORT).show()
            } else if (!granted) {
                Toast.makeText(context, "需要麦克风权限才能说话张嘴", Toast.LENGTH_SHORT).show()
            }
        }

    DisposableEffect(context) {
        SharedLipSyncHub.acquire(context)
        onDispose {
            SharedLipSyncHub.release()
            MicrophoneLipSyncEngine.stop()
        }
    }

    val needsMic =
        remember(activeRoles, settings.perRoleConfigs) {
            settings.anyRoleNeedsMic(activeRoles)
        }
    LaunchedEffect(needsMic) {
        if (needsMic) {
            MicrophoneLipSyncEngine.start(context)
        } else {
            MicrophoneLipSyncEngine.stop()
        }
    }

    // Pause Visualizer hardware capture automatically when zero active roles want music lip-sync
    LaunchedEffect(activeRoles, settings.perRoleConfigs, settings.syncWithMusic) {
        val needed = activeRoles.any { val rc = settings.configFor(it); rc.syncWithMusic && !rc.useMicLipSync }
        SharedLipSyncHub.setCaptureEnabled(needed)
        if (needed) SharedLipSyncHub.tryAttachVisualizer()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val maxAllowedSizePx = minOf(maxW * 0.45f, maxH * 0.40f).coerceAtLeast(48f)
        val topMargin = with(density) { 44.dp.toPx() }
        val bottomInsetPx = 0f

        val spawnFractions = remember { listOf(0.20f, 0.72f, 0.44f, 0.08f, 0.86f, 0.32f, 0.60f, 0.14f) }
        val steppers = remember { mutableMapOf<String, SingingPetStepper>() }
        val perRoleSettingsCache = remember { mutableMapOf<String, Pair<SingingPetRoleConfig, SingingPetSettings>>() }
        var simMap by remember { mutableStateOf<Map<String, SingingPetSimulationState>>(emptyMap()) }

        fun roleMetrics(roleId: String, s: SingingPetSettings): Triple<Float, Float, Float> {
            val cfg = s.configFor(roleId)
            val sizePx = with(density) { cfg.sizeDp.dp.toPx() }.coerceIn(48f, maxAllowedSizePx)
            val floor = (maxH - sizePx - bottomInsetPx).coerceAtLeast(topMargin)
            val rightMax = (maxW - sizePx).coerceAtLeast(0f)
            return Triple(sizePx, floor, rightMax)
        }

        // Ensure every enabled role has a valid clamped state without dropping existing dragged positions
        LaunchedEffect(activeRoles, maxW, maxH, settings.perRoleConfigs, settings.sizeDp) {
            val next = mutableMapOf<String, SingingPetSimulationState>()
            activeRoles.forEachIndexed { idx, roleId ->
                val (_, floor, rightMax) = roleMetrics(roleId, currentSettings)
                val existing = simMap[roleId]
                next[roleId] =
                    if (existing != null) {
                        existing.copy(
                            xPx = existing.xPx.coerceIn(0f, rightMax),
                            yPx = existing.yPx.coerceIn(topMargin, floor),
                        )
                    } else {
                        val frac = spawnFractions[idx % spawnFractions.size]
                        SingingPetSimulationState(
                            xPx = (rightMax * frac).coerceIn(0f, rightMax),
                            yPx = floor,
                            facingRight = idx % 2 == 0,
                            swayPhase = idx * 1.15f,
                            blinkTimerSec = 1.8f + idx * 0.75f,
                        )
                    }
            }
            simMap = next
        }

        LaunchedEffect(activeRoles, maxW, maxH, settings.enabled) {
            var lastStepNanos = 0L
            var lastMusicDetected = false
            while (true) {
                withFrameNanos { nanos ->
                    if (lastStepNanos == 0L) {
                        lastStepNanos = nanos
                        return@withFrameNanos
                    }
                    val curSettings = currentSettings
                    val anyDragged = activeRoles.any { simMap[it]?.isDragged == true }
                    val anyWander = activeRoles.any { curSettings.configFor(it).autoWander }
                    val anyBounce = activeRoles.any { curSettings.configFor(it).bounceStrength > 0.005f }
                    val anyMic = activeRoles.any { curSettings.configFor(it).useMicLipSync }
                    val targetIntervalNs =
                        when {
                            anyDragged -> 16_000_000L
                            lastMusicDetected || anyMic || anyWander -> 33_000_000L
                            anyBounce -> 64_000_000L
                            else -> 140_000_000L
                        }
                    if (nanos - lastStepNanos < targetIntervalNs) {
                        return@withFrameNanos
                    }
                    val dt = ((nanos - lastStepNanos) / 1_000_000_000f).coerceIn(0.004f, 0.08f)
                    lastStepNanos = nanos
                    val timeSec = nanos / 1_000_000_000f
                    val silentSample =
                        MusicLipSyncMonitor.LipSyncSample(
                            vowel = VowelShape.CLOSED,
                            intensity = 0f,
                            musicDetected = false,
                            usingFft = false,
                        )
                    var sawMusic = false
                    val updated = LinkedHashMap<String, SingingPetSimulationState>(activeRoles.size)
                    activeRoles.forEach { roleId ->
                        val prev = simMap[roleId] ?: return@forEach
                        val roleCfg = curSettings.configFor(roleId)
                        val cached = perRoleSettingsCache[roleId]
                        val roleSettings =
                            if (cached != null && cached.first == roleCfg) {
                                cached.second
                            } else {
                                curSettings.copy(
                                    sizeDp = roleCfg.sizeDp,
                                    syncWithMusic = roleCfg.syncWithMusic,
                                    autoWander = roleCfg.autoWander,
                                    sensitivity = roleCfg.sensitivity,
                                    opacity = roleCfg.opacity,
                                ).also { perRoleSettingsCache[roleId] = roleCfg to it }
                            }
                        val sample =
                            if (roleCfg.useMicLipSync) {
                                SharedLipSyncHub.sample(
                                    timeSec = timeSec,
                                    sensitivity = roleCfg.sensitivity,
                                    syncWithMusic = false,
                                    useMicLipSync = true,
                                ).also { if (it.musicDetected) sawMusic = true }
                            } else if (roleCfg.syncWithMusic) {
                                SharedLipSyncHub.sample(
                                    timeSec = timeSec,
                                    sensitivity = roleCfg.sensitivity,
                                    syncWithMusic = true,
                                    useMicLipSync = false,
                                ).also { if (it.musicDetected) sawMusic = true }
                            } else {
                                silentSample
                            }
                        val (_, floor, rightMax) = roleMetrics(roleId, curSettings)
                        val stepper = steppers.getOrPut(roleId) { SingingPetStepper() }
                        updated[roleId] =
                            stepper.step(
                                sim = prev,
                                dt = dt,
                                settings = roleSettings,
                                sample = sample,
                                minX = 0f,
                                maxX = rightMax,
                                topMargin = topMargin,
                                bottomFloor = floor,
                            )
                    }
                    lastMusicDetected = sawMusic
                    if (updated.isNotEmpty()) {
                        simMap = updated
                    }
                }
            }
        }

        activeRoles.forEach { roleId ->
            val sim = simMap[roleId] ?: return@forEach
            val roleCfg = settings.configFor(roleId)
            val (petSizePx, bottomFloor, maxX) = roleMetrics(roleId, settings)
            val effectiveSizeDp = with(density) { petSizePx.toDp() }
            val touchMod =
                if (settings.touchPassthrough) {
                    Modifier
                } else {
                    Modifier
                        .pointerInput(roleId) {
                            detectTapGestures(
                                onDoubleTap = {
                                    menuRoleId = roleId
                                    showMenu = true
                                },
                            )
                        }.pointerInput(roleId, maxW, maxH, petSizePx) {
                            detectDragGestures(
                                onDragStart = {
                                    simMap[roleId]?.let { cur ->
                                        simMap = simMap + (roleId to cur.copy(isDragged = true))
                                    }
                                },
                                onDragEnd = {
                                    simMap[roleId]?.let { cur ->
                                        simMap = simMap + (roleId to cur.copy(isDragged = false))
                                    }
                                },
                                onDragCancel = {
                                    simMap[roleId]?.let { cur ->
                                        simMap = simMap + (roleId to cur.copy(isDragged = false))
                                    }
                                },
                            ) { change, dragAmount ->
                                change.consume()
                                simMap[roleId]?.let { cur ->
                                    simMap =
                                        simMap +
                                            (
                                                roleId to
                                                    cur.copy(
                                                        xPx = (cur.xPx + dragAmount.x).coerceIn(0f, maxX),
                                                        yPx = (cur.yPx + dragAmount.y).coerceIn(topMargin, bottomFloor),
                                                    )
                                            )
                                }
                            }
                        }
                }

            Canvas(
                modifier =
                    Modifier
                        .offset {
                            IntOffset(
                                sim.xPx.coerceIn(0f, maxX).roundToInt(),
                                sim.yPx.coerceIn(topMargin, bottomFloor).roundToInt(),
                            )
                        }
                        .size(effectiveSizeDp)
                        .graphicsLayer { alpha = roleCfg.opacity.coerceIn(0.15f, 1.0f) }
                        .then(touchMod),
            ) {
                drawIntoCanvas { canvas ->
                    val drewSprite =
                        SingingPetSpriteRepository.draw(
                            context = context,
                            canvas = canvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            roleId = roleId,
                            vowel = sim.vowel,
                            isBlinking = sim.isBlinking,
                            swayPhase = sim.swayPhase,
                            singIntensity = sim.singIntensity,
                            facingRight = sim.facingRight,
                            showMusicNotes = true,
                            bounceStrength = roleCfg.bounceStrength,
                            earStyleId = earStyleId,
                        )
                    if (!drewSprite) {
                        CozySittingOcRenderer.draw(
                            canvas = canvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            appearance = currentAppearance,
                            vowel = sim.vowel,
                            isBlinking = sim.isBlinking,
                            swayPhase = sim.swayPhase,
                            singIntensity = sim.singIntensity,
                            facingRight = sim.facingRight,
                            holdingConsole = false,
                            showMusicNotes = true,
                            bounceStrength = roleCfg.bounceStrength,
                        )
                    }
                }
            }
        }

        if (showMenu && onUpdateSettings != null) {
            val selectedCfg = settings.configFor(effectiveMenuRoleId)
            val bouncePct = (selectedCfg.bounceStrength.coerceIn(0f, 1f) * 100f).roundToInt()
            var menuOffset by remember(showMenu) { mutableStateOf(Offset.Zero) }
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
                    windowTitle = "歌唱桌宠菜单",
                    headerColor = StyleA.HeaderSky,
                    onCloseClick = { showMenu = false },
                    modifier =
                        Modifier
                            .offset { IntOffset(menuOffset.x.roundToInt(), menuOffset.y.roundToInt()) }
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 316.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    menuOffset += dragAmount
                                }
                            }
                            .pointerInput(Unit) { detectTapGestures { } },
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    ) {
                        PetMenuRoleDropdown(
                            prefixLabel = "当前操作角色：",
                            activeRoles = activeRoles,
                            selectedRoleId = effectiveMenuRoleId,
                            accentColor = StyleA.HeaderLemon,
                            onSelectRole = { menuRoleId = it },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TactileLabelButton(
                                text = if (selectedCfg.syncWithMusic) "唱歌:开" else "唱歌:关",
                                containerColor = if (selectedCfg.syncWithMusic) StyleA.HeaderLemon else Color(0xFFF3F4F6),
                                contentColor = StyleC.Black,
                                fontSizeSp = 11f,
                                onClick = {
                                    onUpdateSettings { s ->
                                        val nextSync = !selectedCfg.syncWithMusic
                                        s.updateRole(effectiveMenuRoleId) {
                                            it.copy(
                                                syncWithMusic = nextSync,
                                                useMicLipSync = if (nextSync) false else it.useMicLipSync,
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TactileLabelButton(
                                text = if (selectedCfg.useMicLipSync) "麦:开" else "麦:关",
                                containerColor = if (selectedCfg.useMicLipSync) StyleA.HeaderSky else Color(0xFFF3F4F6),
                                contentColor = StyleC.Black,
                                fontSizeSp = 11f,
                                onClick = {
                                    if (selectedCfg.useMicLipSync) {
                                        onUpdateSettings { s ->
                                            s.updateRole(effectiveMenuRoleId) { it.copy(useMicLipSync = false) }
                                        }
                                    } else if (MicrophoneLipSyncEngine.hasRecordPermission(context)) {
                                        onUpdateSettings { s ->
                                            s.updateRole(effectiveMenuRoleId) {
                                                it.copy(useMicLipSync = true, syncWithMusic = false)
                                            }
                                        }
                                    } else {
                                        pendingMicRoleId = effectiveMenuRoleId
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TactileLabelButton(
                                text = if (selectedCfg.autoWander) "散步:开" else "散步:关",
                                containerColor = if (selectedCfg.autoWander) StyleC.AcidGreen else Color(0xFFF3F4F6),
                                contentColor = StyleC.Black,
                                fontSizeSp = 11f,
                                onClick = {
                                    onUpdateSettings { s ->
                                        s.updateRole(effectiveMenuRoleId) { it.copy(autoWander = !it.autoWander) }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Q 弹程度 $bouncePct%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StyleC.Black,
                            )
                            Slider(
                                value = selectedCfg.bounceStrength.coerceIn(0f, 1f),
                                onValueChange = { nextBounce ->
                                    onUpdateSettings { s ->
                                        s.updateRole(effectiveMenuRoleId) { it.copy(bounceStrength = nextBounce) }
                                    }
                                },
                                valueRange = 0f..1f,
                            )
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
                                    onUpdateSettings { s ->
                                        s.updateRole(effectiveMenuRoleId) { it.copy(sizeDp = nextSize) }
                                    }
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
                                onValueChange = { nextOpacity ->
                                    onUpdateSettings { s ->
                                        s.updateRole(effectiveMenuRoleId) { it.copy(opacity = nextOpacity) }
                                    }
                                },
                                valueRange = 0.15f..1f,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "人声灵敏度 ${"%.1f".format(selectedCfg.sensitivity)}x",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StyleC.Black,
                            )
                            Slider(
                                value = selectedCfg.sensitivity.coerceIn(0.5f, 2.0f),
                                onValueChange = { nextSens ->
                                    onUpdateSettings { s ->
                                        s.updateRole(effectiveMenuRoleId) { it.copy(sensitivity = nextSens) }
                                    }
                                },
                                valueRange = 0.5f..2.0f,
                            )
                        }

                        TactileLabelButton(
                            text = if (settings.touchPassthrough) "穿透: 开" else "点击穿透",
                            containerColor = if (settings.touchPassthrough) StyleA.HeaderPink else Color(0xFFF3F4F6),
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
                                        val updated = s.withRoleEnabled(effectiveMenuRoleId, false)
                                        if (enabledSingingRolesFrom(updated).isEmpty()) {
                                            updated.copy(enabled = false)
                                        } else {
                                            updated
                                        }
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

