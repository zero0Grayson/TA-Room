package com.aistudio.occollection.core.juice

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class JuiceParticleKind {
    DOT,
    STAR,
    HEART,
    SQUARE,
}

data class JuiceParticle(
    val id: Long,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    val sizePx: Float,
    val kind: JuiceParticleKind,
    var ageSec: Float = 0f,
    val lifeSec: Float = 0.58f,
    var rotationDeg: Float = 0f,
    val spinSpeedDeg: Float = 0f,
)

data class FloatingJuiceText(
    val id: Long,
    var x: Float,
    var y: Float,
    val text: String,
    val color: Color,
    val scale: Float = 1f,
    var ageSec: Float = 0f,
    val lifeSec: Float = 0.78f,
)

/**
 * Shared Game Feel / Juice controller for minigames & the OC lobby stage.
 * Handles gravity particles, thick-outlined floating popups, 1.5s combo escalation,
 * and 150ms container shake.
 */
class JuiceController {
    val particles = mutableStateListOf<JuiceParticle>()
    val floatingTexts = mutableStateListOf<FloatingJuiceText>()

    var shakeTimerSec by mutableFloatStateOf(0f)
        private set
    var comboCount by mutableIntStateOf(0)
        private set
    private var lastHitEpochMs = 0L
    private var seq = 1L

    fun spawnParticles(
        x: Float,
        y: Float,
        color: Color,
        count: Int = 8,
        kind: JuiceParticleKind = JuiceParticleKind.STAR,
        palette: List<Color>? = null,
    ) {
        val safeCount = count.coerceIn(4, 18)
        for (i in 0 until safeCount) {
            val angle = (i.toFloat() / safeCount) * 2f * PI.toFloat() + (Random.nextFloat() - 0.5f) * 0.65f
            val speed = 150f + Random.nextFloat() * 240f
            val c = palette?.getOrNull(i % palette.size) ?: color
            particles +=
                JuiceParticle(
                    id = seq++,
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 130f,
                    color = c,
                    sizePx = 10f + Random.nextFloat() * 10f,
                    kind = kind,
                    lifeSec = 0.45f + Random.nextFloat() * 0.28f,
                    rotationDeg = Random.nextFloat() * 360f,
                    spinSpeedDeg = (Random.nextFloat() - 0.5f) * 420f,
                )
        }
    }

    fun spawnFloatingText(
        x: Float,
        y: Float,
        text: String,
        color: Color = Color(0xFFFFE600),
        scale: Float = 1f,
    ) {
        floatingTexts +=
            FloatingJuiceText(
                id = seq++,
                x = x,
                y = y,
                text = text,
                color = color,
                scale = scale.coerceIn(0.85f, 2.0f),
                lifeSec = 0.72f,
            )
    }

    /**
     * Records a successful hit; if within 1.5s of previous hit, escalates COMBO xN floating popup.
     */
    fun registerComboHit(
        x: Float,
        y: Float,
        label: String,
        color: Color = Color(0xFFFFE600),
        nowMs: Long = System.currentTimeMillis(),
    ): Int {
        comboCount = if (nowMs - lastHitEpochMs <= 1500L) comboCount + 1 else 1
        lastHitEpochMs = nowMs
        spawnFloatingText(x, y - 16f, label, color, scale = 1.05f)
        if (comboCount >= 2) {
            val comboScale = (1.0f + (comboCount - 1) * 0.10f).coerceAtMost(1.8f)
            spawnFloatingText(
                x = x,
                y = y - 62f,
                text = "COMBO x$comboCount",
                color = if (comboCount >= 5) Color(0xFFFF4D94) else Color(0xFF00E5FF),
                scale = comboScale,
            )
        }
        return comboCount
    }

    fun resetCombo() {
        comboCount = 0
        lastHitEpochMs = 0L
    }

    fun triggerShake(durationSec: Float = 0.15f) {
        shakeTimerSec = maxOf(shakeTimerSec, durationSec.coerceIn(0.06f, 0.35f))
    }

    fun step(dt: Float) {
        if (shakeTimerSec > 0f) {
            shakeTimerSec = (shakeTimerSec - dt).coerceAtLeast(0f)
        }
        val gravity = 640f
        for (i in particles.lastIndex downTo 0) {
            val p = particles[i]
            val nextAge = p.ageSec + dt
            if (nextAge >= p.lifeSec) {
                particles.removeAt(i)
            } else {
                p.ageSec = nextAge
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += gravity * dt
                p.rotationDeg += p.spinSpeedDeg * dt
            }
        }
        for (i in floatingTexts.lastIndex downTo 0) {
            val t = floatingTexts[i]
            val nextAge = t.ageSec + dt
            if (nextAge >= t.lifeSec) {
                floatingTexts.removeAt(i)
            } else {
                t.ageSec = nextAge
                t.y -= 105f * dt * (1f - nextAge / (t.lifeSec * 1.4f)).coerceAtLeast(0.25f)
            }
        }
    }

    fun hasActiveEffects(): Boolean =
        particles.isNotEmpty() || floatingTexts.isNotEmpty() || shakeTimerSec > 0f
}

@Composable
fun rememberJuiceController(): JuiceController {
    val controller = remember { JuiceController() }
    LaunchedEffect(controller) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNs = ns
                if (controller.hasActiveEffects()) {
                    controller.step(dt)
                }
            }
        }
    }
    return controller
}

/**
 * Applies a crisp 150ms impact shake offset when [JuiceController.triggerShake] fires.
 */
fun Modifier.juiceShake(controller: JuiceController): Modifier =
    graphicsLayer {
        val rem = controller.shakeTimerSec
        if (rem > 0f) {
            val mag = (rem / 0.15f).coerceIn(0f, 1f) * 14f
            translationX = sin(rem * 120f) * mag
            translationY = cos(rem * 95f) * mag * 0.45f
        } else {
            translationX = 0f
            translationY = 0f
        }
    }

/**
 * Safe micro-vibration for tactile button presses, hits, and combo triggers.
 */
fun triggerJuiceHaptic(
    context: Context,
    durationMs: Long = 15L,
) {
    runCatching {
        val vibrator: Vibrator? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }
}

/**
 * Non-intercepting overlay canvas rendering active particles and thick-outlined floating popups.
 */
@Composable
fun JuiceCanvasOverlay(
    controller: JuiceController,
    modifier: Modifier = Modifier,
) {
    val strokePaint =
        remember {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 10f
                strokeJoin = Paint.Join.ROUND
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                color = android.graphics.Color.BLACK
            }
        }
    val fillPaint =
        remember {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        }
    val tmpPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Trigger recomposition/redraw cleanly by reading snapshot lists inside DrawScope
        val pList = controller.particles
        for (i in 0 until pList.size) {
            val p = pList[i]
            val alpha = (1f - p.ageSec / p.lifeSec).coerceIn(0f, 1f)
            val s = p.sizePx * (0.45f + 0.55f * alpha)
            val c = p.color.copy(alpha = alpha)
            when (p.kind) {
                JuiceParticleKind.DOT -> drawCircle(c, s * 0.55f, Offset(p.x, p.y))
                JuiceParticleKind.SQUARE -> drawRect(c, Offset(p.x - s * 0.5f, p.y - s * 0.5f), Size(s, s))
                JuiceParticleKind.STAR -> drawJuiceStar(tmpPath, Offset(p.x, p.y), s, c)
                JuiceParticleKind.HEART -> drawJuiceHeart(tmpPath, Offset(p.x, p.y), s, c)
            }
        }

        val tList = controller.floatingTexts
        if (tList.isNotEmpty()) {
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                for (i in 0 until tList.size) {
                    val t = tList[i]
                    val progress = (t.ageSec / t.lifeSec).coerceIn(0f, 1f)
                    val alphaInt = ((1f - progress * progress) * 255f).toInt().coerceIn(0, 255)
                    val popScale = if (progress < 0.16f) 0.7f + (progress / 0.16f) * 0.45f else 1.15f - progress * 0.2f
                    val textPx = 46f * t.scale * popScale
                    strokePaint.textSize = textPx
                    strokePaint.strokeWidth = (9f * t.scale).coerceAtLeast(6f)
                    strokePaint.alpha = alphaInt
                    fillPaint.textSize = textPx
                    fillPaint.color = t.color.toArgb()
                    fillPaint.alpha = alphaInt
                    native.drawText(t.text, t.x, t.y, strokePaint)
                    native.drawText(t.text, t.x, t.y, fillPaint)
                }
            }
        }
    }
}

private fun DrawScope.drawJuiceStar(
    path: Path,
    center: Offset,
    r: Float,
    color: Color,
) {
    path.reset()
    path.moveTo(center.x, center.y - r)
    path.lineTo(center.x + r * 0.34f, center.y - r * 0.34f)
    path.lineTo(center.x + r, center.y)
    path.lineTo(center.x + r * 0.34f, center.y + r * 0.34f)
    path.lineTo(center.x, center.y + r)
    path.lineTo(center.x - r * 0.34f, center.y + r * 0.34f)
    path.lineTo(center.x - r, center.y)
    path.lineTo(center.x - r * 0.34f, center.y - r * 0.34f)
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawJuiceHeart(
    path: Path,
    center: Offset,
    r: Float,
    color: Color,
) {
    path.reset()
    val w = r * 1.1f
    val h = r * 1.0f
    path.moveTo(center.x, center.y + h * 0.65f)
    path.cubicTo(center.x - w, center.y + h * 0.1f, center.x - w, center.y - h * 0.7f, center.x, center.y - h * 0.25f)
    path.cubicTo(center.x + w, center.y - h * 0.7f, center.x + w, center.y + h * 0.1f, center.x, center.y + h * 0.65f)
    path.close()
    drawPath(path, color)
}
