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
import kotlin.math.abs
import kotlin.random.Random

@Composable
fun KlotskiGameScreen(
    highScore: Int,
    onPlaySlideSfx: () -> Unit,
    onPlayWinSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val gridSize = 4
    val goal = remember { (1..15).toList() + 0 }

    // Generate solvable state via valid random sliding moves from goal
    fun createSolvableBoard(): List<Int> {
        val work = goal.toMutableList()
        var emptyIdx = 15
        var prevEmpty = -1
        repeat(90) {
            val er = emptyIdx / gridSize
            val ec = emptyIdx % gridSize
            val neighbors =
                listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
                    .map { (dr, dc) -> (er + dr) to (ec + dc) }
                    .filter { (r, c) -> r in 0 until gridSize && c in 0 until gridSize }
                    .map { (r, c) -> r * gridSize + c }
                    .filter { it != prevEmpty }
            val pick = neighbors[Random.nextInt(neighbors.size)]
            work[emptyIdx] = work[pick]
            work[pick] = 0
            prevEmpty = emptyIdx
            emptyIdx = pick
        }
        return work
    }

    var board by remember { mutableStateOf(createSolvableBoard()) }
    var moves by remember { mutableIntStateOf(0) }
    var won by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var runId by remember { mutableStateOf("klotski_${System.currentTimeMillis()}") }

    fun slideTile(idx: Int) {
        if (won) return
        val emptyIdx = board.indexOf(0)
        val r1 = idx / gridSize
        val c1 = idx % gridSize
        val r2 = emptyIdx / gridSize
        val c2 = emptyIdx % gridSize
        if (abs(r1 - r2) + abs(c1 - c2) == 1) {
            val next = board.toMutableList()
            next[emptyIdx] = next[idx]
            next[idx] = 0
            board = next
            moves++
            onPlaySlideSfx()
            if (next == goal) {
                won = true
                score = (1000 - moves * 5).coerceAtLeast(150)
                onPlayWinSfx()
                onSubmitResult(score, runId)
            }
        }
    }

    fun restart() {
        board = createSolvableBoard()
        moves = 0
        won = false
        score = 0
        runId = "klotski_${System.currentTimeMillis()}"
        onPlaySlideSfx()
    }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("klotski_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("数字华容道", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("最高分 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("klotski_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.LemonJelly.copy(alpha = 0.25f),
            accentColor = JellyPalette.LemonJelly,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("移动步数：$moves", fontWeight = FontWeight.Black)
                Text("目标：1 ~ 15 顺序归位", fontWeight = FontWeight.Bold, color = JellyPalette.InkSoft)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (r in 0 until gridSize) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (c in 0 until gridSize) {
                            val idx = r * gridSize + c
                            val num = board[idx]
                            val isCorrect = num != 0 && num == idx + 1
                            if (num == 0) {
                                Box(modifier = Modifier.weight(1f).fillMaxSize())
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isCorrect) JellyPalette.MintJelly else JellyPalette.CardWhite,
                                    border = BorderStroke(2.dp, if (isCorrect) Color(0xFF42A885) else JellyPalette.OutlineSoft),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { slideTile(idx) }
                                            .testTag("klotski_tile_$num"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("$num", fontSize = 24.sp, fontWeight = FontWeight.Black, color = JellyPalette.InkDeep)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (won) {
                JellyCard(
                    modifier = Modifier.padding(16.dp),
                    containerColor = JellyPalette.CardWhite.copy(alpha = 0.96f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("还原成功！", fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("步数：$moves · 得分：$score", color = JellyPalette.InkSoft)
                        JellyButton(text = "再来一局", onClick = ::restart, backgroundColor = JellyPalette.MintJelly, contentColor = JellyPalette.InkDeep)
                    }
                }
            }
        }
    }
}
