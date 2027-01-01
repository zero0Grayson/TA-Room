package com.aistudio.occollection.games.oclife

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.model.OcOutfitConfig
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.shimeji.CozySittingOcRenderer
import com.aistudio.occollection.shimeji.OcAppearanceSpec
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.VowelShape
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OcDressupChallengeGameScreen(
    roomState: OcRoomState,
    highScore: Int,
    onApplyOutfitToOc: (OcOutfitConfig) -> Unit,
    onPlayClickSfx: () -> Unit,
    onPlaySuccessSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val themes =
        remember {
            listOf(
                Triple("深夜游戏宅主题", OcOutfitConfig("hair_jelly_bob", "top_hoodie_black", "bottom_pants_dark", "shoes_boots_night", "acc_cat_ears"), "黑夜连帽衫 + 软萌猫耳"),
                Triple("甜美莓果派对风", OcOutfitConfig("hair_twin_tails", "top_sailor_berry", "bottom_skirt_berry", "shoes_sneaker_berry", "acc_bunny_ears"), "草莓水手服 + 兔子软耳"),
                Triple("苏打星光露营装", OcOutfitConfig("hair_spiky_night", "top_hoodie_mint", "bottom_shorts_cream", "shoes_slipper_cat", "acc_star_clip"), "薄荷卫衣 + 星糖发卡"),
            )
        }

    var themeIdx by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf(roomState.outfit) }
    var score by remember { mutableIntStateOf(0) }
    var roundCount by remember { mutableIntStateOf(1) }
    var swayPhase by remember { mutableFloatStateOf(0f) }
    var runId by remember { mutableStateOf("dress_game_${System.currentTimeMillis()}") }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                    return@withFrameNanos
                }
                val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = ns
                swayPhase += dt * 3.5f
            }
        }
    }

    val currentTheme = themes[themeIdx]
    val target = currentTheme.second
    val appearance = remember(roomState.activeOcId, draft) { OcAppearanceSpec.fromOcId(roomState.activeOcId, draft) }

    fun evaluateSubmission() {
        var matchPoints = 0
        if (draft.hairId == target.hairId) matchPoints += 25
        if (draft.topId == target.topId) matchPoints += 30
        if (draft.bottomId == target.bottomId) matchPoints += 20
        if (draft.shoesId == target.shoesId) matchPoints += 15
        if (draft.accessoryId == target.accessoryId) matchPoints += 30
        score += matchPoints.coerceAtLeast(30)
        onApplyOutfitToOc(draft)
        onPlaySuccessSfx()
        onSubmitResult(score, runId)
        roundCount++
        themeIdx = (themeIdx + 1) % themes.size
    }

    fun restart() {
        score = 0
        roundCount = 1
        themeIdx = Random.nextInt(themes.size)
        runId = "dress_game_${System.currentTimeMillis()}"
        onPlayClickSfx()
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(JellyPalette.CreamCanvas)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("dressgame_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("OC 时尚搭配赛", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("第 $roundCount 轮 · 最高 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = ::restart, modifier = Modifier.testTag("dressgame_restart")) {
                Icon(Icons.Filled.Refresh, contentDescription = "重置")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.BerryPink.copy(alpha = 0.16f),
            accentColor = JellyPalette.BerryPink,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("本轮主题：${currentTheme.first}（推荐：${currentTheme.third}）", fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text("当前总评：$score 分 · 提交后也会直接穿在桌面角色身上！", fontSize = 11.sp, color = JellyPalette.InkSoft)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            ActiveOcCharacterCanvas(
                activeOcId = roomState.activeOcId,
                appearance = appearance,
                roomMascotStyle = roomState.roomMascotStyle,
                shimejiAnimState = ShimejiAnimState.STAND,
                vowel = VowelShape.A,
                isBlinking = false,
                swayPhase = swayPhase,
                singIntensity = 0.4f,
                facingRight = true,
                holdingConsole = false,
                showMusicNotes = false,
                earStyleId = roomState.earStyleId,
                modifier = Modifier.size(165.dp),
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("top_hoodie_black" to "黑夜卫衣", "top_hoodie_mint" to "薄荷卫衣", "top_sailor_berry" to "草莓水手", "top_star_hoodie" to "星空披风").forEach { (id, label) ->
                FilterChip(
                    selected = draft.topId == id,
                    onClick = { onPlayClickSfx(); draft = draft.copy(topId = id) },
                    label = { Text(label) },
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("acc_cat_ears" to "猫耳", "acc_bunny_ears" to "兔耳", "acc_star_clip" to "星卡", "acc_bat_pin" to "蝙蝠徽").forEach { (id, label) ->
                FilterChip(
                    selected = draft.accessoryId == id,
                    onClick = { onPlayClickSfx(); draft = draft.copy(accessoryId = id) },
                    label = { Text(label) },
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("hair_jelly_bob" to "碎发", "hair_spiky_night" to "翘毛", "hair_twin_tails" to "双马尾").forEach { (id, label) ->
                FilterChip(
                    selected = draft.hairId == id,
                    onClick = { onPlayClickSfx(); draft = draft.copy(hairId = id) },
                    label = { Text(label) },
                )
            }
        }

        JellyButton(
            text = "提交评分并穿戴展示！",
            icon = Icons.Filled.Check,
            onClick = ::evaluateSubmission,
            backgroundColor = JellyPalette.CoralButton,
            modifier = Modifier.fillMaxWidth().testTag("dressgame_submit"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OcRoomChallengeGameScreen(
    roomState: OcRoomState,
    highScore: Int,
    onApplyThemeToRoom: (wallpaperId: String, floorId: String) -> Unit,
    onPlayClickSfx: () -> Unit,
    onPlaySuccessSfx: () -> Unit,
    onSubmitResult: (score: Int, runId: String) -> Unit,
    onOpenFullRoom: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedWall by remember { mutableStateOf(roomState.wallpaperId) }
    var selectedFloor by remember { mutableStateOf(roomState.floorId) }
    var score by remember { mutableIntStateOf(0) }
    var orderIdx by remember { mutableIntStateOf(0) }
    var runId by remember { mutableStateOf("room_game_${System.currentTimeMillis()}") }

    val orders =
        remember {
            listOf(
                Triple("哥谭星空小屋委托", "wall_night_city", "floor_cozy_carpet"),
                Triple("草莓甜品茶室委托", "wall_strawberry", "floor_checker"),
                Triple("薄荷奶油书房委托", "wall_mint_grid", "floor_wood"),
            )
        }

    val curOrder = orders[orderIdx % orders.size]

    fun submitDesign() {
        var pts = 40
        if (selectedWall == curOrder.second) pts += 45
        if (selectedFloor == curOrder.third) pts += 45
        score += pts
        onApplyThemeToRoom(selectedWall, selectedFloor)
        onPlaySuccessSfx()
        onSubmitResult(score, runId)
        orderIdx++
    }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("roomgame_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("OC 房屋装修挑战", fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("装修分 $score · 最高 ${maxOf(highScore, score)}", style = MaterialTheme.typography.bodySmall, color = JellyPalette.InkSoft)
            }
            IconButton(onClick = onOpenFullRoom, modifier = Modifier.testTag("roomgame_open_room")) {
                Icon(Icons.Filled.Home, contentDescription = "自由小屋")
            }
        }

        JellyCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = JellyPalette.LemonJelly.copy(alpha = 0.25f),
            accentColor = JellyPalette.LemonJelly,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("当前装修委托：${curOrder.first}", fontWeight = FontWeight.Black)
                Text("提示：选择对应的墙纸与地板完成验收即可拿满分！", fontSize = 12.sp, color = JellyPalette.InkSoft)
            }
        }

        val wallPreviewColor =
            when (selectedWall) {
                "wall_strawberry" -> Color(0xFFFFDCE6)
                "wall_mint_grid" -> Color(0xFFD9F3EA)
                "wall_night_city" -> Color(0xFF283452)
                else -> Color(0xFFF6EBD9)
            }
        val floorPreviewColor =
            when (selectedFloor) {
                "floor_checker" -> Color(0xFFFFC1D0)
                "floor_wood" -> Color(0xFFDDB892)
                else -> Color(0xFFE5EDF9)
            }

        JellyCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            containerColor = wallPreviewColor,
            accentColor = JellyPalette.OutlineSoft,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(floorPreviewColor)
                            .padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "墙纸：$selectedWall · 地板：$selectedFloor",
                        fontWeight = FontWeight.Bold,
                        color = JellyPalette.InkDeep,
                    )
                }
            }
        }

        Text("选择墙纸主题", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("wall_night_city" to "夜巡星窗", "wall_strawberry" to "草莓甜心", "wall_mint_grid" to "薄荷格子", "wall_cream" to "奶油墙").forEach { (id, label) ->
                FilterChip(
                    selected = selectedWall == id,
                    onClick = { onPlayClickSfx(); selectedWall = id },
                    label = { Text(label) },
                )
            }
        }

        Text("选择地板地毯", fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("floor_cozy_carpet" to "软萌绒毯", "floor_checker" to "棋盘格", "floor_wood" to "暖木地板").forEach { (id, label) ->
                FilterChip(
                    selected = selectedFloor == id,
                    onClick = { onPlayClickSfx(); selectedFloor = id },
                    label = { Text(label) },
                )
            }
        }

        JellyButton(
            text = "提交装修方案并同步小屋",
            icon = Icons.Filled.Check,
            onClick = ::submitDesign,
            backgroundColor = JellyPalette.MintJelly,
            contentColor = JellyPalette.InkDeep,
            modifier = Modifier.fillMaxWidth().testTag("roomgame_submit"),
        )
    }
}
