package com.aistudio.occollection.games.game2048

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.JellyPhysics
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

private enum class SwipeDir { UP, DOWN, LEFT, RIGHT }

@Composable
fun Jelly2048GameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    initialResumeJson: String?,
    onSaveResumeJson: (String?) -> Unit,
    onPlayClickSfx: () -> Unit,
    onPlayMergeSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String, clearResume: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var board by remember { mutableStateOf(createInitialBoard()) }
    var prevBoard by remember { mutableStateOf<IntArray?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var prevScore by remember { mutableIntStateOf(0) }
    var moveCounter by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("2048_${System.currentTimeMillis()}") }

    val boardBounce = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!initialResumeJson.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(initialResumeJson)
                val arr = root.getJSONArray("board")
                if (arr.length() == 16) {
                    board = IntArray(16) { i -> arr.optInt(i, 0) }
                    score = root.optInt("score", 0)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!gameOver && board.any { it > 0 }) {
                val obj =
                    JSONObject().apply {
                        put("score", score)
                        put("board", JSONArray(board.toList()))
                    }
                onSaveResumeJson(obj.toString())
            } else {
                onSaveResumeJson(null)
            }
        }
    }

    fun applySwipe(dir: SwipeDir) {
        if (gameOver) return
        val (nextBoard, gained, moved, mergedAny) = step2048(board, dir)
        if (!moved) return
        prevBoard = board.copyOf()
        prevScore = score
        board = spawnTile(nextBoard)
        score += gained
        moveCounter++
        if (mergedAny) onPlayMergeSfx() else onPlayClickSfx()

        if (jellyEnabled) {
            scope.launch {
                val squish = if (dir == SwipeDir.LEFT || dir == SwipeDir.RIGHT) 1.06f else 0.94f
                boardBounce.snapTo(squish)
                boardBounce.animateTo(1f, JellyPhysics.bounceSpring(elasticity))
            }
        }

        if (!hasMoves2048(board)) {
            gameOver = true
            onSubmitResult(score, runId, true)
        }
    }

    fun restart() {
        board = createInitialBoard()
        prevBoard = null
        score = 0
        prevScore = 0
        gameOver = false
        runId = "2048_${System.currentTimeMillis()}"
        onSaveResumeJson(null)
        onPlayClickSfx()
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("game2048_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("Q弹 2048", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("最高纪录 ${maxOf(highScore, score)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    enabled = prevBoard != null && !gameOver,
                    onClick = {
                        prevBoard?.let {
                            board = it
                            score = prevScore
                            prevBoard = null
                            onPlayClickSfx()
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销一步")
                }
                IconButton(onClick = { restart() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            JellyCard(modifier = Modifier.weight(1f)) {
                Column {
                    Text("当前分数", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$score", fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
            }
            JellyCard(modifier = Modifier.weight(1f)) {
                Column {
                    Text("最大果冻块", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${board.maxOrNull() ?: 0}", fontSize = 22.sp, fontWeight = FontWeight.Black, color = JellyPalette.MintJelly)
                }
            }
        }

        var dragAccumX = 0f
        var dragAccumY = 0f
        var swipeTriggered = false

        JellyCard(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = boardBounce.value
                        scaleY = (2f - boardBounce.value).coerceIn(0.92f, 1.08f)
                    }.pointerInput(moveCounter, gameOver) {
                        detectDragGestures(
                            onDragStart = {
                                dragAccumX = 0f
                                dragAccumY = 0f
                                swipeTriggered = false
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (swipeTriggered) return@detectDragGestures
                                dragAccumX += dragAmount.x
                                dragAccumY += dragAmount.y
                                val threshold = 48f
                                if (abs(dragAccumX) > threshold || abs(dragAccumY) > threshold) {
                                    swipeTriggered = true
                                    val dir =
                                        if (abs(dragAccumX) > abs(dragAccumY)) {
                                            if (dragAccumX > 0) SwipeDir.RIGHT else SwipeDir.LEFT
                                        } else {
                                            if (dragAccumY > 0) SwipeDir.DOWN else SwipeDir.UP
                                        }
                                    applySwipe(dir)
                                }
                            },
                        )
                    },
            containerColor = Color(0xFFF3E7EE),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (r in 0 until 4) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (c in 0 until 4) {
                            val value = board[r * 4 + c]
                            JellyTileBox(
                                value = value,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                            )
                        }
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
                        Text("无法继续合并啦！", fontWeight = FontWeight.Bold)
                        Text("最终得分：$score", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    JellyButton("再来一局", onClick = { restart() })
                }
            }
        } else {
            Text(
                "在棋盘上任意方向滑动合并相同数字果冻块",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Quick directional helper buttons for one-handed precision
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JellyButton("←", onClick = { applySwipe(SwipeDir.LEFT) }, modifier = Modifier.weight(1f))
                JellyButton("↑", onClick = { applySwipe(SwipeDir.UP) }, modifier = Modifier.weight(1f))
                JellyButton("↓", onClick = { applySwipe(SwipeDir.DOWN) }, modifier = Modifier.weight(1f))
                JellyButton("→", onClick = { applySwipe(SwipeDir.RIGHT) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun JellyTileBox(
    value: Int,
    modifier: Modifier = Modifier,
) {
    val tileColor =
        when (value) {
            0 -> Color(0xFFE7D8E2)
            2 -> Color(0xFFFFF4F7)
            4 -> Color(0xFFFFE1EC)
            8 -> Color(0xFFFFB5CE)
            16 -> Color(0xFFFF8DB6)
            32 -> Color(0xFFFFB76B)
            64 -> Color(0xFFFF8E5E)
            128 -> Color(0xFF7BE3C5)
            256 -> Color(0xFF4CD4B0)
            512 -> Color(0xFF6AB8FF)
            1024 -> Color(0xFF9F7AEA)
            else -> Color(0xFFFF6B9D)
        }
    val textColor = if (value >= 16) Color.White else JellyPalette.InkDeep

    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(tileColor.copy(alpha = 0.94f), tileColor),
                    ),
                ).border(
                    width = if (value > 0) 1.5.dp else 1.dp,
                    color = Color.White.copy(alpha = if (value > 0) 0.7f else 0.35f),
                    shape = RoundedCornerShape(16.dp),
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (value > 0) {
            Text(
                text = value.toString(),
                color = textColor,
                fontSize = if (value >= 1024) 18.sp else if (value >= 128) 22.sp else 26.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

private fun createInitialBoard(): IntArray = spawnTile(spawnTile(IntArray(16)))

private fun spawnTile(board: IntArray): IntArray {
    val empty = board.indices.filter { board[it] == 0 }
    if (empty.isEmpty()) return board
    val copy = board.copyOf()
    copy[empty.random()] = if (Random.nextFloat() < 0.85f) 2 else 4
    return copy
}

private data class Step2048Result(
    val board: IntArray,
    val gainedScore: Int,
    val moved: Boolean,
    val mergedAny: Boolean,
)

private fun step2048(
    board: IntArray,
    dir: SwipeDir,
): Step2048Result {
    val next = board.copyOf()
    var gained = 0
    var moved = false
    var mergedAny = false

    fun readLine(idx: Int): IntArray =
        IntArray(4) { k ->
            when (dir) {
                SwipeDir.LEFT -> board[idx * 4 + k]
                SwipeDir.RIGHT -> board[idx * 4 + (3 - k)]
                SwipeDir.UP -> board[k * 4 + idx]
                SwipeDir.DOWN -> board[(3 - k) * 4 + idx]
            }
        }

    fun writeLine(
        idx: Int,
        line: IntArray,
    ) {
        for (k in 0 until 4) {
            val pos =
                when (dir) {
                    SwipeDir.LEFT -> idx * 4 + k
                    SwipeDir.RIGHT -> idx * 4 + (3 - k)
                    SwipeDir.UP -> k * 4 + idx
                    SwipeDir.DOWN -> (3 - k) * 4 + idx
                }
            if (next[pos] != line[k]) moved = true
            next[pos] = line[k]
        }
    }

    for (lineIdx in 0 until 4) {
        val compact = readLine(lineIdx).filter { it != 0 }
        val merged = mutableListOf<Int>()
        var i = 0
        while (i < compact.size) {
            if (i + 1 < compact.size && compact[i] == compact[i + 1]) {
                val v = compact[i] * 2
                merged.add(v)
                gained += v
                mergedAny = true
                i += 2
            } else {
                merged.add(compact[i])
                i += 1
            }
        }
        while (merged.size < 4) merged.add(0)
        writeLine(lineIdx, merged.toIntArray())
    }
    return Step2048Result(next, gained, moved, mergedAny)
}

private fun hasMoves2048(board: IntArray): Boolean {
    if (board.any { it == 0 }) return true
    for (r in 0 until 4) {
        for (c in 0 until 4) {
            val v = board[r * 4 + c]
            if (c + 1 < 4 && board[r * 4 + c + 1] == v) return true
            if (r + 1 < 4 && board[(r + 1) * 4 + c] == v) return true
        }
    }
    return false
}
