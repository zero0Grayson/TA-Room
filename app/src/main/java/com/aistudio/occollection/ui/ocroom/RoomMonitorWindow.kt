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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.jelly.OcArtImage
import com.aistudio.occollection.core.juice.PixelConsolePalette
import com.aistudio.occollection.core.juice.PixelTriColorBar
import com.aistudio.occollection.core.registry.GameRegistry
import com.example.R

enum class RoomWindowMode {
    ROOM,
    COMPUTER_HOME,
    COMPUTER_GAMES,
}

/**
 * Retro Pixel Console Computer Monitor view:
 * - Matte Black CRT chassis with Blue / Red / Yellow arcade bezel trim
 * - Computer Home: [📁 购物] & [📁 游戏] two large interactive folders
 * - Computer Games: 2 columns x 3 rows of game folders + bottom [< 1/X >] page bar
 */
@Composable
fun RoomComputerMonitorView(
    mode: RoomWindowMode,
    onBackToRoom: () -> Unit,
    onBackToComputerHome: () -> Unit,
    onOpenShopping: () -> Unit,
    onOpenGameList: () -> Unit,
    onSelectGame: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = PixelConsolePalette.ConsoleMatte,
        border = BorderStroke(2.5.dp, PixelConsolePalette.PixelBlue),
        modifier = modifier.testTag("room_computer_monitor_frame"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Monitor Top Status / Header Bar
            Surface(
                color = PixelConsolePalette.BodyBlack,
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PixelConsolePalette.PanelElevated,
                            border = BorderStroke(1.2.dp, PixelConsolePalette.PixelBlue),
                            modifier =
                                Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        when (mode) {
                                            RoomWindowMode.COMPUTER_GAMES -> onBackToComputerHome()
                                            else -> onBackToRoom()
                                        }
                                    }.testTag("monitor_top_back_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "返回",
                                    tint = PixelConsolePalette.PixelBlue,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (mode == RoomWindowMode.COMPUTER_GAMES) "返回电脑" else "返回房间",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PixelConsolePalette.InkWhite,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Text(
                        text = if (mode == RoomWindowMode.COMPUTER_HOME) "CRT // 桌面" else "ARCADE // 游戏仓",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = PixelConsolePalette.PixelYellow,
                        maxLines = 1,
                        softWrap = false,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(PixelConsolePalette.PixelGreen),
                        )
                        Text(
                            text = "ON",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.PixelGreen,
                        )
                    }
                }
            }

            PixelTriColorBar(heightDp = 3.dp)

            // Monitor Screen Inner Display with pixel CRT artwork scrim
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(PixelConsolePalette.ScreenVoid),
            ) {
                OcArtImage(
                    resId = R.drawable.img_pixel_monitor_bg,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.24f },
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(PixelConsolePalette.BodyBlack.copy(alpha = 0.42f)),
                )

                when (mode) {
                    RoomWindowMode.COMPUTER_HOME -> {
                        ComputerHomeDesktop(
                            onOpenShopping = onOpenShopping,
                            onOpenGameList = onOpenGameList,
                            onPlayJellyClick = onPlayJellyClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    RoomWindowMode.COMPUTER_GAMES -> {
                        ComputerGameListView(
                            onSelectGame = onSelectGame,
                            onPlayJellyClick = onPlayJellyClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

/**
 * Two large pixel console folders: [购物] & [游戏]
 */
@Composable
private fun ComputerHomeDesktop(
    onOpenShopping: () -> Unit,
    onOpenGameList: () -> Unit,
    onPlayJellyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Folder 1: 购物 (Shopping - Electric Blue Accent)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = PixelConsolePalette.PanelDark.copy(alpha = 0.94f),
                border = BorderStroke(2.dp, PixelConsolePalette.PixelBlue),
                modifier =
                    Modifier
                        .weight(1f)
                        .height(144.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onPlayJellyClick()
                            onOpenShopping()
                        }.testTag("computer_folder_shopping"),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(PixelConsolePalette.PixelBlue))
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PixelConsolePalette.CobaltTrim),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = "📁", fontSize = 26.sp)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "购物",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.InkWhite,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "零食 · 服装 · 宠物",
                            fontSize = 10.sp,
                            color = PixelConsolePalette.PixelBlue,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Folder 2: 游戏 (Games - Crimson Red Accent)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = PixelConsolePalette.PanelDark.copy(alpha = 0.94f),
                border = BorderStroke(2.dp, PixelConsolePalette.PixelRed),
                modifier =
                    Modifier
                        .weight(1f)
                        .height(144.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onPlayJellyClick()
                            onOpenGameList()
                        }.testTag("computer_folder_games"),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(PixelConsolePalette.PixelRed))
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PixelConsolePalette.PixelRed),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = "🎮", fontSize = 26.sp)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "游戏",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.InkWhite,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "6款/页 · 街机与益智",
                            fontSize = 10.sp,
                            color = PixelConsolePalette.PixelYellow,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 6 game folder tiles (2 columns x 3 rows) + bottom [< 1/X >] page bar
 */
@Composable
private fun ComputerGameListView(
    onSelectGame: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val games = remember { GameRegistry.allGames.filter { it.status.isPlayable } }
    val pageSize = 6
    val totalPages = ((games.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    var page by remember { mutableIntStateOf(0) }
    val safePage = page.coerceIn(0, totalPages - 1)
    val pageGames = remember(safePage, games) { games.drop(safePage * pageSize).take(pageSize) }
    val trimCycle = listOf(PixelConsolePalette.PixelBlue, PixelConsolePalette.PixelRed, PixelConsolePalette.PixelYellow)

    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 2 Columns x 3 Rows grid
        val rows = pageGames.chunked(2)
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            for (r in 0 until 3) {
                val rowItems = rows.getOrNull(r).orEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (c in 0 until 2) {
                        val g = rowItems.getOrNull(c)
                        val accent = trimCycle[(r * 2 + c) % trimCycle.size]
                        if (g != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PixelConsolePalette.PanelDark.copy(alpha = 0.94f),
                                border = BorderStroke(1.5.dp, accent),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            onPlayJellyClick()
                                            onSelectGame(g.id)
                                        }.testTag("computer_game_${g.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(6.dp, 26.dp)
                                                .background(accent, RoundedCornerShape(2.dp)),
                                    )
                                    Text(text = "📁", fontSize = 18.sp)
                                    Text(
                                        text = g.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PixelConsolePalette.InkWhite,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Bottom Page Bar: < 1 / X >
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (safePage > 0) {
                        onPlayJellyClick()
                        page = safePage - 1
                    }
                },
                enabled = safePage > 0,
                modifier = Modifier.testTag("computer_page_prev"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "上一页",
                    tint = if (safePage > 0) PixelConsolePalette.PixelYellow else PixelConsolePalette.HairlineDark,
                )
            }
            Text(
                text = "${safePage + 1} / $totalPages",
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                color = PixelConsolePalette.PixelYellow,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            IconButton(
                onClick = {
                    if (safePage < totalPages - 1) {
                        onPlayJellyClick()
                        page = safePage + 1
                    }
                },
                enabled = safePage < totalPages - 1,
                modifier = Modifier.testTag("computer_page_next"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "下一页",
                    tint = if (safePage < totalPages - 1) PixelConsolePalette.PixelYellow else PixelConsolePalette.HairlineDark,
                )
            }
        }
    }
}

/**
 * Cross D-Pad (`十字方向键`) styled as a matte-black retro console directional pad.
 */
@Composable
fun RoomCrossDPad(
    onDirection: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val btnSize = 34.dp
    Column(
        modifier = modifier.testTag("room_cross_dpad"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        DPadButton(
            icon = Icons.Filled.KeyboardArrowUp,
            label = "上",
            onClick = { onDirection(Offset(0f, -1f)) },
            btnSize = btnSize,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DPadButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                label = "左",
                onClick = { onDirection(Offset(-1f, 0f)) },
                btnSize = btnSize,
            )
            Box(
                modifier =
                    Modifier
                        .size(btnSize)
                        .clip(RoundedCornerShape(4.dp))
                        .background(PixelConsolePalette.PanelElevated),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(PixelConsolePalette.PixelRed),
                )
            }
            DPadButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                label = "右",
                onClick = { onDirection(Offset(1f, 0f)) },
                btnSize = btnSize,
            )
        }
        DPadButton(
            icon = Icons.Filled.KeyboardArrowDown,
            label = "下",
            onClick = { onDirection(Offset(0f, 1f)) },
            btnSize = btnSize,
        )
    }
}

@Composable
private fun DPadButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    btnSize: androidx.compose.ui.unit.Dp,
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = PixelConsolePalette.PanelDark,
        border = BorderStroke(1.5.dp, PixelConsolePalette.PixelBlue),
        modifier =
            Modifier
                .minimumInteractiveComponentSize()
                .size(btnSize)
                .clip(RoundedCornerShape(4.dp))
                .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = label,
                tint = PixelConsolePalette.InkWhite,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
