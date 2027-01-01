package com.aistudio.occollection.games.action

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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class TowerBlock(
    val leftFrac: Float, // 0..1 relative to canvas
    val widthFrac: Float,
    val color: Color,
    var squash: Float = 1f,
)

@Composable
fun StackTowerGameScreen(
    highScore: Int,
    jellyEnabled: Boolean,
    onPlayPlaceSfx: () -> Unit,
    onPlayPerfectSfx: () -> Unit,
    onPlayCrashSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val palette =
        remember {
            listOf(
                JellyPalette.BerryPink,
                JellyPalette.LemonJelly,
                JellyPalette.MintJelly,
                JellyPalette.SkyJelly,
                JellyPalette.Periwinkle,
                JellyPalette.CoralButton,
            )
        }

    var score by remember { mutableIntStateOf(0) }
    var perfectStreak by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("stack_${System.currentTimeMillis()}") }

    val blocks =
        remember {
            mutableStateListOf(
                TowerBlock(leftFrac = 0.25f, widthFrac = 0.50f, color = JellyPalette.Periwinkle, squash = 0f),
            )
        }
    var movingLeftFrac by remember { mutableFloatStateOf(0.05f) }
    var movingDir by remember { mutableFloatStateOf(1f) }
    var movingWidthFrac by remember { mutableFloatStateOf(0.50f) }
    var animTime by remember { mutableFloatStateOf(0f) }

    fun restart() {
        score = 0
        perfectStreak = 0
        gameOver = false
        blocks.clear()
        blocks += TowerBlock(leftFrac = 0.25f, widthFrac = 0.50f, color = palette[0], squash = 0f)
        movingLeftFrac = 0.05f
        movingDir = 1f
        movingWidthFrac = 0.50f
        runId = "stack_${System.currentTimeMillis()}"
    }

    fun dropCurrentBlock() {
        if (gameOver) return
        val top = blocks.last()
        val movingRight = movingLeftFrac + movingWidthFrac
        val topRight = top.leftFrac + top.widthFrac
        val overlapLeft = max(movingLeftFrac, top.leftFrac)
        val overlapRight = min(movingRight, topRight)
        val overlapWidth = overlapRight - overlapLeft

        if (overlapWidth <= 0.015f) {
            gameOver = true
            onPlayCrashSfx()
            onSubmitResult(score, runId)
            return
        }

        val delta = abs(movingLeftFrac - top.leftFrac)
        val nextBlock =
            if (delta < 0.032f) {
                perfectStreak++
                val bonusGrow = if (perfectStreak >= 3) 0.02f else 0f
                val w = (top.widthFrac + bonusGrow).coerceAtMost(0.55f)
                score += 2 + perfectStreak
                onPlayPerfectSfx()
                TowerBlock(top.leftFrac, w, palette[blocks.size % palette.size], squash = 1f)
            } else {
                perfectStreak = 0
                score += 1
                onPlayPlaceSfx()
                TowerBlock(overlapLeft, overlapWidth, palette[blocks.size % palette.size], squash = 1f)
            }
        blocks += nextBlock
        movingWidthFrac = nextBlock.widthFrac
        movingLeftFrac = if (movingDir > 0f) 0.02f else (0.98f - movingWidthFrac).coerceAtLeast(0.02f)
    }

    LaunchedEffect(runId, gameOver) {
        var lastNs = 0L
        while (!gameOver) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.036f)
                lastNs = ns
                animTime += dt

                val speed = (0.55f + blocks.size * 0.025f).coerceAtMost(1.25f)
                movingLeftFrac += movingDir * speed * dt
                if (movingLeftFrac <= 0.02f) {
                    movingLeftFrac = 0.02f
                    movingDir = 1f
                } else if (movingLeftFrac + movingWidthFrac >= 0.98f) {
                    movingLeftFrac = (0.98f - movingWidthFrac).coerceAtLeast(0.02f)
                    movingDir = -1f
                }
                for (i in blocks.indices) {
                    if (blocks[i].squash > 0f) {
                        blocks[i].squash = (blocks[i].squash - dt * 5f).coerceAtLeast(0f)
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("stack_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("方块叠叠乐", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("点击屏幕精准叠高 · 最高 ${maxOf(highScore, score)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { restart() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            containerColor = Color(0xFFFFFAEA),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .pointerInput(gameOver) {
                                detectTapGestures { dropCurrentBlock() }
                            }
                            .testTag("stack_canvas_tap"),
                ) {
                    val blockH = 38f
                    val maxVisible = (size.height * 0.72f / blockH).toInt().coerceAtLeast(6)
                    val cameraOffset = (blocks.size - maxVisible).coerceAtLeast(0) * blockH
                    val baseBottom = size.height * 0.90f
                    val sway = if (jellyEnabled) sin((animTime * 2.4f).toDouble()).toFloat() * (blocks.size * 0.35f).coerceAtMost(9f) else 0f

                    blocks.forEachIndexed { idx, b ->
                        val topY = baseBottom - (idx + 1) * blockH + cameraOffset
                        if (topY < size.height && topY + blockH > 0f) {
                            val ratio = idx.toFloat() / blocks.size.coerceAtLeast(1)
                            val wobbleX = sway * ratio
                            val squashExpand = if (jellyEnabled) b.squash * 10f else 0f
                            val squashFlat = if (jellyEnabled) b.squash * 6f else 0f
                            drawRoundRect(
                                color = b.color,
                                topLeft = Offset(b.leftFrac * size.width - squashExpand * 0.5f + wobbleX, topY + squashFlat),
                                size = Size(b.widthFrac * size.width + squashExpand, blockH - squashFlat - 2f),
                                cornerRadius = CornerRadius(10f, 10f),
                            )
                        }
                    }

                    if (!gameOver) {
                        val activeTopY = baseBottom - (blocks.size + 1) * blockH + cameraOffset
                        drawRoundRect(
                            color = palette[blocks.size % palette.size],
                            topLeft = Offset(movingLeftFrac * size.width, activeTopY),
                            size = Size(movingWidthFrac * size.width, blockH - 2f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                    }
                }

                Column(modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalAlignment = Alignment.End) {
                    Text("高度 ${blocks.size - 1} · 得分 $score", fontWeight = FontWeight.Black, fontSize = 17.sp, color = JellyPalette.InkDeep)
                    if (perfectStreak > 0) {
                        Text("完美连击 x$perfectStreak", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = JellyPalette.BerryPink)
                    }
                }

                if (gameOver) {
                    JellyCard(modifier = Modifier.align(Alignment.Center).padding(20.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("高塔倒塌啦！得分 $score", fontWeight = FontWeight.Black, fontSize = 17.sp)
                            JellyButton("再来一局", onClick = { restart() })
                        }
                    }
                }
            }
        }
    }
}
