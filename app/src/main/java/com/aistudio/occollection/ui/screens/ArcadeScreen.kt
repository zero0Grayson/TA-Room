package com.aistudio.occollection.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.ContentScale
import com.aistudio.occollection.core.jelly.JellyButton
import com.aistudio.occollection.core.jelly.JellyCard
import com.aistudio.occollection.core.jelly.JellyPalette
import com.aistudio.occollection.core.jelly.OcArtImage
import com.aistudio.occollection.core.jelly.PocketWindowCard
import com.aistudio.occollection.core.jelly.drawJellySphere
import com.aistudio.occollection.core.jelly.pastelDotGridBackground
import com.aistudio.occollection.core.jelly.stickerShadow
import com.aistudio.occollection.core.juice.neoBrutalStripeBackground
import com.aistudio.occollection.core.model.AssetStatus
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.FavoriteType
import com.aistudio.occollection.core.model.GameCategory
import com.aistudio.occollection.core.model.GameDevStatus
import com.aistudio.occollection.core.model.MinigameDefinition
import com.aistudio.occollection.core.model.ResolvedAssetEntry
import com.aistudio.occollection.core.registry.GameRegistry
import com.example.R

@Composable
fun ArcadeScreen(
    state: CollectionState,
    resolveAssets: (String) -> List<ResolvedAssetEntry>,
    onLaunchGame: (String) -> Unit,
    onToggleFavorite: (FavoriteType, String, String, String) -> Unit,
    onPlayJellyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember { mutableStateOf<GameCategory?>(null) }
    var playableOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var inspectingUnfinishedGame by remember { mutableStateOf<MinigameDefinition?>(null) }

    val filteredGames =
        remember(selectedCategory, playableOnly, searchQuery) {
            GameRegistry.allGames.filter { game ->
                val catOk = selectedCategory == null || game.category == selectedCategory
                val statusOk = !playableOnly || game.status.isPlayable
                val queryOk =
                    searchQuery.isBlank() ||
                        game.title.contains(searchQuery, ignoreCase = true) ||
                        game.shortDescription.contains(searchQuery, ignoreCase = true)
                catOk && statusOk && queryOk
            }
        }

    val recentPlayedGames =
        remember(state.scoresByGame) {
            state.scoresByGame.values
                .filter { it.playCount > 0 }
                .sortedByDescending { it.lastPlayedEpochMs }
                .mapNotNull { GameRegistry.findById(it.gameId) }
                .take(4)
        }

    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalStripeBackground()
                .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            com.aistudio.occollection.core.juice.RetroWindowPanel(
                windowTitle = "ARCADE_26.EXE // ALL PLAYABLE",
                headerColor = com.aistudio.occollection.core.juice.StyleE.HeroYellow,
                bodyColor = com.aistudio.occollection.core.juice.StyleC.BgCharcoal,
                borderColor = com.aistudio.occollection.core.juice.StyleC.Black,
                cornerRadius = 10.dp,
                shadowOffset = 4.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(136.dp),
                ) {
                    OcArtImage(
                        resId = R.drawable.img_oc_hero_banner,
                        contentDescription = "游戏厅梦幻像素街机横幅",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF0F0A19).copy(alpha = 0.84f),
                                            Color(0xFF0F0A19).copy(alpha = 0.28f),
                                        ),
                                    ),
                                ),
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            com.aistudio.occollection.core.juice.BrutalSkewTag(
                                text = "★ 26 / 26 全解锁",
                                bgColor = com.aistudio.occollection.core.juice.StyleC.AcidGreen,
                            )
                            Text(
                                text = "OC 街头游乐园",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                            )
                            Text(
                                text = "动作机能 · 暗黑音游 · 像素手账 · 复古养成",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = com.aistudio.occollection.core.juice.StyleD.NeonYellow,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier =
                                Modifier
                                    .size(88.dp)
                                    .border(2.5.dp, com.aistudio.occollection.core.juice.StyleC.Black, RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White),
                        ) {
                            OcArtImage(
                                resId = R.drawable.img_oc_arcade_mascot,
                                contentDescription = "游戏厅吉祥物",
                                contentScale = ContentScale.Crop,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                        .clip(RoundedCornerShape(9.dp)),
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜索小游戏名称或玩法...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategory == null && !playableOnly,
                    onClick = {
                        onPlayJellyClick()
                        selectedCategory = null
                        playableOnly = false
                    },
                    label = { Text("全部 (${GameRegistry.allGames.size})") },
                )
                FilterChip(
                    selected = playableOnly,
                    onClick = {
                        onPlayJellyClick()
                        playableOnly = !playableOnly
                    },
                    label = { Text("已上线可玩 (${GameRegistry.allGames.count { it.status.isPlayable }})") },
                )
                GameCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            onPlayJellyClick()
                            selectedCategory = if (selectedCategory == cat) null else cat
                        },
                        label = { Text(cat.displayName) },
                    )
                }
            }
        }

        if (recentPlayedGames.isNotEmpty() && selectedCategory == null && searchQuery.isBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("最近游玩", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        recentPlayedGames.forEach { g ->
                            val high = state.scoresByGame[g.id]?.highScore ?: 0
                            JellyCard(
                                cornerRadius = 16.dp,
                                onClick = {
                                    onPlayJellyClick()
                                    if (g.status.isPlayable) onLaunchGame(g.id) else inspectingUnfinishedGame = g
                                },
                            ) {
                                Column {
                                    Text(g.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("最高 $high", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        items(filteredGames, key = { it.id }) { game ->
            val scoreRec = state.scoresByGame[game.id]
            val isFav = state.favorites.any { it.id == "${FavoriteType.GAME.name}:${game.id}" }
            val assets = remember(game.id) { resolveAssets(game.id) }
            val hasOfficialArt = assets.any { it.status == AssetStatus.OFFICIAL }
            val statusColor =
                when (game.status) {
                    GameDevStatus.COMPLETED -> JellyPalette.MintJelly
                    GameDevStatus.TESTING -> JellyPalette.SkyJelly
                    GameDevStatus.IN_DEVELOPMENT -> JellyPalette.LemonJelly
                    GameDevStatus.PLANNED -> JellyPalette.InkSoft
                }

            JellyCard(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("arcade_game_card_${game.id}"),
                accentColor = Color(game.accentColorHex),
                onClick = {
                    onPlayJellyClick()
                    if (game.status.isPlayable) {
                        onLaunchGame(game.id)
                    } else {
                        inspectingUnfinishedGame = game
                    }
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Game Cover: Night Patrol keeps dark pixel badge; others use Q-弹 jelly cover
                    Box(
                        modifier =
                            Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (game.usesJellyStyle) {
                                        Color(game.accentColorHex).copy(alpha = 0.22f)
                                    } else {
                                        Color(0xFF101A29)
                                    },
                                ).border(
                                    1.5.dp,
                                    Color(game.accentColorHex).copy(alpha = 0.65f),
                                    RoundedCornerShape(16.dp),
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (game.usesJellyStyle) {
                            Canvas(modifier = Modifier.size(44.dp)) {
                                drawJellySphere(
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.minDimension * 0.44f,
                                    color = Color(game.accentColorHex),
                                )
                            }
                        }
                        Text(
                            text = "#${game.orderNumber}",
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            color = if (game.usesJellyStyle) JellyPalette.InkDeep else Color(0xFFF3CA62),
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(game.title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Box(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(statusColor.copy(alpha = 0.22f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = game.status.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = JellyPalette.InkDeep,
                                )
                            }
                        }
                        Text(
                            text = game.shortDescription,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = game.category.displayName,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (hasOfficialArt) "含正式素材" else "几何占位中",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (scoreRec != null && scoreRec.playCount > 0) {
                                Text(
                                    text = "最高 ${scoreRec.highScore}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = JellyPalette.MintJelly,
                                )
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = {
                                onPlayJellyClick()
                                onToggleFavorite(
                                    FavoriteType.GAME,
                                    game.id,
                                    game.title,
                                    "${game.category.displayName} · ${game.status.label}",
                                )
                            },
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "收藏游戏",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Icon(
                            imageVector = if (game.status.isPlayable) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                            contentDescription = if (game.status.isPlayable) "进入游玩" else "尚未完成",
                            tint = if (game.status.isPlayable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    inspectingUnfinishedGame?.let { game ->
        val assets = resolveAssets(game.id)
        AlertDialog(
            onDismissRequest = { inspectingUnfinishedGame = null },
            title = { Text("${game.title} · ${game.status.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(game.shortDescription)
                    Text("Q 弹设计规划：${game.qBounceNote}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Text("当前状态说明：该模块按第 13 章规范独立隔离，尚未达到可玩标准，因此暂不启动游戏逻辑，也不影响其他已完成游戏。", fontSize = 12.sp)
                    Text("素材清单：", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    assets.forEach { entry ->
                        Text("• ${entry.spec.displayName}：${entry.status.label}", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingUnfinishedGame = null }) {
                    Text("知道了")
                }
            },
        )
    }
}
