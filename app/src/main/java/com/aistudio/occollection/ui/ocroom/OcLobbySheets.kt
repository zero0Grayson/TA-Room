package com.aistudio.occollection.ui.ocroom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.juice.BrutalSkewTag
import com.aistudio.occollection.core.juice.JournalNoteCard
import com.aistudio.occollection.core.juice.RetroWindowPanel
import com.aistudio.occollection.core.juice.StyleA
import com.aistudio.occollection.core.juice.StyleB
import com.aistudio.occollection.core.juice.StyleC
import com.aistudio.occollection.core.juice.StyleE
import com.aistudio.occollection.core.juice.TactileButton
import com.aistudio.occollection.core.juice.TactileLabelButton
import com.aistudio.occollection.core.juice.hardShadow
import com.aistudio.occollection.core.model.FavoriteType
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.registry.GameRegistry

enum class LobbySheetType {
    NONE,
    CARE_FEED,
    WARDROBE_ALBUM,
    GAME_HUB,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OcLobbyBottomSheets(
    activeSheet: LobbySheetType,
    room: OcRoomState,
    currentDialogue: String,
    onDismiss: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onToggleFavorite: (FavoriteType, String, String, String) -> Unit,
    onTriggerReaction: (dialogue: String, floatText: String, color: Color) -> Unit,
    onOpenArcade: () -> Unit,
    onOpenGame: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    when (activeSheet) {
        LobbySheetType.NONE -> Unit

        LobbySheetType.CARE_FEED -> {
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color.Transparent,
                dragHandle = null,
            ) {
                RetroWindowPanel(
                    windowTitle = "CARE_CHAT.EXE · ${room.ocName}",
                    headerColor = StyleA.HeaderPink,
                    bodyColor = StyleA.WindowBody,
                    borderColor = StyleC.Black,
                    onCloseClick = onDismiss,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .hardShadow(2.dp, 3.dp, StyleC.Black, 6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(StyleA.BgSky)
                                    .border(2.dp, StyleC.Black, RoundedCornerShape(6.dp))
                                    .padding(12.dp),
                        ) {
                            Text(
                                text = "「$currentDialogue」",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = StyleA.Ink,
                            )
                        }

                        Text(
                            text = "投喂零食（提升饱食度 & 好感度）",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = StyleA.Ink,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val foods =
                                listOf(
                                    Triple("🐟 小鱼干", "+8 好感", StyleE.HeroYellow),
                                    Triple("🍓 莓果布丁", "+6 心情", StyleA.HeaderPink),
                                    Triple("🥛 温牛奶", "+10 饱食", StyleA.HeaderSky),
                                )
                            foods.forEachIndexed { idx, (label, bonus, tint) ->
                                TactileButton(
                                    onClick = {
                                        onPlayJellyClick()
                                        onUpdateRoom {
                                            it.copy(
                                                affinity = it.affinity + (if (idx == 0) 8 else 4),
                                                mood = (it.mood + (if (idx == 1) 10 else 5)).coerceAtMost(100),
                                                satiety = (it.satiety + 12).coerceAtMost(100),
                                                currentXp =
                                                    (it.currentXp + 20).let { xp ->
                                                        if (xp >= it.maxXp) xp - it.maxXp else xp
                                                    },
                                                level = if (it.currentXp + 20 >= it.maxXp) it.level + 1 else it.level,
                                                dailyRoomInteractCount = it.dailyRoomInteractCount + 1,
                                            )
                                        }
                                        onTriggerReaction("好好吃！投喂「$label」成功~", bonus, tint)
                                        onDismiss()
                                    },
                                    containerColor = tint,
                                    cornerRadius = 8.dp,
                                    shadowOffset = 3.dp,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Filled.Fastfood, contentDescription = null, modifier = Modifier.size(16.dp), tint = StyleC.Black)
                                        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Black, color = StyleC.Black, maxLines = 1)
                                        Text(bonus, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StyleC.Black)
                                    }
                                }
                            }
                        }

                        Text(
                            text = "快速互动对话",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = StyleA.Ink,
                        )
                        val chatPrompts =
                            listOf(
                                "今天夜巡顺利吗？" to "今晚风很舒服，陪你打完这局就出发！",
                                "摸摸黑炭小猫" to "呼噜噜~ 它把尾巴翘起来蹭你了。",
                                "夸你今天超帅！" to "哼哼，被你看穿了？好感度暴涨！",
                                "一起听首歌唱歌吧" to "把音乐打开，我的歌唱桌宠会跟着唱 AEIOU！",
                            )
                        chatPrompts.forEach { (prompt, reply) ->
                            TactileButton(
                                onClick = {
                                    onPlayJellyClick()
                                    onUpdateRoom {
                                        it.copy(
                                            affinity = it.affinity + 3,
                                            mood = (it.mood + 5).coerceAtMost(100),
                                        )
                                    }
                                    onTriggerReaction(reply, "+3 ♥", StyleE.CandyPink)
                                    onDismiss()
                                },
                                containerColor = Color.White,
                                cornerRadius = 6.dp,
                                shadowOffset = 2.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "▸ $prompt",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StyleA.Ink,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }

        LobbySheetType.WARDROBE_ALBUM -> {
            var subTab by remember { mutableIntStateOf(0) } // 0=换装, 1=场景, 2=手账相册
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color.Transparent,
                dragHandle = null,
            ) {
                RetroWindowPanel(
                    windowTitle = if (subTab == 2) "DIARY_ALBUM.LOG" else "CLOSET_SYNC.OS",
                    headerColor = if (subTab == 2) StyleB.TaroLavender else StyleA.HeaderSky,
                    bodyColor = if (subTab == 2) StyleB.PaperWhite else StyleA.WindowBody,
                    borderColor = StyleC.Black,
                    onCloseClick = onDismiss,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(460.dp)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("👗 换装", "🏠 主题", "📔 相册").forEachIndexed { idx, label ->
                                TactileLabelButton(
                                    text = label,
                                    onClick = {
                                        onPlayJellyClick()
                                        subTab = idx
                                    },
                                    containerColor = if (subTab == idx) StyleE.HeroYellow else StyleB.BgMist,
                                    cornerRadius = 6.dp,
                                    shadowOffset = 2.dp,
                                    fontSizeSp = 12f,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        when (subTab) {
                            0 -> {
                                Text("切换 OC（桌面歌唱桌宠实时同步）", fontSize = 12.sp, fontWeight = FontWeight.Black, color = StyleA.Ink)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    GameRegistry.ocCharacters.forEach { oc ->
                                        StyledChip(
                                            selected = room.activeOcId == oc.id,
                                            label = oc.name.substringBefore(" · "),
                                            onClick = {
                                                onPlayJellyClick()
                                                onUpdateRoom { it.copy(activeOcId = oc.id, ocName = oc.name.substringBefore(" · ")) }
                                                onTriggerReaction("切换到「${oc.name}」啦！", "SYNC!", StyleE.CandySky)
                                            },
                                        )
                                    }
                                }

                                OutfitRow(
                                    title = "发型",
                                    selectedId = room.outfit.hairId,
                                    options = listOf("hair_jelly_bob" to "软萌碎发", "hair_spiky_night" to "夜巡翘毛", "hair_twin_tails" to "元气双马尾"),
                                    onSelect = { id, label ->
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(outfit = it.outfit.copy(hairId = id)) }
                                        onTriggerReaction("换上「$label」！", "✨", StyleE.HeroYellow)
                                    },
                                )
                                OutfitRow(
                                    title = "上衣",
                                    selectedId = room.outfit.topId,
                                    options = listOf("top_hoodie_black" to "黑夜卫衣", "top_hoodie_mint" to "薄荷软胶", "top_sailor_berry" to "草莓水手", "top_star_hoodie" to "星空披风"),
                                    onSelect = { id, label ->
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(outfit = it.outfit.copy(topId = id)) }
                                        onTriggerReaction("换上「$label」！", "DRESS!", StyleE.CandyPink)
                                    },
                                )
                                OutfitRow(
                                    title = "下装",
                                    selectedId = room.outfit.bottomId,
                                    options = listOf("bottom_shorts_cream" to "奶油短裤", "bottom_pants_dark" to "夜影长裤", "bottom_skirt_berry" to "莓果百褶裙"),
                                    onSelect = { id, _ ->
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(outfit = it.outfit.copy(bottomId = id)) }
                                    },
                                )
                                OutfitRow(
                                    title = "鞋履",
                                    selectedId = room.outfit.shoesId,
                                    options = listOf("shoes_sneaker_berry" to "厚底运动鞋", "shoes_boots_night" to "夜巡短靴", "shoes_slipper_cat" to "猫爪拖鞋"),
                                    onSelect = { id, _ ->
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(outfit = it.outfit.copy(shoesId = id)) }
                                    },
                                )
                                OutfitRow(
                                    title = "配饰",
                                    selectedId = room.outfit.accessoryId,
                                    options = listOf("acc_cat_ears" to "软萌猫耳", "acc_star_clip" to "星糖发卡", "acc_bunny_ears" to "兔子软耳", "acc_bat_pin" to "蝙蝠徽章"),
                                    onSelect = { id, label ->
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(outfit = it.outfit.copy(accessoryId = id)) }
                                        onTriggerReaction("戴上「$label」！", "CUTE!", StyleE.CandyMint)
                                    },
                                )

                                TactileLabelButton(
                                    text = "收藏这套穿搭",
                                    icon = Icons.Filled.Checkroom,
                                    containerColor = StyleA.HeaderPink,
                                    onClick = {
                                        onPlayJellyClick()
                                        onToggleFavorite(
                                            FavoriteType.OUTFIT,
                                            "${room.activeOcId}_${room.outfit.hairId}_${room.outfit.topId}_${room.outfit.accessoryId}",
                                            "${room.ocName} · 定制穿搭",
                                            "${room.outfit.hairId} · ${room.outfit.topId} · ${room.outfit.accessoryId}",
                                        )
                                        onTriggerReaction("穿搭已存入图鉴收藏夹！", "SAVED!", StyleE.HeroYellow)
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            1 -> {
                                Text("切换背景氛围色", fontSize = 12.sp, fontWeight = FontWeight.Black, color = StyleA.Ink)
                                val themes =
                                    listOf(
                                        "wall_night_city" to "哥谭月夜",
                                        "wall_mint" to "奶油薄荷",
                                        "wall_sunset" to "落日橘子",
                                        "wall_berry" to "浅樱草莓",
                                    )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    themes.forEach { (id, label) ->
                                        StyledChip(
                                            selected = room.wallpaperId == id,
                                            label = label,
                                            onClick = {
                                                onPlayJellyClick()
                                                onUpdateRoom { it.copy(wallpaperId = id) }
                                                onTriggerReaction("小屋换成「$label」风格啦！", "THEME!", StyleE.CandySky)
                                            },
                                        )
                                    }
                                }
                                TactileLabelButton(
                                    text = "收藏当前房间搭配",
                                    icon = Icons.Filled.Home,
                                    containerColor = StyleA.HeaderMint,
                                    onClick = {
                                        onPlayJellyClick()
                                        onToggleFavorite(
                                            FavoriteType.ROOM,
                                            "room_${room.wallpaperId}",
                                            "${room.ocName}的小屋装扮",
                                            "主题：${room.wallpaperId}",
                                        )
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            2 -> {
                                TactileLabelButton(
                                    text = "拍摄一张立拍得手账快照",
                                    icon = Icons.Filled.CameraAlt,
                                    containerColor = StyleB.TapeYellow,
                                    onClick = {
                                        onPlayJellyClick()
                                        val note = "${room.ocName} · 房间时刻 · Lv.${room.level} · 好感 ${room.affinity}"
                                        onUpdateRoom { it.copy(albumNotes = listOf(note) + it.albumNotes) }
                                        onToggleFavorite(
                                            FavoriteType.ALBUM,
                                            "album_${System.currentTimeMillis()}",
                                            "房间快照",
                                            note,
                                        )
                                        onTriggerReaction("咔嚓！已贴进你的像素手账！", "SNAP!", StyleE.HeroYellow)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                room.albumNotes.forEachIndexed { idx, note ->
                                    JournalNoteCard(
                                        bgColor = if (idx % 2 == 0) StyleB.PaperWhite else StyleB.MintNote,
                                        tapeColor = if (idx % 2 == 0) StyleB.TapeYellow else null,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "MEMO #${room.albumNotes.size - idx}  $note",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StyleB.InkSlate,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        LobbySheetType.GAME_HUB -> {
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color.Transparent,
                dragHandle = null,
            ) {
                RetroWindowPanel(
                    windowTitle = "ARCADE_HUB.EXE · 26/26",
                    headerColor = StyleE.HeroYellow,
                    bodyColor = StyleC.BgCream,
                    borderColor = StyleC.Black,
                    onCloseClick = onDismiss,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BrutalSkewTag("HOT GAMES // 26 PLAYABLE", bgColor = StyleC.AcidGreen)
                            TextButton(onClick = {
                                onDismiss()
                                onOpenArcade()
                            }) {
                                Text("完整游戏厅 >", fontWeight = FontWeight.Black, color = StyleC.Black)
                            }
                        }

                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(370.dp)
                                    .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GameRegistry.allGames.filter { it.status.isPlayable }.forEach { game ->
                                TactileButton(
                                    onClick = {
                                        onPlayJellyClick()
                                        onDismiss()
                                        onOpenGame(game.id)
                                    },
                                    containerColor = Color.White,
                                    cornerRadius = 6.dp,
                                    shadowOffset = 3.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(36.dp)
                                                    .background(Color(game.accentColorHex), RoundedCornerShape(4.dp))
                                                    .border(2.dp, StyleC.Black, RoundedCornerShape(4.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "${game.orderNumber}",
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 13.sp,
                                                color = StyleC.Black,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(game.title, fontSize = 14.sp, fontWeight = FontWeight.Black, color = StyleC.Black)
                                            Text(
                                                game.shortDescription,
                                                fontSize = 11.sp,
                                                color = StyleA.InkSub,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .background(StyleE.HeroYellow, RoundedCornerShape(4.dp))
                                                    .border(1.5.dp, StyleC.Black, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = "游玩", tint = StyleC.Black, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutfitRow(
    title: String,
    selectedId: String,
    options: List<Pair<String, String>>,
    onSelect: (String, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp, color = StyleA.Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (id, label) ->
                StyledChip(selected = selectedId == id, label = label, onClick = { onSelect(id, label) })
            }
        }
    }
}

@Composable
private fun StyledChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = StyleC.Black,
            )
        },
        shape = RoundedCornerShape(6.dp),
        colors =
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = StyleE.HeroYellow,
                containerColor = Color.White,
            ),
        border = BorderStroke(1.8.dp, StyleC.Black),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
    )
}

@Composable
fun LobbyRenameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(currentName) { androidx.compose.runtime.mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StyleA.WindowBody,
        title = { Text("修改角色昵称", fontWeight = FontWeight.Black, color = StyleC.Black) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(12) },
                singleLine = true,
                placeholder = { Text("角色 1") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TactileLabelButton(
                text = "保存",
                containerColor = StyleE.HeroYellow,
                shadowOffset = 2.dp,
                onClick = { onSave(text.ifBlank { "角色 1" }) },
                modifier = Modifier.width(90.dp),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = StyleA.InkSub) }
        },
    )
}

@Composable
fun LobbyStarDialog(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onClaimCheckIn: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StyleA.WindowBody,
        title = { Text("⭐ 星星糖 · ${room.starCount}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = StyleC.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("每日签到、互动摸头或通关小游戏即可获得星星糖代币。", fontSize = 13.sp, color = StyleA.InkSub)
                if (!room.dailyCheckInDone) {
                    TactileLabelButton(
                        text = "领取今日打卡 (+5 ⭐)",
                        icon = Icons.Filled.Star,
                        containerColor = StyleE.HeroYellow,
                        onClick = onClaimCheckIn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text("今日已领取过啦~ 明天继续来玩！", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("好的", fontWeight = FontWeight.Black, color = StyleC.Black) }
        },
    )
}
