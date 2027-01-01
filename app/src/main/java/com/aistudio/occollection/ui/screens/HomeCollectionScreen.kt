package com.aistudio.occollection.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.OcArtImage
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.MinigameDefinition
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.ShimejiFrameRepository
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import com.example.R
import kotlin.math.roundToInt

private object HomeCream {
    val Bg = Color(0xFFF7F8FC)
    val Card = Color(0xFFFFFFFF)
    val Hairline = Color(0xFFE5E9F2)
    val Ink = Color(0xFF1E2433)
    val InkSub = Color(0xFF647087)
    val SoftPink = Color(0xFFFFEDF2)
    val AccentPink = Color(0xFFFF6B97)
    val SoftSky = Color(0xFFECF4FF)
    val SoftMint = Color(0xFFEAFAF3)
    val SoftAmber = Color(0xFFFFF6D6)
    val HeroAmber = Color(0xFFFFDC66)
    val HeroAmberBorder = Color(0xFFE5BA30)
}

/**
 * Minimal, airy #F7F8FC Overview screen matching the Square Living-Room Cottage.
 * Zero grid noise, zero white box framing the OC portrait, zero heavy drop shadows.
 */
@Composable
fun HomeCollectionScreen(
    state: CollectionState,
    hasOverlayPermission: Boolean,
    onOpenOcRoom: () -> Unit,
    onOpenArcade: () -> Unit,
    onContinueLastGame: (gameId: String) -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenAssetCenter: () -> Unit,
    onToggleShimeji: (Boolean) -> Unit,
    onRequestDesktopOverlay: () -> Unit,
    onToggleSingingPet: (Boolean) -> Unit,
    onRequestSingingOverlay: () -> Unit,
    onPlayJellyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activeOc =
        GameRegistry.ocCharacters.find { it.id == state.ocRoomState.activeOcId }
            ?: GameRegistry.ocCharacters.first()
    val lastGame =
        state.lastPlayedGameId?.let { GameRegistry.findById(it) }
            ?: GameRegistry.findById(GameRegistry.GAME_NIGHT_PATROL)
    val playableCount = GameRegistry.allGames.count { it.status.isPlayable }
    val unlockedAchCount = state.unlockedAchievements.size

    val featuredGames =
        remember {
            listOf(
                GameRegistry.GAME_NIGHT_PATROL,
                GameRegistry.GAME_SUIKA_MERGE,
                GameRegistry.GAME_2048,
                GameRegistry.GAME_WHACK_A_MOLE,
            ).mapNotNull { GameRegistry.findById(it) }
        }

    // Transparent Shimeji preview for the hero card (no white square box!)
    val heroRepo = remember(context) { ShimejiFrameRepository(context, ShimejiRoleIds.ROLE_A).apply { ensureLoaded() } }
    val heroFrame = remember(heroRepo) { heroRepo.getSpriteFrames(ShimejiAnimState.STAND).firstOrNull() }
    val heroImg = remember(heroFrame) { heroFrame?.bitmap?.asImageBitmap() }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(HomeCream.Bg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Minimal Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "OC 电子小屋",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = HomeCream.Ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "把喜欢的角色，放进清爽的小房间里。",
                        fontSize = 12.sp,
                        color = HomeCream.InkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = HomeCream.Card,
                    border = BorderStroke(1.dp, HomeCream.Hairline),
                ) {
                    Text(
                        text = "Lv.${state.ocRoomState.level}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = HomeCream.Ink,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Clean Hero Room Entry Card (transparent OC + soft contact shadow over subtle room backdrop)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = HomeCream.Card,
                border = BorderStroke(1.dp, HomeCream.Hairline),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            onPlayJellyClick()
                            onOpenOcRoom()
                        }.testTag("home_enter_oc_room"),
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(136.dp)) {
                    OcArtImage(
                        resId = R.drawable.img_oc_room_scene,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .background(Color.White.copy(alpha = 0.72f)),
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(104.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawOval(
                                    color = Color(0xFF1E2433).copy(alpha = 0.18f),
                                    topLeft = Offset(size.width * 0.24f, size.height * 0.84f),
                                    size = Size(size.width * 0.52f, size.height * 0.10f),
                                )
                                if (heroImg != null && heroFrame != null) {
                                    val bw = heroFrame.bitmap.width.toFloat().coerceAtLeast(1f)
                                    val bh = heroFrame.bitmap.height.toFloat().coerceAtLeast(1f)
                                    val scale = minOf(size.width / bw, size.height / bh)
                                    val dw = bw * scale
                                    val dh = bh * scale
                                    val bottomFrac = heroFrame.contentRect.bottom.toFloat() / bh
                                    drawImage(
                                        image = heroImg,
                                        dstOffset =
                                            IntOffset(
                                                ((size.width - dw) * 0.5f).roundToInt(),
                                                (size.height * 0.90f - dh * bottomFrac).roundToInt(),
                                            ),
                                        dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = state.ocRoomState.ocName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = HomeCream.Ink,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${activeOc.name.substringBefore(" · ")} · 好感 ${state.ocRoomState.affinity}",
                                fontSize = 12.sp,
                                color = HomeCream.InkSub,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = HomeCream.Ink,
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "进入小屋",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact Continue Last Game Row
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = HomeCream.SoftAmber,
                border = BorderStroke(1.dp, HomeCream.HeroAmberBorder.copy(alpha = 0.6f)),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            onPlayJellyClick()
                            if (lastGame != null && lastGame.status.isPlayable) {
                                onContinueLastGame(lastGame.id)
                            } else {
                                onOpenArcade()
                            }
                        }.testTag("home_continue_last_game"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(HomeCream.HeroAmber),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = HomeCream.Ink, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "继续上次游玩",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HomeCream.InkSub,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = lastGame?.title ?: "夜巡模拟器",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = HomeCream.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = HomeCream.Card,
                    ) {
                        Text(
                            text = "开始",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HomeCream.Ink,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Desktop Pets Quick Controls (compact, hairline-bordered)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = HomeCream.Card,
                border = BorderStroke(1.dp, HomeCream.Hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(HomeCream.SoftSky),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Pets, contentDescription = null, tint = HomeCream.Ink, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text("Shimeji 桌面桌宠", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HomeCream.Ink, maxLines = 1, softWrap = false)
                                Text(
                                    if (hasOverlayPermission) "可多开并支持双向互斥拥抱" else "点右侧开启桌面悬浮权限",
                                    fontSize = 11.sp,
                                    color = HomeCream.InkSub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!hasOverlayPermission) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = HomeCream.SoftSky,
                                    modifier =
                                        Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                onPlayJellyClick()
                                                onRequestDesktopOverlay()
                                            }.testTag("home_request_desktop_overlay"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text("授权", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HomeCream.Ink, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            Switch(
                                checked = state.shimejiSettings.enabled,
                                onCheckedChange = {
                                    onPlayJellyClick()
                                    onToggleShimeji(it)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = HomeCream.Ink),
                                modifier = Modifier.testTag("home_shimeji_switch"),
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(HomeCream.Hairline))

                    Row(
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(HomeCream.SoftPink),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = HomeCream.AccentPink, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text("音乐对口型桌宠", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HomeCream.Ink, maxLines = 1, softWrap = false)
                                Text(
                                    "仅人声张口 · 共享单路频谱防崩溃",
                                    fontSize = 11.sp,
                                    color = HomeCream.InkSub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!hasOverlayPermission || !state.singingPetSettings.enabled) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = HomeCream.SoftPink,
                                    modifier =
                                        Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                onPlayJellyClick()
                                                onRequestSingingOverlay()
                                            }.testTag("home_request_singing_overlay"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(
                                            if (hasOverlayPermission) "召唤" else "授权",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HomeCream.Ink,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = state.singingPetSettings.enabled,
                                onCheckedChange = {
                                    onPlayJellyClick()
                                    onToggleSingingPet(it)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = HomeCream.AccentPink),
                                modifier = Modifier.testTag("home_singing_pet_switch"),
                            )
                        }
                    }
                }
            }

            // Section Title + Arcade Link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "精选小游戏",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = HomeCream.Ink,
                    maxLines = 1,
                    softWrap = false,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Transparent,
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                onPlayJellyClick()
                                onOpenArcade()
                            }.testTag("home_enter_arcade"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "全部 $playableCount 款",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HomeCream.InkSub,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "查看全部", tint = HomeCream.InkSub, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Clean 2x2 Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                featuredGames.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { game ->
                            MinimalGameCard(
                                game = game,
                                highScore = state.scoresByGame[game.id]?.highScore ?: 0,
                                onClick = {
                                    onPlayJellyClick()
                                    onContinueLastGame(game.id)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Bottom Minimal Utility Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HomeCream.Card,
                    border = BorderStroke(1.dp, HomeCream.Hairline),
                    modifier =
                        Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                onPlayJellyClick()
                                onOpenAchievements()
                            },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(20.dp))
                        Column {
                            Text("成就勋章", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = HomeCream.Ink, maxLines = 1, softWrap = false)
                            Text("$unlockedAchCount/${GameRegistry.achievements.size}", fontSize = 11.sp, color = HomeCream.InkSub, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HomeCream.Card,
                    border = BorderStroke(1.dp, HomeCream.Hairline),
                    modifier =
                        Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                onPlayJellyClick()
                                onOpenAssetCenter()
                            },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = Color(0xFF5CAEFF), modifier = Modifier.size(20.dp))
                        Column {
                            Text("素材管理", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = HomeCream.Ink, maxLines = 1, softWrap = false)
                            Text("折叠收纳·分页", fontSize = 11.sp, color = HomeCream.InkSub, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(64.dp))
        }
    }
}

@Composable
private fun MinimalGameCard(
    game: MinigameDefinition,
    highScore: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(game.accentColorHex)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = HomeCream.Card,
        border = BorderStroke(1.dp, HomeCream.Hairline),
        modifier =
            modifier
                .defaultMinSize(minHeight = 78.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .testTag("home_featured_${game.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
            )
            Text(
                text = game.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = HomeCream.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (highScore > 0) "最高分 $highScore" else "待挑战",
                fontSize = 11.sp,
                color = HomeCream.InkSub,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
