package com.aistudio.occollection.games.physics

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.drawJellySphere
import kotlin.math.abs

private data class JellyBrick(
    val row: Int,
    val col: Int,
    var hp: Int,
    val color: Color,
    var wobble: Float = 0f,
)

@Composable
fun BrickBreakerGameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    onPlayBounceSfx: () -> Unit,
    onPlayBreakSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var gameOver by remember { mutableStateOf(false) }
    var won by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("brick_${System.currentTimeMillis()}") }

    var canvasW by remember { mutableFloatStateOf(800f) }
    var canvasH by remember { mutableFloatStateOf(1000f) }

    var paddleX by remember { mutableFloatStateOf(0.5f) } // normalized 0..1
    var ballX by remember { mutableFloatStateOf(400f) }
    var ballY by remember { mutableFloatStateOf(720f) }
    var ballVx by remember { mutableFloatStateOf(290f) }
    var ballVy by remember { mutableFloatStateOf(-470f) }
    var ballSquash by remember { mutableFloatStateOf(0f) }

    val bricks = remember { mutableStateListOf<JellyBrick>() }

    fun initBricks() {
        bricks.clear()
        val colors = listOf(JellyPalette.BerryPink, JellyPalette.CoralButton, JellyPalette.LemonJelly, JellyPalette.MintJelly, JellyPalette.SkyJelly)
        for (r in 0 until 5) {
            for (c in 0 until 6) {
                bricks += JellyBrick(row = r, col = c, hp = if (r == 0) 2 else 1, color = colors[r % colors.size])
            }
        }
    }

    fun restart() {
        score = 0
        lives = 3
        gameOver = false
        won = false
        ballX = canvasW * 0.5f
        ballY = canvasH * 0.72f
        ballVx = 290f
        ballVy = -470f
        ballSquash = 0f
        paddleX = 0.5f
        initBricks()
        runId = "brick_${System.currentTimeMillis()}"
    }

    LaunchedEffect(Unit) { initBricks() }

    LaunchedEffect(runId, gameOver, canvasW, canvasH) {
        if (canvasW < 100f) return@LaunchedEffect
        var lastNs = 0L
        var submitted = false
        while (!gameOver) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                lastNs = ns

                val ballR = 16f
                ballX += ballVx * dt
                ballY += ballVy * dt
                if (ballSquash > 0f) ballSquash = (ballSquash - dt * 5f).coerceAtLeast(0f)

                if (ballX - ballR < 10f) {
                    ballX = ballR + 10f
                    ballVx = abs(ballVx)
                    ballSquash = 0.7f
                    onPlayBounceSfx()
                } else if (ballX + ballR > canvasW - 10f) {
                    ballX = canvasW - ballR - 10f
                    ballVx = -abs(ballVx)
                    ballSquash = 0.7f
                    onPlayBounceSfx()
                }
                if (ballY - ballR < 10f) {
                    ballY = ballR + 10f
                    ballVy = abs(ballVy)
                    ballSquash = 0.7f
                    onPlayBounceSfx()
                }

                // Paddle bounce
                val paddleY = canvasH * 0.88f
                val paddleW = canvasW * 0.24f
                val pxCenter = paddleX * canvasW
                if (ballVy > 0f &&
                    ballY + ballR >= paddleY - 10f &&
                    ballY - ballR <= paddleY + 18f &&
                    abs(ballX - pxCenter) <= paddleW * 0.54f + ballR
                ) {
                    val rel = ((ballX - pxCenter) / (paddleW * 0.5f)).coerceIn(-1f, 1f)
                    val speedBoost = 0.96f + elasticity * 0.05f
                    ballVx = rel * 460f
                    ballVy = -abs(ballVy * speedBoost).coerceIn(420f, 680f)
                    ballY = paddleY - 10f - ballR
                    ballSquash = 1f
                    onPlayBounceSfx()
                }

                // Bricks collision
                val cellW = (canvasW - 40f) / 6f
                val cellH = 34f
                val hitBrick =
                    bricks.firstOrNull { b ->
                        val bx = 20f + b.col * cellW
                        val by = 60f + b.row * (cellH + 8f)
                        ballX + ballR > bx &&
                            ballX - ballR < bx + cellW - 6f &&
                            ballY + ballR > by &&
                            ballY - ballR < by + cellH
                    }
                if (hitBrick != null) {
                    hitBrick.hp--
                    hitBrick.wobble = 1f
                    ballVy = -ballVy
                    ballSquash = 0.9f
                    score += 10
                    if (hitBrick.hp <= 0) {
                        bricks.remove(hitBrick)
                        score += 15
                        onPlayBreakSfx()
                    } else {
                        onPlayBounceSfx()
                    }
                    if (bricks.isEmpty() && !submitted) {
                        submitted = true
                        won = true
                        gameOver = true
                        onSubmitResult(score + lives * 50, runId)
                    }
                }

                // Lose life
                if (ballY > canvasH + 30f) {
                    lives--
                    if (lives <= 0 && !submitted) {
                        submitted = true
                        gameOver = true
                        onSubmitResult(score, runId)
                    } else {
                        ballX = paddleX * canvasW
                        ballY = canvasH * 0.72f
                        ballVx = 270f
                        ballVy = -460f
                    }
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("brick_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("弹球打砖块", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("左右拖动挡板反弹果冻球 · 最高 ${maxOf(highScore, score)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { restart() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            containerColor = Color(0xFFE7F7FC),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged {
                                val oldW = canvasW
                                canvasW = it.width.toFloat().coerceAtLeast(300f)
                                canvasH = it.height.toFloat().coerceAtLeast(400f)
                                if (abs(oldW - canvasW) > 5f) {
                                    ballX = canvasW * 0.5f
                                    ballY = canvasH * 0.72f
                                }
                            }
                            .pointerInput(gameOver) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    if (!gameOver) {
                                        change.consume()
                                        paddleX = (paddleX + dragAmount / canvasW).coerceIn(0.12f, 0.88f)
                                    }
                                }
                            },
                ) {
                    val cellW = (size.width - 40f) / 6f
                    val cellH = 34f
                    bricks.forEach { b ->
                        val bx = 20f + b.col * cellW
                        val by = 60f + b.row * (cellH + 8f)
                        drawRoundRect(
                            color = if (b.hp > 1) JellyPalette.DeepNavy else b.color,
                            topLeft = Offset(bx, by),
                            size = Size(cellW - 6f, cellH),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                    }

                    // Paddle
                    val pw = size.width * 0.24f
                    val px = paddleX * size.width - pw / 2f
                    val py = size.height * 0.88f
                    drawRoundRect(
                        color = JellyPalette.DeepNavy,
                        topLeft = Offset(px, py),
                        size = Size(pw, 20f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )

                    // Jelly Ball
                    drawJellySphere(
                        center = Offset(ballX, ballY),
                        radius = 16f,
                        color = JellyPalette.CoralButton,
                        scaleX = if (jellyEnabled) 1f + ballSquash * 0.28f else 1f,
                        scaleY = if (jellyEnabled) 1f - ballSquash * 0.22f else 1f,
                    )
                }

                Text(
                    text = "得分 $score · ❤️ x$lives",
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    color = JellyPalette.InkDeep,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                )

                if (gameOver) {
                    JellyCard(modifier = Modifier.align(Alignment.Center).padding(20.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(if (won) "全清通关！得分 $score" else "挑战结束！得分 $score", fontWeight = FontWeight.Black, fontSize = 17.sp)
                            JellyButton("再来一局", onClick = { restart() })
                        }
                    }
                }
            }
        }
    }
}
