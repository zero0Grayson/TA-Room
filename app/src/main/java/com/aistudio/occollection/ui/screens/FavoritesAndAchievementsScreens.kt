package com.aistudio.occollection.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.juice.pixelJournalBackground
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.FavoriteType
import com.aistudio.occollection.core.registry.GameRegistry

@Composable
fun FavoritesScreen(
    state: CollectionState,
    onRemoveFavorite: (FavoriteType, String, String, String) -> Unit,
    onOpenGame: (String) -> Unit,
    onOpenOcRoom: () -> Unit,
    onPlayJellyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by remember { mutableStateOf<FavoriteType?>(null) }
    val items =
        remember(state.favorites, selectedFilter) {
            state.favorites.filter { selectedFilter == null || it.type == selectedFilter }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .pixelJournalBackground()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        com.aistudio.occollection.core.juice.JournalNoteCard(
            bgColor = com.aistudio.occollection.core.juice.StyleB.PaperWhite,
            tapeColor = com.aistudio.occollection.core.juice.StyleB.TapeYellow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "DIARY // 我的图鉴与收藏",
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = com.aistudio.occollection.core.juice.StyleB.InkSlate,
                )
                Text(
                    "收录喜欢的关卡、穿搭方案、小屋主题与手账快照。",
                    fontSize = 12.sp,
                    color = com.aistudio.occollection.core.juice.StyleB.InkMuted,
                )
            }
        }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = {
                    onPlayJellyClick()
                    selectedFilter = null
                },
                label = { Text("全部 (${state.favorites.size})") },
            )
            FavoriteType.entries.forEach { t ->
                FilterChip(
                    selected = selectedFilter == t,
                    onClick = {
                        onPlayJellyClick()
                        selectedFilter = if (selectedFilter == t) null else t
                    },
                    label = { Text(t.label) },
                )
            }
        }

        if (items.isEmpty()) {
            JellyCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("暂时还没有收藏内容", fontWeight = FontWeight.Bold)
                    Text("去游戏厅点亮爱心，或在 OC 房间保存穿搭与照片吧！", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items.forEach { entry ->
                JellyCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onPlayJellyClick()
                        when (entry.type) {
                            FavoriteType.GAME -> {
                                val g = GameRegistry.findById(entry.refId)
                                if (g?.status?.isPlayable == true) onOpenGame(g.id)
                            }
                            else -> onOpenOcRoom()
                        }
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(entry.type.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(entry.title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text(entry.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                onPlayJellyClick()
                                onRemoveFavorite(entry.type, entry.refId, entry.title, entry.subtitle)
                            },
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "取消收藏")
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(64.dp))
    }
}

@Composable
fun AchievementsScreen(
    state: CollectionState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val unlockedCount = state.unlockedAchievements.size
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column {
                Text("成就勋章馆", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "已解锁 $unlockedCount / ${GameRegistry.achievements.size} · 当前总积分 ${state.totalPoints}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        GameRegistry.achievements.forEach { ach ->
            val unlocked = state.unlockedAchievements.containsKey(ach.id)
            JellyCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (unlocked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                accentColor = if (unlocked) JellyPalette.MintJelly else JellyPalette.OutlineSoft,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = if (unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (unlocked) JellyPalette.LemonJelly else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ach.title, fontWeight = FontWeight.ExtraBold)
                        Text(ach.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = if (unlocked) "已获 +${ach.pointsReward}" else "+${ach.pointsReward} 分",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (unlocked) JellyPalette.MintJelly else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
