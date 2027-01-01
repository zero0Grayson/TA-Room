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
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.aistudio.occollection.core.model.PetInstance

@Composable
fun RoomBedModal(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onNotify: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF7F8FC),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).widthIn(max = 440.dp).testTag("room_bed_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "温馨双人床 · 睡眠与休息", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                    IconButton(onClick = { onPlayJellyClick(); onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF647087))
                    }
                }
                Text(text = "让 OC 上床睡觉可以恢复全部体力、提升心情，并领取每日睡眠奖励。", fontSize = 12.sp, color = Color(0xFF647087))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "床铺款式选择", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("bed_pink" to "软粉甜心", "bed_mint" to "薄荷森林", "bed_star" to "星空夜梦").forEach { (id, label) ->
                                val selected = room.beddingStyle == id
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) Color(0xFFFF6B97) else Color(0xFFF1F4FA),
                                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(beddingStyle = id) }
                                    },
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else Color(0xFF1E2433),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFEDF2),
                    border = BorderStroke(1.dp, Color(0xFFFFB5C5)),
                    modifier = Modifier.fillMaxWidth().clickable {
                        onPlayJellyClick()
                        onUpdateRoom { it.copy(mood = 100, satiety = 100, starCount = it.starCount + 10) }
                        onNotify("呼噜呼噜~ 体力与心情已拉满，获得了 +10 星星糖奖励！")
                        onDismiss()
                    },
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFFF6B97)), contentAlignment = Alignment.Center) {
                            Text(text = "💤", fontSize = 18.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "上床午休 / 深度睡眠", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                            Text(text = "恢复状态 · 领取 +10 星星糖", fontSize = 11.sp, color = Color(0xFF647087))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomWindowModal(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onNotify: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF7F8FC),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).widthIn(max = 440.dp).testTag("room_window_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "星空观景窗 · 窗外天气与景色", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                    IconButton(onClick = { onPlayJellyClick(); onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF647087))
                    }
                }
                Text(text = "切换窗外天气和时间，OC 会根据窗外景色走到窗边看风景。", fontSize = 12.sp, color = Color(0xFF647087))

                val weathers = listOf("starry" to "🌃 繁星夜空", "sunny" to "☀️ 晴朗白昼", "rainy" to "🌧️ 浪漫雨夜", "snow" to "❄️ 飘雪冬景")
                weathers.forEach { (id, label) ->
                    val selected = room.weatherState == id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) Color(0xFFE0F2FE) else Color.White,
                        border = BorderStroke(1.dp, if (selected) Color(0xFF0284C7) else Color(0xFFE5E9F2)),
                        modifier = Modifier.fillMaxWidth().clickable {
                            onPlayJellyClick()
                            onUpdateRoom { it.copy(weatherState = id) }
                            onNotify("窗外已切换为：$label")
                        },
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                            if (selected) Text(text = "当前", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomDisplayModal(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF7F8FC),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).widthIn(max = 440.dp).testTag("room_display_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "荣誉展示柜 · 奖杯与收藏", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                    IconButton(onClick = { onPlayJellyClick(); onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF647087))
                    }
                }
                Column(modifier = Modifier.height(240.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    room.trophies.forEach { trophy ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(text = "🏆", fontSize = 20.sp)
                                Column {
                                    Text(text = trophy, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                                    Text(text = "已由小游戏及小屋日常解锁", fontSize = 11.sp, color = Color(0xFF647087))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomFishTankModal(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onNotify: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF7F8FC),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).widthIn(max = 440.dp).testTag("room_fishtank_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "梦幻鱼缸 · 观赏鱼与水族箱", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                    IconButton(onClick = { onPlayJellyClick(); onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF647087))
                    }
                }
                Text(text = "鱼缸里的小鱼正在欢快地游动。你可以投喂鱼食或增加观赏鱼数量。", fontSize = 12.sp, color = Color(0xFF647087))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE0F2FE),
                    border = BorderStroke(1.dp, Color(0xFF7DD3FC)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "🐠 🐡 🐬 鲨鱼宝宝", fontSize = 24.sp)
                        Text(text = "当前鱼缸内游动着 ${room.fishCount} 只可爱小鱼", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0369A1))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White,
                                modifier = Modifier.clickable {
                                    onPlayJellyClick()
                                    onUpdateRoom { it.copy(fishCount = (it.fishCount + 1).coerceAtMost(8)) }
                                    onNotify("成功放入了一只新观赏鱼！")
                                },
                            ) {
                                Text(text = "➕ 增加小鱼", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White,
                                modifier = Modifier.clickable {
                                    onPlayJellyClick()
                                    onNotify("投喂鱼食成功！小鱼们欢快地冒起泡泡~")
                                },
                            ) {
                                Text(text = "🍞 投喂鱼食", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomStorageModal(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onNotify: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF7F8FC),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).widthIn(max = 440.dp).testTag("room_storage_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "收纳整理箱 · 家具摆放管理", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                    IconButton(onClick = { onPlayJellyClick(); onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF647087))
                    }
                }
                Text(text = "房间内已摆放 ${room.furniture.size} 件家具。点击可将其重置回默认摆放位置。", fontSize = 12.sp, color = Color(0xFF647087))

                Column(modifier = Modifier.height(240.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    room.furniture.forEach { furn ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = furn.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                                Text(text = "位置 (${(furn.xFraction * 100).toInt()}%, ${(furn.yFraction * 100).toInt()}%)", fontSize = 11.sp, color = Color(0xFF647087))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomPetsModal(
    room: OcRoomState,
    onDismiss: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onNotify: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF7F8FC),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).widthIn(max = 460.dp).testTag("room_pets_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Pets, contentDescription = null, tint = Color(0xFFFF6B97))
                        Text(text = "房间宠物管理中心", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                    }
                    IconButton(onClick = { onPlayJellyClick(); onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF647087))
                    }
                }
                Text(text = "提示：宠物窝是宠物休息的地方（非商店）。你可以新增猫、狗、鸟、蛇或自定义移动方式的宠物！", fontSize = 11.sp, color = Color(0xFF647087))

                Column(modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    room.pets.forEach { pet ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFFFEDF2)), contentAlignment = Alignment.Center) {
                                    Text(text = when (pet.species) {
                                        "cat" -> "🐱"
                                        "dog" -> "🐶"
                                        "bird" -> "🐦"
                                        "snake" -> "🐍"
                                        else -> "🐾"
                                    }, fontSize = 18.sp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = pet.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                                    Text(text = "移动方式：${if (pet.movementType == "air") "空中飞行" else "地面活动"} · 状态：活跃", fontSize = 11.sp, color = Color(0xFF647087))
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFFF6B97),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).clickable {
                        onPlayJellyClick()
                        val nextPet = PetInstance(
                            id = "custom_pet_${System.currentTimeMillis()}",
                            name = "新宠物 ${room.pets.size + 1}",
                            species = "custom",
                            movementType = "ground",
                            xFrac = 0.5f,
                            yFrac = 0.75f,
                        )
                        onUpdateRoom { it.copy(pets = it.pets + nextPet) }
                        onNotify("成功领养并召唤了新宠物！")
                    },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                        Text(text = "+ 领养 / 添加新宠物", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
