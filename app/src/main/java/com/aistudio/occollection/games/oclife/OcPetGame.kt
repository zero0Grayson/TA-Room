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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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

@Composable
fun OcPetGameScreen(
    ocName: String,
    activeOcId: String,
    outfit: OcOutfitConfig,
    roomMascotStyle: String = "shimeji",
    earStyleId: String = "ears_none",
    highScore: Int,
    onPlayCareSfx: () -> Unit,
    onPlayHappySfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var hunger by remember { mutableIntStateOf(65) }
    var clean by remember { mutableIntStateOf(70) }
    var energy by remember { mutableIntStateOf(80) }
    var affection by remember { mutableIntStateOf(50) }
    var score by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("$ocName 正在软垫上乖乖等你照顾~") }
    var activeVowel by remember { mutableStateOf(VowelShape.CLOSED) }
    var swayPhase by remember { mutableFloatStateOf(0f) }
    var blink by remember { mutableStateOf(false) }
    var singTimer by remember { mutableFloatStateOf(0f) }
    var runId by remember { mutableStateOf("ocpet_${System.currentTimeMillis()}") }

    LaunchedEffect(runId) {
        var lastNs = 0L
        var decayAcc = 0f
        var blinkAcc = 0f
        while (true) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = ns
                swayPhase += dt * if (singTimer > 0f) 6.5f else 2.6f
                blinkAcc = (blinkAcc + dt) % 3.2f
                blink = blinkAcc > 3.05f
                if (singTimer > 0f) {
                    singTimer -= dt
                    val seq = listOf(VowelShape.A, VowelShape.E, VowelShape.O, VowelShape.I)
                    activeVowel = seq[((singTimer * 6f).toInt().coerceAtLeast(0)) % seq.size]
                } else {
                    activeVowel = VowelShape.CLOSED
                }
                decayAcc += dt
                if (decayAcc >= 3.5f) {
                    decayAcc = 0f
                    hunger = (hunger - 2).coerceAtLeast(10)
                    clean = (clean - 1).coerceAtLeast(10)
                    energy = (energy - 2).coerceAtLeast(10)
                }
            }
        }
    }

    fun performAction(
        label: String,
        dHunger: Int,
        dClean: Int,
        dEnergy: Int,
        dAffection: Int,
        vowel: VowelShape,
    ) {
        hunger = (hunger + dHunger).coerceIn(0, 100)
        clean = (clean + dClean).coerceIn(0, 100)
        energy = (energy + dEnergy).coerceIn(0, 100)
        affection = (affection + dAffection).coerceIn(0, 100)
        score += 25 + (affection / 10)
        statusText = label
        activeVowel = vowel
        singTimer = 0.85f
        onPlayHappySfx()
        onSubmitResult(score, runId)
    }

    fun restart() {
        hunger = 65
        clean = 70
        energy = 80
        affection = 50
        score = 0
        statusText = "$ocName 正在软垫上乖乖等你照顾~"
        runId = "ocpet_${System.currentTimeMillis()}"
        onPlayCareSfx()
    }

    val appearance = remember(activeOcId, outfit) { OcAppearanceSpec.fromOcId(activeOcId, outfit) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(JellyPalette.CreamCanvas)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ocpet_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("OC 虚拟宠物养成", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("亲密积分 $score · 最高 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("ocpet_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重置")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.BerryPink.copy(alpha = 0.14f),
            accentColor = JellyPalette.BerryPink,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatMeter("饱食度", hunger, JellyPalette.CoralButton)
                StatMeter("清洁度", clean, JellyPalette.SkyJelly)
                StatMeter("精力值", energy, JellyPalette.MintJelly)
                StatMeter("好感度", affection, JellyPalette.BerryPink)
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActiveOcCharacterCanvas(
                    activeOcId = activeOcId,
                    appearance = appearance,
                    roomMascotStyle = roomMascotStyle,
                    shimejiAnimState = if (singTimer > 0f) ShimejiAnimState.IDLE_SPIN else ShimejiAnimState.STAND,
                    vowel = activeVowel,
                    isBlinking = blink,
                    swayPhase = swayPhase,
                    singIntensity = if (singTimer > 0f) 0.7f else 0.15f,
                    facingRight = true,
                    holdingConsole = false,
                    showMusicNotes = singTimer > 0f,
                    earStyleId = earStyleId,
                    modifier = Modifier.size(210.dp),
                )
                Text(statusText, fontWeight = FontWeight.Bold, color = JellyPalette.InkDeep, fontSize = 14.sp)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JellyButton(
                text = "喂小鱼干",
                icon = Icons.Filled.Cookie,
                onClick = { performAction("唔姆唔姆~ 小鱼干超好吃！", 20, -2, 6, 8, VowelShape.O) },
                backgroundColor = JellyPalette.CoralButton,
                modifier = Modifier.weight(1f).testTag("ocpet_feed"),
            )
            JellyButton(
                text = "摸摸头",
                icon = Icons.Filled.Favorite,
                onClick = { performAction("嘿嘿~ 好喜欢被摸头！", 0, 0, 4, 15, VowelShape.A) },
                backgroundColor = JellyPalette.BerryPink,
                modifier = Modifier.weight(1f).testTag("ocpet_pat"),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JellyButton(
                text = "泡泡浴",
                icon = Icons.Filled.Bathtub,
                onClick = { performAction("香喷喷的软胶泡泡澡~", -3, 28, -4, 10, VowelShape.I) },
                backgroundColor = JellyPalette.SkyJelly,
                contentColor = JellyPalette.InkDeep,
                modifier = Modifier.weight(1f).testTag("ocpet_bath"),
            )
            JellyButton(
                text = "盖被休息",
                icon = Icons.Filled.Bedtime,
                onClick = { performAction("呼呼……充满能量啦！", -4, 0, 30, 8, VowelShape.U) },
                backgroundColor = JellyPalette.Periwinkle,
                modifier = Modifier.weight(1f).testTag("ocpet_sleep"),
            )
        }
    }
}

@Composable
private fun StatMeter(
    label: String,
    value: Int,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 4.dp))
        LinearProgressIndicator(
            progress = { value / 100f },
            color = color,
            trackColor = Color.White,
            modifier = Modifier.weight(1f).height(8.dp),
        )
        Text("$value%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
