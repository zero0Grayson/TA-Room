package com.aistudio.occollection.games.whackamole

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
import androidx.compose.ui.geometry.Size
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
import com.aistudio.occollection.core.jelly.drawJellyOcPlaceholder
import com.aistudio.occollection.core.juice.BrutalSkewTag
import com.aistudio.occollection.core.juice.JuiceCanvasOverlay
import com.aistudio.occollection.core.juice.JuiceParticleKind
import com.aistudio.occollection.core.juice.StyleC
import com.aistudio.occollection.core.juice.StyleE
import com.aistudio.occollection.core.juice.TactileButton
import com.aistudio.occollection.core.juice.TactileLabelButton
import com.aistudio.occollection.core.juice.hardShadow
import com.aistudio.occollection.core.juice.juiceShake
import com.aistudio.occollection.core.juice.neoBrutalStripeBackground
import com.aistudio.occollection.core.juice.rememberJuiceController
import com.aistudio.occollection.core.juice.triggerJuiceHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class BurrowSlot(
    val index: Int,
    val visible: Boolean = false,
    val dying: Boolean = false, // True during ~220ms Anticipation & Pop destruction
    val isGolden: Boolean = false,
    val hitAnimVersion: Int = 0,
)

/**
 * Style C (Neo-Brutalism) Whack-A-Mole with full Game Feel / Juice:
 * - Delayed destroy (~220ms): 80ms scale(1.22) + white flash -> 140ms scale(0)/alpha(0) -> remove
 * - Particle burst at tap coordinate + escalating floating COMBO xN
 * - 150ms impact shake + haptic micro-vibration
 */
@Composable
fun WhackAMoleGameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    onPlayClickSfx: () -> Unit,
    onPlaySuccessSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val juice = rememberJuiceController()
    var rootOffset by remember { mutableStateOf(Offset.Zero) }

    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableIntStateOf(30) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("mole_${System.currentTimeMillis()}") }
    val slots = remember { mutableStateListOf<BurrowSlot>().apply { repeat(9) { add(BurrowSlot(it)) } } }

    fun restart() {
        score = 0
        combo = 0
        timeLeft = 30
        gameOver = false
        juice.resetCombo()
        runId = "mole_${System.currentTimeMillis()}"
        for (i in 0 until 9) slots[i] = BurrowSlot(i)
        onPlayClickSfx()
    }

    LaunchedEffect(runId, gameOver) {
        if (gameOver) return@LaunchedEffect
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft--
        }
        gameOver = true
        for (i in 0 until 9) slots[i] = slots[i].copy(visible = false, dying = false)
        onSubmitResult(score, runId)
    }

    LaunchedEffect(runId, gameOver) {
        while (!gameOver) {
            val activeCount = slots.count { it.visible && !it.dying }
            if (activeCount < 3) {
                val hiddenIndices = slots.indices.filter { !slots[it].visible && !slots[it].dying }
                if (hiddenIndices.isNotEmpty()) {
                    val pick = hiddenIndices.random()
                    val golden = Random.nextFloat() < 0.22f
                    slots[pick] = slots[pick].copy(visible = true, dying = false, isGolden = golden)
                    val stayMs = if (timeLeft < 10) 760L else 1040L
                    if (Random.nextFloat() < 0.42f) {
                        val visibleIndices = slots.indices.filter { slots[it].visible && !slots[it].dying && it != pick }
                        if (visibleIndices.isNotEmpty()) {
                            val clearIdx = visibleIndices.random()
                            slots[clearIdx] = slots[clearIdx].copy(visible = false)
                        }
                    }
                    delay(stayMs / 2)
                }
            } else {
                val candidates = slots.indices.filter { slots[it].visible && !slots[it].dying }
                if (candidates.isNotEmpty()) {
                    val clearIdx = candidates.random()
                    slots[clearIdx] = slots[clearIdx].copy(visible = false)
                }
                delay(380L)
            }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalStripeBackground(baseColor = StyleC.BgCream)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TactileButton(
                        onClick = onBack,
                        containerColor = StyleC.White,
                        cornerRadius = 6.dp,
                        shadowOffset = 3.dp,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(48.dp).testTag("mole_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅", tint = StyleC.Black)
                    }
                    Column {
                        BrutalSkewTag("WHACK // 极速打地鼠", bgColor = StyleC.AcidGreen)
                        Text(
                            text = "BEST: ${maxOf(highScore, score)}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = StyleC.Black,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                TactileButton(
                    onClick = { restart() },
                    containerColor = StyleC.ElectricCyan,
                    cornerRadius = 6.dp,
                    shadowOffset = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新开始", tint = StyleC.Black)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .hardShadow(3.dp, 3.dp, StyleC.Black, 4.dp)
                            .background(StyleC.HotPink, RoundedCornerShape(4.dp))
                            .border(2.5.dp, StyleC.Black, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column {
                        Text("SCORE / COMBO", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Black, color = StyleC.Black)
                        Text("$score  (x$combo)", fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White)
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .hardShadow(3.dp, 3.dp, StyleC.Black, 4.dp)
                            .background(if (timeLeft <= 7) StyleE.AlertRed else StyleC.AcidGreen, RoundedCornerShape(4.dp))
                            .border(2.5.dp, StyleC.Black, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column {
                        Text("TIME LEFT", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Black, color = StyleC.Black)
                        Text("${timeLeft}s", fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Black, color = StyleC.Black)
                    }
                }
            }

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .hardShadow(4.dp, 5.dp, StyleC.Black, 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StyleC.BgCharcoal)
                        .border(3.dp, StyleC.Black, RoundedCornerShape(6.dp))
                        .padding(12.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (r in 0 until 3) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            for (c in 0 until 3) {
                                val idx = r * 3 + c
                                val slot = slots[idx]
                                BrutalBurrowCell(
                                    slot = slot,
                                    onTapAtRoot = { rootPos ->
                                        if (gameOver || slot.dying) return@BrutalBurrowCell
                                        val rel = rootPos - rootOffset
                                        if (slot.visible) {
                                            val wasGolden = slot.isGolden
                                            val pts = if (wasGolden) 3 else 1
                                            score += pts
                                            val cNow = juice.registerComboHit(
                                                x = rel.x,
                                                y = rel.y,
                                                label = if (wasGolden) "+$pts GOLD!" else "+$pts",
                                                color = if (wasGolden) StyleC.BrightYellow else StyleC.AcidGreen,
                                            )
                                            combo = cNow
                                            juice.spawnParticles(
                                                x = rel.x,
                                                y = rel.y,
                                                color = if (wasGolden) StyleC.BrightYellow else StyleC.HotPink,
                                                count = if (wasGolden) 12 else 8,
                                                kind = JuiceParticleKind.STAR,
                                                palette = listOf(StyleC.AcidGreen, StyleC.HotPink, StyleC.ElectricCyan, StyleC.BrightYellow),
                                            )
                                            if (wasGolden || cNow >= 4) juice.triggerShake(0.15f)
                                            triggerJuiceHaptic(context, if (wasGolden) 24L else 15L)
                                            onPlaySuccessSfx()

                                            // Delayed destroy (~220ms) after Anticipation & Pop animation
                                            slots[idx] = slot.copy(dying = true, hitAnimVersion = slot.hitAnimVersion + 1)
                                            scope.launch {
                                                delay(220L)
                                                slots[idx] = slots[idx].copy(visible = false, dying = false)
                                            }
                                        } else {
                                            combo = 0
                                            juice.resetCombo()
                                            juice.spawnFloatingText(rel.x, rel.y, "MISS", StyleC.HotPink, 0.9f)
                                            juice.triggerShake(0.11f)
                                            triggerJuiceHaptic(context, 18L)
                                            onPlayClickSfx()
                                        }
                                    },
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
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .hardShadow(4.dp, 4.dp, StyleC.Black, 6.dp)
                            .background(StyleC.AcidGreen, RoundedCornerShape(6.dp))
                            .border(3.dp, StyleC.Black, RoundedCornerShape(6.dp))
                            .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("★ TIME UP!", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 18.sp, color = StyleC.Black)
                            Text("本局得分：$score", fontWeight = FontWeight.Black, fontSize = 13.sp, color = StyleC.Black)
                        }
                        TactileLabelButton(
                            text = "再来一局",
                            containerColor = StyleC.BrightYellow,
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
private fun BrutalBurrowCell(
    slot: BurrowSlot,
    onTapAtRoot: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val popScale = remember { Animatable(1f) }
    val popAlpha = remember { Animatable(1f) }
    var flashAlpha by remember { mutableFloatStateOf(0f) }
    var cellRootOrigin by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(slot.dying, slot.hitAnimVersion) {
        if (slot.dying) {
            // Phase 1: 80ms anticipation pop to 1.22x + white flash
            flashAlpha = 0.85f
            popScale.snapTo(1f)
            popAlpha.snapTo(1f)
            popScale.animateTo(1.24f, tween(75))
            flashAlpha = 0f
            // Phase 2: 140ms shrink & fade out
            launch { popScale.animateTo(0f, tween(135)) }
            popAlpha.animateTo(0f, tween(135))
        } else {
            flashAlpha = 0f
            popScale.snapTo(1f)
            popAlpha.snapTo(1f)
        }
    }

    Box(
        modifier =
            modifier
                .onGloballyPositioned { cellRootOrigin = it.positionInRoot() }
                .clip(RoundedCornerShape(6.dp))
                .background(if (slot.visible) Color(0xFF27272A) else Color(0xFF1F1F23))
                .border(
                    width = 2.5.dp,
                    color =
                        when {
                            slot.visible && slot.isGolden -> StyleC.BrightYellow
                            slot.visible -> StyleC.AcidGreen
                            else -> Color(0xFF3F3F46)
                        },
                    shape = RoundedCornerShape(6.dp),
                ).pointerInput(slot.index, slot.visible, slot.dying, slot.isGolden) {
                    detectTapGestures { local ->
                        onTapAtRoot(cellRootOrigin + local)
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        // Hole pit graphic
        Canvas(modifier = Modifier.fillMaxSize()) {
            val holeW = size.width * 0.72f
            val holeH = size.height * 0.24f
            drawOval(
                color = Color(0xFF09090B),
                topLeft = Offset((size.width - holeW) * 0.5f, size.height * 0.68f),
                size = Size(holeW, holeH),
            )
            if (slot.visible) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.48f
                val r = size.minDimension * 0.36f
                drawJellyOcPlaceholder(
                    center = Offset(cx, cy),
                    radius = r,
                    bodyColor = if (slot.isGolden) StyleC.BrightYellow else StyleC.HotPink,
                    hairColor = if (slot.isGolden) Color(0xFFD97706) else Color(0xFF18181B),
                    accentColor = StyleC.ElectricCyan,
                    expressionId = if (slot.dying) "surprised" else "happy",
                    squashX = popScale.value,
                    squashY = if (slot.dying && popScale.value > 1.05f) 0.85f else popScale.value,
                )
            }
        }
        if (flashAlpha > 0.01f) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = flashAlpha)),
            )
        }
        if (slot.visible && slot.isGolden && !slot.dying) {
            Text(
                text = "★x3",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = StyleC.BrightYellow,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
            )
        }
    }
}
