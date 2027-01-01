package com.aistudio.occollection.games.action

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import com.aistudio.occollection.core.jelly.drawJellySphere
import kotlin.math.abs
import kotlin.random.Random

private enum class PlatformType { NORMAL, SPRING, MOVING }

private data class JumpPlatform(
    val id: Int,
    var x: Float,
    var y: Float,
    val width: Float,
    val type: PlatformType,
    var dir: Float = 1f,
    var squash: Float = 0f,
)

private data class JumpStar(
    val id: Int,
    val x: Float,
    var y: Float,
    var collected: Boolean = false,
)

@Composable
fun InfiniteJumpGameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    onPlayJumpSfx: () -> Unit,
    onPlayBonusSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var score by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("jump_${System.currentTimeMillis()}") }

    var canvasW by remember { mutableFloatStateOf(800f) }
    var canvasH by remember { mutableFloatStateOf(1200f) }

    var playerX by remember { mutableFloatStateOf(400f) }
    var playerY by remember { mutableFloatStateOf(950f) }
    var playerVy by remember { mutableFloatStateOf(-920f) }
    var playerSquash by remember { mutableFloatStateOf(0f) }
    var bonusPoints by remember { mutableIntStateOf(0) }

    val platforms = remember { mutableStateListOf<JumpPlatform>() }
    val stars = remember { mutableStateListOf<JumpStar>() }
    var nextPlatformId by remember { mutableIntStateOf(1) }

    fun resetWorld(w: Float, h: Float) {
        score = 0
        bonusPoints = 0
        gameOver = false
        runId = "jump_${System.currentTimeMillis()}"
        playerX = w * 0.5f
        playerY = h * 0.78f
        playerVy = -980f
        playerSquash = 0f
        platforms.clear()
        stars.clear()
        nextPlatformId = 1

        // Safe floor platform right under player
        platforms += JumpPlatform(nextPlatformId++, w * 0.5f, h * 0.86f, 170f, PlatformType.NORMAL)
        var py = h * 0.72f
        while (py > -h * 0.4f) {
            val type =
                when {
                    Random.nextFloat() < 0.16f -> PlatformType.SPRING
                    Random.nextFloat() < 0.30f -> PlatformType.MOVING
                    else -> PlatformType.NORMAL
                }
            val pw = if (type == PlatformType.SPRING) 136f else 156f
            val px = Random.nextFloat() * (w - pw).coerceAtLeast(80f) + pw * 0.5f
            platforms += JumpPlatform(nextPlatformId++, px, py, pw, type, dir = if (Random.nextBoolean()) 1f else -1f)
            if (Random.nextFloat() < 0.28f) {
                stars += JumpStar(nextPlatformId++, px, py - 46f)
            }
            py -= Random.nextFloat() * 70f + 92f
        }
    }

    LaunchedEffect(runId, canvasW, canvasH) {
        if (canvasW <= 100f || canvasH <= 100f) return@LaunchedEffect
        if (platforms.isEmpty()) resetWorld(canvasW, canvasH)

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

                val gravity = 2250f
                playerVy += gravity * dt
                playerY += playerVy * dt
                if (playerSquash > 0f) playerSquash = (playerSquash - dt * 4f).coerceAtLeast(0f)

                // Horizontal screen wrap
                if (playerX < -24f) playerX = canvasW + 24f
                if (playerX > canvasW + 24f) playerX = -24f

                // Move moving platforms & recover squash
                for (i in platforms.indices) {
                    val p = platforms[i]
                    if (p.type == PlatformType.MOVING) {
                        var nx = p.x + p.dir * 135f * dt
                        var ndir = p.dir
                        if (nx < p.width * 0.5f + 16f) {
                            nx = p.width * 0.5f + 16f
                            ndir = 1f
                        } else if (nx > canvasW - p.width * 0.5f - 16f) {
                            nx = canvasW - p.width * 0.5f - 16f
                            ndir = -1f
                        }
                        p.x = nx
                        p.dir = ndir
                    }
                    if (p.squash > 0f) p.squash = (p.squash - dt * 5f).coerceAtLeast(0f)
                }

                // Landing check only while falling
                if (playerVy > 0f) {
                    val footY = playerY + 34f
                    val prevFootY = footY - playerVy * dt
                    val hit =
                        platforms.firstOrNull { p ->
                            abs(playerX - p.x) <= p.width * 0.52f + 18f &&
                                footY >= p.y - 12f &&
                                prevFootY <= p.y + 18f
                        }
                    if (hit != null) {
                        val jumpBoost = if (hit.type == PlatformType.SPRING) -1580f else -1080f
                        playerVy = jumpBoost * (0.94f + elasticity * 0.06f)
                        playerY = hit.y - 34f
                        hit.squash = 1f
                        playerSquash = 1f
                        if (hit.type == PlatformType.SPRING) {
                            onPlayBonusSfx()
                        } else {
                            onPlayJumpSfx()
                        }
                    }
                }

                // Star collection
                stars.forEach { star ->
                    if (!star.collected && abs(playerX - star.x) < 48f && abs(playerY - star.y) < 48f) {
                        star.collected = true
                        bonusPoints += 25
                        onPlayBonusSfx()
                    }
                }

                // Scroll camera upward if player rises above upper 40%
                val cameraLine = canvasH * 0.42f
                if (playerY < cameraLine) {
                    val shift = cameraLine - playerY
                    playerY = cameraLine
                    val heightScore = (shift * 0.25f).toInt().coerceAtLeast(1)
                    score += heightScore
                    platforms.forEach { it.y += shift }
                    stars.forEach { it.y += shift }
                }

                // Recycle off-screen platforms & spawn higher ones
                platforms.removeAll { it.y > canvasH + 60f }
                stars.removeAll { it.y > canvasH + 60f || it.collected }
                var topY = platforms.minOfOrNull { it.y } ?: (canvasH * 0.5f)
                while (topY > -120f) {
                    val gap = Random.nextFloat() * 68f + 92f
                    val ny = topY - gap
                    val type =
                        when {
                            Random.nextFloat() < 0.16f -> PlatformType.SPRING
                            Random.nextFloat() < 0.34f -> PlatformType.MOVING
                            else -> PlatformType.NORMAL
                        }
                    val pw = if (type == PlatformType.SPRING) 132f else 150f
                    val px = Random.nextFloat() * (canvasW - pw - 32f).coerceAtLeast(60f) + pw * 0.5f + 16f
                    platforms += JumpPlatform(nextPlatformId++, px, ny, pw, type, dir = if (Random.nextBoolean()) 1f else -1f)
                    if (Random.nextFloat() < 0.30f) {
                        stars += JumpStar(nextPlatformId++, px, ny - 44f)
                    }
                    topY = ny
                }

                if (playerY > canvasH + 70f && !submitted) {
                    submitted = true
                    gameOver = true
                    onSubmitResult(score + bonusPoints, runId)
                }
            }
        }
    }

    val displayScore = score + bonusPoints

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("jump_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("无限向上跳跃", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("左右拖动或点按屏幕两侧移动 · 最高 ${maxOf(highScore, displayScore)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { resetWorld(canvasW, canvasH) }) {
                Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            containerColor = Color(0xFFE7F9F4),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged {
                                canvasW = it.width.toFloat().coerceAtLeast(300f)
                                canvasH = it.height.toFloat().coerceAtLeast(400f)
                            }
                            .pointerInput(gameOver) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    if (!gameOver) {
                                        change.consume()
                                        playerX = (playerX + dragAmount * 1.15f).coerceIn(0f, canvasW)
                                    }
                                }
                            }
                            .pointerInput(gameOver) {
                                detectTapGestures { offset ->
                                    if (!gameOver) {
                                        val step = if (offset.x < canvasW * 0.5f) -85f else 85f
                                        playerX = (playerX + step).coerceIn(0f, canvasW)
                                    }
                                }
                            },
                ) {
                    // Platforms
                    platforms.forEach { p ->
                        val dip = if (jellyEnabled) p.squash * 12f else 0f
                        val platColor =
                            when (p.type) {
                                PlatformType.NORMAL -> JellyPalette.MintJelly
                                PlatformType.SPRING -> JellyPalette.BerryPink
                                PlatformType.MOVING -> JellyPalette.SkyJelly
                            }
                        drawRoundRect(
                            color = platColor,
                            topLeft = Offset(p.x - p.width / 2f, p.y - 10f + dip),
                            size = Size(p.width, 20f - dip * 0.3f),
                            cornerRadius = CornerRadius(12f, 12f),
                        )
                        if (p.type == PlatformType.SPRING) {
                            drawRoundRect(
                                color = JellyPalette.LemonJelly,
                                topLeft = Offset(p.x - p.width * 0.28f, p.y - 16f + dip),
                                size = Size(p.width * 0.56f, 8f),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                        }
                    }

                    // Collectible stars
                    stars.filter { !it.collected }.forEach { s ->
                        drawJellySphere(
                            center = Offset(s.x, s.y),
                            radius = 16f,
                            color = JellyPalette.LemonJelly,
                        )
                    }

                    // OC Hero
                    val sx = if (jellyEnabled) (1f + playerSquash * 0.22f) else 1f
                    val sy = if (jellyEnabled) (1f - playerSquash * 0.20f) else 1f
                    drawJellyOcPlaceholder(
                        center = Offset(playerX, playerY),
                        radius = 30f * ((sx + sy) * 0.5f),
                        bodyColor = JellyPalette.DeepNavy,
                        hairColor = Color(0xFF1F222C),
                        accentColor = JellyPalette.LemonJelly,
                        expressionId = if (playerVy < -800f) "surprised" else "happy",
                    )
                }

                Text(
                    text = "得分 $displayScore",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = JellyPalette.InkDeep,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )

                if (gameOver) {
                    JellyCard(
                        modifier = Modifier.align(Alignment.Center).padding(20.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("坠落啦！本局得分 $displayScore", fontWeight = FontWeight.Black, fontSize = 17.sp)
                            JellyButton("再来一局", onClick = { resetWorld(canvasW, canvasH) })
                        }
                    }
                }
            }
        }
    }
}
