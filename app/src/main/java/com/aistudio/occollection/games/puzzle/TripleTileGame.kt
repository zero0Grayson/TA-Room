package com.aistudio.occollection.games.puzzle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette

private data class StackedTile(
    val id: Int,
    val layer: Int, // 0 bottom, 1 top
    val gridIndex: Int,
    val kind: Int,
    val removed: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripleTileGameScreen(
    highScore: Int,
    onPlayPickSfx: () -> Unit,
    onPlayTripleSfx: () -> Unit,
    onPlayFailSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val emblems = remember { listOf("🐱", "🌙", "🍓", "🎧", "⭐", "💎") }

    fun buildDeck(): List<StackedTile> {
        // 18 top tiles + 18 bottom tiles = 36 tiles = 12 triples
        val kinds = (0 until 12).flatMap { t -> List(3) { t % emblems.size } }.shuffled()
        return kinds.mapIndexed { idx, kind ->
            StackedTile(
                id = idx,
                layer = if (idx < 18) 1 else 0,
                gridIndex = idx % 18,
                kind = kind,
            )
        }
    }

    var tiles by remember { mutableStateOf(buildDeck()) }
    var tray by remember { mutableStateOf<List<Int>>(emptyList()) }
    var score by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var won by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("triple_${System.currentTimeMillis()}") }

    fun isClickable(tile: StackedTile): Boolean {
        if (tile.removed || gameOver || won) return false
        if (tile.layer == 1) return true
        // layer 0 unlocked once overlapping layer 1 tile is removed
        return tiles.none { !it.removed && it.layer == 1 && it.gridIndex == tile.gridIndex }
    }

    fun pickTile(tile: StackedTile) {
        if (!isClickable(tile)) return
        tiles = tiles.map { if (it.id == tile.id) it.copy(removed = true) else it }
        val nextTray = tray + tile.kind
        val grouped = nextTray.groupingBy { it }.eachCount()
        val tripleKind = grouped.entries.firstOrNull { it.value >= 3 }?.key
        if (tripleKind != null) {
            var removedCount = 0
            tray =
                nextTray.filter {
                    if (it == tripleKind && removedCount < 3) {
                        removedCount++
                        false
                    } else {
                        true
                    }
                }
            score += 45
            onPlayTripleSfx()
            if (tiles.all { it.removed }) {
                won = true
                score += 150
                onSubmitResult(score, runId)
            }
        } else {
            tray = nextTray
            onPlayPickSfx()
            if (nextTray.size >= 7) {
                gameOver = true
                onPlayFailSfx()
                onSubmitResult(score, runId)
            }
        }
    }

    fun restart() {
        tiles = buildDeck()
        tray = emptyList()
        score = 0
        gameOver = false
        won = false
        runId = "triple_${System.currentTimeMillis()}"
        onPlayPickSfx()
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("triple_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("三层收集消除", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("最高分 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("triple_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开")
            }
        }

        val remainingCount = tiles.count { !it.removed }
        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.Periwinkle.copy(alpha = 0.16f),
            accentColor = JellyPalette.Periwinkle,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("得分：$score", fontWeight = FontWeight.Black)
                Text("场上剩余：$remainingCount 张", fontWeight = FontWeight.Bold, color = JellyPalette.InkSoft)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (slot in 0 until 18) {
                    val top = tiles.firstOrNull { !it.removed && it.layer == 1 && it.gridIndex == slot }
                    val bottom = tiles.firstOrNull { !it.removed && it.layer == 0 && it.gridIndex == slot }
                    val shown = top ?: bottom
                    val unlocked = shown != null && isClickable(shown)
                    Box(
                        modifier = Modifier.size(54.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bottom != null && top != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFE7E2F0),
                                border = BorderStroke(1.dp, JellyPalette.OutlineSoft),
                                modifier = Modifier.fillMaxSize().padding(top = 6.dp, start = 4.dp),
                            ) {}
                        }
                        if (shown != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = JellyPalette.CardWhite,
                                border = BorderStroke(2.dp, if (shown.layer == 1) JellyPalette.Periwinkle else JellyPalette.MintJelly),
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .alpha(if (unlocked) 1f else 0.6f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = unlocked) { pickTile(shown) }
                                        .testTag("triple_tile_${shown.id}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(emblems[shown.kind], fontSize = 24.sp)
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
                        Text(if (won) "完美清空！" else "收集槽满啦！", fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("本局得分：$score", color = JellyPalette.InkSoft)
                        JellyButton(text = "再玩一局", onClick = ::restart, backgroundColor = JellyPalette.Periwinkle)
                    }
                }
            }
        }

        // 7-slot collector tray
        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.DeepNavy,
            accentColor = JellyPalette.DeepNavy,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("收集槽（凑齐 3 个自动消除 · ${tray.size}/7）", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (i in 0 until 7) {
                        val kind = tray.getOrNull(i)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (kind != null) JellyPalette.CardWhite else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (kind != null) {
                                    Text(emblems[kind], fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
