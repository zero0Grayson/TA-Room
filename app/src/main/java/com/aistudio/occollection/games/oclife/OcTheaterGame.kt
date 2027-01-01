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
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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

private data class TheaterNode(
    val sceneTitle: String,
    val dialogue: String,
    val vowel: VowelShape,
    val optionAText: String,
    val optionBText: String,
    val nextA: Int,
    val nextB: Int,
    val scoreA: Int,
    val scoreB: Int,
    val isEnding: Boolean = false,
)

@Composable
fun OcTheaterGameScreen(
    ocName: String,
    activeOcId: String,
    outfit: OcOutfitConfig,
    roomMascotStyle: String = "shimeji",
    earStyleId: String = "ears_none",
    highScore: Int,
    onPlayChoiceSfx: () -> Unit,
    onPlayEndingSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val nodes =
        remember(ocName) {
            listOf(
                TheaterNode(
                    sceneTitle = "序幕 · 深夜的掌机微光",
                    dialogue = "$ocName 抱着靠垫看过来：「外面下着小雨呢，今天小剧场想演哪段剧本呀？」",
                    vowel = VowelShape.A,
                    optionAText = "邀请一起玩双人合作夜巡",
                    optionBText = "递给 TA 一杯热可可和草莓蛋糕",
                    nextA = 1,
                    nextB = 2,
                    scoreA = 60,
                    scoreB = 60,
                ),
                TheaterNode(
                    sceneTitle = "第二幕 · 屋顶的星光约定",
                    dialogue = "$ocName 眼睛亮了起来：「那我就负责侦察左边的屋檐！如果看到信号灯就喊暗号吧~」",
                    vowel = VowelShape.I,
                    optionAText = "比出「猫爪 OK」暗号出发",
                    optionBText = "先给黑猫伙伴戴上小披风再出发",
                    nextA = 3,
                    nextB = 4,
                    scoreA = 90,
                    scoreB = 110,
                ),
                TheaterNode(
                    sceneTitle = "第二幕 · 暖融融茶话会",
                    dialogue = "$ocName 开心地晃了晃脚丫：「热可可甜度刚刚好！要不要趁现在即兴唱一首摇篮曲？」",
                    vowel = VowelShape.O,
                    optionAText = "跟着手机音乐哼起轻快小调",
                    optionBText = "一起翻看墙上的拍立得合影",
                    nextA = 4,
                    nextB = 5,
                    scoreA = 110,
                    scoreB = 95,
                ),
                TheaterNode(
                    sceneTitle = "结局 A · 最佳夜巡搭档！",
                    dialogue = "「圆满完成夜巡！下次也要一起守卫这片温暖的霓虹天际线喵~」",
                    vowel = VowelShape.A,
                    optionAText = "",
                    optionBText = "",
                    nextA = 0,
                    nextB = 0,
                    scoreA = 0,
                    scoreB = 0,
                    isEnding = true,
                ),
                TheaterNode(
                    sceneTitle = "隐藏结局 S · 音乐与猫猫的安可夜！",
                    dialogue = "「今晚的歌声和软萌陪伴简直是满星回忆！小黑猫也高兴得打呼噜啦♪」",
                    vowel = VowelShape.E,
                    optionAText = "",
                    optionBText = "",
                    nextA = 0,
                    nextB = 0,
                    scoreA = 0,
                    scoreB = 0,
                    isEnding = true,
                ),
                TheaterNode(
                    sceneTitle = "结局 B · 纪念册里的微光",
                    dialogue = "「这一页相册又多了一段故事呢！快收藏起来吧~」",
                    vowel = VowelShape.U,
                    optionAText = "",
                    optionBText = "",
                    nextA = 0,
                    nextB = 0,
                    scoreA = 0,
                    scoreB = 0,
                    isEnding = true,
                ),
            )
        }

    var nodeIdx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var swayPhase by remember { mutableFloatStateOf(0f) }
    var blink by remember { mutableStateOf(false) }
    var runId by remember { mutableStateOf("theater_${System.currentTimeMillis()}") }

    LaunchedEffect(runId) {
        var lastNs = 0L
        var blinkAcc = 0f
        while (true) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = ns
                swayPhase += dt * 3f
                blinkAcc = (blinkAcc + dt) % 3.4f
                blink = blinkAcc > 3.25f
            }
        }
    }

    fun choose(optionA: Boolean) {
        val cur = nodes[nodeIdx]
        if (cur.isEnding) return
        val next = if (optionA) cur.nextA else cur.nextB
        score += if (optionA) cur.scoreA else cur.scoreB
        nodeIdx = next
        if (nodes[next].isEnding) {
            onPlayEndingSfx()
            onSubmitResult(score, runId)
        } else {
            onPlayChoiceSfx()
        }
    }

    fun restart() {
        nodeIdx = 0
        score = 0
        runId = "theater_${System.currentTimeMillis()}"
        onPlayChoiceSfx()
    }

    val cur = nodes[nodeIdx]
    val appearance = remember(activeOcId, outfit) { OcAppearanceSpec.fromOcId(activeOcId, outfit) }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("theater_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("OC 互动小剧场", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("剧情分 $score · 最高 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("theater_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重演")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.MintJelly.copy(alpha = 0.22f),
            accentColor = JellyPalette.MintJelly,
        ) {
            Text(cur.sceneTitle, fontWeight = FontWeight.Black, color = JellyPalette.InkDeep)
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            ActiveOcCharacterCanvas(
                activeOcId = activeOcId,
                appearance = appearance,
                roomMascotStyle = roomMascotStyle,
                shimejiAnimState = if (cur.isEnding) ShimejiAnimState.IDLE_SPIN else ShimejiAnimState.SIT,
                vowel = cur.vowel,
                isBlinking = blink,
                swayPhase = swayPhase,
                singIntensity = if (cur.isEnding) 0.7f else 0.35f,
                facingRight = true,
                holdingConsole = nodeIdx == 0,
                showMusicNotes = cur.isEnding,
                earStyleId = earStyleId,
                modifier = Modifier.size(210.dp),
            )
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.CardWhite,
            accentColor = JellyPalette.OutlineSoft,
        ) {
            Text(cur.dialogue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
        }

        if (cur.isEnding) {
            JellyButton(
                text = "重新演绎不同分支",
                icon = Icons.Filled.AutoAwesome,
                onClick = ::restart,
                backgroundColor = JellyPalette.CoralButton,
                modifier = Modifier.fillMaxWidth().testTag("theater_replay"),
            )
        } else {
            JellyButton(
                text = cur.optionAText,
                onClick = { choose(true) },
                backgroundColor = JellyPalette.SkyJelly,
                contentColor = JellyPalette.InkDeep,
                modifier = Modifier.fillMaxWidth().testTag("theater_opt_a"),
            )
            JellyButton(
                text = cur.optionBText,
                onClick = { choose(false) },
                backgroundColor = JellyPalette.BerryPink,
                modifier = Modifier.fillMaxWidth().testTag("theater_opt_b"),
            )
        }
    }
}
