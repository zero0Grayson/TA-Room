package com.aistudio.occollection.games.rhythm

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.abs
import kotlin.random.Random

private data class TapNote(
    val id: Int,
    val lane: Int, // 0..3
    var yFrac: Float,
    var hit: Boolean = false,
    var dyingTimerSec: Float = 0f, // > 0 during 200ms Anticipation & Pop animation
)

/**
 * Style D (Dark Pop / Cyber Street Collage) 4-Lane Rhythm Tap with Juice:
 * - Notes expand to 1.25x with white flash & fade out over 200ms instead of disappearing instantly
 * - Particle burst on hit line, escalating floating "PERFECT! / COMBO xN", screen shake on MISS
 */
@Composable
fun RhythmTapGameScreen(
    highScore: Int,
    jellyEnabled: Boolean,
    onPlayPerfectSfx: () -> Unit,
    onPlayClickSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val juice = rememberJuiceController()
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    var stageOrigin by remember { mutableStateOf(Offset.Zero) }
    var stageSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    val laneColors =
        remember {
            listOf(
                StyleD.NeonMagenta,
                StyleD.NeonCyan,
                StyleD.NeonLime,
                StyleD.NeonYellow,
            )
        }

    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var judgement by remember { mutableStateOf("READY!") }
    var timeLeft by remember { mutableFloatStateOf(30f) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("rtap_${System.currentTimeMillis()}") }

    val notes = remember { mutableStateListOf<TapNote>() }
    val lanePulse = remember { mutableStateListOf(0f, 0f, 0f, 0f) }
    var nextNoteId by remember { mutableIntStateOf(1) }

    fun restart() {
        score = 0
        combo = 0
        judgement = "READY!"
        timeLeft = 30f
        gameOver = false
        notes.clear()
        juice.resetCombo()
        for (i in 0 until 4) lanePulse[i] = 0f
        runId = "rtap_${System.currentTimeMillis()}"
    }

    fun hitLane(lane: Int) {
        if (gameOver) return
        lanePulse[lane] = 1f
        val judgeY = 0.84f
        val candidate =
            notes
                .filter { !it.hit && it.lane == lane }
                .minByOrNull { abs(it.yFrac - judgeY) }
        val hitX = (stageOrigin.x - rootOffset.x) + stageSize.width * ((lane + 0.5f) / 4f)
        val hitY = (stageOrigin.y - rootOffset.y) + stageSize.height * judgeY

        if (candidate != null && abs(candidate.yFrac - judgeY) < 0.15f) {
            candidate.hit = true
            candidate.dyingTimerSec = 0.20f
            val diff = abs(candidate.yFrac - judgeY)
            val isPerfect = diff < 0.065f
            val cNow =
                juice.registerComboHit(
                    x = hitX,
                    y = hitY - 24f,
                    label = if (isPerfect) "PERFECT!" else "GOOD!",
                    color = if (isPerfect) StyleD.NeonYellow else StyleD.NeonCyan,
                )
            combo = cNow
            score += if (isPerfect) 10 + cNow else 6 + cNow / 2
            judgement = if (isPerfect) "PERFECT! x$cNow" else "GOOD! x$cNow"
            juice.spawnParticles(hitX, hitY, laneColors[lane], if (isPerfect) 10 else 6, JuiceParticleKind.STAR)
            triggerJuiceHaptic(context, if (isPerfect) 16L else 10L)
            if (isPerfect && cNow >= 4) juice.triggerShake(0.10f)
            if (isPerfect) onPlayPerfectSfx() else onPlayClickSfx()
        } else {
            combo = 0
            juice.resetCombo()
            judgement = "MISS!"
            juice.spawnFloatingText(hitX, hitY - 24f, "MISS", StyleD.NeonMagenta, 0.9f)
            juice.triggerShake(0.12f)
            triggerJuiceHaptic(context, 18L)
            onPlayClickSfx()
        }
    }

    LaunchedEffect(runId, gameOver) {
        var lastNs = 0L
        var spawnTimer = 0.25f
        var submitted = false
        while (!gameOver) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.036f)
                lastNs = ns

                timeLeft = (timeLeft - dt).coerceAtLeast(0f)
                spawnTimer -= dt
                if (spawnTimer <= 0f && timeLeft > 1.2f) {
                    notes += TapNote(nextNoteId++, Random.nextInt(4), yFrac = -0.04f)
                    spawnTimer = 0.34f + Random.nextFloat() * 0.20f
                }

                for (i in 0 until 4) {
                    if (lanePulse[i] > 0f) lanePulse[i] = (lanePulse[i] - dt * 5f).coerceAtLeast(0f)
                }

                val speed = 0.56f
                notes.forEach { n ->
                    if (!n.hit) {
                        n.yFrac += speed * dt
                        if (n.yFrac > 0.98f) {
                            n.hit = true
                            n.dyingTimerSec = 0.14f
                            combo = 0
                            juice.resetCombo()
                            judgement = "MISS"
                            juice.triggerShake(0.10f)
                        }
                    } else {
                        n.dyingTimerSec -= dt
                    }
                }
                notes.removeAll { it.hit && it.dyingTimerSec <= 0f }

                if (timeLeft <= 0f && !submitted) {
                    submitted = true
                    gameOver = true
                    onSubmitResult(score, runId)
                }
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
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        borderColor = StyleD.NeonYellow,
                        shadowColor = StyleD.NeonPurple,
                        cornerRadius = 6.dp,
                        shadowOffset = 3.dp,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(48.dp).testTag("rtap_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅", tint = StyleD.NeonYellow)
                    }
                    Column {
                        PopStickerBadge("CYBER BEAT 4K", bgColor = StyleD.NeonMagenta, textColor = Color.White, rotationDeg = -2f)
                        Text(
                            text = "BEST ${maxOf(highScore, score)} // $judgement",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = StyleD.NeonYellow,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                TactileButton(
                    onClick = { restart() },
                    containerColor = StyleD.NeonCyan,
                    cornerRadius = 6.dp,
                    shadowOffset = 3.dp,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新开始", tint = StyleC.Black)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .hardShadow(2.dp, 3.dp, StyleD.NeonPurple, 6.dp)
                            .background(StyleD.CardDark, RoundedCornerShape(6.dp))
                            .border(2.dp, StyleD.NeonCyan, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text("SCORE: $score  x$combo", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = StyleD.NeonYellow)
                }
                Box(
                    modifier =
                        Modifier
                            .hardShadow(2.dp, 3.dp, StyleD.NeonMagenta, 6.dp)
                            .background(StyleD.CardDark, RoundedCornerShape(6.dp))
                            .border(2.dp, StyleD.NeonYellow, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text("${timeLeft.toInt()}s", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = StyleD.NeonCyan)
                }
            }

            // 4-Lane Neon Stage
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .hardShadow(4.dp, 4.dp, StyleD.NeonPurple, 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF160E26))
                        .border(2.5.dp, StyleD.NeonCyan, RoundedCornerShape(8.dp))
                        .onGloballyPositioned {
                            stageOrigin = it.positionInRoot()
                            stageSize = it.size
                        }.pointerInput(gameOver) {
                            detectTapGestures { offset ->
                                val lane = ((offset.x / size.width.coerceAtLeast(1)) * 4).toInt().coerceIn(0, 3)
                                hitLane(lane)
                            }
                        },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val laneW = size.width / 4f
                    val judgeY = size.height * 0.84f

                    for (i in 0 until 4) {
                        val pulse = lanePulse[i]
                        if (pulse > 0.01f) {
                            drawRect(
                                color = laneColors[i].copy(alpha = pulse * 0.30f),
                                topLeft = Offset(i * laneW, 0f),
                                size = Size(laneW, size.height),
                            )
                        }
                        if (i > 0) {
                            drawLine(
                                color = StyleD.NeonPurple.copy(alpha = 0.45f),
                                start = Offset(i * laneW, 0f),
                                end = Offset(i * laneW, size.height),
                                strokeWidth = 2.5f,
                            )
                        }
                        // Target Receptor
                        drawRoundRect(
                            color = laneColors[i].copy(alpha = 0.28f + pulse * 0.55f),
                            topLeft = Offset(i * laneW + 10f, judgeY - 22f),
                            size = Size(laneW - 20f, 44f),
                            cornerRadius = CornerRadius(8f, 8f),
                            style = Stroke(width = 4f),
                        )
                    }

                    // Judge line
                    drawLine(
                        color = StyleD.NeonYellow,
                        start = Offset(0f, judgeY),
                        end = Offset(size.width, judgeY),
                        strokeWidth = 5f,
                    )

                    // Notes with delayed Anticipation & Pop animation
                    for (i in 0 until notes.size) {
                        val n = notes[i]
                        val ny = size.height * n.yFrac
                        val baseW = laneW - 18f
                        val baseH = 42f
                        if (n.hit) {
                            val prog = (1f - (n.dyingTimerSec / 0.20f)).coerceIn(0f, 1f)
                            val sc = if (prog < 0.35f) 1f + (prog / 0.35f) * 0.28f else (1.28f * (1f - (prog - 0.35f) / 0.65f)).coerceAtLeast(0f)
                            val alpha = (1f - prog * prog).coerceIn(0f, 1f)
                            val w = baseW * sc
                            val h = baseH * sc
                            drawRoundRect(
                                color = Color.White.copy(alpha = alpha),
                                topLeft = Offset(n.lane * laneW + (laneW - w) * 0.5f, ny - h * 0.5f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(8f, 8f),
                            )
                        } else {
                            drawRoundRect(
                                color = laneColors[n.lane],
                                topLeft = Offset(n.lane * laneW + 9f, ny - baseH * 0.5f),
                                size = Size(baseW, baseH),
                                cornerRadius = CornerRadius(8f, 8f),
                            )
                            drawRoundRect(
                                color = StyleC.Black,
                                topLeft = Offset(n.lane * laneW + 9f, ny - baseH * 0.5f),
                                size = Size(baseW, baseH),
                                cornerRadius = CornerRadius(8f, 8f),
                                style = Stroke(width = 3f),
                            )
                        }
                    }
                }
            }

            // Physical 4-Lane Tap Pads (thumb-friendly bottom buttons)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val keys = listOf("D", "F", "J", "K")
                for (i in 0 until 4) {
                    TactileButton(
                        onClick = { hitLane(i) },
                        containerColor = laneColors[i],
                        contentColor = StyleC.Black,
                        borderColor = StyleC.Black,
                        shadowColor = StyleD.NeonPurple,
                        cornerRadius = 8.dp,
                        shadowOffset = 3.dp,
                        hapticMs = 0L,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) {
                        Text(keys[i], fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 18.sp, color = StyleC.Black)
                    }
                }
            }

            if (gameOver) {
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
