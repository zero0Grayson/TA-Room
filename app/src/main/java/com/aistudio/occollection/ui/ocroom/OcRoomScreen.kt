package com.aistudio.occollection.ui.ocroom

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.OcArtImage
import com.aistudio.occollection.core.juice.JuiceCanvasOverlay
import com.aistudio.occollection.core.juice.JuiceParticleKind
import com.aistudio.occollection.core.juice.rememberJuiceController
import com.aistudio.occollection.core.juice.triggerJuiceHaptic
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.model.RoomCatalogItem
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.CozySittingOcRenderer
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
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private object CottageColors {
    val CanvasCream = Color(0xFFF7F8FC)
    val CardWhite = Color(0xFFFFFFFF)
    val HairlineBorder = Color(0xFFE5E9F2)
    val InkPrimary = Color(0xFF1E2433)
    val InkSecondary = Color(0xFF647087)
    val AccentPink = Color(0xFFFF6B97)
    val HeroAmber = Color(0xFFFFDC66)
}

/**
 * Immersive Interactive OC Room — ONLY primary home destination of the app:
 * - No bottom navigation bar and no bottom menu buttons.
 * - Top bar: level/profile pill, Star Token counter, and Gear Settings button.
 * - Interactive stage objects:
 *   1. Table Snacks (tap -> OC walks over and eats; OR drag directly onto OC to feed)
 *   2. Desk Computer (tap -> 2x3 paginated 6-game-per-page Game Picker)
 *   3. Wardrobe (tap -> Dressing Room with real SingingPetSpriteRepository + bouncy beast ears)
 *   4. Exchange Stand (tap -> Star Token shop for outfits and table snacks)
 * - Tap floor anywhere to walk there (`点哪走哪`), tap OC for squash-and-stretch + custom quotes.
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

    var showComputerModal by remember { mutableStateOf(false) }
    var showShopModal by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showStarDialog by remember { mutableStateOf(false) }
    var showLiveSingingMode by remember { mutableStateOf(false) }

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

    // Optional live music lip-sync when user switches room character to Singing mode & turns on vocal sync
    val singingCaptureActive = showLiveSingingMode && room.roomSingingEnabled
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

    val customIdleIds =
        remember(state.customShimejiIdleActions, stageRoleId, assetRefreshTick) {
            state.customShimejiIdleActions
                .filter { it.roleId == stageRoleId && frameRepo.getCustomIdleFrames(it.id).isNotEmpty() }
                .map { it.id }
        }
    val latestCustomIdleIds by rememberUpdatedState(customIdleIds)
    val latestSingingCapture by rememberUpdatedState(singingCaptureActive)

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
        val spawnPos =
            tapRootPos?.let { it - rootOffset }
                ?: Offset(
                    x = stageOrigin.x - rootOffset.x + stageSize.width * mascot.xFrac,
                    y = stageOrigin.y - rootOffset.y + stageSize.height * (mascot.yFrac - 0.14f),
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

    // 60fps autonomous behavior + table snack arrival check
    LaunchedEffect(stageRoleId) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    val stepped = LivingRoomMascotStepper.step(mascot, dt, latestCustomIdleIds)
                    mascot = stepped
                    if (stepped.arrivedSnackId != null) {
                        val eaten = GameRegistry.roomSnackCatalog.find { it.id == stepped.arrivedSnackId }
                        if (eaten != null) {
                            eatSnack(eaten)
                        }
                    }
                    if (latestSingingCapture) {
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
    val tableSnacks =
        remember(room.activeTableSnackIds) {
            room.activeTableSnackIds.mapNotNull { id -> GameRegistry.roomSnackCatalog.find { it.id == id } }
                .ifEmpty { listOf(GameRegistry.roomSnackCatalog.first()) }
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(CottageColors.CanvasCream)
                .navigationBarsPadding()
                .onGloballyPositioned { rootOffset = it.positionInRoot() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ================= 1. TOP BAR (PROFILE, STAR TOKENS, SETTINGS GEAR) =================
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CottageColors.CardWhite,
                    border = BorderStroke(1.dp, CottageColors.HairlineBorder),
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                onPlayJellyClick()
                                showRenameDialog = true
                            }.testTag("room_profile_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .background(CottageColors.HeroAmber, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "Lv.${room.level}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CottageColors.InkPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = room.ocName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CottageColors.InkPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val pct = (room.currentXp.toFloat() / room.maxXp.toFloat()).coerceIn(0f, 1f)
                            Box(
                                modifier =
                                    Modifier
                                        .width(68.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFFEDF0F7)),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth(pct)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(CottageColors.AccentPink),
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = CottageColors.CardWhite,
                        border = BorderStroke(1.dp, CottageColors.HairlineBorder),
                        modifier =
                            Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    onPlayJellyClick()
                                    showStarDialog = true
                                }.testTag("room_star_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = "星星糖", tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                            Text(
                                text = "${room.starCount}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CottageColors.InkPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Icon(Icons.Filled.Add, contentDescription = "每日签到", tint = CottageColors.InkSecondary, modifier = Modifier.size(15.dp))
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = CottageColors.CardWhite,
                        border = BorderStroke(1.dp, CottageColors.HairlineBorder),
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onPlayJellyClick()
                                    onOpenSettings()
                                }.testTag("room_top_settings_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "设置",
                                tint = CottageColors.InkPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // ================= 2. FULL IMMERSIVE ROOM STAGE =================
            BoxWithConstraints(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.dp, CottageColors.HairlineBorder, RoundedCornerShape(28.dp))
                        .onGloballyPositioned {
                            stageOrigin = it.positionInRoot()
                            stageSize = it.size
                        }.pointerInput(stageRoleId, roleQuotes) {
                            detectTapGestures { localPos ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val xf = localPos.x / w
                                val yf = localPos.y / h
                                val charCenterX = mascot.xFrac
                                val charCenterY = mascot.yFrac - 0.12f - mascot.hopOffsetNorm
                                if (kotlin.math.abs(xf - charCenterX) < 0.15f && kotlin.math.abs(yf - charCenterY) < 0.20f) {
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
                                } else if (yf >= 0.44f) {
                                    // Tap floor anywhere -> OC walks right there!
                                    onPlayJellyClick()
                                    mascot = LivingRoomMascotStepper.walkToFloorPoint(mascot, xf, yf)
                                }
                            }
                        },
            ) {
                val stageW = with(density) { maxWidth.toPx() }
                val stageH = with(density) { maxHeight.toPx() }
                val petSizePx = minOf(stageW, stageH) * 0.34f
                val petSizeDp = with(density) { petSizePx.toDp() }

                OcArtImage(
                    resId = R.drawable.img_oc_room_scene,
                    contentDescription = "OC 互动小屋",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                val moodTint =
                    when (room.wallpaperId) {
                        "wall_mint", "wall_mint_garden" -> Color(0xFF6EE7B7).copy(alpha = 0.14f)
                        "wall_sunset", "wall_cream_sun" -> Color(0xFFFDBA74).copy(alpha = 0.15f)
                        "wall_berry", "wall_sakura_tea" -> Color(0xFFF9A8D4).copy(alpha = 0.16f)
                        else -> Color(0xFF818CF8).copy(alpha = 0.05f)
                    }
                Box(modifier = Modifier.fillMaxSize().background(moodTint))

                // Floor ripple + soft contact shadow
                Canvas(modifier = Modifier.fillMaxSize()) {
                    mascot.floorRipplePos?.let { rPos ->
                        val t = (mascot.floorRippleAgeSec / 0.65f).coerceIn(0f, 1f)
                        val cx = size.width * rPos.x
                        val cy = size.height * rPos.y
                        drawOval(
                            color = Color.White.copy(alpha = (1f - t) * 0.75f),
                            topLeft = Offset(cx - 12f - t * 28f, cy - 5f - t * 10f),
                            size = Size(24f + t * 56f, 10f + t * 20f),
                            style = Stroke(width = 2.5f),
                        )
                    }

                    val shadowScale = (1f - mascot.hopOffsetNorm * 2.2f).coerceIn(0.45f, 1f)
                    val shadowW = petSizePx * 0.46f * shadowScale
                    val shadowH = petSizePx * 0.11f * shadowScale
                    val sx = size.width * mascot.xFrac - shadowW * 0.5f
                    val sy = size.height * mascot.yFrac - shadowH * 0.45f
                    drawOval(
                        color = Color(0xFF1F2433).copy(alpha = 0.22f * shadowScale),
                        topLeft = Offset(sx, sy),
                        size = Size(shadowW, shadowH),
                    )
                }

                // Top-left status + form switcher pills
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = CottageColors.CardWhite.copy(alpha = 0.94f),
                    ) {
                        Text(
                            text = "心情 ${room.mood} · 饱食 ${room.satiety}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CottageColors.InkPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showLiveSingingMode) CottageColors.HeroAmber else CottageColors.CardWhite.copy(alpha = 0.94f),
                        modifier =
                            Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    onPlayJellyClick()
                                    showLiveSingingMode = !showLiveSingingMode
                                }.testTag("room_toggle_preview_mode"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = if (showLiveSingingMode) "歌唱形态" else "动作形态",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CottageColors.InkPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    if (showLiveSingingMode) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (room.roomSingingEnabled) Color(0xFFFFEDF2) else CottageColors.CardWhite.copy(alpha = 0.94f),
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(roomSingingEnabled = !it.roomSingingEnabled) }
                                    },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = "对口型", tint = CottageColors.InkPrimary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (room.roomSingingEnabled) "唱歌中" else "静音",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CottageColors.InkPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                // Interactive Room Object 1: Wardrobe (Left wall)
                RoomHotspotBadge(
                    label = "衣柜",
                    icon = Icons.Filled.Checkroom,
                    tint = Color(0xFFECF4FF),
                    onClick = {
                        onPlayJellyClick()
                        onOpenWardrobe()
                    },
                    modifier =
                        Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp, bottom = 110.dp)
                            .testTag("room_hotspot_wardrobe"),
                )

                // Interactive Room Object 2: Exchange Stand (Below wardrobe on left)
                RoomHotspotBadge(
                    label = "兑换台",
                    icon = Icons.Filled.Storefront,
                    tint = Color(0xFFFFF8DC),
                    onClick = {
                        onPlayJellyClick()
                        showShopModal = true
                    },
                    modifier =
                        Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp, top = 20.dp)
                            .testTag("room_hotspot_shop"),
                )

                // Interactive Room Object 3: Desk Computer (Top-right desk)
                RoomHotspotBadge(
                    label = "电脑",
                    icon = Icons.Filled.Computer,
                    tint = Color(0xFFEAFAF3),
                    onClick = {
                        onPlayJellyClick()
                        showComputerModal = true
                    },
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp, end = 12.dp)
                            .testTag("room_hotspot_computer"),
                )

                // Interactive Room Object 4: Table Snacks Tray (Tap to walk & eat, OR drag onto OC)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CottageColors.CardWhite.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, CottageColors.HairlineBorder),
                    modifier =
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp, top = 74.dp)
                            .testTag("room_table_snacks_tray"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "桌面零食",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CottageColors.InkSecondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                        tableSnacks.forEach { snack ->
                            val snackTargetX = 0.72f
                            val snackTargetY = 0.68f
                            var itemOrigin by remember { mutableStateOf(Offset.Zero) }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(snack.colorHex).copy(alpha = 0.25f))
                                        .onGloballyPositioned { itemOrigin = it.positionInRoot() }
                                        .pointerInput(snack.id, stageW, stageH) {
                                            detectTapGestures {
                                                onPlayJellyClick()
                                                mascot =
                                                    LivingRoomMascotStepper.walkToFloorPoint(
                                                        mascot,
                                                        xFrac = snackTargetX,
                                                        yFrac = snackTargetY,
                                                        snackId = snack.id,
                                                    )
                                            }
                                        }.pointerInput(snack.id, stageW, stageH, mascot.xFrac, mascot.yFrac) {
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
                                                    val dropXf = draggingSnackPosPx.x / stageW.coerceAtLeast(1f)
                                                    val dropYf = draggingSnackPosPx.y / stageH.coerceAtLeast(1f)
                                                    draggingSnack = null
                                                    if (dropped != null) {
                                                        val charY = mascot.yFrac - 0.14f - mascot.hopOffsetNorm
                                                        val d = hypot((dropXf - mascot.xFrac).toDouble(), (dropYf - charY).toDouble())
                                                        if (d < 0.22) {
                                                            eatSnack(dropped)
                                                        }
                                                    }
                                                },
                                                onDragCancel = { draggingSnack = null },
                                            )
                                        }.testTag("room_snack_${snack.id}"),
                            ) {
                                Text(text = snack.emoji, fontSize = 21.sp)
                            }
                        }
                    }
                }

                // Transparent Live Character (ZERO white box, ZERO geometric fallback!)
                val feetX = stageW * mascot.xFrac
                val feetY = stageH * (mascot.yFrac - mascot.hopOffsetNorm)
                val landScaleX = 1f + sin(mascot.landSquash * 3.14f) * 0.14f
                val landScaleY = 1f - sin(mascot.landSquash * 3.14f) * 0.12f

                Box(
                    modifier =
                        Modifier
                            .offset {
                                IntOffset(
                                    (feetX - petSizePx * 0.5f).roundToInt(),
                                    (feetY - petSizePx * 0.94f).roundToInt(),
                                )
                            }.size(petSizeDp)
                            .graphicsLayer {
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.94f)
                                scaleX = breathScale * squashX.value * landScaleX
                                scaleY = breathScale * squashY.value * landScaleY
                            }.testTag("room_oc_character_tap_target"),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (showLiveSingingMode) {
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
                                        showMusicNotes = room.roomSingingEnabled,
                                        bounceStrength = 0.55f,
                                        earStyleId = room.earStyleId,
                                    )
                                if (!drawn && stageRoleId != ShimejiRoleIds.ROLE_A) {
                                    SingingPetSpriteRepository.draw(
                                        context = context,
                                        canvas = canvas.nativeCanvas,
                                        width = size.width,
                                        height = size.height,
                                        roleId = ShimejiRoleIds.ROLE_A,
                                        vowel = activeVowel,
                                        isBlinking = ocBlinking,
                                        swayPhase = mascot.animTimerSec * 2.4f,
                                        singIntensity = singIntensity,
                                        facingRight = mascot.facingRight,
                                        showMusicNotes = room.roomSingingEnabled,
                                        bounceStrength = 0.55f,
                                        earStyleId = room.earStyleId,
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
                            // Unuploaded custom role action fallback: try SingingPet sprite, else tinted chibi mascot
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
                                        (draggingSnackPosPx.x - 26f).roundToInt(),
                                        (draggingSnackPosPx.y - 26f).roundToInt(),
                                    )
                                }.size(52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = dragged.emoji, fontSize = 24.sp)
                        }
                    }
                }

                // Tiny floating symbol bubble above character
                mascot.bubbleSymbol?.let { sym ->
                    Surface(
                        shape = CircleShape,
                        color = CottageColors.CardWhite.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, CottageColors.HairlineBorder),
                        modifier =
                            Modifier.offset {
                                IntOffset(
                                    ((feetX + petSizePx * 0.22f).coerceIn(16f, stageW - 44f)).roundToInt(),
                                    ((feetY - petSizePx * 1.04f).coerceIn(52f, stageH - 44f)).roundToInt(),
                                )
                            },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = sym,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (sym == "❤") CottageColors.AccentPink else CottageColors.InkPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                // Speech toast
                androidx.compose.animation.AnimatedVisibility(
                    visible = showSpeechToast,
                    enter = fadeIn() + scaleIn(initialScale = 0.92f),
                    exit = fadeOut(),
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = CottageColors.CardWhite.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, CottageColors.HairlineBorder),
                        modifier = Modifier.clickable { showSpeechToast = false },
                    ) {
                        Text(
                            text = currentDialogue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = CottageColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            // ================= 3. CLEAN ROLE SWITCHER ROW ONLY (NO BOTTOM TABS!) =================
            val manyRoles = allCharacters.size > 4
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (manyRoles) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                allCharacters.forEach { ch ->
                    val selected = stageRoleId == ch.id
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) CottageColors.InkPrimary else CottageColors.CardWhite,
                        border = if (selected) null else BorderStroke(1.dp, CottageColors.HairlineBorder),
                        modifier =
                            Modifier
                                .then(if (manyRoles) Modifier.defaultMinSize(minWidth = 72.dp, minHeight = 48.dp) else Modifier.weight(1f).defaultMinSize(minHeight = 48.dp))
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    onPlayJellyClick()
                                    onUpdateRoom { it.copy(activeOcId = ch.id, ocName = ch.name) }
                                    mascot = LivingRoomMascotStepper.triggerHappyHop(mascot, "♪")
                                }.testTag("room_role_chip_${ch.id}"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                text = ch.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else CottageColors.InkSecondary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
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

@Composable
private fun RoomHotspotBadge(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, CottageColors.HairlineBorder),
        modifier =
            modifier
                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Icon(icon, contentDescription = label, tint = CottageColors.InkPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CottageColors.InkPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
