package com.aistudio.occollection.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.aistudio.occollection.core.model.AudioSlotKind
import com.aistudio.occollection.core.model.GameAudioConfig
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Independent audio engine for the OC Minigame Collection (separate from Night Patrol's own engine).
 * Safely skips missing/corrupt audio files without blocking gameplay or deleting user-imported files.
 */
class CollectionAudioManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private var bgmPlayer: MediaPlayer? = null
    private var previewPlayer: MediaPlayer? = null
    private var activeBgmPath: String? = null
    private var isForeground: Boolean = true

    fun syncGameBgm(
        masterVolume: Float,
        config: GameAudioConfig?,
        useMenuBgm: Boolean = false,
        onAudioError: (String) -> Unit = {},
    ) {
        if (config == null || !config.bgmEnabled || !isForeground || masterVolume <= 0.01f || config.bgmVolume <= 0.01f) {
            pauseBgm()
            return
        }
        val slot = if (useMenuBgm) AudioSlotKind.MENU_BGM else AudioSlotKind.MAIN_BGM
        val path = config.customPaths[slot] ?: config.customPaths[AudioSlotKind.MAIN_BGM]
        if (path == null) {
            stopBgm()
            return
        }
        val effectiveVol = (masterVolume * config.bgmVolume).coerceIn(0f, 1f)
        if (path == activeBgmPath && bgmPlayer != null) {
            runCatching {
                bgmPlayer?.setVolume(effectiveVol, effectiveVol)
                if (bgmPlayer?.isPlaying == false) bgmPlayer?.start()
            }
            return
        }
        stopBgm()
        val file = File(path)
        if (!file.isFile) {
            onAudioError("背景音乐文件不存在，已跳过播放：$path")
            return
        }
        runCatching {
            val player =
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    setDataSource(file.absolutePath)
                    isLooping = true
                    prepare()
                    setVolume(effectiveVol, effectiveVol)
                    start()
                }
            bgmPlayer = player
            activeBgmPath = path
        }.onFailure {
            onAudioError("无法播放音乐格式或文件损坏，已自动跳过。")
            stopBgm()
        }
    }

    fun playGameSfx(
        masterVolume: Float,
        config: GameAudioConfig?,
        slot: AudioSlotKind,
        onAudioError: (String) -> Unit = {},
    ) {
        val sfxEnabled = config?.sfxEnabled ?: true
        val sfxVolume = config?.sfxVolume ?: 0.85f
        val effectiveVol = (masterVolume * sfxVolume).coerceIn(0f, 1f)
        if (!sfxEnabled || effectiveVol <= 0.01f) return

        val customPath = config?.customPaths?.get(slot)
        if (customPath != null) {
            val file = File(customPath)
            if (file.isFile) {
                val played =
                    runCatching {
                        val player =
                            MediaPlayer().apply {
                                setAudioAttributes(
                                    AudioAttributes
                                        .Builder()
                                        .setUsage(AudioAttributes.USAGE_GAME)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                        .build(),
                                )
                                setDataSource(file.absolutePath)
                                prepare()
                                setVolume(effectiveVol, effectiveVol)
                                setOnCompletionListener { runCatching { it.release() } }
                                setOnErrorListener { mp, _, _ ->
                                    runCatching { mp.release() }
                                    true
                                }
                                start()
                            }
                        player
                    }.isSuccess
                if (played) return
                onAudioError("自定义音效加载失败，已切换默认果冻提示音。")
            } else {
                onAudioError("自定义音效文件缺失，已切换默认提示音。")
            }
        }
        playSynthesizedJellyTone(slot, effectiveVol)
    }

    fun previewAudioFile(
        path: String?,
        volume: Float = 0.85f,
        fallbackSlot: AudioSlotKind = AudioSlotKind.CLICK_SFX,
        onAudioError: (String) -> Unit = {},
    ) {
        stopPreview()
        if (path == null) {
            playSynthesizedJellyTone(fallbackSlot, volume)
            return
        }
        val file = File(path)
        if (!file.isFile) {
            onAudioError("找不到试听文件，已播放默认果冻提示音。")
            playSynthesizedJellyTone(fallbackSlot, volume)
            return
        }
        runCatching {
            previewPlayer =
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    setDataSource(file.absolutePath)
                    prepare()
                    val v = volume.coerceIn(0f, 1f)
                    setVolume(v, v)
                    setOnCompletionListener { stopPreview() }
                    start()
                }
        }.onFailure {
            onAudioError("该音频文件格式暂不支持试听，已跳过。")
            stopPreview()
        }
    }

    fun stopPreview() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
    }

    fun onForegroundChanged(foreground: Boolean) {
        isForeground = foreground
        if (!foreground) {
            pauseBgm()
            stopPreview()
        }
    }

    private fun pauseBgm() {
        runCatching {
            if (bgmPlayer?.isPlaying == true) bgmPlayer?.pause()
        }
    }

    private fun stopBgm() {
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        }
        bgmPlayer = null
        activeBgmPath = null
    }

    fun release() {
        stopBgm()
        stopPreview()
    }

    /**
     * Synthesizes a super lightweight zero-asset soft jelly pop/chime cue on a background thread.
     */
    private fun playSynthesizedJellyTone(
        slot: AudioSlotKind,
        volume: Float,
    ) {
        Thread {
            runCatching {
                val sampleRate = 22050
                val durationMs =
                    when (slot) {
                        AudioSlotKind.SUCCESS_SFX -> 180
                        AudioSlotKind.FAIL_SFX -> 220
                        else -> 95
                    }
                val count = (sampleRate * durationMs) / 1000
                val samples = ShortArray(count)
                val startFreq =
                    when (slot) {
                        AudioSlotKind.CLICK_SFX -> 520.0
                        AudioSlotKind.COLLISION_SFX -> 340.0
                        AudioSlotKind.SUCCESS_SFX -> 580.0
                        AudioSlotKind.FAIL_SFX -> 360.0
                        else -> 460.0
                    }
                val endFreq =
                    when (slot) {
                        AudioSlotKind.CLICK_SFX -> 780.0
                        AudioSlotKind.COLLISION_SFX -> 240.0
                        AudioSlotKind.SUCCESS_SFX -> 960.0
                        AudioSlotKind.FAIL_SFX -> 190.0
                        else -> 660.0
                    }
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toDouble() / count
                    val freq = startFreq + (endFreq - startFreq) * t
                    phase += 2.0 * PI * freq / sampleRate
                    val env = exp(-t * 5.2) * (1.0 - exp(-t * 35.0))
                    val sample = (sin(phase) * env * volume * 0.45 * Short.MAX_VALUE).toInt()
                    samples[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val minBuf =
                    AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                    )
                val track =
                    AudioTrack
                        .Builder()
                        .setAudioAttributes(
                            AudioAttributes
                                .Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build(),
                        ).setAudioFormat(
                            AudioFormat
                                .Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        ).setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
                        .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 40L)
                track.stop()
                track.release()
            }
        }.start()
    }
}
