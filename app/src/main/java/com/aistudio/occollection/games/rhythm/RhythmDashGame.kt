package com.aistudio.occollection.games.rhythm

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.drawJellyOcPlaceholder
import kotlin.math.sin
import kotlin.random.Random

private data class RhythmSpike(
    var x: Float,
    val isBlock: Boolean,
    var passed: Boolean = false,
)

@Composable
fun RhythmDashGameScreen(
    highScore: Int,
    jellyEnabled: Boolean,
    onPlayBeatJumpSfx: () -> Unit,
    onPlayCrashSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var score by remember { mutableIntStateOf(0) }
    var beatPulse by remember { mutableFloatStateOf(0f) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("rdash_${System.currentTimeMillis()}") }

    var canvasW by remember { mutableFloatStateOf(900f) }
    var canvasH by remember { mutableFloatStateOf(650f) }

    var yOffset by remember { mutableFloatStateOf(0f) }
    var vy by remember { mutableFloatStateOf(0f) }
    var rotDeg by remember { mutableFloatStateOf(0f) }
    val obstacles = remember { mutableStateListOf<RhythmSpike>() }

    fun restart() {
        score = 0
        beatPulse = 0f
        gameOver = false
        yOffset = 0f
        vy = 0f
        rotDeg = 0f
        obstacles.clear()
        runId = "rdash_${System.currentTimeMillis()}"
    }

    fun tapJump() {
        if (gameOver) return
        if (yOffset >= -6f) {
            vy = -860f
            onPlayBeatJumpSfx()
        }
    }

    LaunchedEffect(runId, gameOver) {
        var lastNs = 0L
        var beatTimer = 0f
        var beatIndex = 0
        var submitted = false
        while (!gameOver) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.036f)
                lastNs = ns

                beatTimer += dt
                val beatPeriod = 0.48f
                if (beatTimer >= beatPeriod) {
                    beatTimer -= beatPeriod
                    beatIndex++
                    beatPulse = 1f
                    // Spawn obstacles synchronized with beats (skip beat 1-2 for easy start)
                    if (beatIndex >= 3 && (beatIndex % 2 == 0 || Random.nextFloat() < 0.45f)) {
                        obstacles += RhythmSpike(x = canvasW + 60f, isBlock = Random.nextFloat() < 0.35f)
                    }
                }
                if (beatPulse > 0f) beatPulse = (beatPulse - dt * 3.5f).coerceAtLeast(0f)

                val speed = (420f + score * 4f).coerceAtMost(720f)
                vy += 2450f * dt
                yOffset += vy * dt
                if (yOffset < 0f) {
                    rotDeg += 340f * dt
                } else {
                    yOffset = 0f
                    vy = 0f
                    rotDeg = 0f
                }

                val px = canvasW * 0.24f
                val groundY = canvasH * 0.76f
                val pCenterY = groundY + yOffset - 28f

                for (i in obstacles.indices) {
                    val o = obstacles[i]
                    o.x -= speed * dt
                    if (!o.passed && o.x < px - 35f) {
                        o.passed = true
                        score += 5
                    }
                }

                val hit =
                    obstacles.any { o ->
                        val top = if (o.isBlock) groundY - 64f else groundY - 52f
                        px + 22f > o.x - 20f &&
                            px - 22f < o.x + 20f &&
                            pCenterY + 22f > top
                    }

                obstacles.removeAll { it.x < -70f }
                if (hit && !submitted) {
                    submitted = true
                    gameOver = true
                    onPlayCrashSfx()
                    onSubmitResult(score, runId)
                }
            }
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("rdash_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("节奏跳跃", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("随节拍点击屏幕跳起跨越地刺 · 最高 ${maxOf(highScore, score)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { restart() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            containerColor = Color(0xFFECEBFF),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged {
                                canvasW = it.width.toFloat().coerceAtLeast(300f)
                                canvasH = it.height.toFloat().coerceAtLeast(300f)
                            }
                            .pointerInput(gameOver) {
                                detectTapGestures { tapJump() }
                            }
                            .testTag("rdash_tap_surface"),
                ) {
                    val groundY = size.height * 0.76f
                    // Pulsing beat equalizer bars in background
                    for (i in 0 until 8) {
                        val barH = (40f + beatPulse * 70f * (0.5f + 0.5f * sin((i * 1.1f).toDouble()).toFloat()))
                        drawRoundRect(
                            color = JellyPalette.Periwinkle.copy(alpha = 0.35f),
                            topLeft = Offset(i * (size.width / 8f) + 8f, groundY - barH),
                            size = Size(size.width / 8f - 16f, barH),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                    }
                    drawRect(Color(0xFF5D69B8), Offset(0f, groundY), Size(size.width, size.height - groundY))

                    // Spikes & blocks
                    obstacles.forEach { o ->
                        if (o.isBlock) {
                            drawRoundRect(
                                color = JellyPalette.DeepNavy,
                                topLeft = Offset(o.x - 26f, groundY - 64f),
                                size = Size(52f, 64f),
                                cornerRadius = CornerRadius(10f, 10f),
                            )
                        } else {
                            val spike =
                                Path().apply {
                                    moveTo(o.x - 24f, groundY)
                                    lineTo(o.x, groundY - 54f)
                                    lineTo(o.x + 24f, groundY)
                                    close()
                                }
                            drawPath(spike, JellyPalette.CoralButton)
                        }
                    }

                    // Character cube/chibi
                    val px = size.width * 0.24f
                    val py = groundY + yOffset - 28f
                    drawJellyOcPlaceholder(
                        center = Offset(px, py),
                        radius = 28f + if (jellyEnabled) beatPulse * 3f else 0f,
                        bodyColor = JellyPalette.SkyJelly,
                        hairColor = JellyPalette.DeepNavy,
                        accentColor = JellyPalette.LemonJelly,
                        expressionId = if (gameOver) "surprised" else "happy",
                    )
                }

                Text(
                    text = "得分 $score",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = JellyPalette.InkDeep,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )

                if (gameOver) {
                    JellyCard(modifier = Modifier.align(Alignment.Center).padding(20.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("节奏中断啦！得分 $score", fontWeight = FontWeight.Black, fontSize = 17.sp)
                            JellyButton("再来一局", onClick = { restart() })
                        }
                    }
                }
            }
        }
    }
}
