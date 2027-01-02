package com.aistudio.occollection.ui.ocroom

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.OcArtImage
import com.aistudio.occollection.core.juice.JuiceCanvasOverlay
import com.aistudio.occollection.core.juice.JuiceParticleKind
import com.aistudio.occollection.core.juice.PixelConsolePalette
import com.aistudio.occollection.core.juice.PixelTriColorBar
import com.aistudio.occollection.core.juice.hardShadow
import com.aistudio.occollection.core.juice.pixelConsoleBackground
import com.aistudio.occollection.core.juice.rememberJuiceController
import com.aistudio.occollection.core.juice.triggerJuiceHaptic
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.model.RoomCatalogItem
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.CozySittingOcRenderer
import com.aistudio.occollection.shimeji.MicrophoneLipSyncEngine
import com.aistudio.occollection.shimeji.OcAppearanceSpec
import com.aistudio.occollection.shimeji.SharedLipSyncHub
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.ShimejiFrameRepositoryCache
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import com.aistudio.occollection.shimeji.SingingPetSpriteRepository
import com.aistudio.occollection.shimeji.VowelShape
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private object CottageColors {
    val CanvasCream = PixelConsolePalette.BodyBlack
    val CardWhite = PixelConsolePalette.PanelDark
    val HairlineBorder = PixelConsolePalette.HairlineDark
    val InkPrimary = PixelConsolePalette.InkWhite
    val InkSecondary = PixelConsolePalette.InkMuted
    val AccentPink = PixelConsolePalette.PixelRed
    val HeroAmber = PixelConsolePalette.PixelYellow
    val WoodPlankLight = Color(0xFFEBD0AC)
    val WoodPlankMid = Color(0xFFDFBE93)
    val WoodTrim = Color(0xFFA9744F)
    val Baseboard = Color(0xFFC59369)
}

private data class RoomFurnitureSpec(
    val id: String,
    val label: String,
    val drawableRes: Int,
    val worldXFrac: Float,
    val worldYFrac: Float,
    val walkXFrac: Float,
    val walkYFrac: Float,
    val sizeRatioOfStage: Float,
)

private val RoomFurnitureObjects =
    listOf(
        RoomFurnitureSpec(
            id = "bed",
            label = "温馨双人床",
            drawableRes = R.drawable.img_room_bed,
            worldXFrac = 0.20f,
            worldYFrac = 0.42f,
            walkXFrac = 0.22f,
            walkYFrac = 0.58f,
            sizeRatioOfStage = 0.32f,
        ),
        RoomFurnitureSpec(
            id = "wardrobe",
            label = "衣柜",
            drawableRes = R.drawable.img_room_wardrobe,
            worldXFrac = 0.45f,
            worldYFrac = 0.40f,
            walkXFrac = 0.45f,
            walkYFrac = 0.58f,
            sizeRatioOfStage = 0.32f,
        ),
        RoomFurnitureSpec(
            id = "computer",
            label = "电脑桌",
            drawableRes = R.drawable.img_room_computer,
            worldXFrac = 0.75f,
            worldYFrac = 0.42f,
            walkXFrac = 0.73f,
            walkYFrac = 0.58f,
            sizeRatioOfStage = 0.34f,
        ),
        RoomFurnitureSpec(
            id = "snacks",
            label = "零食盘",
            drawableRes = R.drawable.img_room_snacks,
            worldXFrac = 0.35f,
            worldYFrac = 0.72f,
            walkXFrac = 0.35f,
            walkYFrac = 0.72f,
            sizeRatioOfStage = 0.22f,
        ),
        RoomFurnitureSpec(
            id = "pet_bed",
            label = "宠物窝",
            drawableRes = R.drawable.img_room_pet_cushion,
            worldXFrac = 0.65f,
            worldYFrac = 0.72f,
            walkXFrac = 0.65f,
            walkYFrac = 0.72f,
            sizeRatioOfStage = 0.24f,
        ),
    )

private const val WORLD_SCALE_X = 1.78f
private const val WORLD_SCALE_Y = 1.34f

/**
 * Interactive Stardew-style OC Room:
 * - Centered 1:1 square viewport showing a larger scrollable room world with smooth camera tracking
 * - Pure transparent furniture sprites inside the room (computer, wardrobe, pet cushion shop, snacks)
 * - Above square: Mood + Satiety + "Shimeji小人 / 换装小人" toggle
 * - Above OC's head: Floating dialogue speech bubble
 * - Below square: 360-degree draggable directional wheel (`方向转盘`) + clean `◀ name ▶` role switcher
 */
@Composable
fun OcRoomScreen(
    state: CollectionState,
    assetRefreshTick: Int = 0,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onRenameRole: (String, String) -> Unit = { _, _ -> },
    onOpenWardrobe: () -> Unit,
    onOpenGame: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onNotify: (String) -> Unit = {},
    onPlayJellyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val room = state.ocRoomState
    val allCharacters =
        remember(state.customOcRoles, state.roleCustomNames) {
            GameRegistry.allCharacters(state)
        }
    val stageRoleId =
        if (allCharacters.any { it.id == room.activeOcId }) {
            room.activeOcId
        } else {
            ShimejiRoleIds.ROLE_A
        }
    val activeOc = allCharacters.find { it.id == stageRoleId } ?: allCharacters.first()
    val currentRoleIndex = allCharacters.indexOfFirst { it.id == stageRoleId }.coerceAtLeast(0)

    val isSingingStyle = room.roomMascotStyle == "singing"

    var windowMode by remember { mutableStateOf(RoomWindowMode.ROOM) }
    var showRoleDropdown by remember { mutableStateOf(false) }

    var showComputerModal by remember { mutableStateOf(false) }
    var showShopModal by remember { mutableStateOf(false) }
    var showBedModal by remember { mutableStateOf(false) }
    var showWindowModal by remember { mutableStateOf(false) }
    var showDisplayModal by remember { mutableStateOf(false) }
    var showFishTankModal by remember { mutableStateOf(false) }
    var showStorageModal by remember { mutableStateOf(false) }
    var showPetsModal by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showStarDialog by remember { mutableStateOf(false) }

    val micPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) {
                onUpdateRoom {
                    it.copy(
                        roomMascotStyle = "singing",
                        roomMicLipSyncEnabled = true,
                        roomSingingEnabled = false,
                    )
                }
                onNotify("麦克风对口型已开启！对着手机说话角色会实时张嘴（已自动关闭唱歌模式）")
            } else {
                onNotify("需要麦克风权限才能开启实时说话对口型")
            }
        }

    val frameRepo =
        remember(context, stageRoleId, assetRefreshTick) {
            ShimejiFrameRepositoryCache.get(context, stageRoleId)
        }
    val frameBitmapCache = remember(stageRoleId, assetRefreshTick) { mutableMapOf<Int, ImageBitmap>() }

    val roleQuotes =
        remember(room.customQuotesByRole, stageRoleId, activeOc) {
            room.customQuotesByRole[stageRoleId]?.filter { it.isNotBlank() }.orEmpty().ifEmpty { activeOc.quoteList }
        }
    var currentDialogue by remember(stageRoleId) { mutableStateOf(roleQuotes.firstOrNull() ?: "今天也要一起玩呀！") }
    var speechIndex by remember { mutableIntStateOf(0) }
    var showSpeechToast by remember { mutableStateOf(true) }

    val juice = rememberJuiceController()
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    var stageOrigin by remember { mutableStateOf(Offset.Zero) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }

    var mascot by remember { mutableStateOf(LivingRoomMascotState()) }
    var joystickDir by remember { mutableStateOf(Offset.Zero) }
    var camX by remember { mutableFloatStateOf(0f) }
    var camY by remember { mutableFloatStateOf(0f) }
    var activeVowel by remember { mutableStateOf(VowelShape.CLOSED) }
    var singIntensity by remember { mutableFloatStateOf(0f) }

    // Dragging snack overlay state (in stage-local pixels)
    var draggingSnack by remember { mutableStateOf<RoomCatalogItem?>(null) }
    var draggingSnackPosPx by remember { mutableStateOf(Offset.Zero) }

    val squashX = remember { Animatable(1f) }
    val squashY = remember { Animatable(1f) }
    var flashAlpha by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    val inf = rememberInfiniteTransition(label = "cottageBreath")
    val breathScale by inf.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.018f,
        animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Reverse),
        label = "breathScale",
    )

    val singingCaptureActive = isSingingStyle && room.roomSingingEnabled && !room.roomMicLipSyncEnabled
    val micCaptureActive = isSingingStyle && room.roomMicLipSyncEnabled && !room.roomSingingEnabled

    DisposableEffect(singingCaptureActive) {
        if (singingCaptureActive) {
            SharedLipSyncHub.acquire(context)
            SharedLipSyncHub.setCaptureEnabled(true)
            SharedLipSyncHub.tryAttachVisualizer()
        }
        onDispose {
            if (singingCaptureActive) {
                SharedLipSyncHub.release()
            }
        }
    }

    DisposableEffect(micCaptureActive) {
        if (micCaptureActive) {
            val started = MicrophoneLipSyncEngine.start(context)
            if (!started) {
                onUpdateRoom { it.copy(roomMicLipSyncEnabled = false) }
            }
        }
        onDispose {
            if (micCaptureActive) {
                MicrophoneLipSyncEngine.stop()
            }
        }
    }

    val customIdleIds =
        remember(state.customShimejiIdleActions, stageRoleId, assetRefreshTick) {
            state.customShimejiIdleActions
                .filter { it.roleId == stageRoleId && frameRepo.getCustomIdleFrames(it.id).isNotEmpty() }
                .map { it.id }
        }
    val latestCustomIdleIds by rememberUpdatedState(customIdleIds)
    val latestSingingCapture by rememberUpdatedState(singingCaptureActive)
    val latestMicCapture by rememberUpdatedState(micCaptureActive)
    val latestJoystick by rememberUpdatedState(joystickDir)
    val tableSnacks =
        remember(room.activeTableSnackIds) {
            room.activeTableSnackIds.mapNotNull { id -> GameRegistry.roomSnackCatalog.find { it.id == id } }
                .ifEmpty { listOf(GameRegistry.roomSnackCatalog.first()) }
        }
    val latestTableSnacks by rememberUpdatedState(tableSnacks)

    fun triggerOcReaction(
        dialogueText: String? = null,
        floatLabel: String = "+2 ♥",
        floatColor: Color = CottageColors.AccentPink,
        tapRootPos: Offset? = null,
    ) {
        triggerJuiceHaptic(context, 15L)
        mascot = LivingRoomMascotStepper.triggerHappyHop(mascot, symbol = "❤")
        scope.launch {
            flashAlpha = 0.35f
            squashX.snapTo(1.22f)
            squashY.snapTo(0.80f)
            delay(70L)
            flashAlpha = 0f
            launch { squashX.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 480f)) }
            launch { squashY.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 480f)) }
        }
        val stW = stageSize.width.toFloat().coerceAtLeast(1f)
        val stH = stageSize.height.toFloat().coerceAtLeast(1f)
        val wW = stW * WORLD_SCALE_X
        val wH = stH * WORLD_SCALE_Y
        val spawnPos =
            tapRootPos?.let { it - rootOffset }
                ?: Offset(
                    x = stageOrigin.x - rootOffset.x + (wW * mascot.xFrac - camX),
                    y = stageOrigin.y - rootOffset.y + (wH * mascot.yFrac - camY - stH * 0.14f),
                )
        juice.spawnParticles(
            x = spawnPos.x,
            y = spawnPos.y,
            color = floatColor,
            count = 8,
            kind = JuiceParticleKind.HEART,
            palette = listOf(CottageColors.AccentPink, CottageColors.HeroAmber, Color(0xFF7CB7FF), Color(0xFF6CD9A9)),
        )
        juice.registerComboHit(spawnPos.x, spawnPos.y - 20f, floatLabel, floatColor)

        if (dialogueText != null) {
            currentDialogue = dialogueText
        } else if (roleQuotes.isNotEmpty()) {
            speechIndex = (speechIndex + 1) % roleQuotes.size
            currentDialogue = roleQuotes[speechIndex]
        }
        showSpeechToast = true
    }

    fun eatSnack(snack: RoomCatalogItem) {
        onPlayJellyClick()
        onUpdateRoom { cur ->
            val nextXp = cur.currentXp + 20
            cur.copy(
                affinity = cur.affinity + snack.affinityBoost,
                mood = (cur.mood + snack.moodBoost).coerceAtMost(100),
                satiety = (cur.satiety + snack.satietyBoost).coerceAtMost(100),
                currentXp = if (nextXp >= cur.maxXp) nextXp - cur.maxXp else nextXp,
                level = if (nextXp >= cur.maxXp) cur.level + 1 else cur.level,
                dailyRoomInteractCount = cur.dailyRoomInteractCount + 1,
            )
        }
        triggerOcReaction(
            dialogueText = "好好吃！${snack.emoji} ${snack.label}真甜~",
            floatLabel = "+${snack.moodBoost} 心情",
            floatColor = CottageColors.AccentPink,
        )
    }

    fun openFurnitureAction(furnitureId: String) {
        onPlayJellyClick()
        when (furnitureId) {
            "bed" -> showBedModal = true
            "wardrobe" -> onOpenWardrobe()
            "window" -> showWindowModal = true
            "fish_tank" -> showFishTankModal = true
            "shop" -> showShopModal = true
            "computer" -> windowMode = RoomWindowMode.COMPUTER_HOME
            "snacks" -> {
                val snack = latestTableSnacks.firstOrNull() ?: GameRegistry.roomSnackCatalog.first()
                eatSnack(snack)
            }
            "display_case" -> showDisplayModal = true
            "storage_box" -> showStorageModal = true
            "pet_bed" -> showPetsModal = true
        }
    }

    // 60fps simulation, joystick movement, furniture/snack arrival, & Stardew camera tracking
    LaunchedEffect(stageRoleId) {
        var lastNs = 0L
        var camInitialized = false
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    val stepped =
                        LivingRoomMascotStepper.step(
                            state = mascot,
                            dt = dt,
                            customIdleIds = latestCustomIdleIds,
                            joystickDir = latestJoystick,
                        )
                    mascot = stepped
                    if (stepped.arrivedSnackId != null) {
                        val eaten = GameRegistry.roomSnackCatalog.find { it.id == stepped.arrivedSnackId }
                        if (eaten != null) eatSnack(eaten)
                    } else if (stepped.arrivedFurnitureId != null) {
                        openFurnitureAction(stepped.arrivedFurnitureId)
                    }

                    val stW = stageSize.width.toFloat()
                    val stH = stageSize.height.toFloat()
                    if (stW > 1f && stH > 1f) {
                        val worldW = stW * WORLD_SCALE_X
                        val worldH = stH * WORLD_SCALE_Y
                        val targetCamX = (worldW * stepped.xFrac - stW * 0.50f).coerceIn(0f, (worldW - stW).coerceAtLeast(0f))
                        val targetCamY = (worldH * stepped.yFrac - stH * 0.64f).coerceIn(0f, (worldH - stH).coerceAtLeast(0f))
                        if (!camInitialized) {
                            camX = targetCamX
                            camY = targetCamY
                            camInitialized = true
                        } else {
                            val lerpFactor = (dt * 7.5f).coerceIn(0.05f, 0.45f)
                            camX += (targetCamX - camX) * lerpFactor
                            camY += (targetCamY - camY) * lerpFactor
                        }
                    }

                    if (latestMicCapture) {
                        val s = MicrophoneLipSyncEngine.sample()
                        activeVowel = s.vowel
                        singIntensity = s.intensity
                    } else if (latestSingingCapture) {
                        val s = SharedLipSyncHub.sample(ns / 1_000_000_000f, 1.0f, true)
                        activeVowel = s.vowel
                        singIntensity = s.intensity
                    } else {
                        activeVowel = VowelShape.CLOSED
                        singIntensity = 0f
                    }
                }
                lastNs = ns
            }
        }
    }

    val ocBlinking = (mascot.animTimerSec % 4.4f) > 4.24f

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .pixelConsoleBackground()
                .navigationBarsPadding()
                .onGloballyPositioned { rootOffset = it.positionInRoot() },
    ) {
        OcArtImage(
            resId = R.drawable.img_pixel_console_shell,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.24f },
        )

        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            val squareSideDp = minOf(maxWidth, (maxHeight - 294.dp).coerceAtLeast(204.dp))

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // ================= 1. TOP BAR (角色名 [切换 ▾] | [代币 ⭐] [齿轮 ⚙️]) =================
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = activeOc.name,
                                fontSize = 18.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = PixelConsolePalette.InkWhite,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .widthIn(max = 132.dp)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable {
                                            onPlayJellyClick()
                                            showRenameDialog = true
                                        }.padding(vertical = 10.dp)
                                        .testTag("room_top_role_name"),
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PixelConsolePalette.PanelDark,
                                border = BorderStroke(1.6.dp, PixelConsolePalette.PixelBlue),
                                modifier =
                                    Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            onPlayJellyClick()
                                            showRoleDropdown = true
                                        }.testTag("room_role_switch_dropdown_btn"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "切换",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PixelConsolePalette.InkWhite,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Icon(
                                        Icons.Filled.ArrowDropDown,
                                        contentDescription = "切换角色",
                                        tint = PixelConsolePalette.PixelBlue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = showRoleDropdown,
                            onDismissRequest = { showRoleDropdown = false },
                            modifier = Modifier.background(PixelConsolePalette.ConsoleMatte),
                        ) {
                            allCharacters.forEach { character ->
                                val selected = character.id == stageRoleId
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (selected) "✓ ${character.name}" else character.name,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) PixelConsolePalette.PixelYellow else PixelConsolePalette.InkWhite,
                                        )
                                    },
                                    onClick = {
                                        onPlayJellyClick()
                                        showRoleDropdown = false
                                        onUpdateRoom { it.copy(activeOcId = character.id, ocName = character.name) }
                                        mascot = LivingRoomMascotStepper.triggerHappyHop(mascot, "♪")
                                    },
                                )
                            }
                            HorizontalDivider(color = PixelConsolePalette.HairlineDark)
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = null,
                                        tint = PixelConsolePalette.PixelBlue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = { Text("修改当前角色名", color = PixelConsolePalette.InkWhite) },
                                onClick = {
                                    onPlayJellyClick()
                                    showRoleDropdown = false
                                    showRenameDialog = true
                                },
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PixelConsolePalette.PanelDark,
                            border = BorderStroke(1.6.dp, PixelConsolePalette.PixelYellow),
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        showStarDialog = true
                                    }.testTag("room_star_badge"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.Star, contentDescription = "代币星星糖", tint = PixelConsolePalette.PixelYellow, modifier = Modifier.size(17.dp))
                                Text(
                                    text = "${room.starCount}",
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = PixelConsolePalette.InkWhite,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Icon(Icons.Filled.Add, contentDescription = "每日签到", tint = PixelConsolePalette.PixelBlue, modifier = Modifier.size(15.dp))
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PixelConsolePalette.PanelDark,
                            border = BorderStroke(1.6.dp, PixelConsolePalette.PixelRed),
                            modifier =
                                Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        onOpenSettings()
                                    }.testTag("room_top_settings_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "设置",
                                    tint = PixelConsolePalette.InkWhite,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }

                // ================= 2. SUB-TOP BAR ([状态栏] | [一些按钮]) =================
                Row(
                    modifier = Modifier.width(squareSideDp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Left: [状态栏]
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PixelConsolePalette.PanelDark,
                        border = BorderStroke(1.6.dp, PixelConsolePalette.PixelBlue),
                        modifier =
                            Modifier
                                .weight(1.08f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("room_status_bar"),
                    ) {
                        Column {
                            PixelTriColorBar(heightDp = 3.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .background(PixelConsolePalette.PixelYellow, RoundedCornerShape(3.dp))
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text(
                                            text = "Lv.${room.level}",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            color = PixelConsolePalette.BodyBlack,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    val pct = (room.currentXp.toFloat() / room.maxXp.toFloat()).coerceIn(0f, 1f)
                                    Box(
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(PixelConsolePalette.ScreenVoid),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth(pct)
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(PixelConsolePalette.PixelRed),
                                        )
                                    }
                                }
                                Text(
                                    text = "心情 ${room.mood} · 饱食 ${room.satiety}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PixelConsolePalette.PixelBlue,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Right: [一些按钮] (形态切换 + 始终可见且互斥的唱歌/麦克风开关)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PixelConsolePalette.PanelDark,
                        border = BorderStroke(1.6.dp, PixelConsolePalette.PixelRed),
                        modifier =
                            Modifier
                                .weight(1.0f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("room_action_buttons_box"),
                    ) {
                        Column {
                            PixelTriColorBar(heightDp = 3.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = if (isSingingStyle) PixelConsolePalette.PixelYellow else PixelConsolePalette.PanelElevated,
                                    border = BorderStroke(1.dp, if (isSingingStyle) PixelConsolePalette.PixelYellow else PixelConsolePalette.HairlineDark),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 44.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .clickable {
                                                onPlayJellyClick()
                                                val next = if (isSingingStyle) "shimeji" else "singing"
                                                onUpdateRoom { it.copy(roomMascotStyle = next) }
                                            }.testTag("room_toggle_preview_mode"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    ) {
                                        Text(
                                            text = if (isSingingStyle) "唱歌宠" else "Shimeji",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            color = if (isSingingStyle) PixelConsolePalette.BodyBlack else PixelConsolePalette.InkWhite,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }

                                // Music Singing Toggle (mutually exclusive with Microphone)
                                val singingOn = isSingingStyle && room.roomSingingEnabled && !room.roomMicLipSyncEnabled
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = if (singingOn) Color(0xFF3A1220) else PixelConsolePalette.PanelElevated,
                                    border =
                                        BorderStroke(
                                            1.2.dp,
                                            if (singingOn) PixelConsolePalette.PixelRed else PixelConsolePalette.HairlineDark,
                                        ),
                                    modifier =
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .clickable {
                                                onPlayJellyClick()
                                                onUpdateRoom { cur ->
                                                    val enableSing = !(cur.roomMascotStyle == "singing" && cur.roomSingingEnabled && !cur.roomMicLipSyncEnabled)
                                                    cur.copy(
                                                        roomMascotStyle = if (enableSing) "singing" else cur.roomMascotStyle,
                                                        roomSingingEnabled = enableSing,
                                                        roomMicLipSyncEnabled = if (enableSing) false else cur.roomMicLipSyncEnabled,
                                                    )
                                                }
                                            }.testTag("room_singing_toggle"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.MusicNote,
                                            contentDescription = "唱歌对口型",
                                            tint = if (singingOn) PixelConsolePalette.PixelRed else PixelConsolePalette.InkMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Microphone Lip-Sync Toggle (always reachable; auto-switches to singing style & mutually exclusive with Music Singing)
                                val micOn = isSingingStyle && room.roomMicLipSyncEnabled && !room.roomSingingEnabled
                                val micPulse = micOn && singIntensity > 0.05f
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = if (micOn) Color(0xFF0E293D) else PixelConsolePalette.PanelElevated,
                                    border =
                                        BorderStroke(
                                            1.2.dp,
                                            if (micOn) PixelConsolePalette.PixelBlue else PixelConsolePalette.HairlineDark,
                                        ),
                                    modifier =
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .clickable {
                                                onPlayJellyClick()
                                                if (micOn) {
                                                    onUpdateRoom { it.copy(roomMicLipSyncEnabled = false) }
                                                    onNotify("麦克风对口型已关闭")
                                                } else if (MicrophoneLipSyncEngine.hasRecordPermission(context)) {
                                                    onUpdateRoom {
                                                        it.copy(
                                                            roomMascotStyle = "singing",
                                                            roomMicLipSyncEnabled = true,
                                                            roomSingingEnabled = false,
                                                        )
                                                    }
                                                    onNotify("麦克风对口型已开启！对着手机说话角色会张嘴")
                                                } else {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }.testTag("room_mic_toggle"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (micOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                            contentDescription = "麦克风对口型",
                                            tint =
                                                when {
                                                    micPulse -> PixelConsolePalette.PixelGreen
                                                    micOn -> PixelConsolePalette.PixelBlue
                                                    else -> PixelConsolePalette.InkMuted
                                                },
                                            modifier = Modifier.size(18.dp),
                                        )
                                        if (micOn) {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(3.dp)
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (micPulse) PixelConsolePalette.PixelGreen else PixelConsolePalette.PixelBlue),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ================= 3. CENTER WINDOW (Pixel Console Bezel around Room OR Computer) =================
                if (windowMode != RoomWindowMode.ROOM) {
                    RoomComputerMonitorView(
                        mode = windowMode,
                        onBackToRoom = { windowMode = RoomWindowMode.ROOM },
                        onBackToComputerHome = { windowMode = RoomWindowMode.COMPUTER_HOME },
                        onOpenShopping = { showShopModal = true },
                        onOpenGameList = { windowMode = RoomWindowMode.COMPUTER_GAMES },
                        onSelectGame = onOpenGame,
                        onPlayJellyClick = onPlayJellyClick,
                        modifier = Modifier.size(squareSideDp),
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PixelConsolePalette.ConsoleMatte,
                        border = BorderStroke(2.5.dp, PixelConsolePalette.PixelBlue),
                        modifier =
                            Modifier
                                .size(squareSideDp)
                                .hardShadow(4.dp, 4.dp, PixelConsolePalette.PureBlack, 10.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Top retro handheld bezel strip
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .background(PixelConsolePalette.BodyBlack)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (micCaptureActive) PixelConsolePalette.PixelGreen else PixelConsolePalette.PixelRed),
                                    )
                                    Text(
                                        text = if (micCaptureActive) "MIC LIVE // 说话对口型" else "OC-DECK // 像素小屋",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = if (micCaptureActive) PixelConsolePalette.PixelGreen else PixelConsolePalette.InkMuted,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Box(modifier = Modifier.size(10.dp, 5.dp).background(PixelConsolePalette.PixelBlue))
                                    Box(modifier = Modifier.size(10.dp, 5.dp).background(PixelConsolePalette.PixelRed))
                                    Box(modifier = Modifier.size(10.dp, 5.dp).background(PixelConsolePalette.PixelYellow))
                                }
                            }

                            BoxWithConstraints(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .onGloballyPositioned {
                                            stageOrigin = it.positionInRoot()
                                            stageSize = it.size
                                        }.pointerInput(stageRoleId, roleQuotes, room.activeTableSnackIds) {
                                detectTapGestures { localPos ->
                                    val stW = size.width.toFloat().coerceAtLeast(1f)
                                    val stH = size.height.toFloat().coerceAtLeast(1f)
                                    val wW = stW * WORLD_SCALE_X
                                    val wH = stH * WORLD_SCALE_Y
                                    val worldPx = localPos.x + camX
                                    val worldPy = localPos.y + camY
                                    val worldXf = worldPx / wW
                                    val worldYf = worldPy / wH

                                    // 1. Check OC hit
                                    val charCenterPx = wW * mascot.xFrac
                                    val charCenterPy = wH * (mascot.yFrac - mascot.hopOffsetNorm) - stW * 0.14f
                                    if (abs(worldPx - charCenterPx) < stW * 0.16f && abs(worldPy - charCenterPy) < stW * 0.18f) {
                                        onPlayJellyClick()
                                        triggerOcReaction(tapRootPos = stageOrigin + localPos)
                                        onUpdateRoom { cur ->
                                            val nextXp = cur.currentXp + 15
                                            cur.copy(
                                                affinity = cur.affinity + 2,
                                                currentXp = if (nextXp >= cur.maxXp) nextXp - cur.maxXp else nextXp,
                                                level = if (nextXp >= cur.maxXp) cur.level + 1 else cur.level,
                                                mood = (cur.mood + 5).coerceAtMost(100),
                                                dailyRoomInteractCount = cur.dailyRoomInteractCount + 1,
                                            )
                                        }
                                        return@detectTapGestures
                                    }

                                    // 2. Check transparent furniture sprites
                                    val hitFurniture =
                                        RoomFurnitureObjects.firstOrNull { furn ->
                                            val fx = wW * furn.worldXFrac
                                            val fy = wH * furn.worldYFrac
                                            val halfHit = stW * furn.sizeRatioOfStage * 0.48f
                                            abs(worldPx - fx) <= halfHit && abs(worldPy - fy) <= halfHit
                                        }
                                    if (hitFurniture != null) {
                                        onPlayJellyClick()
                                        val distToFurn = hypot((mascot.xFrac - hitFurniture.walkXFrac).toDouble(), (mascot.yFrac - hitFurniture.walkYFrac).toDouble())
                                        if (distToFurn < 0.09) {
                                            openFurnitureAction(hitFurniture.id)
                                        } else {
                                            mascot =
                                                LivingRoomMascotStepper.walkToFloorPoint(
                                                    state = mascot,
                                                    xFrac = hitFurniture.walkXFrac,
                                                    yFrac = hitFurniture.walkYFrac,
                                                    furnitureId = hitFurniture.id,
                                                )
                                        }
                                        return@detectTapGestures
                                    }

                                    // 3. Walk to floor point (`点哪走哪`)
                                    if (worldYf >= 0.46f) {
                                        onPlayJellyClick()
                                        mascot = LivingRoomMascotStepper.walkToFloorPoint(mascot, worldXf, worldYf)
                                    }
                                }
                            },
                ) {
                    val stageW = with(density) { maxWidth.toPx() }
                    val stageH = with(density) { maxHeight.toPx() }
                    val worldW = stageW * WORLD_SCALE_X
                    val worldH = stageH * WORLD_SCALE_Y
                    val petSizePx = stageW * 0.30f
                    val petSizeDp = with(density) { petSizePx.toDp() }

                    // Layered Stardew-style cozy room canvas scrolled by camera (-camX, -camY)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        translate(left = -camX, top = -camY) {
                            drawStardewCottageWorld(
                                worldW = worldW,
                                worldH = worldH,
                                wallpaperId = room.wallpaperId,
                            )

                            mascot.floorRipplePos?.let { rPos ->
                                val t = (mascot.floorRippleAgeSec / 0.65f).coerceIn(0f, 1f)
                                val cx = worldW * rPos.x
                                val cy = worldH * rPos.y
                                drawOval(
                                    color = Color.White.copy(alpha = (1f - t) * 0.8f),
                                    topLeft = Offset(cx - 12f - t * 28f, cy - 5f - t * 10f),
                                    size = Size(24f + t * 56f, 10f + t * 20f),
                                    style = Stroke(width = 2.5f),
                                )
                            }

                            // Soft contact shadow directly under OC's feet
                            val shadowScale = (1f - mascot.hopOffsetNorm * 2.2f).coerceIn(0.45f, 1f)
                            val shadowW = petSizePx * 0.46f * shadowScale
                            val shadowH = petSizePx * 0.11f * shadowScale
                            val sx = worldW * mascot.xFrac - shadowW * 0.5f
                            val sy = worldH * mascot.yFrac - shadowH * 0.45f
                            drawOval(
                                color = Color(0xFF1F2433).copy(alpha = 0.22f * shadowScale),
                                topLeft = Offset(sx, sy),
                                size = Size(shadowW, shadowH),
                            )
                        }
                    }

                    // Pure transparent furniture sprites placed inside the scrolling virtual world (NO card/badge boxes)
                    RoomFurnitureObjects.forEach { furn ->
                        val furnSizePx = stageW * furn.sizeRatioOfStage
                        val furnSizeDp = with(density) { furnSizePx.toDp() }
                        val screenX = worldW * furn.worldXFrac - camX - furnSizePx * 0.5f
                        val screenY = worldH * furn.worldYFrac - camY - furnSizePx * 0.5f
                        Image(
                            painter = painterResource(id = furn.drawableRes),
                            contentDescription = furn.label,
                            contentScale = ContentScale.Fit,
                            modifier =
                                Modifier
                                    .offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) }
                                    .size(furnSizeDp)
                                    .testTag("room_hotspot_${furn.id}"),
                        )
                    }

                    // Draggable transparent snack items floating right beside the snack tray (worldXFrac=0.35, worldYFrac=0.72)
                    val snackAnchorX = worldW * 0.35f - camX
                    val snackAnchorY = worldH * 0.72f - camY - stageW * 0.12f
                    Row(
                        modifier =
                            Modifier.offset {
                                IntOffset(
                                    (snackAnchorX - 42f).roundToInt(),
                                    (snackAnchorY - 24f).roundToInt(),
                                )
                            },
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        tableSnacks.take(3).forEach { snack ->
                            var itemOrigin by remember { mutableStateOf(Offset.Zero) }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(36.dp)
                                        .onGloballyPositioned { itemOrigin = it.positionInRoot() }
                                        .pointerInput(snack.id, stageW, stageH, mascot.xFrac, mascot.yFrac, camX, camY) {
                                            detectDragGestures(
                                                onDragStart = { startOffset ->
                                                    draggingSnack = snack
                                                    draggingSnackPosPx = (itemOrigin - stageOrigin) + startOffset
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    draggingSnackPosPx += dragAmount
                                                },
                                                onDragEnd = {
                                                    val dropped = draggingSnack
                                                    val dropWorldXf = (draggingSnackPosPx.x + camX) / worldW.coerceAtLeast(1f)
                                                    val dropWorldYf = (draggingSnackPosPx.y + camY) / worldH.coerceAtLeast(1f)
                                                    draggingSnack = null
                                                    if (dropped != null) {
                                                        val charY = mascot.yFrac - 0.12f - mascot.hopOffsetNorm
                                                        val d = hypot((dropWorldXf - mascot.xFrac).toDouble(), (dropWorldYf - charY).toDouble())
                                                        if (d < 0.22) {
                                                            eatSnack(dropped)
                                                        }
                                                    }
                                                },
                                                onDragCancel = { draggingSnack = null },
                                            )
                                        }.testTag("room_snack_${snack.id}"),
                            ) {
                                Text(text = snack.emoji, fontSize = 18.sp)
                            }
                        }
                    }

                    // Live transparent OC character in world space -> screen space
                    val feetScreenX = worldW * mascot.xFrac - camX
                    val feetScreenY = worldH * (mascot.yFrac - mascot.hopOffsetNorm) - camY
                    val landScaleX = 1f + sin(mascot.landSquash * 3.14f) * 0.14f
                    val landScaleY = 1f - sin(mascot.landSquash * 3.14f) * 0.12f

                    Box(
                        modifier =
                            Modifier
                                .offset {
                                    IntOffset(
                                        (feetScreenX - petSizePx * 0.5f).roundToInt(),
                                        (feetScreenY - petSizePx * 0.94f).roundToInt(),
                                    )
                                }.size(petSizeDp)
                                .graphicsLayer {
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.94f)
                                    scaleX = breathScale * squashX.value * landScaleX
                                    scaleY = breathScale * squashY.value * landScaleY
                                }.testTag("room_oc_character_tap_target"),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (isSingingStyle) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawIntoCanvas { canvas ->
                                    val drawn =
                                        SingingPetSpriteRepository.draw(
                                            context = context,
                                            canvas = canvas.nativeCanvas,
                                            width = size.width,
                                            height = size.height,
                                            roleId = stageRoleId,
                                            vowel = activeVowel,
                                            isBlinking = ocBlinking,
                                            swayPhase = mascot.animTimerSec * 2.4f,
                                            singIntensity = singIntensity,
                                            facingRight = mascot.facingRight,
                                            showMusicNotes = singingCaptureActive || micCaptureActive,
                                            bounceStrength = 0.55f,
                                            earStyleId = room.earStyleId,
                                        )
                                    if (!drawn && stageRoleId != ShimejiRoleIds.ROLE_A) {
                                        val appearance =
                                            OcAppearanceSpec(
                                                activeOcId = stageRoleId,
                                                hairColorInt = activeOc.hairColorHex.toInt(),
                                                primaryColorInt = activeOc.primaryColorHex.toInt(),
                                                accentColorInt = activeOc.accentColorHex.toInt(),
                                                outfit = room.outfit,
                                            )
                                        CozySittingOcRenderer.draw(
                                            canvas = canvas.nativeCanvas,
                                            width = size.width,
                                            height = size.height,
                                            appearance = appearance,
                                            vowel = activeVowel,
                                            isBlinking = ocBlinking,
                                            swayPhase = mascot.animTimerSec * 2.4f,
                                            singIntensity = singIntensity,
                                            facingRight = mascot.facingRight,
                                            holdingConsole = false,
                                            showMusicNotes = singingCaptureActive || micCaptureActive,
                                        )
                                    }
                                }
                            }
                        } else {
                            val customFrames =
                                if (mascot.behavior == LivingRoomBehavior.CUSTOM_IDLE) {
                                    frameRepo.getCustomIdleFrames(mascot.activeCustomIdleId)
                                } else {
                                    emptyList()
                                }
                            val frames =
                                customFrames.ifEmpty {
                                    frameRepo.getSpriteFrames(mascot.mappedShimejiState)
                                }
                            val fallbackFrames = if (frames.isNotEmpty()) frames else frameRepo.getSpriteFrames(ShimejiAnimState.STAND)
                            if (fallbackFrames.isNotEmpty()) {
                                val fps = if (mascot.behavior == LivingRoomBehavior.STROLL || customFrames.isNotEmpty()) 6f else 2.2f
                                val idx = ((mascot.animTimerSec * fps).toInt()) % fallbackFrames.size
                                val sprite = fallbackFrames[idx]
                                val img =
                                    frameBitmapCache.getOrPut(System.identityHashCode(sprite.bitmap)) {
                                        sprite.bitmap.asImageBitmap()
                                    }
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val rect = sprite.contentRect
                                    val bw = sprite.bitmap.width.toFloat().coerceAtLeast(1f)
                                    val bh = sprite.bitmap.height.toFloat().coerceAtLeast(1f)
                                    val contentBottomFrac = rect.bottom.toFloat() / bh
                                    val fitScale = minOf(size.width / bw, size.height / bh)
                                    val dstW = bw * fitScale
                                    val dstH = bh * fitScale
                                    val left = (size.width - dstW) * 0.5f
                                    val top = size.height * 0.94f - dstH * contentBottomFrac
                                    scale(
                                        scaleX = if (mascot.facingRight) -1f else 1f,
                                        scaleY = 1f,
                                        pivot = Offset(size.width * 0.5f, size.height * 0.5f),
                                    ) {
                                        drawImage(
                                            image = img,
                                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                            dstSize = IntSize(dstW.roundToInt(), dstH.roundToInt()),
                                            alpha = 1f - flashAlpha * 0.25f,
                                        )
                                    }
                                }
                            } else {
                                val appearance =
                                    remember(stageRoleId, activeOc, room.outfit) {
                                        OcAppearanceSpec(
                                            activeOcId = stageRoleId,
                                            hairColorInt = activeOc.hairColorHex.toInt(),
                                            primaryColorInt = activeOc.primaryColorHex.toInt(),
                                            accentColorInt = activeOc.accentColorHex.toInt(),
                                            outfit = room.outfit,
                                        )
                                    }
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawIntoCanvas { canvas ->
                                        val drawn =
                                            SingingPetSpriteRepository.draw(
                                                context = context,
                                                canvas = canvas.nativeCanvas,
                                                width = size.width,
                                                height = size.height,
                                                roleId = stageRoleId,
                                                vowel = VowelShape.CLOSED,
                                                isBlinking = ocBlinking,
                                                swayPhase = mascot.animTimerSec * 2.2f,
                                                singIntensity = 0f,
                                                facingRight = mascot.facingRight,
                                                showMusicNotes = false,
                                                bounceStrength = 0.45f,
                                                earStyleId = room.earStyleId,
                                            )
                                        if (!drawn) {
                                            CozySittingOcRenderer.draw(
                                                canvas = canvas.nativeCanvas,
                                                width = size.width,
                                                height = size.height,
                                                appearance = appearance,
                                                vowel = VowelShape.CLOSED,
                                                isBlinking = ocBlinking,
                                                swayPhase = mascot.animTimerSec * 2.2f,
                                                singIntensity = 0f,
                                                facingRight = mascot.facingRight,
                                                holdingConsole = false,
                                                showMusicNotes = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dragging floating snack icon following finger
                    draggingSnack?.let { dragged ->
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(1.5.dp, CottageColors.HeroAmber),
                            modifier =
                                Modifier
                                    .offset {
                                        IntOffset(
                                            (draggingSnackPosPx.x - 24f).roundToInt(),
                                            (draggingSnackPosPx.y - 24f).roundToInt(),
                                        )
                                    }.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = dragged.emoji, fontSize = 22.sp)
                            }
                        }
                    }

                    // Dialogue bubble floating ABOVE OC's head (dark pixel console style)
                    var bubbleWidthPx by remember { mutableIntStateOf(200) }
                    val maxBubbleX = (stageW - bubbleWidthPx - with(density) { 8.dp.toPx() }).coerceAtLeast(8f)
                    val bubbleX = (feetScreenX - bubbleWidthPx * 0.5f).coerceIn(with(density) { 8.dp.toPx() }, maxBubbleX)
                    val bubbleY = (feetScreenY - petSizePx * 1.15f).coerceIn(with(density) { 8.dp.toPx() }, stageH * 0.68f)

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSpeechToast,
                        enter = fadeIn() + scaleIn(initialScale = 0.90f),
                        exit = fadeOut(),
                        modifier =
                            Modifier
                                .offset { IntOffset(bubbleX.roundToInt(), bubbleY.roundToInt()) }
                                .onGloballyPositioned { bubbleWidthPx = it.size.width },
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PixelConsolePalette.ConsoleMatte.copy(alpha = 0.95f),
                                border = BorderStroke(1.5.dp, PixelConsolePalette.PixelBlue),
                                modifier =
                                    Modifier
                                        .widthIn(max = squareSideDp * 0.72f)
                                        .clickable { showSpeechToast = false }
                                        .testTag("room_head_speech_bubble"),
                            ) {
                                Text(
                                    text = currentDialogue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PixelConsolePalette.InkWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                )
                            }
                            Canvas(modifier = Modifier.size(12.dp, 6.dp)) {
                                val path =
                                    Path().apply {
                                        moveTo(0f, 0f)
                                        lineTo(size.width, 0f)
                                        lineTo(size.width * 0.5f, size.height)
                                        close()
                                    }
                                drawPath(path = path, color = PixelConsolePalette.PixelBlue)
                            }
                        }
                    }

                    // Tiny floating reaction symbol ("❤" / "♪" / "✨")
                    mascot.bubbleSymbol?.let { sym ->
                        Surface(
                            shape = CircleShape,
                            color = PixelConsolePalette.ConsoleMatte.copy(alpha = 0.96f),
                            border = BorderStroke(1.2.dp, PixelConsolePalette.PixelYellow),
                            modifier =
                                Modifier.offset {
                                    IntOffset(
                                        ((feetScreenX + petSizePx * 0.24f).coerceIn(12f, stageW - 44f)).roundToInt(),
                                        ((feetScreenY - petSizePx * 0.94f).coerceIn(12f, stageH - 44f)).roundToInt(),
                                    )
                                },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = sym,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sym == "❤") PixelConsolePalette.PixelRed else PixelConsolePalette.PixelYellow,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                            }
                        }
                    }
                } // end else (windowMode == ROOM)

                // ================= 4. CONTROLS AREA (Sketch: 十字方向键 | 一些按钮 | 移动摇杆) =================
                Row(
                    modifier = Modifier.width(squareSideDp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Left: Cross D-Pad (上/下/左/右)
                    RoomCrossDPad(
                        onDirection = { dir ->
                            onPlayJellyClick()
                            if (windowMode != RoomWindowMode.ROOM) {
                                windowMode = RoomWindowMode.ROOM
                            }
                            mascot =
                                LivingRoomMascotStepper.walkToFloorPoint(
                                    state = mascot,
                                    xFrac = mascot.xFrac + dir.x * 0.14f,
                                    yFrac = mascot.yFrac + dir.y * 0.12f,
                                )
                        },
                    )

                    // Center: Quick room interaction buttons (吃零食 / 睡觉 / 宠物窝 / 衣柜)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RoomQuickChipButton(
                                label = "吃零食",
                                emoji = "🥪",
                                onClick = {
                                    windowMode = RoomWindowMode.ROOM
                                    val snack = latestTableSnacks.firstOrNull() ?: GameRegistry.roomSnackCatalog.first()
                                    eatSnack(snack)
                                },
                                testTag = "room_quick_snack",
                            )
                            RoomQuickChipButton(
                                label = "睡觉",
                                emoji = "💤",
                                onClick = {
                                    onPlayJellyClick()
                                    windowMode = RoomWindowMode.ROOM
                                    val bed = RoomFurnitureObjects.first { it.id == "bed" }
                                    mascot =
                                        LivingRoomMascotStepper.walkToFloorPoint(
                                            state = mascot,
                                            xFrac = bed.walkXFrac,
                                            yFrac = bed.walkYFrac,
                                            furnitureId = "bed",
                                        )
                                },
                                testTag = "room_quick_sleep",
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RoomQuickChipButton(
                                label = "宠物窝",
                                emoji = "🐾",
                                onClick = {
                                    onPlayJellyClick()
                                    windowMode = RoomWindowMode.ROOM
                                    showPetsModal = true
                                },
                                testTag = "room_quick_pets",
                            )
                            RoomQuickChipButton(
                                label = "窗户",
                                emoji = "🪟",
                                onClick = {
                                    onPlayJellyClick()
                                    showWindowModal = true
                                },
                                testTag = "room_quick_window",
                            )
                        }
                    }

                    // Right: 360° Joystick (`移动遥杆`)
                    RoomDirectionWheel(
                        onDirectionChanged = { dir ->
                            if (dir != Offset.Zero && windowMode != RoomWindowMode.ROOM) {
                                windowMode = RoomWindowMode.ROOM
                            }
                            joystickDir = dir
                        },
                        modifier = Modifier.testTag("room_direction_wheel"),
                    )
                }

                // ================= 5. BOTTOM QUICK BAR (Sketch: 3 boxes at bottom) =================
                Row(
                    modifier = Modifier.width(squareSideDp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Bottom quick bar
                    RoomBottomActionBox(
                        label = if (windowMode == RoomWindowMode.ROOM) "💻 电脑" else "🏠 回房间",
                        highlighted = windowMode != RoomWindowMode.ROOM,
                        accentColor = PixelConsolePalette.PixelBlue,
                        onClick = {
                            onPlayJellyClick()
                            windowMode =
                                if (windowMode == RoomWindowMode.ROOM) {
                                    RoomWindowMode.COMPUTER_HOME
                                } else {
                                    RoomWindowMode.ROOM
                                }
                        },
                        modifier = Modifier.weight(1f).testTag("room_bottom_computer_toggle"),
                    )
                    RoomBottomActionBox(
                        label = "👗 衣柜",
                        highlighted = false,
                        accentColor = PixelConsolePalette.PixelRed,
                        onClick = {
                            onPlayJellyClick()
                            onOpenWardrobe()
                        },
                        modifier = Modifier.weight(1f).testTag("room_bottom_wardrobe"),
                    )
                    RoomBottomActionBox(
                        label = "🏆 展示柜",
                        highlighted = false,
                        accentColor = PixelConsolePalette.PixelYellow,
                        onClick = {
                            onPlayJellyClick()
                            showDisplayModal = true
                        },
                        modifier = Modifier.weight(1f).testTag("room_bottom_display"),
                    )
                }
            }
        }

        JuiceCanvasOverlay(controller = juice)
    }

    if (showComputerModal) {
        RoomGameComputerModal(
            onDismiss = { showComputerModal = false },
            onSelectGame = onOpenGame,
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showShopModal) {
        RoomShopModal(
            room = room,
            onDismiss = { showShopModal = false },
            onUpdateRoom = onUpdateRoom,
            onOpenWardrobe = onOpenWardrobe,
            onNotify = onNotify,
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showBedModal) {
        RoomBedModal(
            room = room,
            onDismiss = { showBedModal = false },
            onUpdateRoom = onUpdateRoom,
            onNotify = onNotify,
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showWindowModal) {
        RoomWindowModal(
            room = room,
            onDismiss = { showWindowModal = false },
            onUpdateRoom = onUpdateRoom,
            onNotify = onNotify,
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showDisplayModal) {
        RoomDisplayModal(
            room = room,
            onDismiss = { showDisplayModal = false },
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showFishTankModal) {
        RoomFishTankModal(
            room = room,
            onDismiss = { showFishTankModal = false },
            onUpdateRoom = onUpdateRoom,
            onNotify = onNotify,
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showStorageModal) {
        RoomStorageModal(
            room = room,
            onDismiss = { showStorageModal = false },
            onUpdateRoom = onUpdateRoom,
            onNotify = onNotify,
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showPetsModal) {
        RoomPetsModal(
            room = room,
            onDismiss = { showPetsModal = false },
            onUpdateRoom = onUpdateRoom,
            onNotify = onNotify,
            onPlayJellyClick = onPlayJellyClick,
        )
    }

    if (showRenameDialog) {
        LobbyRenameDialog(
            currentName = activeOc.name,
            onDismiss = { showRenameDialog = false },
            onSave = { newName ->
                onPlayJellyClick()
                onRenameRole(stageRoleId, newName)
                onUpdateRoom { it.copy(ocName = newName) }
                showRenameDialog = false
            },
        )
    }

    if (showStarDialog) {
        LobbyStarDialog(
            room = room,
            onDismiss = { showStarDialog = false },
            onClaimCheckIn = {
                onPlayJellyClick()
                onUpdateRoom { it.copy(starCount = it.starCount + 5, dailyCheckInDone = true) }
                showStarDialog = false
                triggerOcReaction("签到成功！获得了 5 颗星星糖！", "+5 ⭐", Color(0xFFF59E0B))
            },
        )
    }
}

/**
 * 360-degree draggable arcade joystick below the room viewport.
 */
@Composable
private fun RoomDirectionWheel(
    onDirectionChanged: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val wheelDp = 104.dp
    val maxRadiusPx = with(density) { 30.dp.toPx() }
    var knobOffsetPx by remember { mutableStateOf(Offset.Zero) }

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(wheelDp)
                .clip(CircleShape)
                .background(PixelConsolePalette.ConsoleMatte)
                .border(2.dp, PixelConsolePalette.PixelBlue, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val center = Offset(size.width * 0.5f, size.height * 0.5f)
                            val delta = start - center
                            val dist = hypot(delta.x.toDouble(), delta.y.toDouble()).toFloat()
                            val clamped =
                                if (dist > maxRadiusPx && dist > 1f) {
                                    delta * (maxRadiusPx / dist)
                                } else {
                                    delta
                                }
                            knobOffsetPx = clamped
                            onDirectionChanged(Offset(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx))
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val next = knobOffsetPx + dragAmount
                            val dist = hypot(next.x.toDouble(), next.y.toDouble()).toFloat()
                            val clamped =
                                if (dist > maxRadiusPx && dist > 1f) {
                                    next * (maxRadiusPx / dist)
                                } else {
                                    next
                                }
                            knobOffsetPx = clamped
                            onDirectionChanged(Offset(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx))
                        },
                        onDragEnd = {
                            knobOffsetPx = Offset.Zero
                            onDirectionChanged(Offset.Zero)
                        },
                        onDragCancel = {
                            knobOffsetPx = Offset.Zero
                            onDirectionChanged(Offset.Zero)
                        },
                    )
                },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.5f
            drawCircle(
                color = PixelConsolePalette.ScreenVoid,
                radius = r * 0.72f,
            )
            // Arcade Blue / Red / Yellow cardinal ticks
            val dotR = 3.2f
            drawCircle(PixelConsolePalette.PixelYellow, dotR, Offset(r, r * 0.22f))
            drawCircle(PixelConsolePalette.PixelBlue, dotR, Offset(r, size.height - r * 0.22f))
            drawCircle(PixelConsolePalette.PixelRed, dotR, Offset(r * 0.22f, r))
            drawCircle(PixelConsolePalette.PixelYellow, dotR, Offset(size.width - r * 0.22f, r))
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .offset { IntOffset(knobOffsetPx.x.roundToInt(), knobOffsetPx.y.roundToInt()) }
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(PixelConsolePalette.PixelRed, Color(0xFFB91C1C)),
                        ),
                    ).border(2.dp, PixelConsolePalette.PixelYellow, CircleShape),
        ) {
            Text(
                text = "移动",
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = PixelConsolePalette.InkWhite,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun RoomQuickChipButton(
    label: String,
    emoji: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val accent =
        when (testTag) {
            "room_quick_snack" -> PixelConsolePalette.PixelYellow
            "room_quick_sleep" -> PixelConsolePalette.PixelBlue
            "room_quick_pets" -> PixelConsolePalette.PixelRed
            else -> PixelConsolePalette.PixelBlue
        }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = PixelConsolePalette.PanelDark,
        border = BorderStroke(1.5.dp, accent),
        modifier =
            Modifier
                .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = emoji, fontSize = 13.sp, maxLines = 1, softWrap = false)
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = PixelConsolePalette.InkWhite,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun RoomBottomActionBox(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PixelConsolePalette.PixelYellow,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) PixelConsolePalette.PixelYellow else PixelConsolePalette.PanelDark,
        border = BorderStroke(1.8.dp, if (highlighted) PixelConsolePalette.PixelYellow else accentColor),
        modifier =
            modifier
                .defaultMinSize(minHeight = 48.dp)
                .hardShadow(2.dp, 2.dp, PixelConsolePalette.PureBlack, 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = if (highlighted) PixelConsolePalette.BodyBlack else PixelConsolePalette.InkWhite,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Crisp layered Stardew Valley-style room canvas:
 * - Upper wall with theme wallpaper + wainscoting stripes + glowing cottage windows + wooden baseboard
 * - Lower walkable wood floor planks + woven cozy oval rug
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStardewCottageWorld(
    worldW: Float,
    worldH: Float,
    wallpaperId: String,
) {
    val wallTopColor: Color
    val wallBottomColor: Color
    val stripeColor: Color
    val windowSkyColor: Color
    when (wallpaperId) {
        "wall_mint", "wall_mint_grid", "wall_mint_garden" -> {
            wallTopColor = Color(0xFFE0F5EC)
            wallBottomColor = Color(0xFFCDEEE0)
            stripeColor = Color(0xFFB5E3D0)
            windowSkyColor = Color(0xFF93E2F7)
        }
        "wall_sunset", "wall_cream_sun", "wall_cream" -> {
            wallTopColor = Color(0xFFFFF0DB)
            wallBottomColor = Color(0xFFFDE0BE)
            stripeColor = Color(0xFFF6CEA0)
            windowSkyColor = Color(0xFFFDB87D)
        }
        "wall_berry", "wall_strawberry", "wall_sakura_tea" -> {
            wallTopColor = Color(0xFFFFE5EE)
            wallBottomColor = Color(0xFFFCD0DF)
            stripeColor = Color(0xFFF6B7CD)
            windowSkyColor = Color(0xFFFDE2EC)
        }
        else -> {
            wallTopColor = Color(0xFFD8E4F8)
            wallBottomColor = Color(0xFFC3D4F1)
            stripeColor = Color(0xFFAEBEE3)
            windowSkyColor = Color(0xFF28375E)
        }
    }

    val wallH = worldH * 0.48f
    // Upper wall gradient
    drawRect(
        brush = Brush.verticalGradient(listOf(wallTopColor, wallBottomColor), startY = 0f, endY = wallH),
        topLeft = Offset.Zero,
        size = Size(worldW, wallH),
    )

    // Subtle vertical wallpaper stripes
    val stripeStep = worldW / 18f
    var sx = stripeStep * 0.5f
    while (sx < worldW) {
        drawRect(
            color = stripeColor.copy(alpha = 0.25f),
            topLeft = Offset(sx, 0f),
            size = Size(stripeStep * 0.22f, wallH),
        )
        sx += stripeStep
    }

    // Two cozy cottage windows along the back wall
    listOf(0.28f, 0.56f).forEach { wxFrac ->
        val winW = worldW * 0.12f
        val winH = wallH * 0.46f
        val wx = worldW * wxFrac - winW * 0.5f
        val wy = wallH * 0.20f
        drawRoundRect(
            color = CottageColors.WoodTrim,
            topLeft = Offset(wx - 6f, wy - 6f),
            size = Size(winW + 12f, winH + 12f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            color = windowSkyColor,
            topLeft = Offset(wx, wy),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(8f, 8f),
        )
        // Window mullions
        drawRect(
            color = CottageColors.WoodTrim,
            topLeft = Offset(wx + winW * 0.5f - 2f, wy),
            size = Size(4f, winH),
        )
        drawRect(
            color = CottageColors.WoodTrim,
            topLeft = Offset(wx, wy + winH * 0.52f - 2f),
            size = Size(winW, 4f),
        )
        // Window sill
        drawRoundRect(
            color = CottageColors.Baseboard,
            topLeft = Offset(wx - 10f, wy + winH + 2f),
            size = Size(winW + 20f, 8f),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }

    // Baseboard molding separating wall and walkable wood floor
    drawRect(
        color = CottageColors.Baseboard,
        topLeft = Offset(0f, wallH - 14f),
        size = Size(worldW, 18f),
    )
    drawRect(
        color = CottageColors.WoodTrim,
        topLeft = Offset(0f, wallH + 2f),
        size = Size(worldW, 4f),
    )

    // Lower Stardew-style warm wooden plank floor
    val floorY = wallH + 4f
    val floorH = worldH - floorY
    drawRect(
        color = CottageColors.WoodPlankLight,
        topLeft = Offset(0f, floorY),
        size = Size(worldW, floorH),
    )

    val rowCount = 7
    val rowH = floorH / rowCount
    for (r in 0 until rowCount) {
        val ry = floorY + r * rowH
        if (r % 2 == 1) {
            drawRect(
                color = CottageColors.WoodPlankMid.copy(alpha = 0.5f),
                topLeft = Offset(0f, ry),
                size = Size(worldW, rowH),
            )
        }
        drawLine(
            color = CottageColors.WoodTrim.copy(alpha = 0.25f),
            start = Offset(0f, ry),
            end = Offset(worldW, ry),
            strokeWidth = 2f,
        )
        val plankW = worldW / 6f
        val offset = if (r % 2 == 0) 0f else plankW * 0.5f
        var px = offset
        while (px < worldW) {
            drawLine(
                color = CottageColors.WoodTrim.copy(alpha = 0.20f),
                start = Offset(px, ry),
                end = Offset(px, ry + rowH),
                strokeWidth = 1.5f,
            )
            px += plankW
        }
    }

    // Cozy woven central rug
    val rugLeft = worldW * 0.25f
    val rugTop = worldH * 0.58f
    val rugW = worldW * 0.44f
    val rugH = worldH * 0.27f
    drawRoundRect(
        color = Color(0xFFFFE5DC),
        topLeft = Offset(rugLeft, rugTop),
        size = Size(rugW, rugH),
        cornerRadius = CornerRadius(24f, 24f),
    )
    drawRoundRect(
        color = Color(0xFFF6B6A5),
        topLeft = Offset(rugLeft + 10f, rugTop + 10f),
        size = Size(rugW - 20f, rugH - 20f),
        cornerRadius = CornerRadius(18f, 18f),
        style = Stroke(width = 3f),
    )
}
