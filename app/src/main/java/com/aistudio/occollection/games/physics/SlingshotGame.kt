package com.aistudio.occollection.games.physics

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.drawJellyOcPlaceholder
import com.aistudio.occollection.core.jelly.drawJellySphere
import kotlin.math.hypot

private data class SlingshotTarget(
    var x: Float,
    var y: Float,
    val radius: Float,
    val color: Color,
    var hit: Boolean = false,
)

@Composable
fun SlingshotGameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    onPlayLaunchSfx: () -> Unit,
    onPlayHitSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var score by remember { mutableIntStateOf(0) }
    var stage by remember { mutableIntStateOf(1) }
    var shotsLeft by remember { mutableIntStateOf(5) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("sling_${System.currentTimeMillis()}") }

    var canvasW by remember { mutableFloatStateOf(900f) }
    var canvasH by remember { mutableFloatStateOf(720f) }

    var projX by remember { mutableFloatStateOf(180f) }
    var projY by remember { mutableFloatStateOf(500f) }
    var projVx by remember { mutableFloatStateOf(0f) }
    var projVy by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isFlying by remember { mutableStateOf(false) }

    val targets = remember { mutableStateListOf<SlingshotTarget>() }

    fun anchor(): Offset = Offset(canvasW * 0.22f, canvasH * 0.66f)

    fun spawnStage(st: Int) {
        targets.clear()
        val colors = listOf(JellyPalette.BerryPink, JellyPalette.LemonJelly, JellyPalette.MintJelly, JellyPalette.SkyJelly)
        val count = (3 + st).coerceAtMost(7)
        for (i in 0 until count) {
            val col = i % 2
            val row = i / 2
            targets +=
                SlingshotTarget(
                    x = canvasW * (0.64f + col * 0.14f),
                    y = canvasH * (0.76f - row * 0.12f),
                    radius = 24f,
                    color = colors[i % colors.size],
                )
        }
        val a = anchor()
        projX = a.x
        projY = a.y
        projVx = 0f
        projVy = 0f
        isFlying = false
    }

    fun restart() {
        score = 0
        stage = 1
        shotsLeft = 5
        gameOver = false
        runId = "sling_${System.currentTimeMillis()}"
        spawnStage(1)
    }

    LaunchedEffect(canvasW, canvasH) {
        if (targets.isEmpty() && canvasW > 100f) {
            spawnStage(stage)
        }
    }

    LaunchedEffect(runId, isFlying) {
        if (!isFlying) return@LaunchedEffect
        var lastNs = 0L
        while (isFlying && !gameOver) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                lastNs = ns

                projVy += 1280f * dt
                projX += projVx * dt
                projY += projVy * dt

                // Floor bounce
                val floorY = canvasH * 0.84f
                if (projY + 22f >= floorY) {
                    projY = floorY - 22f
                    projVy = -projVy * 0.56f
                    projVx *= 0.78f
                }

                // Target collision
                targets.forEach { t ->
                    if (!t.hit && hypot(projX - t.x, projY - t.y) < t.radius + 24f) {
                        t.hit = true
                        score += 50 * stage
                        projVx *= 0.75f
                        projVy *= 0.75f
                        onPlayHitSfx()
                    }
                }
                targets.removeAll { it.hit }

                if (targets.isEmpty()) {
                    stage++
                    shotsLeft += 3
                    spawnStage(stage)
                    return@withFrameNanos
                }

                val settled = hypot(projVx, projVy) < 40f && projY > canvasH * 0.78f
                if (projX > canvasW + 60f || projX < -60f || settled) {
                    isFlying = false
                    shotsLeft--
                    if (shotsLeft <= 0) {
                        gameOver = true
                        onSubmitResult(score, runId)
                    } else {
                        val a = anchor()
                        projX = a.x
                        projY = a.y
                        projVx = 0f
                        projVy = 0f
                    }
                }
            }
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("sling_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("弹弓物理射击", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("向后拉动软胶弹弓瞄准击倒目标 · 最高 ${maxOf(highScore, score)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { restart() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            containerColor = Color(0xFFFFF0EE),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged {
                                canvasW = it.width.toFloat().coerceAtLeast(300f)
                                canvasH = it.height.toFloat().coerceAtLeast(300f)
                                if (!isDragging && !isFlying) {
                                    val a = anchor()
                                    projX = a.x
                                    projY = a.y
                                }
                            }
                            .pointerInput(gameOver, isFlying) {
                                detectDragGestures(
                                    onDragStart = {
                                        if (!gameOver && !isFlying) {
                                            isDragging = true
                                        }
                                    },
                                    onDragEnd = {
                                        if (isDragging && !gameOver && !isFlying) {
                                            isDragging = false
                                            val a = anchor()
                                            val dx = a.x - projX
                                            val dy = a.y - projY
                                            if (hypot(dx, dy) > 18f) {
                                                val boost = (5.4f + elasticity * 0.6f)
                                                projVx = dx * boost
                                                projVy = dy * boost
                                                isFlying = true
                                                onPlayLaunchSfx()
                                            } else {
                                                projX = a.x
                                                projY = a.y
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        val a = anchor()
                                        projX = a.x
                                        projY = a.y
                                    },
                                ) { change, dragAmount ->
                                    if (isDragging) {
                                        change.consume()
                                        val a = anchor()
                                        val nx = (projX + dragAmount.x).coerceIn(24f, a.x + 60f)
                                        val ny = (projY + dragAmount.y).coerceIn(a.y - 140f, canvasH * 0.82f)
                                        val dist = hypot(nx - a.x, ny - a.y)
                                        if (dist <= 165f) {
                                            projX = nx
                                            projY = ny
                                        }
                                    }
                                }
                            },
                ) {
                    val groundY = size.height * 0.84f
                    drawRect(Color(0xFFBCE6C6), Offset(0f, groundY), Size(size.width, size.height - groundY))

                    // Slingshot Y fork
                    val a = anchor()
                    drawLine(Color(0xFF6B4F3B), Offset(a.x, groundY), a, strokeWidth = 14f, cap = StrokeCap.Round)

                    // Elastic rubber bands
                    if (!isFlying) {
                        drawLine(JellyPalette.DeepNavy, a, Offset(projX, projY), strokeWidth = 6f, cap = StrokeCap.Round)
                    }

                    // Trajectory preview dots while aiming
                    if (isDragging) {
                        val boost = 5.4f + elasticity * 0.6f
                        val vx0 = (a.x - projX) * boost
                        val vy0 = (a.y - projY) * boost
                        for (step in 1..8) {
                            val t = step * 0.08f
                            val tx = projX + vx0 * t
                            val ty = projY + vy0 * t + 0.5f * 1280f * t * t
                            if (ty < groundY) {
                                drawCircle(JellyPalette.DeepNavy.copy(alpha = 0.45f), 5f, Offset(tx, ty))
                            }
                        }
                    }

                    // Target tower blocks + jelly targets
                    targets.forEach { t ->
                        drawRoundRect(
                            color = Color(0xFFD7B79B),
                            topLeft = Offset(t.x - 28f, t.y + t.radius),
                            size = Size(56f, 16f),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        drawJellySphere(
                            center = Offset(t.x, t.y),
                            radius = t.radius,
                            color = t.color,
                        )
                    }

                    // Projectile OC sphere
                    drawJellyOcPlaceholder(
                        center = Offset(projX, projY),
                        radius = if (jellyEnabled && isDragging) 24f else 22f,
                        bodyColor = JellyPalette.CoralButton,
                        hairColor = JellyPalette.DeepNavy,
                        accentColor = JellyPalette.LemonJelly,
                        expressionId = if (isFlying) "surprised" else "happy",
                    )
                }

                Text(
                    text = "第 $stage 关 · 得分 $score · 剩余弹珠 $shotsLeft",
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    color = JellyPalette.InkDeep,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                )

                if (gameOver) {
                    JellyCard(modifier = Modifier.align(Alignment.Center).padding(20.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("弹珠用完啦！得分 $score", fontWeight = FontWeight.Black, fontSize = 17.sp)
                            JellyButton("再来一局", onClick = { restart() })
                        }
                    }
                }
            }
        }
    }
}
