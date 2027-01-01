package com.aistudio.occollection.games.oclife

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.model.OcOutfitConfig
import com.aistudio.occollection.shimeji.CozySittingOcRenderer
import com.aistudio.occollection.shimeji.OcAppearanceSpec
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.VowelShape
import kotlin.math.abs
import kotlin.math.sin

private data class DanceStepPrompt(
    val id: String,
    val label: String,
    val vowel: VowelShape,
    val color: Color,
)

@Composable
fun OcDanceGameScreen(
    ocName: String,
    activeOcId: String,
    outfit: OcOutfitConfig,
    roomMascotStyle: String = "shimeji",
    earStyleId: String = "ears_none",
    highScore: Int,
    onPlayMoveSfx: () -> Unit,
    onPlayBeatSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val steps =
        remember {
            listOf(
                DanceStepPrompt("wave", "左摆摇摇", VowelShape.A, JellyPalette.BerryPink),
                DanceStepPrompt("spin", "开心旋转", VowelShape.E, JellyPalette.SkyJelly),
                DanceStepPrompt("hop", "星光起跳", VowelShape.I, JellyPalette.LemonJelly),
                DanceStepPrompt("sing", "啦啦高歌", VowelShape.O, JellyPalette.MintJelly),
            )
        }

    var targetIdx by remember { mutableIntStateOf(0) }
    var beatPulse by remember { mutableFloatStateOf(0f) }
    var swayPhase by remember { mutableFloatStateOf(0f) }
    var stageHue by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("跟着舞台节拍点亮对应动作！") }
    var activePose by remember { mutableStateOf(steps[0]) }
    var runId by remember { mutableStateOf("ocdance_${System.currentTimeMillis()}") }

    LaunchedEffect(runId) {
        var lastNs = 0L
        var beatTime = 0f
        while (true) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = ns
                swayPhase += dt * 7f
                beatTime += dt * 2.2f
                beatPulse = (beatTime % 1f)
            }
        }
    }

    fun triggerPose(idx: Int) {
        val chosen = steps[idx]
        activePose = chosen
        val onBeat = beatPulse < 0.25f || beatPulse > 0.75f
        if (idx == targetIdx) {
            combo++
            val gained = (if (onBeat) 40 else 25) + combo * 5
            score += gained
            feedback = if (onBeat) "PERFECT 节拍同步！+$gained (连击 $combo)" else "NICE 动作命中！+$gained"
            targetIdx = (idx + 1 + (score % 3)) % steps.size
            onPlayBeatSfx()
            onSubmitResult(score, runId)
        } else {
            combo = 0
            score += 5
            feedback = "自由发挥摆姿~ 下一个提示是「${steps[targetIdx].label}」"
            onPlayMoveSfx()
        }
    }

    fun restart() {
        score = 0
        combo = 0
        targetIdx = 0
        feedback = "舞台重新打光完毕！准备起舞~"
        runId = "ocdance_${System.currentTimeMillis()}"
        onPlayMoveSfx()
    }

    val stageColors =
        listOf(
            Color(0xFF212642),
            Color(0xFF34224D),
            Color(0xFF1F384A),
        )
    val appearance = remember(activeOcId, outfit) { OcAppearanceSpec.fromOcId(activeOcId, outfit) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(stageColors[stageHue % stageColors.size])
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ocdance_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$ocName 舞台秀", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color.White)
                Text("最高分 ${maxOf(highScore, score)} · 连击 $combo", fontSize = 12.sp, color = Color.White.copy(alpha = 0.78f))
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("ocdance_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重开", tint = Color.White)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("星夜蓝", "霓虹紫", "薄荷光").forEachIndexed { idx, label ->
                FilterChip(
                    selected = stageHue == idx,
                    onClick = { stageHue = idx },
                    label = { Text(label) },
                )
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color.White.copy(alpha = 0.14f),
            accentColor = steps[targetIdx].color,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("得分：$score · 下一步动作：${steps[targetIdx].label}", color = Color.White, fontWeight = FontWeight.Black)
                Text(feedback, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val scaleBounce = 1f + sin((beatPulse * Math.PI).toFloat().toDouble()).toFloat() * 0.08f
            val tilt =
                when (activePose.id) {
                    "wave" -> sin(swayPhase.toDouble()).toFloat() * 10f
                    "spin" -> (swayPhase * 30f) % 360f
                    else -> sin((swayPhase * 0.6f).toDouble()).toFloat() * 4f
                }
            val jumpY = if (activePose.id == "hop") -abs(sin(swayPhase.toDouble()).toFloat()) * 28f else 0f

            val shimejiPose =
                when (activePose.id) {
                    "wave" -> ShimejiAnimState.WALK
                    "spin" -> ShimejiAnimState.IDLE_SPIN
                    "hop" -> ShimejiAnimState.JUMP
                    else -> ShimejiAnimState.SIT_SWING_LEGS
                }
            Box(
                modifier =
                    Modifier
                        .size(230.dp)
                        .graphicsLayer {
                            scaleX = scaleBounce
                            scaleY = 2f - scaleBounce
                            rotationZ = if (activePose.id == "spin") tilt else tilt * 0.4f
                            translationY = jumpY
                        },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = steps[targetIdx].color.copy(alpha = 0.25f),
                        radius = size.minDimension * 0.44f,
                    )
                }
                ActiveOcCharacterCanvas(
                    activeOcId = activeOcId,
                    appearance = appearance,
                    roomMascotStyle = roomMascotStyle,
                    shimejiAnimState = shimejiPose,
                    vowel = activePose.vowel,
                    isBlinking = false,
                    swayPhase = swayPhase,
                    singIntensity = 0.85f,
                    facingRight = activePose.id != "wave" || sin(swayPhase.toDouble()) > 0,
                    holdingConsole = false,
                    showMusicNotes = true,
                    earStyleId = earStyleId,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            steps.take(2).forEachIndexed { idx, step ->
                JellyButton(
                    text = step.label,
                    icon = Icons.Filled.MusicNote,
                    onClick = { triggerPose(idx) },
                    backgroundColor = step.color,
                    contentColor = JellyPalette.InkDeep,
                    modifier = Modifier.weight(1f).testTag("ocdance_pose_$idx"),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            steps.drop(2).forEachIndexed { offset, step ->
                val idx = offset + 2
                JellyButton(
                    text = step.label,
                    icon = Icons.Filled.MusicNote,
                    onClick = { triggerPose(idx) },
                    backgroundColor = step.color,
                    contentColor = JellyPalette.InkDeep,
                    modifier = Modifier.weight(1f).testTag("ocdance_pose_$idx"),
                )
            }
        }
    }
}
