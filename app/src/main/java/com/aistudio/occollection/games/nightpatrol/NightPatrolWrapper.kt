package com.aistudio.occollection.games.nightpatrol

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aistudio.nightpatrol.ui.navigation.NightPatrolNavHost
import com.aistudio.nightpatrol.ui.navigation.Routes
import com.aistudio.nightpatrol.ui.theme.NightGold
import com.aistudio.nightpatrol.ui.theme.NightOverlaySurface
import com.aistudio.nightpatrol.ui.theme.NightPatrolTheme
import com.aistudio.nightpatrol.viewmodel.MainViewModel

/**
 * Isolated wrapper around the original Night Patrol simulator.
 * Preserves 100% of its pixel art, difficulty presets, custom skin/audio uploaders,
 * and gameplay physics without forcing Q-弹 jelly styling onto it.
 */
@Composable
fun NightPatrolWrapperScreen(
    onSyncScoreToCollection: (score: Int) -> Unit,
    onExitToArcade: () -> Unit,
) {
    val nightPatrolViewModel: MainViewModel = viewModel()
    val nightState by nightPatrolViewModel.appState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backEntry?.destination?.route

    // Track last seen total runs in Night Patrol so completed runs award Collection points
    val totalPlaysCount = nightState.scoresByDifficulty.values.sumOf { it.recentRecords.size }
    var lastSyncedCount by remember { mutableIntStateOf(-1) }

    LaunchedEffect(totalPlaysCount) {
        if (lastSyncedCount == -1) {
            lastSyncedCount = totalPlaysCount
        } else if (totalPlaysCount > lastSyncedCount) {
            lastSyncedCount = totalPlaysCount
            val latestScore =
                nightState.scoresByDifficulty[nightState.selectedDifficulty]
                    ?.recentRecords
                    ?.firstOrNull()
                    ?.score ?: 0
            onSyncScoreToCollection(latestScore)
        }
    }

    DisposableEffect(Unit) {
        nightPatrolViewModel.onAppForegroundChanged(true)
        onDispose {
            nightPatrolViewModel.onAppForegroundChanged(false)
        }
    }

    if (currentRoute == null || currentRoute == Routes.HOME) {
        BackHandler(onBack = onExitToArcade)
    }

    NightPatrolTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            NightPatrolNavHost(
                viewModel = nightPatrolViewModel,
                navController = navController,
            )

            // Non-intrusive return-to-arcade action when on Night Patrol's Home menu
            if (currentRoute == null || currentRoute == Routes.HOME) {
                OutlinedButton(
                    onClick = onExitToArcade,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NightGold.copy(alpha = 0.7f)),
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            containerColor = NightOverlaySurface,
                            contentColor = NightGold,
                        ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 8.dp, end = 12.dp)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("night_patrol_exit_to_arcade"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "返回游戏厅",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("游戏厅", fontSize = 12.sp, color = NightGold)
                    }
                }
            }
        }
    }
}
