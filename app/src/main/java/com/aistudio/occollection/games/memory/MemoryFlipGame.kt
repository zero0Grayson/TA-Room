package com.aistudio.occollection.games.memory

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateListOf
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
import com.aistudio.occollection.core.jelly.drawJellySphere
import com.aistudio.occollection.core.juice.JournalNoteCard
import com.aistudio.occollection.core.juice.JuiceCanvasOverlay
import com.aistudio.occollection.core.juice.JuiceParticleKind
import com.aistudio.occollection.core.juice.StyleB
import com.aistudio.occollection.core.juice.StyleE
import com.aistudio.occollection.core.juice.TactileButton
import com.aistudio.occollection.core.juice.TactileLabelButton
import com.aistudio.occollection.core.juice.hardShadow
import com.aistudio.occollection.core.juice.juiceShake
import com.aistudio.occollection.core.juice.pixelJournalBackground
import com.aistudio.occollection.core.juice.rememberJuiceController
import com.aistudio.occollection.core.juice.triggerJuiceHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class FlipCard(
    val id: Int,
    val pairId: Int,
    val flipped: Boolean = false,
    val matched: Boolean = false,
    val matchPop: Boolean = false,
)

private val PAIR_COLORS =
    listOf(
        Color(0xFFF472B6),
        Color(0xFF34D399),
        Color(0xFF60A5FA),
        Color(0xFFFBBF24),
        Color(0xFFA78BFA),
        Color(0xFFFB923C),
        Color(0xFF22D3EE),
        Color(0xFFFB7185),
    )

private val PAIR_ICONS = listOf("★", "♥", "♪", "✿", "◆", "☾", "✦", "☁")

/**
 * Style B (Healing Pixel Journal / E-Desk) Memory Flip with Game Feel Juice:
 * - Soft mist-blue dotted notebook canvas, sharp 4dp sticker borders, solid bottom shadow
 * - Matched pairs perform white-flash pop animation + particle burst + floating "+MATCH!"
 */
@Composable
fun MemoryFlipGameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    onPlayClickSfx: () -> Unit,
    onPlaySuccessSfx: () -> Unit,
    onSubmitResult: (score: Int, timeSec: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val juice = rememberJuiceController()
    var rootOffset by remember { mutableStateOf(Offset.Zero) }

    fun shuffledDeck(): List<FlipCard> {
        val pairs = (0 until 8).flatMap { listOf(it, it) }.shuffled()
        return pairs.mapIndexed { idx, p -> FlipCard(idx, p) }
    }

    val cards = remember { mutableStateListOf<FlipCard>().apply { addAll(shuffledDeck()) } }
    var firstIdx by remember { mutableStateOf<Int?>(null) }
    var locked by remember { mutableStateOf(false) }
    var moves by remember { mutableIntStateOf(0) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var won by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("mem_${System.currentTimeMillis()}") }

    LaunchedEffect(runId, won) {
        while (!won) {
            delay(1000L)
            elapsedSec++
        }
    }

    fun restart() {
        cards.clear()
        cards.addAll(shuffledDeck())
        firstIdx = null
        locked = false
        moves = 0
        elapsedSec = 0
        won = false
        juice.resetCombo()
        runId = "mem_${System.currentTimeMillis()}"
        onPlayClickSfx()
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .pixelJournalBackground(baseColor = StyleB.BgMist)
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
                        containerColor = StyleB.PaperWhite,
                        borderColor = StyleB.BorderSlate,
                        shadowColor = StyleB.BorderSlate,
                        cornerRadius = 4.dp,
                        shadowOffset = 3.dp,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(48.dp).testTag("memory_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅", tint = StyleB.InkSlate)
                    }
                    Column {
                        Text(
                            "MEMORY_DIARY.TXT",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = StyleB.InkSlate,
                        )
                        Text(
                            "BEST $highScore // 治愈像素翻牌",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = StyleB.InkMuted,
                        )
                    }
                }
                TactileButton(
                    onClick = { restart() },
                    containerColor = StyleB.TaroLavender,
                    borderColor = StyleB.BorderSlate,
                    shadowColor = StyleB.BorderSlate,
                    cornerRadius = 4.dp,
                    shadowOffset = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新开始", tint = StyleB.InkSlate)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                JournalNoteCard(
                    bgColor = StyleB.PaperWhite,
                    tapeColor = null,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("MOVES: $moves", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = StyleB.InkSlate)
                }
                JournalNoteCard(
                    bgColor = StyleB.MintNote,
                    tapeColor = null,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("TIME: ${elapsedSec}s", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = StyleB.InkSlate)
                }
            }

            JournalNoteCard(
                bgColor = StyleB.TaroLavender.copy(alpha = 0.55f),
                tapeColor = StyleB.TapeYellow,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (r in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            for (c in 0 until 4) {
                                val idx = r * 4 + c
                                val card = cards[idx]
                                JournalFlipCard(
                                    card = card,
                                    onTapAtRoot = { rootPos ->
                                        if (locked || card.flipped || card.matched) return@JournalFlipCard
                                        triggerJuiceHaptic(context, 10L)
                                        onPlayClickSfx()
                                        val rel = rootPos - rootOffset
                                        cards[idx] = card.copy(flipped = true)
                                        val prev = firstIdx
                                        if (prev == null) {
                                            firstIdx = idx
                                        } else {
                                            moves++
                                            locked = true
                                            val prevCard = cards[prev]
                                            if (prevCard.pairId == card.pairId) {
                                                onPlaySuccessSfx()
                                                triggerJuiceHaptic(context, 18L)
                                                val matchColor = PAIR_COLORS[card.pairId % PAIR_COLORS.size]
                                                juice.spawnParticles(rel.x, rel.y, matchColor, 10, JuiceParticleKind.HEART)
                                                juice.registerComboHit(rel.x, rel.y, "MATCH!", matchColor)
                                                cards[prev] = prevCard.copy(matchPop = true)
                                                cards[idx] = cards[idx].copy(matchPop = true)
                                                scope.launch {
                                                    delay(220L)
                                                    cards[prev] = cards[prev].copy(matched = true, matchPop = false)
                                                    cards[idx] = cards[idx].copy(matched = true, matchPop = false)
                                                    firstIdx = null
                                                    locked = false
                                                    if (cards.all { it.matched }) {
                                                        won = true
                                                        val finalScore = (300 - moves * 8 - elapsedSec * 2).coerceAtLeast(60)
                                                        onSubmitResult(finalScore, elapsedSec, runId)
                                                    }
                                                }
                                            } else {
                                                juice.triggerShake(0.10f)
                                                scope.launch {
                                                    delay(540L)
                                                    cards[prev] = cards[prev].copy(flipped = false)
                                                    cards[idx] = cards[idx].copy(flipped = false)
                                                    firstIdx = null
                                                    locked = false
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            if (won) {
                val finalScore = (300 - moves * 8 - elapsedSec * 2).coerceAtLeast(60)
                JournalNoteCard(bgColor = StyleB.TapeYellow, tapeColor = null, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("★ 全部配对完成！", fontWeight = FontWeight.Black, color = StyleB.InkSlate)
                            Text("得分：$finalScore（$moves 步 / ${elapsedSec}s）", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = StyleB.InkSlate)
                        }
                        TactileLabelButton(
                            text = "再来一局",
                            containerColor = StyleE.HeroYellow,
                            onClick = { restart() },
                        )
                    }
                }
            }
        }

        JuiceCanvasOverlay(controller = juice)
    }
}

@Composable
private fun JournalFlipCard(
    card: FlipCard,
    onTapAtRoot: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scaleAnim = remember { Animatable(1f) }
    var flashAlpha by remember { mutableFloatStateOf(0f) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val faceColor = PAIR_COLORS[card.pairId % PAIR_COLORS.size]

    LaunchedEffect(card.flipped, card.matchPop) {
        if (card.matchPop) {
            flashAlpha = 0.78f
            scaleAnim.snapTo(1.0f)
            scaleAnim.animateTo(1.20f, tween(80))
            flashAlpha = 0f
            scaleAnim.animateTo(0.95f, tween(130))
        } else if (card.flipped) {
            scaleAnim.snapTo(0.88f)
            scaleAnim.animateTo(1.0f, tween(120))
        }
    }

    Box(
        modifier =
            modifier
                .onGloballyPositioned { rootOrigin = it.positionInRoot() }
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                }.hardShadow(0.dp, if (card.matched) 1.dp else 3.dp, StyleB.BorderSlate, 4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    when {
                        card.matched -> faceColor.copy(alpha = 0.32f)
                        card.flipped -> StyleB.PaperWhite
                        else -> StyleB.PaperWhite
                    },
                ).border(2.dp, StyleB.BorderSlate, RoundedCornerShape(4.dp))
                .pointerInput(card.id, card.flipped, card.matched) {
                    detectTapGestures { local ->
                        onTapAtRoot(rootOrigin + local)
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        if (card.flipped || card.matched || card.matchPop) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Canvas(modifier = Modifier.size(34.dp)) {
                    drawJellySphere(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.44f, faceColor)
                }
                Text(
                    text = PAIR_ICONS[card.pairId % PAIR_ICONS.size],
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = StyleB.InkSlate,
                )
            }
        } else {
            Text(
                text = "?",
                fontFamily = FontFamily.Monospace,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                color = StyleB.InkMuted,
            )
        }
        if (flashAlpha > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = flashAlpha)))
        }
    }
}
