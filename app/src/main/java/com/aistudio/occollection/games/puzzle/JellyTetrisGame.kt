package com.aistudio.occollection.games.puzzle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import kotlinx.coroutines.delay
import kotlin.random.Random

private data class TetrominoShape(
    val cells: List<Pair<Int, Int>>,
    val colorIndex: Int,
)

private val TETROMINOES =
    listOf(
        TetrominoShape(listOf(-1 to 0, 0 to 0, 1 to 0, 2 to 0), 1), // I
        TetrominoShape(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), 2), // O
        TetrominoShape(listOf(-1 to 0, 0 to 0, 1 to 0, 0 to 1), 3), // T
        TetrominoShape(listOf(0 to 0, 1 to 0, -1 to 1, 0 to 1), 4), // S
        TetrominoShape(listOf(-1 to 0, 0 to 0, 0 to 1, 1 to 1), 5), // Z
        TetrominoShape(listOf(-1 to 0, 0 to 0, 1 to 0, -1 to 1), 6), // J
        TetrominoShape(listOf(-1 to 0, 0 to 0, 1 to 0, 1 to 1), 7), // L
    )

@Composable
fun JellyTetrisGameScreen(
    highScore: Int,
    jellyEnabled: Boolean,
    onPlayMoveSfx: () -> Unit,
    onPlayClearSfx: () -> Unit,
    onPlayOverSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val cols = 10
    val rows = 18
    val blockColors =
        remember {
            listOf(
                Color.Transparent,
                JellyPalette.SkyJelly,
                JellyPalette.LemonJelly,
                JellyPalette.Periwinkle,
                JellyPalette.MintJelly,
                JellyPalette.CoralButton,
                JellyPalette.BerryPink,
                Color(0xFFFFB74D),
            )
        }

    var board by remember { mutableStateOf(List(rows) { IntArray(cols) }) }
    var currentPiece by remember { mutableStateOf(TETROMINOES.random()) }
    var pieceX by remember { mutableIntStateOf(4) }
    var pieceY by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var linesCleared by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var bouncePulse by remember { mutableFloatStateOf(1f) }
    var runId by remember { mutableStateOf("tetris_${System.currentTimeMillis()}") }

    fun canPlace(
        cells: List<Pair<Int, Int>>,
        nx: Int,
        ny: Int,
        grid: List<IntArray>,
    ): Boolean =
        cells.all { (dx, dy) ->
            val x = nx + dx
            val y = ny + dy
            x in 0 until cols && y in 0 until rows && grid[y][x] == 0
        }

    fun spawnNext(grid: List<IntArray>) {
        val next = TETROMINOES[Random.nextInt(TETROMINOES.size)]
        val sx = 4
        val sy = 0
        if (!canPlace(next.cells, sx, sy, grid)) {
            gameOver = true
            onPlayOverSfx()
            onSubmitResult(score, runId)
        } else {
            currentPiece = next
            pieceX = sx
            pieceY = sy
        }
    }

    fun lockAndClear() {
        val copy = board.map { it.clone() }
        currentPiece.cells.forEach { (dx, dy) ->
            val x = pieceX + dx
            val y = pieceY + dy
            if (x in 0 until cols && y in 0 until rows) {
                copy[y][x] = currentPiece.colorIndex
            }
        }
        val remaining = copy.filter { row -> row.any { it == 0 } }.toMutableList()
        val cleared = rows - remaining.size
        while (remaining.size < rows) {
            remaining.add(0, IntArray(cols))
        }
        board = remaining
        if (cleared > 0) {
            linesCleared += cleared
            score += cleared * cleared * 100
            bouncePulse = if (jellyEnabled) 1.14f else 1f
            onPlayClearSfx()
        } else {
            score += 10
            bouncePulse = if (jellyEnabled) 1.05f else 1f
            onPlayMoveSfx()
        }
        spawnNext(remaining)
    }

    fun moveHorizontal(dx: Int) {
        if (gameOver) return
        if (canPlace(currentPiece.cells, pieceX + dx, pieceY, board)) {
            pieceX += dx
            onPlayMoveSfx()
        }
    }

    fun rotatePiece() {
        if (gameOver || currentPiece.colorIndex == 2) return
        val rotated = currentPiece.cells.map { (dx, dy) -> -dy to dx }
        val kicks = listOf(0, -1, 1, -2, 2)
        for (kick in kicks) {
            if (canPlace(rotated, pieceX + kick, pieceY, board)) {
                currentPiece = currentPiece.copy(cells = rotated)
                pieceX += kick
                onPlayMoveSfx()
                return
            }
        }
    }

    fun hardDrop() {
        if (gameOver) return
        var ny = pieceY
        while (canPlace(currentPiece.cells, pieceX, ny + 1, board)) {
            ny++
        }
        pieceY = ny
        lockAndClear()
    }

    fun restart() {
        board = List(rows) { IntArray(cols) }
        score = 0
        linesCleared = 0
        gameOver = false
        bouncePulse = 1f
        runId = "tetris_${System.currentTimeMillis()}"
        spawnNext(board)
        onPlayMoveSfx()
    }

    LaunchedEffect(runId, gameOver, linesCleared) {
        if (gameOver) return@LaunchedEffect
        val tickMs = (540L - (linesCleared * 16L)).coerceAtLeast(180L)
        while (!gameOver) {
            delay(tickMs)
            if (bouncePulse > 1f) {
                bouncePulse = (bouncePulse - 0.04f).coerceAtLeast(1f)
            }
            if (canPlace(currentPiece.cells, pieceX, pieceY + 1, board)) {
                pieceY++
            } else {
                lockAndClear()
            }
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(JellyPalette.CreamCanvas)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("tetris_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Q弹俄罗斯方块", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text(
                    "消行 $linesCleared · 最高 ${maxOf(highScore, score)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = JellyPalette.InkSoft,
                )
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("tetris_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.SkyJelly.copy(alpha = 0.16f),
            accentColor = JellyPalette.SkyJelly,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("当前得分", fontWeight = FontWeight.Bold, color = JellyPalette.InkDeep)
                Text(
                    text = "$score",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1E4C8A),
                )
            }
        }

        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .widthIn(max = 360.dp)
                    .aspectRatio(cols.toFloat() / rows.toFloat()),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / cols
                val cellH = size.height / rows
                drawRoundRect(
                    color = Color(0xFF202A44),
                    size = size,
                    cornerRadius = CornerRadius(18f, 18f),
                )
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.05f),
                            topLeft = Offset(c * cellW + 2f, r * cellH + 2f),
                            size = Size(cellW - 4f, cellH - 4f),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        val colorIdx = board[r][c]
                        if (colorIdx > 0) {
                            val pad = 2f
                            drawRoundRect(
                                color = blockColors[colorIdx],
                                topLeft = Offset(c * cellW + pad, r * cellH + pad),
                                size = Size((cellW - pad * 2f) * bouncePulse.coerceAtMost(1.06f), cellH - pad * 2f),
                                cornerRadius = CornerRadius(8f, 8f),
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.35f),
                                radius = cellW * 0.14f,
                                center = Offset(c * cellW + cellW * 0.3f, r * cellH + cellH * 0.3f),
                            )
                        }
                    }
                }
                if (!gameOver) {
                    val activeColor = blockColors[currentPiece.colorIndex]
                    currentPiece.cells.forEach { (dx, dy) ->
                        val c = pieceX + dx
                        val r = pieceY + dy
                        if (c in 0 until cols && r in 0 until rows) {
                            drawRoundRect(
                                color = activeColor,
                                topLeft = Offset(c * cellW + 2f, r * cellH + 2f),
                                size = Size(cellW - 4f, cellH - 4f),
                                cornerRadius = CornerRadius(8f, 8f),
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.45f),
                                radius = cellW * 0.15f,
                                center = Offset(c * cellW + cellW * 0.32f, r * cellH + cellH * 0.32f),
                            )
                        }
                    }
                }
            }

            if (gameOver) {
                JellyCard(
                    modifier = Modifier.padding(16.dp),
                    containerColor = JellyPalette.CardWhite.copy(alpha = 0.96f),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("堆满啦！", fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("得分 $score · 消除 $linesCleared 行", color = JellyPalette.InkSoft)
                        JellyButton(
                            text = "再来一局",
                            onClick = ::restart,
                            backgroundColor = JellyPalette.CoralButton,
                            modifier = Modifier.testTag("tetris_retry"),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            JellyButton(
                text = "左移",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                onClick = { moveHorizontal(-1) },
                backgroundColor = JellyPalette.Periwinkle,
                modifier = Modifier.weight(1f).testTag("tetris_left"),
            )
            JellyButton(
                text = "旋转",
                icon = Icons.Filled.RotateRight,
                onClick = ::rotatePiece,
                backgroundColor = JellyPalette.BerryPink,
                modifier = Modifier.weight(1f).testTag("tetris_rotate"),
            )
            JellyButton(
                text = "速降",
                icon = Icons.Filled.ArrowDownward,
                onClick = ::hardDrop,
                backgroundColor = JellyPalette.MintJelly,
                contentColor = JellyPalette.InkDeep,
                modifier = Modifier.weight(1f).testTag("tetris_drop"),
            )
            JellyButton(
                text = "右移",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                onClick = { moveHorizontal(1) },
                backgroundColor = JellyPalette.Periwinkle,
                modifier = Modifier.weight(1f).testTag("tetris_right"),
            )
        }
    }
}
