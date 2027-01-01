package com.aistudio.occollection.games.snake

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.JellyPhysics
import com.aistudio.occollection.core.jelly.drawJellySphere
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private enum class SnakeDir(
    val dx: Int,
    val dy: Int,
) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0),
}

private data class GridPt(
    val x: Int,
    val y: Int,
)

@Composable
fun JellySnakeGameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    onPlayEatSfx: () -> Unit,
    onPlayCrashSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val gridSize = 14
    var snake by remember { mutableStateOf(listOf(GridPt(7, 7), GridPt(6, 7), GridPt(5, 7))) }
    var dir by remember { mutableStateOf(SnakeDir.RIGHT) }
    var queuedDir by remember { mutableStateOf(SnakeDir.RIGHT) }
    var food by remember { mutableStateOf(GridPt(10, 7)) }
    var specialFood by remember { mutableStateOf<GridPt?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var tickCount by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("snake_${System.currentTimeMillis()}") }

    val headBulge = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    fun spawnFood(occupied: List<GridPt>): GridPt {
        val candidates =
            buildList {
                for (x in 0 until gridSize) {
                    for (y in 0 until gridSize) {
                        val pt = GridPt(x, y)
                        if (pt !in occupied) add(pt)
                    }
                }
            }
        return if (candidates.isEmpty()) GridPt(0, 0) else candidates.random()
    }

    fun changeDir(next: SnakeDir) {
        if (next.dx + dir.dx == 0 && next.dy + dir.dy == 0) return
        queuedDir = next
    }

    fun restart() {
        snake = listOf(GridPt(7, 7), GridPt(6, 7), GridPt(5, 7))
        dir = SnakeDir.RIGHT
        queuedDir = SnakeDir.RIGHT
        food = GridPt(10, 7)
        specialFood = null
        score = 0
        tickCount = 0
        gameOver = false
        runId = "snake_${System.currentTimeMillis()}"
    }

    LaunchedEffect(runId, gameOver) {
        while (!gameOver) {
            val stepMs = (195L - (snake.size * 3L)).coerceAtLeast(105L)
            delay(stepMs)
            dir = queuedDir
            tickCount++
            val head = snake.first()
            val nextHead = GridPt(head.x + dir.dx, head.y + dir.dy)
            if (nextHead.x !in 0 until gridSize || nextHead.y !in 0 until gridSize || nextHead in snake.dropLast(1)) {
                gameOver = true
                onPlayCrashSfx()
                onSubmitResult(score, runId)
                break
            }
            val ateNormal = nextHead == food
            val ateSpecial = nextHead == specialFood
            val nextSnake =
                if (ateNormal || ateSpecial) {
                    listOf(nextHead) + snake
                } else {
                    listOf(nextHead) + snake.dropLast(1)
                }
            snake = nextSnake
            if (ateNormal) {
                score += 10
                onPlayEatSfx()
                food = spawnFood(nextSnake)
                if (specialFood == null && Random.nextFloat() < 0.25f) {
                    specialFood = spawnFood(nextSnake + food)
                }
                if (jellyEnabled) {
                    scope.launch {
                        headBulge.snapTo(1.36f)
                        headBulge.animateTo(1f, JellyPhysics.bounceSpring(elasticity))
                    }
                }
            } else if (ateSpecial) {
                score += 25
                onPlayEatSfx()
                specialFood = null
                if (jellyEnabled) {
                    scope.launch {
                        headBulge.snapTo(1.42f)
                        headBulge.animateTo(1f, JellyPhysics.bounceSpring(elasticity))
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
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("snake_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("Q弹贪吃蛇", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("最高纪录 ${maxOf(highScore, score)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JellyCard(cornerRadius = 14.dp) {
                    Text("得分 $score", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { restart() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
                }
            }
        }

        var dragX = 0f
        var dragY = 0f
        var swiped = false

        JellyCard(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            containerColor = Color(0xFFFFF6EA),
        ) {
            Canvas(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .pointerInput(gameOver) {
                            detectDragGestures(
                                onDragStart = {
                                    dragX = 0f
                                    dragY = 0f
                                    swiped = false
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (swiped) return@detectDragGestures
                                    dragX += dragAmount.x
                                    dragY += dragAmount.y
                                    if (abs(dragX) > 36f || abs(dragY) > 36f) {
                                        swiped = true
                                        if (abs(dragX) > abs(dragY)) {
                                            changeDir(if (dragX > 0) SnakeDir.RIGHT else SnakeDir.LEFT)
                                        } else {
                                            changeDir(if (dragY > 0) SnakeDir.DOWN else SnakeDir.UP)
                                        }
                                    }
                                },
                            )
                        },
            ) {
                val cell = size.minDimension / gridSize

                // Soft grid dots
                for (gx in 0 until gridSize) {
                    for (gy in 0 until gridSize) {
                        drawCircle(
                            color = JellyPalette.OutlineSoft.copy(alpha = 0.45f),
                            radius = 2.5f,
                            center = Offset((gx + 0.5f) * cell, (gy + 0.5f) * cell),
                        )
                    }
                }

                // Normal jelly candy
                drawJellySphere(
                    center = Offset((food.x + 0.5f) * cell, (food.y + 0.5f) * cell),
                    radius = cell * 0.40f,
                    color = JellyPalette.BerryPink,
                )

                // Special golden treat
                specialFood?.let { sf ->
                    drawJellySphere(
                        center = Offset((sf.x + 0.5f) * cell, (sf.y + 0.5f) * cell),
                        radius = cell * 0.45f,
                        color = JellyPalette.LemonJelly,
                    )
                }

                // Draw jelly snake from tail to head with flexible sine wobble
                for (i in snake.indices.reversed()) {
                    val pt = snake[i]
                    val isHead = i == 0
                    val taper = (1f - (i.toFloat() / (snake.size + 4)) * 0.35f)
                    val wobble =
                        if (jellyEnabled && !isHead) {
                            sin((tickCount * 0.8f + i * 0.7f).toDouble()).toFloat() * cell * 0.12f
                        } else {
                            0f
                        }
                    val cx = (pt.x + 0.5f) * cell + if (dir == SnakeDir.UP || dir == SnakeDir.DOWN) wobble else 0f
                    val cy = (pt.y + 0.5f) * cell + if (dir == SnakeDir.LEFT || dir == SnakeDir.RIGHT) wobble else 0f
                    val scale = if (isHead) headBulge.value else 1f
                    drawJellySphere(
                        center = Offset(cx, cy),
                        radius = cell * 0.46f * taper,
                        color = if (isHead) JellyPalette.MintJelly else Color(0xFF7BE5C9),
                        scaleX = scale,
                        scaleY = scale,
                    )
                    if (isHead) {
                        drawCircle(JellyPalette.InkDeep, cell * 0.08f, Offset(cx - cell * 0.14f, cy - cell * 0.10f))
                        drawCircle(JellyPalette.InkDeep, cell * 0.08f, Offset(cx + cell * 0.14f, cy - cell * 0.10f))
                    }
                }
            }
        }

        if (gameOver) {
            JellyCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("撞到边界啦！", fontWeight = FontWeight.Black)
                        Text("本局得分：$score", color = MaterialTheme.colorScheme.primary)
                    }
                    JellyButton("再来一局", onClick = { restart() })
                }
            }
        } else {
            // Tactile jelly D-pad
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JellyButton("↑", onClick = { changeDir(SnakeDir.UP) }, modifier = Modifier.fillMaxWidth(0.35f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    JellyButton("←", onClick = { changeDir(SnakeDir.LEFT) }, modifier = Modifier.weight(1f))
                    JellyButton("↓", onClick = { changeDir(SnakeDir.DOWN) }, modifier = Modifier.weight(1f))
                    JellyButton("→", onClick = { changeDir(SnakeDir.RIGHT) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
