package com.aistudio.occollection.games.action

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.drawJellyOcPlaceholder
import com.aistudio.occollection.core.jelly.drawJellySphere
import kotlin.math.abs
import kotlin.random.Random

private data class RunnerObstacle(
    var x: Float,
    val isHighBarrier: Boolean, // true => slide under; false => jump over
    val w: Float = 54f,
    val h: Float = 58f,
)

private data class RunnerCoin(
    var x: Float,
    val yOffsetFromGround: Float,
    var collected: Boolean = false,
)

@Composable
fun SideRunnerGameScreen(
    highScore: Int,
    jellyEnabled: Boolean,
    onPlayJumpSfx: () -> Unit,
    onPlayCoinSfx: () -> Unit,
    onPlayCrashSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var score by remember { mutableIntStateOf(0) }
    var distance by remember { mutableFloatStateOf(0f) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("runner_${System.currentTimeMillis()}") }

    var canvasW by remember { mutableFloatStateOf(900f) }
    var canvasH by remember { mutableFloatStateOf(700f) }

    var yOffset by remember { mutableFloatStateOf(0f) } // negative = up in air
    var vy by remember { mutableFloatStateOf(0f) }
    var jumpsLeft by remember { mutableIntStateOf(2) }
    var slideTimer by remember { mutableFloatStateOf(0f) }

    val obstacles = remember { mutableStateListOf<RunnerObstacle>() }
    val coins = remember { mutableStateListOf<RunnerCoin>() }
    var spawnTimer by remember { mutableFloatStateOf(1.1f) }

    fun restart() {
        score = 0
        distance = 0f
        gameOver = false
        yOffset = 0f
        vy = 0f
        jumpsLeft = 2
        slideTimer = 0f
        obstacles.clear()
        coins.clear()
        spawnTimer = 1.0f
        runId = "runner_${System.currentTimeMillis()}"
    }

    fun jump() {
        if (gameOver) return
        if (jumpsLeft > 0) {
            vy = -820f
            jumpsLeft--
            slideTimer = 0f
            onPlayJumpSfx()
        }
    }

    fun slide() {
        if (gameOver) return
        if (yOffset < -10f) {
            vy = 960f // fast fall into slide
        }
        slideTimer = 0.62f
        onPlayJumpSfx()
    }

    LaunchedEffect(runId, gameOver) {
        var lastNs = 0L
        var submitted = false
        while (!gameOver) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.036f)
                lastNs = ns

                val speed = (390f + distance * 0.08f).coerceAtMost(760f)
                distance += speed * dt * 0.05f
                if (slideTimer > 0f) slideTimer = (slideTimer - dt).coerceAtLeast(0f)

                vy += 2250f * dt
                yOffset += vy * dt
                if (yOffset >= 0f) {
                    yOffset = 0f
                    vy = 0f
                    jumpsLeft = 2
                }

                spawnTimer -= dt
                if (spawnTimer <= 0f) {
                    val high = Random.nextFloat() < 0.36f
                    obstacles += RunnerObstacle(x = canvasW + 70f, isHighBarrier = high)
                    if (Random.nextFloat() < 0.72f) {
                        coins += RunnerCoin(x = canvasW + 170f, yOffsetFromGround = if (high) 36f else 118f)
                    }
                    spawnTimer = (Random.nextFloat() * 0.55f + 0.85f).coerceAtLeast(0.65f)
                }

                val playerX = canvasW * 0.22f
                val groundY = canvasH * 0.76f
                val isSliding = slideTimer > 0f && yOffset >= -6f
                val playerCenterY = groundY + yOffset - if (isSliding) 18f else 32f
                val playerRadius = if (isSliding) 18f else 28f

                for (i in obstacles.indices) {
                    obstacles[i].x -= speed * dt
                }
                for (i in coins.indices) {
                    coins[i].x -= speed * dt
                }

                coins.forEach { c ->
                    val cy = groundY - c.yOffsetFromGround
                    if (!c.collected && abs(playerX - c.x) < 44f && abs(playerCenterY - cy) < 44f) {
                        c.collected = true
                        score += 15
                        onPlayCoinSfx()
                    }
                }

                val hit =
                    obstacles.any { o ->
                        val obsTop = if (o.isHighBarrier) groundY - 122f else groundY - o.h
                        val obsBot = if (o.isHighBarrier) groundY - 48f else groundY
                        val obsLeft = o.x - o.w * 0.42f
                        val obsRight = o.x + o.w * 0.42f
                        playerX + playerRadius * 0.72f > obsLeft &&
                            playerX - playerRadius * 0.72f < obsRight &&
                            playerCenterY + playerRadius * 0.72f > obsTop &&
                            playerCenterY - playerRadius * 0.72f < obsBot
                    }

                obstacles.removeAll { it.x < -90f }
                coins.removeAll { it.x < -60f || it.collected }

                if (hit && !submitted) {
                    submitted = true
                    gameOver = true
                    onPlayCrashSfx()
                    onSubmitResult(score + distance.toInt(), runId)
                }
            }
        }
    }

    val totalScore = score + distance.toInt()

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("runner_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("横版跑酷", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("可二段跳越过障碍，或滑铲穿过悬空梁 · 最高 ${maxOf(highScore, totalScore)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { restart() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            containerColor = Color(0xFFFFF2EB),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged {
                                canvasW = it.width.toFloat().coerceAtLeast(300f)
                                canvasH = it.height.toFloat().coerceAtLeast(300f)
                            },
                ) {
                    val groundY = size.height * 0.76f
                    drawRect(Color(0xFFFFD8C4), Offset(0f, groundY), Size(size.width, size.height - groundY))

                    // Obstacles
                    obstacles.forEach { o ->
                        val top = if (o.isHighBarrier) groundY - 122f else groundY - o.h
                        val h = if (o.isHighBarrier) 74f else o.h
                        drawRoundRect(
                            color = if (o.isHighBarrier) JellyPalette.DeepNavy else JellyPalette.CoralButton,
                            topLeft = Offset(o.x - o.w / 2f, top),
                            size = Size(o.w, h),
                            cornerRadius = CornerRadius(12f, 12f),
                        )
                    }

                    // Coins
                    coins.filter { !it.collected }.forEach { c ->
                        drawJellySphere(
                            center = Offset(c.x, groundY - c.yOffsetFromGround),
                            radius = 15f,
                            color = JellyPalette.LemonJelly,
                        )
                    }

                    // OC runner
                    val isSliding = slideTimer > 0f && yOffset >= -6f
                    val px = size.width * 0.22f
                    val py = groundY + yOffset - if (isSliding) 18f else 32f
                    drawJellyOcPlaceholder(
                        center = Offset(px, py),
                        radius = if (isSliding && jellyEnabled) 22f else 30f,
                        bodyColor = JellyPalette.CoralButton,
                        hairColor = JellyPalette.DeepNavy,
                        accentColor = JellyPalette.LemonJelly,
                        expressionId = if (gameOver) "surprised" else "happy",
                    )
                }

                Text(
                    text = "得分 $totalScore",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = JellyPalette.InkDeep,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )

                if (gameOver) {
                    JellyCard(modifier = Modifier.align(Alignment.Center).padding(20.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("撞到障碍啦！得分 $totalScore", fontWeight = FontWeight.Black, fontSize = 17.sp)
                            JellyButton("再来一局", onClick = { restart() })
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            JellyButton(
                text = "滑铲 / 速降",
                icon = Icons.Filled.ArrowDownward,
                backgroundColor = JellyPalette.Periwinkle,
                contentColor = JellyPalette.DeepNavy,
                onClick = { slide() },
                modifier = Modifier.weight(1f).testTag("runner_slide_btn"),
            )
            JellyButton(
                text = "跳跃 / 二段跳",
                icon = Icons.Filled.ArrowUpward,
                backgroundColor = JellyPalette.CoralButton,
                contentColor = Color.White,
                onClick = { jump() },
                modifier = Modifier.weight(1f).testTag("runner_jump_btn"),
            )
        }
    }
}
