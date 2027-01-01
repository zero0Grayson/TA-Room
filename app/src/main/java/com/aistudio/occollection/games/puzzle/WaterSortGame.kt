package com.aistudio.occollection.games.puzzle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
fun WaterSortGameScreen(
    highScore: Int,
    onPlayPourSfx: () -> Unit,
    onPlayWinSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val liquidColors =
        remember {
            listOf(
                JellyPalette.BerryPink,
                JellyPalette.SkyJelly,
                JellyPalette.LemonJelly,
                JellyPalette.MintJelly,
                JellyPalette.Periwinkle,
            )
        }

    fun generateLevel(level: Int): List<List<Int>> {
        val colorCount = (3 + (level - 1)).coerceAtMost(5)
        val pool = (0 until colorCount).flatMap { c -> List(4) { c } }.shuffled()
        val tubes = MutableList(colorCount + 2) { idx ->
            if (idx < colorCount) {
                pool.subList(idx * 4, (idx + 1) * 4).toList()
            } else {
                emptyList()
            }
        }
        return tubes
    }

    fun isLevelSolved(tubes: List<List<Int>>): Boolean =
        tubes.all { tube ->
            tube.isEmpty() || (tube.size == 4 && tube.all { it == tube.first() })
        }

    var level by remember { mutableIntStateOf(1) }
    var tubes by remember { mutableStateOf(generateLevel(1)) }
    var selectedTube by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var moves by remember { mutableIntStateOf(0) }
    var runId by remember { mutableStateOf("water_${System.currentTimeMillis()}") }

    fun nextLevel() {
        level++
        tubes = generateLevel(level)
        selectedTube = -1
        moves = 0
        onPlayPourSfx()
    }

    fun restart() {
        level = 1
        tubes = generateLevel(1)
        selectedTube = -1
        score = 0
        moves = 0
        runId = "water_${System.currentTimeMillis()}"
        onPlayPourSfx()
    }

    val solved = isLevelSolved(tubes)

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(JellyPalette.CreamCanvas)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("water_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Q弹果汁分装", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("第 $level 关 · 最高分 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("water_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.SkyJelly.copy(alpha = 0.16f),
            accentColor = JellyPalette.SkyJelly,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("总分：$score", fontWeight = FontWeight.Black)
                Text("本关步数：$moves", fontWeight = FontWeight.Bold, color = JellyPalette.InkSoft)
            }
        }

        Text("点击一个试管拿起顶部果冻液，再点击目标试管倒入", fontSize = 12.sp, color = JellyPalette.InkSoft)

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tubes.forEachIndexed { idx, stack ->
                    val isSel = selectedTube == idx
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp, topStart = 8.dp, topEnd = 8.dp),
                        color = Color.White.copy(alpha = 0.85f),
                        border = BorderStroke(if (isSel) 3.dp else 2.dp, if (isSel) JellyPalette.InkDeep else Color(0xFFAAB8D0)),
                        modifier =
                            Modifier
                                .width(48.dp)
                                .height(if (isSel) 204.dp else 188.dp)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp, topStart = 8.dp, topEnd = 8.dp))
                                .clickable(enabled = !solved) {
                                    if (selectedTube < 0) {
                                        if (stack.isNotEmpty()) {
                                            selectedTube = idx
                                            onPlayPourSfx()
                                        }
                                    } else if (selectedTube == idx) {
                                        selectedTube = -1
                                    } else {
                                        val src = tubes[selectedTube]
                                        val dst = tubes[idx]
                                        val topColor = src.lastOrNull()
                                        val canPour =
                                            topColor != null &&
                                                dst.size < 4 &&
                                                (dst.isEmpty() || dst.last() == topColor)
                                        if (canPour) {
                                            val nextSrc = src.toMutableList()
                                            val nextDst = dst.toMutableList()
                                            while (nextSrc.isNotEmpty() && nextSrc.last() == topColor && nextDst.size < 4) {
                                                nextDst.add(nextSrc.removeAt(nextSrc.lastIndex))
                                            }
                                            tubes =
                                                tubes.mapIndexed { tIdx, list ->
                                                    when (tIdx) {
                                                        selectedTube -> nextSrc
                                                        idx -> nextDst
                                                        else -> list
                                                    }
                                                }
                                            moves++
                                            selectedTube = -1
                                            onPlayPourSfx()
                                            if (isLevelSolved(tubes)) {
                                                score += 100 + level * 40
                                                onPlayWinSfx()
                                                onSubmitResult(score, runId)
                                            }
                                        } else {
                                            selectedTube = if (stack.isNotEmpty()) idx else -1
                                        }
                                    }
                                }.testTag("water_tube_$idx"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            repeat(4 - stack.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            stack.asReversed().forEach { colorId ->
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .padding(vertical = 1.5.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(liquidColors[colorId % liquidColors.size]),
                                )
                            }
                        }
                    }
                }
            }

            if (solved) {
                JellyCard(
                    modifier = Modifier.padding(16.dp),
                    containerColor = JellyPalette.CardWhite.copy(alpha = 0.96f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("第 $level 关分装完成！", fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("累计得分：$score", color = JellyPalette.InkSoft)
                        JellyButton(
                            text = "下一关",
                            onClick = ::nextLevel,
                            backgroundColor = JellyPalette.MintJelly,
                            contentColor = JellyPalette.InkDeep,
                            modifier = Modifier.testTag("water_next_level"),
                        )
                    }
                }
            }
        }
    }
}
