package com.aistudio.occollection.games.puzzle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette

private data class MineCell(
    val isMine: Boolean = false,
    val adjacent: Int = 0,
    val revealed: Boolean = false,
    val flagged: Boolean = false,
)

@Composable
fun MinesweeperGameScreen(
    highScore: Int,
    onPlayTapSfx: () -> Unit,
    onPlayWinSfx: () -> Unit,
    onPlayBoomSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val gridSize = 8
    val mineCount = 10

    fun createBoard(): List<MineCell> {
        val minePositions = (0 until gridSize * gridSize).shuffled().take(mineCount).toSet()
        return List(gridSize * gridSize) { idx ->
            if (idx in minePositions) {
                MineCell(isMine = true)
            } else {
                val r = idx / gridSize
                val c = idx % gridSize
                var adj = 0
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until gridSize && nc in 0 until gridSize) {
                            if ((nr * gridSize + nc) in minePositions) adj++
                        }
                    }
                }
                MineCell(isMine = false, adjacent = adj)
            }
        }
    }

    var board by remember { mutableStateOf(createBoard()) }
    var flagMode by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var won by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("mine_${System.currentTimeMillis()}") }

    fun revealFlood(startIdx: Int) {
        val work = board.toMutableList()
        val queue = ArrayDeque<Int>()
        queue.add(startIdx)
        val visited = mutableSetOf<Int>()
        var newlyRevealed = 0
        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            if (!visited.add(idx)) continue
            val cell = work[idx]
            if (cell.revealed || cell.flagged || cell.isMine) continue
            work[idx] = cell.copy(revealed = true)
            newlyRevealed++
            if (cell.adjacent == 0) {
                val r = idx / gridSize
                val c = idx % gridSize
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until gridSize && nc in 0 until gridSize) {
                            queue.add(nr * gridSize + nc)
                        }
                    }
                }
            }
        }
        board = work
        score += newlyRevealed * 10
        val allSafeCleared = work.all { it.isMine || it.revealed }
        if (allSafeCleared) {
            won = true
            score += 200
            onPlayWinSfx()
            onSubmitResult(score, runId)
        } else {
            onPlayTapSfx()
        }
    }

    fun restart() {
        board = createBoard()
        flagMode = false
        score = 0
        gameOver = false
        won = false
        runId = "mine_${System.currentTimeMillis()}"
        onPlayTapSfx()
    }

    val flagsPlaced = board.count { it.flagged }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(JellyPalette.CreamCanvas)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("mine_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Q弹扫雷", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("最高分 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("mine_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.CardWhite,
            accentColor = JellyPalette.OutlineSoft,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("得分：$score", fontWeight = FontWeight.Black)
                Text("剩余红旗：${mineCount - flagsPlaced} 🚩", fontWeight = FontWeight.Bold, color = JellyPalette.CoralButton)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (r in 0 until gridSize) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (c in 0 until gridSize) {
                            val idx = r * gridSize + c
                            val cell = board[idx]
                            val bg =
                                when {
                                    cell.revealed && cell.isMine -> JellyPalette.CoralButton
                                    cell.revealed -> Color(0xFFF3EFE8)
                                    cell.flagged -> JellyPalette.LemonJelly
                                    else -> JellyPalette.SkyJelly.copy(alpha = 0.55f)
                                }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = bg,
                                border = BorderStroke(1.dp, JellyPalette.OutlineSoft),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = !gameOver && !won) {
                                            if (flagMode) {
                                                if (!cell.revealed) {
                                                    val work = board.toMutableList()
                                                    work[idx] = cell.copy(flagged = !cell.flagged)
                                                    board = work
                                                    onPlayTapSfx()
                                                }
                                            } else if (!cell.flagged && !cell.revealed) {
                                                if (cell.isMine) {
                                                    board = board.map { if (it.isMine) it.copy(revealed = true) else it }
                                                    gameOver = true
                                                    onPlayBoomSfx()
                                                    onSubmitResult(score, runId)
                                                } else {
                                                    revealFlood(idx)
                                                }
                                            }
                                        }.testTag("mine_cell_$idx"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    val label =
                                        when {
                                            cell.revealed && cell.isMine -> "💣"
                                            cell.revealed && cell.adjacent > 0 -> "${cell.adjacent}"
                                            cell.flagged -> "🚩"
                                            else -> ""
                                        }
                                    Text(label, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }

            if (gameOver || won) {
                JellyCard(
                    modifier = Modifier.padding(16.dp),
                    containerColor = JellyPalette.CardWhite.copy(alpha = 0.96f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (won) "扫雷成功！" else "踩到软胶炸弹啦！", fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("最终得分：$score", color = JellyPalette.InkSoft)
                        JellyButton(text = "再来一局", onClick = ::restart, backgroundColor = JellyPalette.CoralButton)
                    }
                }
            }
        }

        JellyButton(
            text = if (flagMode) "当前模式：🚩 插旗排雷（点此切回翻开）" else "当前模式：🔍 翻开格子（点此切换插旗）",
            icon = Icons.Filled.Flag,
            onClick = { flagMode = !flagMode },
            backgroundColor = if (flagMode) JellyPalette.LemonJelly else JellyPalette.Periwinkle,
            contentColor = if (flagMode) JellyPalette.InkDeep else Color.White,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("mine_toggle_flag"),
        )
    }
}
