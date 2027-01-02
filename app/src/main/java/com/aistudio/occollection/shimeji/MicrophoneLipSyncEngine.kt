package com.aistudio.occollection.shimeji

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * Real-time microphone audio amplitude and vowel formant sampler for Singing Desk Pet.
 * Supports fallback audio sources, adaptive speech sensitivity, and natural 180ms speech
 * hangover so talking into the microphone smoothly animates A/E/I/O/U mouth shapes.
 */
object MicrophoneLipSyncEngine {
    private const val SAMPLE_RATE = 16000
    private const val BUFFER_SIZE = 1024

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    private val isRunning = AtomicBoolean(false)

    @Volatile
    private var currentVowel: VowelShape = VowelShape.CLOSED

    @Volatile
    private var currentIntensity: Float = 0f

    @Volatile
    private var speakingDetected: Boolean = false

    @Volatile
    private var lastVoiceMs: Long = 0L

    @Volatile
    private var sensitivityMultiplier: Float = 1.0f

    private var vowelCycleCounter = 0

    fun hasRecordPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    fun updateSensitivity(sensitivity: Float) {
        sensitivityMultiplier = sensitivity.coerceIn(0.5f, 2.5f)
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(context: Context): Boolean {
        if (isRunning.get()) return true
        if (!hasRecordPermission(context)) return false

        val minBuf =
            AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        if (minBuf <= 0) return false
        val bufSize = maxOf(minBuf, BUFFER_SIZE * 2)

        val audioSources =
            listOf(
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.DEFAULT,
            )

        for (source in audioSources) {
            val started =
                runCatching {
                    val record =
                        AudioRecord(
                            source,
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            bufSize,
                        )
                    if (record.state != AudioRecord.STATE_INITIALIZED) {
                        record.release()
                        return@runCatching false
                    }
                    record.startRecording()
                    if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                        record.release()
                        return@runCatching false
                    }
                    audioRecord = record
                    isRunning.set(true)
                    lastVoiceMs = 0L

                    recordingThread =
                        Thread({
                            val pcmBuffer = ShortArray(BUFFER_SIZE)
                            while (isRunning.get()) {
                                val read = runCatching { record.read(pcmBuffer, 0, pcmBuffer.size) }.getOrDefault(-1)
                                if (read > 0) {
                                    processPcm(pcmBuffer, read)
                                } else {
                                    try {
                                        Thread.sleep(20)
                                    } catch (_: InterruptedException) {
                                        break
                                    }
                                }
                            }
                        }, "MicrophoneLipSyncEngineThread").apply {
                            isDaemon = true
                            start()
                        }
                    true
                }.getOrDefault(false)
            if (started) return true
        }
        return false
    }

    @Synchronized
    fun stop() {
        isRunning.set(false)
        runCatching {
            recordingThread?.interrupt()
            recordingThread = null
            audioRecord?.stop()
            audioRecord?.release()
            audioRecord = null
        }
        currentVowel = VowelShape.CLOSED
        currentIntensity = 0f
        speakingDetected = false
        lastVoiceMs = 0L
    }

    fun isListening(): Boolean = isRunning.get()

    fun currentLevel(): Float = currentIntensity

    private fun processPcm(buffer: ShortArray, count: Int) {
        var sumSquares = 0.0
        var zeroCrossings = 0
        for (i in 0 until count) {
            val v = buffer[i].toDouble()
            sumSquares += v * v
            if (i > 0 && ((buffer[i] >= 0 && buffer[i - 1] < 0) || (buffer[i] < 0 && buffer[i - 1] >= 0))) {
                zeroCrossings++
            }
        }
        val rms = sqrt(sumSquares / count)
        val nowMs = SystemClock.elapsedRealtime()

        // Responsive speech threshold so normal talking triggers smoothly
        val speechThreshold = (75.0 / sensitivityMultiplier.coerceIn(0.5f, 2.5f)).coerceIn(30.0, 150.0)
        if (rms >= speechThreshold) {
            lastVoiceMs = nowMs
            speakingDetected = true
            val scaledSpan = 1100.0 / sensitivityMultiplier.coerceIn(0.5f, 2.5f)
            val rawIntensity = ((rms - speechThreshold) / scaledSpan + 0.38).toFloat().coerceIn(0.38f, 1.0f)
            currentIntensity = currentIntensity * 0.35f + rawIntensity * 0.65f

            val crossingRate = (zeroCrossings.toFloat() / count.toFloat()) * (SAMPLE_RATE / 2f)
            vowelCycleCounter++
            currentVowel =
                when {
                    crossingRate < 350f -> if (vowelCycleCounter % 2 == 0) VowelShape.O else VowelShape.U
                    crossingRate < 1050f -> if (vowelCycleCounter % 4 == 0) VowelShape.O else VowelShape.A
                    crossingRate < 2100f -> if (vowelCycleCounter % 3 == 0) VowelShape.A else VowelShape.E
                    else -> VowelShape.I
                }
        } else if (nowMs - lastVoiceMs <= 180L && lastVoiceMs > 0L) {
            // Keep mouth smoothly animated briefly between syllables
            speakingDetected = true
            currentIntensity = (currentIntensity * 0.88f).coerceAtLeast(0.28f)
        } else {
            currentIntensity = (currentIntensity * 0.55f).coerceAtLeast(0f)
            if (currentIntensity < 0.14f) {
                currentIntensity = 0f
                currentVowel = VowelShape.CLOSED
                speakingDetected = false
            }
        }
    }

    fun sample(sensitivity: Float = 1.0f): MusicLipSyncMonitor.LipSyncSample {
        sensitivityMultiplier = sensitivity.coerceIn(0.5f, 2.5f)
        return MusicLipSyncMonitor.LipSyncSample(
            vowel = currentVowel,
            intensity = currentIntensity,
            musicDetected = speakingDetected,
            usingFft = false,
        )
    }
}
