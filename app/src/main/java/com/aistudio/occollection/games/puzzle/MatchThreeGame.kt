package com.aistudio.occollection.games.puzzle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.juice.JuiceCanvasOverlay
import com.aistudio.occollection.core.juice.JuiceParticleKind
import com.aistudio.occollection.core.juice.PopStickerBadge
import com.aistudio.occollection.core.juice.StyleC
import com.aistudio.occollection.core.juice.StyleD
import com.aistudio.occollection.core.juice.TactileButton
import com.aistudio.occollection.core.juice.TactileLabelButton
import com.aistudio.occollection.core.juice.darkPopHalftoneBackground
import com.aistudio.occollection.core.juice.hardShadow
import com.aistudio.occollection.core.juice.juiceShake
import com.aistudio.occollection.core.juice.rememberJuiceController
import com.aistudio.occollection.core.juice.triggerJuiceHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

/**
 * Style D (Dark Pop / Cyber Street Collage) Match-3 with delayed pop clearing:
 * - Matched tiles flash white, scale(1.22) -> scale(0) over 220ms BEFORE collapsing/refilling
 * - Neon particle burst + floating "+GAIN" / "COMBO xN" + shake on cascades
 */
@Composable
fun MatchThreeGameScreen(
    highScore: Int,
    onPlaySelectSfx: () -> Unit,
    onPlayMatchSfx: () -> Unit,
    onPlayFailSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val juice = rememberJuiceController()
    var rootOffset by remember { mutableStateOf(Offset.Zero) }

    val gridSize = 6
    val emojis = remember { listOf("★", "⚡", "◆", "♥", "✿") }
    val colors =
        remember {
            listOf(
                StyleD.NeonMagenta,
                StyleD.NeonYellow,
                StyleD.NeonCyan,
                StyleD.NeonPurple,
                StyleD.NeonLime,
            )
        }

    fun generateCleanBoard(): List<Int> {
        val list = MutableList(gridSize * gridSize) { Random.nextInt(emojis.size) }
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                while (
                    (c >= 2 && list[r * gridSize + c] == list[r * gridSize + c - 1] && list[r * gridSize + c] == list[r * gridSize + c - 2]) ||
                    (r >= 2 && list[r * gridSize + c] == list[(r - 1) * gridSize + c] && list[r * gridSize + c] == list[(r - 2) * gridSize + c])
                ) {
                    list[r * gridSize + c] = (list[r * gridSize + c] + 1) % emojis.size
                }
            }
        }
        return list
    }

    fun findMatches(board: List<Int>): Set<Int> {
        val matched = mutableSetOf<Int>()
        for (r in 0 until gridSize) {
            var c = 0
            while (c < gridSize) {
                val t = board[r * gridSize + c]
                var end = c + 1
                while (end < gridSize && board[r * gridSize + end] == t) end++
                if (end - c >= 3) for (k in c until end) matched.add(r * gridSize + k)
                c = end
            }
        }
        for (c in 0 until gridSize) {
            var r = 0
            while (r < gridSize) {
                val t = board[r * gridSize + c]
                var end = r + 1
                while (end < gridSize && board[end * gridSize + c] == t) end++
                if (end - r >= 3) for (k in r until end) matched.add(k * gridSize + c)
                r = end
            }
        }
        return matched
    }

    fun collapseOnce(
        src: List<Int>,
        matched: Set<Int>,
    ): List<Int> {
        val work = src.toMutableList()
        matched.forEach { work[it] = -1 }
        for (c in 0 until gridSize) {
            val colValues = mutableListOf<Int>()
            for (r in gridSize - 1 downTo 0) {
                val v = work[r * gridSize + c]
                if (v >= 0) colValues.add(v)
            }
            for (r in gridSize - 1 downTo 0) {
                val idx = gridSize - 1 - r
                work[r * gridSize + c] = if (idx < colValues.size) colValues[idx] else Random.nextInt(emojis.size)
            }
        }
        return work
    }

    var board by remember { mutableStateOf(generateCleanBoard()) }
    var clearingIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val cellCenters = remember { Array(gridSize * gridSize) { Offset.Zero } }
    var busy by remember { mutableStateOf(false) }

    var selectedIdx by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var movesLeft by remember { mutableIntStateOf(20) }
    var comboNote by remember { mutableStateOf("SWAP NEON TILES") }
    var runId by remember { mutableStateOf("m3_${System.currentTimeMillis()}") }

    fun restart() {
        board = generateCleanBoard()
        clearingIndices = emptySet()
        busy = false
        selectedIdx = -1
        score = 0
        movesLeft = 20
        comboNote = "SWAP NEON TILES"
        juice.resetCombo()
        runId = "m3_${System.currentTimeMillis()}"
        onPlaySelectSfx()
    }

    fun onTileTap(idx: Int) {
        if (busy || movesLeft <= 0) return
        triggerJuiceHaptic(context, 10L)
        if (selectedIdx < 0) {
            selectedIdx = idx
            onPlaySelectSfx()
            return
        }
        if (selectedIdx == idx) {
            selectedIdx = -1
            return
        }
        val r1 = selectedIdx / gridSize
        val c1 = selectedIdx % gridSize
        val r2 = idx / gridSize
        val c2 = idx % gridSize
        if (abs(r1 - r2) + abs(c1 - c2) != 1) {
            selectedIdx = idx
            onPlaySelectSfx()
            return
        }
        val swapped = board.toMutableList()
        val tmp = swapped[selectedIdx]
        swapped[selectedIdx] = swapped[idx]
        swapped[idx] = tmp
        val firstMatch = findMatches(swapped)
        selectedIdx = -1

        if (firstMatch.isEmpty()) {
            comboNote = "NO MATCH!"
            juice.triggerShake(0.11f)
            triggerJuiceHaptic(context, 18L)
            onPlayFailSfx()
            return
        }

        // Animated cascade loop: flash & pop 220ms -> burst particles -> collapse -> check again
        busy = true
        board = swapped
        movesLeft--
        scope.launch {
            var currentBoard = swapped
            var cascade = 1
            while (true) {
                val matched = findMatches(currentBoard)
                if (matched.isEmpty()) break
                val gained = matched.size * 15 * cascade
                clearingIndices = matched
                onPlayMatchSfx()
                triggerJuiceHaptic(context, 16L)
                matched.take(6).forEach { mIdx ->
                    val p = cellCenters[mIdx] - rootOffset
                    juice.spawnParticles(p.x, p.y, colors[currentBoard[mIdx]], 5, JuiceParticleKind.STAR)
                }
                val anchor = cellCenters[matched.first()] - rootOffset
                juice.registerComboHit(anchor.x, anchor.y, "+$gained", StyleD.NeonYellow)
                if (cascade >= 2 || matched.size >= 4) juice.triggerShake(0.15f)
                score += gained
                comboNote = if (cascade >= 2) "CASCADE x$cascade! +$gained" else "POP! +$gained"

                delay(220L)
                clearingIndices = emptySet()
                currentBoard = collapseOnce(currentBoard, matched).toMutableList()
                board = currentBoard
                cascade++
                delay(90L)
            }
            busy = false
            if (movesLeft == 0) {
                onSubmitResult(score, runId)
            }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .darkPopHalftoneBackground()
                .onGloballyPositioned { rootOffset = it.positionInRoot() }
                .juiceShake(juice),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TactileButton(
                        onClick = onBack,
                        containerColor = StyleD.CardDark,
                        contentColor = StyleD.InkLight,
                        borderColor = StyleD.NeonCyan,
                        shadowColor = StyleD.NeonPurple,
                        cornerRadius = 6.dp,
                        shadowOffset = 3.dp,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(48.dp).testTag("m3_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅", tint = StyleD.NeonCyan)
                    }
                    Column {
                        PopStickerBadge("NEON MATCH-3", bgColor = StyleD.NeonYellow, rotationDeg = -2f)
                        Text(
                            text = "BEST ${maxOf(highScore, score)} // $comboNote",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = StyleD.InkSub,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                TactileButton(
                    onClick = { restart() },
                    containerColor = StyleD.NeonMagenta,
                    contentColor = Color.White,
                    borderColor = StyleC.Black,
                    shadowColor = StyleD.NeonYellow,
                    cornerRadius = 6.dp,
                    shadowOffset = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新开始", tint = Color.White)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .hardShadow(3.dp, 3.dp, StyleD.NeonPurple, 6.dp)
                            .background(StyleD.CardDark, RoundedCornerShape(6.dp))
                            .border(2.dp, StyleD.NeonCyan, RoundedCornerShape(6.dp))
                            .padding(10.dp),
                ) {
                    Text("SCORE: $score", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp, color = StyleD.NeonYellow)
                }
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .hardShadow(3.dp, 3.dp, StyleD.NeonMagenta, 6.dp)
                            .background(StyleD.CardDark, RoundedCornerShape(6.dp))
                            .border(2.dp, StyleD.NeonYellow, RoundedCornerShape(6.dp))
                            .padding(10.dp),
                ) {
                    Text("MOVES: $movesLeft", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp, color = StyleD.NeonCyan)
                }
            }

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .hardShadow(4.dp, 5.dp, StyleD.NeonPurple, 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StyleD.CardDark)
                        .border(2.5.dp, StyleD.NeonCyan, RoundedCornerShape(8.dp))
                        .padding(8.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until gridSize) {
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (c in 0 until gridSize) {
                                val idx = r * gridSize + c
                                val tileType = board[idx].coerceIn(0, emojis.lastIndex)
                                val isClearing = idx in clearingIndices
                                val isSelected = idx == selectedIdx
                                NeonTileCell(
                                    symbol = emojis[tileType],
                                    color = colors[tileType],
                                    selected = isSelected,
                                    clearing = isClearing,
                                    onPositioned = { center -> cellCenters[idx] = center },
                                    onTap = { onTileTap(idx) },
                                    modifier = Modifier.weight(1f).fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            if (movesLeft == 0 && !busy) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .hardShadow(4.dp, 4.dp, StyleD.NeonCyan, 6.dp)
                            .background(StyleD.NeonYellow, RoundedCornerShape(6.dp))
                            .border(2.5.dp, StyleC.Black, RoundedCornerShape(6.dp))
                            .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("★ FINAL: $score", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 18.sp, color = StyleC.Black)
                        TactileLabelButton(text = "再来一局", containerColor = StyleD.NeonCyan, onClick = { restart() })
                    }
                }
            }
        }

        JuiceCanvasOverlay(controller = juice)
    }
}

@Composable
private fun NeonTileCell(
    symbol: String,
    color: Color,
    selected: Boolean,
    clearing: Boolean,
    onPositioned: (Offset) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(1f) }
    val alpha = remember { Animatable(1f) }
    var flash by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(clearing, selected) {
        if (clearing) {
            flash = 0.85f
            scale.snapTo(1f)
            alpha.snapTo(1f)
            scale.animateTo(1.22f, tween(75))
            flash = 0f
            launch { scale.animateTo(0f, tween(135)) }
            alpha.animateTo(0f, tween(135))
        } else if (selected) {
            scale.animateTo(1.10f, tween(90))
            alpha.snapTo(1f)
        } else {
            flash = 0f
            scale.snapTo(1f)
            alpha.snapTo(1f)
        }
    }

    Box(
        modifier =
            modifier
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    onPositioned(Offset(pos.x + coords.size.width * 0.5f, pos.y + coords.size.height * 0.5f))
                }.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                }.clip(RoundedCornerShape(6.dp))
                .background(if (selected) Color.White else color.copy(alpha = 0.90f))
                .border(
                    width = if (selected) 3.dp else 2.dp,
                    color = if (selected) StyleD.NeonYellow else StyleC.Black,
                    shape = RoundedCornerShape(6.dp),
                ).pointerInput(Unit) {
                    detectTapGestures { onTap() }
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            color = StyleC.Black,
        )
        if (flash > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = flash)))
        }
    }
}
