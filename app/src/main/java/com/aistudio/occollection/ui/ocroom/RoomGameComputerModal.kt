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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SportsEsports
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.occollection.core.juice.PixelConsolePalette
import com.aistudio.occollection.core.juice.PixelTriColorBar
import com.aistudio.occollection.core.model.GameCategory
import com.aistudio.occollection.core.model.MinigameDefinition
import com.aistudio.occollection.core.registry.GameRegistry

/**
 * Clean 2x3 paginated game picker opened by tapping the desk computer inside the OC room:
 * Styled in Matte Black + Blue/Red/Yellow Pixel Console aesthetic.
 */
@Composable
fun RoomGameComputerModal(
    onDismiss: () -> Unit,
    onSelectGame: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
) {
    val games = remember { GameRegistry.allGames.filter { it.status.isPlayable } }
    val pageSize = 6
    val totalPages = ((games.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    var page by remember { mutableIntStateOf(0) }
    val safePage = page.coerceIn(0, totalPages - 1)
    val pageGames = remember(safePage, games) { games.drop(safePage * pageSize).take(pageSize) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PixelConsolePalette.ConsoleMatte,
            border = BorderStroke(2.dp, PixelConsolePalette.PixelBlue),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 460.dp)
                    .testTag("room_computer_game_modal"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PixelTriColorBar(heightDp = 3.dp)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PixelConsolePalette.PixelYellow),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.SportsEsports,
                                    contentDescription = null,
                                    tint = PixelConsolePalette.BodyBlack,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "房间电脑",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    color = PixelConsolePalette.InkWhite,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = "ARCADE CARTRIDGES",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PixelConsolePalette.PixelBlue,
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                onPlayJellyClick()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("computer_modal_close_btn"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭", tint = PixelConsolePalette.InkMuted)
                        }
                    }

                    // 2 Columns x 3 Rows grid (6 items per page)
                    val rows = pageGames.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (rIdx in 0 until 3) {
                            val rowItems = rows.getOrNull(rIdx).orEmpty()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                for (cIdx in 0 until 2) {
                                    val game = rowItems.getOrNull(cIdx)
                                    if (game != null) {
                                        val trimColor =
                                            when ((rIdx * 2 + cIdx) % 3) {
                                                0 -> PixelConsolePalette.PixelBlue
                                                1 -> PixelConsolePalette.PixelRed
                                                else -> PixelConsolePalette.PixelYellow
                                            }
                                        ComputerGameTile(
                                            game = game,
                                            borderColor = trimColor,
                                            onClick = {
                                                onPlayJellyClick()
                                                onDismiss()
                                                onSelectGame(game.id)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f).height(96.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Bottom pagination bar: 上一页 / x / y / 下一页
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PixelConsolePalette.PanelElevated,
                            border =
                                BorderStroke(
                                    1.2.dp,
                                    if (safePage > 0) PixelConsolePalette.PixelBlue else PixelConsolePalette.HairlineDark,
                                ),
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = safePage > 0) {
                                        onPlayJellyClick()
                                        page = (safePage - 1).coerceAtLeast(0)
                                    },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "上一页",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (safePage > 0) PixelConsolePalette.InkWhite else PixelConsolePalette.InkMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        Text(
                            text = "${safePage + 1} / $totalPages",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.PixelYellow,
                            maxLines = 1,
                            softWrap = false,
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PixelConsolePalette.PanelElevated,
                            border =
                                BorderStroke(
                                    1.2.dp,
                                    if (safePage < totalPages - 1) PixelConsolePalette.PixelBlue else PixelConsolePalette.HairlineDark,
                                ),
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = safePage < totalPages - 1) {
                                        onPlayJellyClick()
                                        page = (safePage + 1).coerceAtMost(totalPages - 1)
                                    },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "下一页",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (safePage < totalPages - 1) PixelConsolePalette.InkWhite else PixelConsolePalette.InkMuted,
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

@Composable
private fun ComputerGameTile(
    game: MinigameDefinition,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = PixelConsolePalette.PanelDark,
        border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.72f)),
        modifier =
            modifier
                .height(96.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .testTag("computer_game_${game.id}"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(game.accentColorHex).copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = gameEmojiIcon(game),
                    fontSize = 20.sp,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = game.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = PixelConsolePalette.InkWhite,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun gameEmojiIcon(game: MinigameDefinition): String =
    when (game.id) {
        GameRegistry.GAME_NIGHT_PATROL -> "🦇"
        GameRegistry.GAME_SUIKA_MERGE -> "🍉"
        GameRegistry.GAME_2048 -> "🔢"
        GameRegistry.GAME_WHACK_A_MOLE -> "🔨"
        GameRegistry.GAME_MEMORY_FLIP -> "🃏"
        GameRegistry.GAME_JELLY_SNAKE -> "🐍"
        GameRegistry.GAME_INFINITE_JUMP -> "🚀"
        GameRegistry.GAME_SIDE_RUNNER -> "🏃"
        GameRegistry.GAME_RHYTHM_DASH -> "⚡"
        GameRegistry.GAME_BRICK_BREAKER -> "🧱"
        GameRegistry.GAME_SLINGSHOT -> "🎯"
        GameRegistry.GAME_STACK_TOWER -> "🗼"
        GameRegistry.GAME_TETRIS -> "🧩"
        GameRegistry.GAME_MATCH_THREE -> "🍬"
        GameRegistry.GAME_LINK_MATCH -> "🔗"
        GameRegistry.GAME_TRIPLE_TILE -> "🀄"
        GameRegistry.GAME_WATER_SORT -> "🧪"
        GameRegistry.GAME_ITEM_MERGE -> "✨"
        GameRegistry.GAME_MINESWEEPER -> "💣"
        GameRegistry.GAME_KLOTSKI -> "🟦"
        GameRegistry.GAME_RHYTHM_TAP -> "🎵"
        GameRegistry.GAME_OC_PET -> "🐾"
        GameRegistry.GAME_OC_DANCE -> "💃"
        GameRegistry.GAME_OC_THEATER -> "🎭"
        GameRegistry.GAME_OC_ROOM -> "🏠"
        GameRegistry.GAME_OC_DRESSUP -> "👗"
        else ->
            when (game.category) {
                GameCategory.ACTION -> "⚡"
                GameCategory.PUZZLE -> "🧩"
                GameCategory.PHYSICS -> "🎯"
                GameCategory.RHYTHM -> "🎵"
                GameCategory.OC_LIFE -> "💖"
            }
    }
