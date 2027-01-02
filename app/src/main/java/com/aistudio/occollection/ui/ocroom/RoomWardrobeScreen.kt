package com.aistudio.occollection.ui.ocroom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.juice.PixelConsolePalette
import com.aistudio.occollection.core.juice.PixelTriColorBar
import com.aistudio.occollection.core.juice.pixelConsoleBackground
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.model.RoomCatalogItem
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import com.aistudio.occollection.shimeji.SingingPetSpriteRepository
import com.aistudio.occollection.shimeji.VowelShape

private enum class WardrobeSlotTab(val slotKey: String, val label: String) {
    EARS("ears", "兽耳"),
    ACCESSORY("accessory", "发饰"),
    HAIR("hair", "发型"),
    TOP("top", "上衣"),
    SHOES("shoes", "鞋子"),
    WALLPAPER("wallpaper", "背景"),
}

/**
 * Full Dressing Room screen opened from the Room Wardrobe:
 * Matte Black + Blue/Red/Yellow Pixel Console chassis with high-contrast CRT character preview stage.
 */
@Composable
fun RoomWardrobeScreen(
    room: OcRoomState,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onNotify: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(WardrobeSlotTab.EARS) }
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    phase += ((ns - lastNs) / 1_000_000_000f) * 2.4f
                }
                lastNs = ns
            }
        }
    }

    val isBlinking = (phase % 5.2f) > 4.95f
    val previewRoleId =
        if (room.activeOcId in ShimejiRoleIds.allKnownRoles()) {
            room.activeOcId
        } else {
            ShimejiRoleIds.ROLE_A
        }

    val itemsForTab = remember(selectedTab) { GameRegistry.roomOutfitCatalog.filter { it.slot == selectedTab.slotKey } }
    val equippedId =
        when (selectedTab) {
            WardrobeSlotTab.EARS -> room.earStyleId
            WardrobeSlotTab.ACCESSORY -> room.outfit.accessoryId
            WardrobeSlotTab.HAIR -> room.outfit.hairId
            WardrobeSlotTab.TOP -> room.outfit.topId
            WardrobeSlotTab.SHOES -> room.outfit.shoesId
            WardrobeSlotTab.WALLPAPER -> room.wallpaperId
        }

    val backdropTint =
        when (room.wallpaperId) {
            "wall_cream_sun", "wall_sunset" -> Color(0xFF1F1916)
            "wall_sakura_tea", "wall_berry" -> Color(0xFF211320)
            "wall_mint_garden", "wall_mint" -> Color(0xFF112020)
            else -> Color(0xFF121829)
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .pixelConsoleBackground(PixelConsolePalette.BodyBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = {
                            onPlayJellyClick()
                            onBack()
                        },
                        modifier = Modifier.testTag("wardrobe_back_btn"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回房间",
                            tint = PixelConsolePalette.InkWhite,
                        )
                    }
                    Column {
                        Text(
                            text = "像素衣帽间",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.InkWhite,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "WARDROBE // GEAR DECK",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelConsolePalette.PixelBlue,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PixelConsolePalette.PanelDark,
                    border = BorderStroke(1.5.dp, PixelConsolePalette.PixelYellow),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "星星糖",
                            tint = PixelConsolePalette.PixelYellow,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${room.starCount}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.InkWhite,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            PixelTriColorBar(heightDp = 3.dp)

            // Upper Half: Real Singing/Chibi Live Preview Stage
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = backdropTint,
                border = BorderStroke(2.dp, PixelConsolePalette.PixelBlue),
                modifier = Modifier.fillMaxWidth().weight(0.95f),
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    // Role quick switcher strip at top of preview
                    Row(
                        modifier = Modifier.align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GameRegistry.ocCharacters.forEach { ch ->
                            val active = room.activeOcId == ch.id
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) PixelConsolePalette.PixelBlue else PixelConsolePalette.PanelDark.copy(alpha = 0.94f),
                                border =
                                    BorderStroke(
                                        1.5.dp,
                                        if (active) PixelConsolePalette.PixelBlue else PixelConsolePalette.HairlineDark,
                                    ),
                                modifier =
                                    Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onPlayJellyClick()
                                            onUpdateRoom { it.copy(activeOcId = ch.id, ocName = ch.name) }
                                        },
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = ch.name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (active) PixelConsolePalette.BodyBlack else PixelConsolePalette.InkWhite,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    // Soft lit CRT stage disc so dark hair & suits pop cleanly against dark chassis
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF232C44),
                        border = BorderStroke(1.5.dp, PixelConsolePalette.HairlineDark),
                        modifier = Modifier.size(188.dp).align(Alignment.Center).padding(top = 12.dp),
                    ) {}

                    // Live real sprite character with layered bouncy beast ears
                    Canvas(
                        modifier =
                            Modifier
                                .size(196.dp)
                                .align(Alignment.Center)
                                .padding(top = 20.dp),
                    ) {
                        drawIntoCanvas { canvas ->
                            val drawn =
                                SingingPetSpriteRepository.draw(
                                    context = context,
                                    canvas = canvas.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    roleId = previewRoleId,
                                    vowel = VowelShape.CLOSED,
                                    isBlinking = isBlinking,
                                    swayPhase = phase,
                                    singIntensity = 0f,
                                    facingRight = true,
                                    showMusicNotes = false,
                                    bounceStrength = 0.55f,
                                    earStyleId = room.earStyleId,
                                )
                            if (!drawn && previewRoleId != ShimejiRoleIds.ROLE_A) {
                                SingingPetSpriteRepository.draw(
                                    context = context,
                                    canvas = canvas.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    roleId = ShimejiRoleIds.ROLE_A,
                                    vowel = VowelShape.CLOSED,
                                    isBlinking = isBlinking,
                                    swayPhase = phase,
                                    singIntensity = 0f,
                                    facingRight = true,
                                    showMusicNotes = false,
                                    bounceStrength = 0.55f,
                                    earStyleId = room.earStyleId,
                                )
                            }
                        }
                    }

                    // Current equipped ear / accessory badge
                    val earItem = GameRegistry.roomOutfitCatalog.find { it.id == room.earStyleId }
                    val accItem = GameRegistry.roomOutfitCatalog.find { it.id == room.outfit.accessoryId }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PixelConsolePalette.ConsoleMatte.copy(alpha = 0.94f),
                        border = BorderStroke(1.2.dp, PixelConsolePalette.PixelYellow),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        Text(
                            text = "${room.ocName} · ${earItem?.label ?: "无兽耳"} · ${accItem?.label ?: "默认"}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelConsolePalette.InkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Category Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WardrobeSlotTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) PixelConsolePalette.PixelRed else PixelConsolePalette.PanelDark,
                        border =
                            BorderStroke(
                                1.5.dp,
                                if (selected) PixelConsolePalette.PixelRed else PixelConsolePalette.HairlineDark,
                            ),
                        modifier =
                            Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onPlayJellyClick()
                                    selectedTab = tab
                                }.testTag("wardrobe_tab_${tab.slotKey}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (selected) PixelConsolePalette.InkWhite else PixelConsolePalette.InkMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Lower Half: Items grid
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1.05f)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsForTab.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { item ->
                            val owned = item.priceStars == 0 || item.id in room.unlockedOutfitIds
                            val isEquipped = equippedId == item.id
                            WardrobeItemCard(
                                item = item,
                                owned = owned,
                                equipped = isEquipped,
                                onClick = {
                                    onPlayJellyClick()
                                    if (owned) {
                                        onUpdateRoom { cur -> applyWardrobeItem(cur, selectedTab, item.id) }
                                        onNotify("已穿戴「${item.label}」")
                                    } else if (room.starCount >= item.priceStars) {
                                        onUpdateRoom { cur ->
                                            applyWardrobeItem(
                                                cur.copy(
                                                    starCount = cur.starCount - item.priceStars,
                                                    unlockedOutfitIds = cur.unlockedOutfitIds + item.id,
                                                ),
                                                selectedTab,
                                                item.id,
                                            )
                                        }
                                        onNotify("兑换并穿戴了「${item.label}」！")
                                    } else {
                                        onNotify("星星糖不足，去电脑玩小游戏赚取吧~")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun applyWardrobeItem(
    cur: OcRoomState,
    tab: WardrobeSlotTab,
    itemId: String,
): OcRoomState =
    when (tab) {
        WardrobeSlotTab.EARS -> cur.copy(earStyleId = itemId)
        WardrobeSlotTab.ACCESSORY -> cur.copy(outfit = cur.outfit.copy(accessoryId = itemId))
        WardrobeSlotTab.HAIR -> cur.copy(outfit = cur.outfit.copy(hairId = itemId))
        WardrobeSlotTab.TOP -> cur.copy(outfit = cur.outfit.copy(topId = itemId))
        WardrobeSlotTab.SHOES -> cur.copy(outfit = cur.outfit.copy(shoesId = itemId))
        WardrobeSlotTab.WALLPAPER -> cur.copy(wallpaperId = itemId)
    }

@Composable
private fun WardrobeItemCard(
    item: RoomCatalogItem,
    owned: Boolean,
    equipped: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (equipped) PixelConsolePalette.PanelElevated else PixelConsolePalette.PanelDark,
        border =
            BorderStroke(
                if (equipped) 2.dp else 1.5.dp,
                if (equipped) PixelConsolePalette.PixelYellow else PixelConsolePalette.HairlineDark,
            ),
        modifier =
            modifier
                .defaultMinSize(minHeight = 68.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .testTag("wardrobe_item_${item.id}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(item.colorHex).copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = item.emoji, fontSize = 18.sp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    color = PixelConsolePalette.InkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        when {
                            equipped -> "穿戴中"
                            owned -> "已拥有"
                            else -> "★ ${item.priceStars} 解锁"
                        },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color =
                        when {
                            equipped -> PixelConsolePalette.PixelYellow
                            owned -> PixelConsolePalette.PixelGreen
                            else -> PixelConsolePalette.PixelBlue
                        },
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
