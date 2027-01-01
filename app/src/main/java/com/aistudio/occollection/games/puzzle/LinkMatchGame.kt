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

@Composable
fun LinkMatchGameScreen(
    highScore: Int,
    onPlaySelectSfx: () -> Unit,
    onPlayMatchSfx: () -> Unit,
    onPlayFailSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    // 6x6 inner board padded by 1 empty ring => 8x8 pathfinding grid
    val innerSize = 6
    val fullSize = 8
    val icons = remember { listOf("🐱", "🦇", "🍬", "🎮", "⭐", "🍓", "🎧", "🌙", "☕") }

    fun createBoard(): List<Int> {
        val pairs = (0 until 18).flatMap { listOf(it % icons.size, it % icons.size) }.shuffled()
        val full = MutableList(fullSize * fullSize) { -1 }
        var p = 0
        for (r in 1..innerSize) {
            for (c in 1..innerSize) {
                full[r * fullSize + c] = pairs[p++]
            }
        }
        return full
    }

    fun isClearLine(board: List<Int>, r1: Int, c1: Int, r2: Int, c2: Int): Boolean {
        if (r1 != r2 && c1 != c2) return false
        if (r1 == r2) {
            val minC = minOf(c1, c2) + 1
            val maxC = maxOf(c1, c2) - 1
            for (c in minC..maxC) if (board[r1 * fullSize + c] >= 0) return false
            return true
        }
        val minR = minOf(r1, r2) + 1
        val maxR = maxOf(r1, r2) - 1
        for (r in minR..maxR) if (board[r * fullSize + c1] >= 0) return false
        return true
    }

    fun canConnect(board: List<Int>, aIdx: Int, bIdx: Int): Boolean {
        if (aIdx == bIdx || board[aIdx] < 0 || board[aIdx] != board[bIdx]) return false
        val r1 = aIdx / fullSize
        val c1 = aIdx % fullSize
        val r2 = bIdx / fullSize
        val c2 = bIdx % fullSize

        // 0 turns
        if (isClearLine(board, r1, c1, r2, c2)) return true

        // 1 turn via (r1, c2) or (r2, c1)
        if (board[r1 * fullSize + c2] < 0 &&
            isClearLine(board, r1, c1, r1, c2) &&
            isClearLine(board, r1, c2, r2, c2)
        ) return true
        if (board[r2 * fullSize + c1] < 0 &&
            isClearLine(board, r1, c1, r2, c1) &&
            isClearLine(board, r2, c1, r2, c2)
        ) return true

        // 2 turns via any row r or column c
        for (r in 0 until fullSize) {
            val p1 = r * fullSize + c1
            val p2 = r * fullSize + c2
            if (board[p1] < 0 && board[p2] < 0 &&
                isClearLine(board, r1, c1, r, c1) &&
                isClearLine(board, r, c1, r, c2) &&
                isClearLine(board, r, c2, r2, c2)
            ) return true
        }
        for (c in 0 until fullSize) {
            val p1 = r1 * fullSize + c
            val p2 = r2 * fullSize + c
            if (board[p1] < 0 && board[p2] < 0 &&
                isClearLine(board, r1, c1, r1, c) &&
                isClearLine(board, r1, c, r2, c) &&
                isClearLine(board, r2, c, r2, c2)
            ) return true
        }
        return false
    }

    var board by remember { mutableStateOf(createBoard()) }
    var selected by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var remainingPairs by remember { mutableIntStateOf(18) }
    var hint by remember { mutableStateOf("连接两个 ≤2 折线内可达的相同图案") }
    var runId by remember { mutableStateOf("link_${System.currentTimeMillis()}") }

    fun shuffleRemaining() {
        val active = board.filter { it >= 0 }.shuffled()
        val next = board.toMutableList()
        var i = 0
        next.indices.forEach { idx ->
            if (next[idx] >= 0) next[idx] = active[i++]
        }
        board = next
        selected = -1
        onPlaySelectSfx()
    }

    fun restart() {
        board = createBoard()
        selected = -1
        score = 0
        remainingPairs = 18
        hint = "连接两个 ≤2 折线内可达的相同图案"
        runId = "link_${System.currentTimeMillis()}"
        onPlaySelectSfx()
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("link_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("OC 连连看", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("最高分 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("link_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.MintJelly.copy(alpha = 0.2f),
            accentColor = JellyPalette.MintJelly,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("得分：$score", fontWeight = FontWeight.Black)
                Text("剩余配对：$remainingPairs", fontWeight = FontWeight.Bold, color = Color(0xFF1E6E52))
            }
        }

        Text(hint, fontSize = 13.sp, color = JellyPalette.InkSoft)

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (r in 1..innerSize) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (c in 1..innerSize) {
                            val idx = r * fullSize + c
                            val item = board[idx]
                            val isSel = selected == idx
                            if (item < 0) {
                                Box(modifier = Modifier.weight(1f).fillMaxSize())
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSel) JellyPalette.LemonJelly else JellyPalette.CardWhite,
                                    border = BorderStroke(if (isSel) 2.5.dp else 1.5.dp, if (isSel) JellyPalette.InkDeep else JellyPalette.OutlineSoft),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                if (selected < 0) {
                                                    selected = idx
                                                    onPlaySelectSfx()
                                                } else if (selected == idx) {
                                                    selected = -1
                                                } else if (canConnect(board, selected, idx)) {
                                                    val next = board.toMutableList()
                                                    next[selected] = -1
                                                    next[idx] = -1
                                                    board = next
                                                    selected = -1
                                                    score += 20
                                                    remainingPairs--
                                                    hint = "漂亮连线！+20"
                                                    onPlayMatchSfx()
                                                    if (remainingPairs == 0) {
                                                        score += 120
                                                        onSubmitResult(score, runId)
                                                    }
                                                } else {
                                                    selected = idx
                                                    hint = "这条路径折线超过 2 次啦"
                                                    onPlayFailSfx()
                                                }
                                            }.testTag("link_cell_$idx"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(icons[item], fontSize = 22.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (remainingPairs == 0) {
                JellyCard(
                    modifier = Modifier.padding(16.dp),
                    containerColor = JellyPalette.CardWhite.copy(alpha = 0.96f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("全部连消通关！", fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("总分：$score", fontWeight = FontWeight.Bold, color = JellyPalette.InkSoft)
                        JellyButton(text = "再玩一局", onClick = ::restart, backgroundColor = JellyPalette.MintJelly, contentColor = JellyPalette.InkDeep)
                    }
                }
            }
        }

        JellyButton(
            text = "洗牌重排",
            onClick = ::shuffleRemaining,
            backgroundColor = JellyPalette.Periwinkle,
            modifier = Modifier.fillMaxWidth().testTag("link_shuffle"),
        )
    }
}
