package com.aistudio.occollection.games.suika

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.drawJellyOcPlaceholder
import com.aistudio.occollection.core.jelly.drawJellySphere
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

private data class JellyFruitTier(
    val level: Int,
    val name: String,
    val radiusRatio: Float,
    val color: Color,
    val score: Int,
)

private val FRUIT_TIERS =
    listOf(
        JellyFruitTier(0, "樱桃", 0.048f, Color(0xFFFF5C8A), 2),
        JellyFruitTier(1, "草莓", 0.062f, Color(0xFFFF7AA2), 4),
        JellyFruitTier(2, "葡萄", 0.078f, Color(0xFFA77BFF), 8),
        JellyFruitTier(3, "橘子", 0.095f, Color(0xFFFFB24D), 14),
        JellyFruitTier(4, "苹果", 0.114f, Color(0xFFFF6666), 22),
        JellyFruitTier(5, "蜜桃", 0.135f, Color(0xFFFF9EC4), 34),
        JellyFruitTier(6, "菠萝", 0.156f, Color(0xFFFFD84D), 48),
        JellyFruitTier(7, "哈密瓜", 0.178f, Color(0xFF66E0B8), 68),
        JellyFruitTier(8, "西瓜", 0.205f, Color(0xFF3CCF8E), 100),
        JellyFruitTier(9, "OC果冻王", 0.232f, Color(0xFFFF88B8), 160),
    )

private data class FruitBody(
    val id: Int,
    var level: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var squashX: Float = 1f,
    var squashY: Float = 1f,
    var mergePop: Float = 0f,
    var ageSec: Float = 0f,
)

private data class MergeParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color,
)

@Composable
fun SuikaMergeGameScreen(
    highScore: Int,
    elasticity: Float,
    jellyEnabled: Boolean,
    initialResumeJson: String?,
    onSaveResumeJson: (String?) -> Unit,
    onPlayClickSfx: () -> Unit,
    onPlayMergeSfx: () -> Unit,
    onPlayGameOverSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String, clearResume: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var score by remember { mutableIntStateOf(0) }
    var nextTier by remember { mutableIntStateOf(Random.nextInt(0, 4)) }
    var upcomingTier by remember { mutableIntStateOf(Random.nextInt(0, 4)) }
    var aimXNorm by remember { mutableFloatStateOf(0.5f) }
    var gameOver by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("suika_${System.currentTimeMillis()}") }
    var dangerTimer by remember { mutableFloatStateOf(0f) }
    var dropCooldown by remember { mutableFloatStateOf(0f) }
    var nextBodyId by remember { mutableIntStateOf(1) }

    val bodies = remember { mutableStateListOf<FruitBody>() }
    val particles = remember { mutableStateListOf<MergeParticle>() }

    // Restore resume state once if available
    LaunchedEffect(Unit) {
        if (!initialResumeJson.isNullOrBlank() && bodies.isEmpty()) {
            runCatching {
                val root = JSONObject(initialResumeJson)
                score = root.optInt("score", 0)
                nextTier = root.optInt("nextTier", 0).coerceIn(0, 4)
                upcomingTier = root.optInt("upcomingTier", 1).coerceIn(0, 4)
                val arr = root.optJSONArray("bodies") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val b = arr.getJSONObject(i)
                    bodies.add(
                        FruitBody(
                            id = nextBodyId++,
                            level = b.optInt("level", 0).coerceIn(0, FRUIT_TIERS.lastIndex),
                            x = b.optDouble("x", 0.5).toFloat(),
                            y = b.optDouble("y", 0.5).toFloat(),
                            ageSec = 1.5f,
                        ),
                    )
                }
            }
        }
    }

    fun buildResumePayload(): String? {
        if (gameOver || bodies.isEmpty()) return null
        val root = JSONObject()
        root.put("score", score)
        root.put("nextTier", nextTier)
        root.put("upcomingTier", upcomingTier)
        val arr = JSONArray()
        bodies.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("level", b.level)
                    put("x", b.x.toDouble())
                    put("y", b.y.toDouble())
                },
            )
        }
        root.put("bodies", arr)
        return root.toString()
    }

    DisposableEffect(Unit) {
        onDispose {
            onSaveResumeJson(buildResumePayload())
        }
    }

    fun resetGame() {
        bodies.clear()
        particles.clear()
        score = 0
        nextTier = Random.nextInt(0, 4)
        upcomingTier = Random.nextInt(0, 4)
        aimXNorm = 0.5f
        gameOver = false
        dangerTimer = 0f
        dropCooldown = 0f
        runId = "suika_${System.currentTimeMillis()}"
        onSaveResumeJson(null)
    }

    fun dropCurrentFruit() {
        if (gameOver || dropCooldown > 0f) return
        val r = FRUIT_TIERS[nextTier].radiusRatio
        val clampedX = aimXNorm.coerceIn(r + 0.02f, 1f - r - 0.02f)
        bodies.add(
            FruitBody(
                id = nextBodyId++,
                level = nextTier,
                x = clampedX,
                y = 0.10f,
                vy = 0.15f,
                squashX = if (jellyEnabled) 0.90f else 1f,
                squashY = if (jellyEnabled) 1.12f else 1f,
            ),
        )
        nextTier = upcomingTier
        upcomingTier = Random.nextInt(0, 4)
        dropCooldown = 0.36f
        onPlayClickSfx()
    }

    // Normalized 2D physics loop (x in 0..1, y in 0..1.35 aspect container)
    val aspectH = 1.32f
    val dangerLineY = 0.22f
    LaunchedEffect(gameOver) {
        var lastNanos = 0L
        while (!gameOver) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                    return@withFrameNanos
                }
                val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.002f, 0.032f)
                lastNanos = nanos

                if (dropCooldown > 0f) dropCooldown = (dropCooldown - dt).coerceAtLeast(0f)

                val gravity = 1.55f
                val bounce = (0.28f * elasticity).coerceIn(0.15f, 0.48f)

                // Integrate velocities & spring squash recovery
                for (i in bodies.indices) {
                    val b = bodies[i]
                    b.ageSec += dt
                    b.vy += gravity * dt
                    b.vx *= (1f - 0.45f * dt)
                    b.x += b.vx * dt
                    b.y += b.vy * dt

                    if (jellyEnabled) {
                        b.squashX += (1f - b.squashX) * (10f * dt).coerceAtMost(1f)
                        b.squashY += (1f - b.squashY) * (10f * dt).coerceAtMost(1f)
                        if (b.mergePop > 0f) b.mergePop = (b.mergePop - dt * 3f).coerceAtLeast(0f)
                    } else {
                        b.squashX = 1f
                        b.squashY = 1f
                    }

                    val r = FRUIT_TIERS[b.level].radiusRatio
                    if (b.x - r < 0f) {
                        b.x = r
                        b.vx = abs(b.vx) * bounce
                    } else if (b.x + r > 1f) {
                        b.x = 1f - r
                        b.vx = -abs(b.vx) * bounce
                    }
                    if (b.y + r > aspectH) {
                        if (b.vy > 0.25f && jellyEnabled) {
                            b.squashX = (1f + 0.16f * elasticity).coerceAtMost(1.26f)
                            b.squashY = (1f - 0.14f * elasticity).coerceAtLeast(0.78f)
                        }
                        b.y = aspectH - r
                        b.vy = -abs(b.vy) * bounce
                        b.vx *= 0.92f
                    }
                }

                // Multi-pass circle collision + same-tier merge
                val toRemove = mutableSetOf<Int>()
                val toSpawn = mutableListOf<FruitBody>()

                for (pass in 0 until 3) {
                    for (i in 0 until bodies.size) {
                        val a = bodies[i]
                        if (a.id in toRemove) continue
                        for (j in i + 1 until bodies.size) {
                            val b = bodies[j]
                            if (b.id in toRemove) continue
                            val ra = FRUIT_TIERS[a.level].radiusRatio
                            val rb = FRUIT_TIERS[b.level].radiusRatio
                            val dx = b.x - a.x
                            val dy = b.y - a.y
                            val dist = hypot(dx, dy).coerceAtLeast(0.0001f)
                            val minDist = ra + rb

                            if (dist < minDist) {
                                // Same tier merge!
                                if (pass == 0 && a.level == b.level && a.level < FRUIT_TIERS.lastIndex) {
                                    toRemove.add(a.id)
                                    toRemove.add(b.id)
                                    val newLevel = a.level + 1
                                    val mx = (a.x + b.x) * 0.5f
                                    val my = (a.y + b.y) * 0.5f
                                    toSpawn.add(
                                        FruitBody(
                                            id = nextBodyId++,
                                            level = newLevel,
                                            x = mx,
                                            y = my,
                                            vy = -0.18f,
                                            squashX = if (jellyEnabled) 1.24f else 1f,
                                            squashY = if (jellyEnabled) 0.78f else 1f,
                                            mergePop = 1f,
                                            ageSec = 0.5f,
                                        ),
                                    )
                                    score += FRUIT_TIERS[newLevel].score
                                    onPlayMergeSfx()
                                    val col = FRUIT_TIERS[newLevel].color
                                    repeat(8) { pIdx ->
                                        val ang = (pIdx / 8f) * 6.283f
                                        particles.add(
                                            MergeParticle(
                                                x = mx,
                                                y = my,
                                                vx = kotlin.math.cos(ang) * 0.42f,
                                                vy = kotlin.math.sin(ang) * 0.42f,
                                                life = 1f,
                                                color = col,
                                            ),
                                        )
                                    }
                                    continue
                                }

                                // Soft jelly positional separation + impulse
                                val nx = dx / dist
                                val ny = dy / dist
                                val overlap = minDist - dist
                                a.x -= nx * overlap * 0.5f
                                a.y -= ny * overlap * 0.5f
                                b.x += nx * overlap * 0.5f
                                b.y += ny * overlap * 0.5f

                                val rvx = b.vx - a.vx
                                val rvy = b.vy - a.vy
                                val velAlongNormal = rvx * nx + rvy * ny
                                if (velAlongNormal < 0f) {
                                    val impulse = -(1f + bounce) * velAlongNormal * 0.5f
                                    a.vx -= impulse * nx
                                    a.vy -= impulse * ny
                                    b.vx += impulse * nx
                                    b.vy += impulse * ny
                                    if (jellyEnabled && abs(velAlongNormal) > 0.28f) {
                                        a.squashX = 1.12f
                                        a.squashY = 0.88f
                                        b.squashX = 1.12f
                                        b.squashY = 0.88f
                                    }
                                }
                            }
                        }
                    }
                }

                if (toRemove.isNotEmpty()) {
                    bodies.removeAll { it.id in toRemove }
                }
                if (toSpawn.isNotEmpty()) {
                    bodies.addAll(toSpawn)
                }

                // Update particles
                for (k in particles.indices.reversed()) {
                    val p = particles[k]
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.life -= dt * 2.4f
                    if (p.life <= 0f) particles.removeAt(k)
                }

                // Check danger line overflow for settled fruits
                val breaching =
                    bodies.any { b ->
                        val r = FRUIT_TIERS[b.level].radiusRatio
                        b.ageSec > 1.2f && (b.y - r) < dangerLineY
                    }
                if (breaching) {
                    dangerTimer += dt
                    if (dangerTimer >= 1.6f) {
                        gameOver = true
                        onPlayGameOverSfx()
                        onSubmitResult(score, runId, true)
                    }
                } else {
                    dangerTimer = (dangerTimer - dt * 2f).coerceAtLeast(0f)
                }
            }
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("suika_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回游戏厅")
                }
                Column {
                    Text("Q弹合成大西瓜", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("最高纪录 ${maxOf(highScore, score)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JellyCard(cornerRadius = 14.dp) {
                    Text("得分 $score", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { resetGame() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新开始")
                }
            }
        }

        // Next fruit preview bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "左右滑动或点击投放 · 同级相撞先挤压再融合",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("下一个:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Canvas(modifier = Modifier.size(26.dp)) {
                    drawJellySphere(
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.42f,
                        color = FRUIT_TIERS[upcomingTier].color,
                    )
                }
            }
        }

        // Physics Cup Container
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFFF3E8), Color(0xFFFFE4EE)),
                        ),
                    ).border(3.dp, JellyPalette.BerryPink.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
        ) {
            Canvas(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .pointerInput(gameOver) {
                            detectDragGestures(
                                onDrag = { change, _ ->
                                    change.consume()
                                    aimXNorm = (change.position.x / size.width).coerceIn(0.06f, 0.94f)
                                },
                                onDragEnd = { dropCurrentFruit() },
                            )
                        }.pointerInput(gameOver) {
                            detectTapGestures { offset ->
                                aimXNorm = (offset.x / size.width).coerceIn(0.06f, 0.94f)
                                dropCurrentFruit()
                            }
                        },
            ) {
                val unit = size.width
                val scaleY = size.height / aspectH

                // Danger line
                val dangerYpx = dangerLineY * scaleY
                drawLine(
                    color = if (dangerTimer > 0.2f) Color(0xFFE53935) else JellyPalette.BerryPink.copy(alpha = 0.55f),
                    start = Offset(0f, dangerYpx),
                    end = Offset(size.width, dangerYpx),
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f)),
                )

                // Aim guide + pending fruit at top
                if (!gameOver) {
                    val tier = FRUIT_TIERS[nextTier]
                    val ax = aimXNorm.coerceIn(tier.radiusRatio + 0.02f, 1f - tier.radiusRatio - 0.02f) * unit
                    drawLine(
                        color = tier.color.copy(alpha = 0.35f),
                        start = Offset(ax, 0.10f * scaleY),
                        end = Offset(ax, size.height),
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                    )
                    drawJellySphere(
                        center = Offset(ax, 0.09f * scaleY),
                        radius = tier.radiusRatio * unit,
                        color = tier.color,
                    )
                }

                // Active physics fruits
                bodies.forEach { b ->
                    val tier = FRUIT_TIERS[b.level]
                    val popScale = 1f + b.mergePop * 0.18f
                    val center = Offset(b.x * unit, b.y * scaleY)
                    val radiusPx = tier.radiusRatio * unit * popScale
                    if (b.level == FRUIT_TIERS.lastIndex) {
                        drawJellyOcPlaceholder(
                            center = center,
                            radius = radiusPx,
                            bodyColor = tier.color,
                            hairColor = JellyPalette.BerryPink,
                            accentColor = JellyPalette.LemonJelly,
                            squashX = b.squashX,
                            squashY = b.squashY,
                        )
                    } else {
                        drawJellySphere(
                            center = center,
                            radius = radiusPx,
                            color = tier.color,
                            scaleX = b.squashX,
                            scaleY = b.squashY,
                        )
                        // Cute tiny face on fruit
                        drawCircle(JellyPalette.InkDeep, radiusPx * 0.08f, Offset(center.x - radiusPx * 0.22f, center.y - radiusPx * 0.05f))
                        drawCircle(JellyPalette.InkDeep, radiusPx * 0.08f, Offset(center.x + radiusPx * 0.22f, center.y - radiusPx * 0.05f))
                    }
                }

                // Merge particles
                particles.forEach { p ->
                    drawCircle(
                        color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                        radius = 10f * p.life,
                        center = Offset(p.x * unit, p.y * scaleY),
                    )
                }
            }

            if (gameOver) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xAA1F172A)),
                    contentAlignment = Alignment.Center,
                ) {
                    JellyCard(modifier = Modifier.padding(24.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("果冻满杯啦！", fontWeight = FontWeight.Black, fontSize = 22.sp)
                            Text("本局得分：$score", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(4.dp))
                            JellyButton("再来一局", onClick = { resetGame() })
                        }
                    }
                }
            }
        }
    }
}
