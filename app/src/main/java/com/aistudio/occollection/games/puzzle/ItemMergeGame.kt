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
import androidx.compose.material.icons.filled.AddCircle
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
import kotlin.random.Random

@Composable
fun ItemMergeGameScreen(
    highScore: Int,
    onPlaySpawnSfx: () -> Unit,
    onPlayMergeSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val tiers =
        remember {
            listOf(
                1 to "🍬" to "水果糖",
                2 to "🧁" to "纸杯糕",
                3 to "🍮" to "布丁",
                4 to "🍩" to "甜甜圈",
                5 to "🍰" to "草莓蛋糕",
                6 to "🎮" to "OC 掌机",
                7 to "🧸" to "黑猫玩偶",
                8 to "👑" to "星光皇冠",
            )
        }
    val gridSize = 4

    fun initialBoard(): List<Int> =
        MutableList(gridSize * gridSize) { 0 }.also { list ->
            list[0] = 1
            list[5] = 1
            list[10] = 2
        }

    var board by remember { mutableStateOf(initialBoard()) }
    var selected by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var maxTier by remember { mutableIntStateOf(2) }
    var energy by remember { mutableIntStateOf(24) }
    var note by remember { mutableStateOf("点击相同物品拖动合成下一阶图鉴！") }
    var runId by remember { mutableStateOf("merge_${System.currentTimeMillis()}") }

    fun spawnItem() {
        val emptyIndices = board.mapIndexedNotNull { i, v -> if (v == 0) i else null }
        if (emptyIndices.isEmpty()) {
            note = "棋盘已满，先合成腾出空位吧~"
            onSubmitResult(score, runId)
            return
        }
        val targetIdx = emptyIndices[Random.nextInt(emptyIndices.size)]
        val nextBoard = board.toMutableList()
        nextBoard[targetIdx] = if (Random.nextFloat() < 0.78f) 1 else 2
        board = nextBoard
        energy--
        onPlaySpawnSfx()
        if (energy <= 0) {
            onSubmitResult(score, runId)
        }
    }

    fun onCellTap(idx: Int) {
        val value = board[idx]
        if (selected < 0) {
            if (value > 0) {
                selected = idx
                onPlaySpawnSfx()
            }
            return
        }
        if (selected == idx) {
            selected = -1
            return
        }
        val srcVal = board[selected]
        if (srcVal > 0 && srcVal == value && srcVal < tiers.size) {
            val mergedTier = srcVal + 1
            val next = board.toMutableList()
            next[selected] = 0
            next[idx] = mergedTier
            board = next
            selected = -1
            val gain = mergedTier * 25
            score += gain
            if (mergedTier > maxTier) {
                maxTier = mergedTier
                note = "解锁新图鉴：${tiers[mergedTier - 1].second}！+$gain"
            } else {
                note = "合成成功！+$gain 分"
            }
            onPlayMergeSfx()
            if (mergedTier >= tiers.size) {
                energy += 10
                onSubmitResult(score, runId)
            }
        } else if (value == 0) {
            val next = board.toMutableList()
            next[idx] = srcVal
            next[selected] = 0
            board = next
            selected = -1
        } else {
            selected = idx
        }
    }

    fun restart() {
        board = initialBoard()
        selected = -1
        score = 0
        maxTier = 2
        energy = 24
        note = "点击相同物品拖动合成下一阶图鉴！"
        runId = "merge_${System.currentTimeMillis()}"
        onPlaySpawnSfx()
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("merge_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("物品合合乐", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("最高图鉴 Lv.$maxTier · 最高分 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("merge_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.LemonJelly.copy(alpha = 0.25f),
            accentColor = JellyPalette.LemonJelly,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("积分：$score", fontWeight = FontWeight.Black)
                Text("生成次数：$energy", fontWeight = FontWeight.Bold, color = JellyPalette.CoralButton)
            }
        }

        Text(note, fontSize = 13.sp, color = JellyPalette.InkSoft)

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
                            val tier = board[idx]
                            val isSel = selected == idx
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (tier == 0) Color(0xFFF3EFE8) else if (isSel) JellyPalette.LemonJelly else JellyPalette.CardWhite,
                                border = BorderStroke(if (isSel) 3.dp else 1.5.dp, if (isSel) JellyPalette.InkDeep else JellyPalette.OutlineSoft),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onCellTap(idx) }
                                        .testTag("merge_cell_$idx"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (tier > 0) {
                                        val entry = tiers[tier - 1]
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(entry.first.second, fontSize = 26.sp)
                                            Text("Lv.$tier", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = JellyPalette.InkSoft)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        JellyButton(
            text = if (energy > 0) "生成新物品 (剩余 $energy)" else "已结算本局成绩",
            icon = Icons.Filled.AddCircle,
            onClick = {
                if (energy > 0) spawnItem() else restart()
            },
            backgroundColor = JellyPalette.CoralButton,
            modifier = Modifier.fillMaxWidth().testTag("merge_spawn"),
        )
    }
}
