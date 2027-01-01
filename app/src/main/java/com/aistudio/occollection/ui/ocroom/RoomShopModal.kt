package com.aistudio.occollection.ui.ocroom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.registry.GameRegistry

/**
 * Star Token Exchange modal opened by tapping the Exchange Stand inside the OC Room.
 * - Tab 0: 服饰兑换 (unlocks items for Wardrobe)
 * - Tab 1: 零食兑换 (unlocks snacks & lets user place up to 3 snacks onto the room table)
 */
@Composable
fun RoomShopModal(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onOpenWardrobe: () -> Unit,
    onNotify: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = 服饰兑换, 1 = 零食兑换
    val shopOutfits = remember { GameRegistry.roomOutfitCatalog.filter { it.priceStars > 0 } }
    val snacks = GameRegistry.roomSnackCatalog

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF7F8FC),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 460.dp)
                    .testTag("room_shop_modal"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "星星兑换台",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E2433),
                            maxLines = 1,
                            softWrap = false,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(14.dp))
                                Text(
                                    text = "${room.starCount}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E2433),
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            onPlayJellyClick()
                            onDismiss()
                        },
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF647087))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("服饰兑换", "零食兑换").forEachIndexed { idx, label ->
                        val selected = tabIndex == idx
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) Color(0xFF1E2433) else Color.White,
                            border = if (selected) null else BorderStroke(1.dp, Color(0xFFE5E9F2)),
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        tabIndex = idx
                                    },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.White else Color(0xFF647087),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (tabIndex == 0) {
                        shopOutfits.forEach { item ->
                            val owned = item.id in room.unlockedOutfitIds
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color(item.colorHex).copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(text = item.emoji, fontSize = 18.sp)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1E2433),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (owned) "已解锁" else "需要 ★ ${item.priceStars}",
                                            fontSize = 11.sp,
                                            color = if (owned) Color(0xFF10B981) else Color(0xFF647087),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (owned) Color(0xFFECF4FF) else Color(0xFFFFDC66),
                                        modifier =
                                            Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    onPlayJellyClick()
                                                    if (owned) {
                                                        onDismiss()
                                                        onOpenWardrobe()
                                                    } else if (room.starCount >= item.priceStars) {
                                                        onUpdateRoom { cur ->
                                                            cur.copy(
                                                                starCount = cur.starCount - item.priceStars,
                                                                unlockedOutfitIds = cur.unlockedOutfitIds + item.id,
                                                            )
                                                        }
                                                        onNotify("已解锁「${item.label}」！可去衣帽间穿戴")
                                                    } else {
                                                        onNotify("星星糖不足，去桌面电脑玩游戏赚取吧~")
                                                    }
                                                },
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = if (owned) "去穿戴" else "★ ${item.priceStars} 兑换",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1E2433),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        snacks.forEach { snack ->
                            val owned = snack.priceStars == 0 || snack.id in room.unlockedSnackIds
                            val onTable = snack.id in room.activeTableSnackIds
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color(snack.colorHex).copy(alpha = 0.24f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(text = snack.emoji, fontSize = 18.sp)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = snack.label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1E2433),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "+${snack.moodBoost}心情 · +${snack.satietyBoost}饱食",
                                            fontSize = 11.sp,
                                            color = Color(0xFF647087),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color =
                                            when {
                                                !owned -> Color(0xFFFFDC66)
                                                onTable -> Color(0xFFEAFAF3)
                                                else -> Color(0xFFF1F4FA)
                                            },
                                        modifier =
                                            Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    onPlayJellyClick()
                                                    if (!owned) {
                                                        if (room.starCount >= snack.priceStars) {
                                                            onUpdateRoom { cur ->
                                                                val nextTable = (cur.activeTableSnackIds + snack.id).distinct().takeLast(3)
                                                                cur.copy(
                                                                    starCount = cur.starCount - snack.priceStars,
                                                                    unlockedSnackIds = cur.unlockedSnackIds + snack.id,
                                                                    activeTableSnackIds = nextTable,
                                                                )
                                                            }
                                                            onNotify("兑换了「${snack.label}」并摆上桌面啦！")
                                                        } else {
                                                            onNotify("星星糖不足，去桌面电脑玩游戏赚取吧~")
                                                        }
                                                    } else {
                                                        onUpdateRoom { cur ->
                                                            val nextTable =
                                                                if (snack.id in cur.activeTableSnackIds) {
                                                                    if (cur.activeTableSnackIds.size > 1) {
                                                                        cur.activeTableSnackIds - snack.id
                                                                    } else {
                                                                        cur.activeTableSnackIds
                                                                    }
                                                                } else {
                                                                    (cur.activeTableSnackIds + snack.id).distinct().takeLast(3)
                                                                }
                                                            cur.copy(activeTableSnackIds = nextTable)
                                                        }
                                                    }
                                                },
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text =
                                                    when {
                                                        !owned -> "★ ${snack.priceStars} 兑换"
                                                        onTable -> "已摆桌面"
                                                        else -> "摆上桌面"
                                                    },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1E2433),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
