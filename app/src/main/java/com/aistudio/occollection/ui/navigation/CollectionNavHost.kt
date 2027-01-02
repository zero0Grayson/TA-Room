package com.aistudio.occollection.ui.navigation

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aistudio.occollection.core.juice.PixelConsolePalette
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.games.action.InfiniteJumpGameScreen
import com.aistudio.occollection.games.action.SideRunnerGameScreen
import com.aistudio.occollection.games.action.StackTowerGameScreen
import com.aistudio.occollection.games.game2048.Jelly2048GameScreen
import com.aistudio.occollection.games.memory.MemoryFlipGameScreen
import com.aistudio.occollection.games.nightpatrol.NightPatrolWrapperScreen
import com.aistudio.occollection.games.oclife.OcDanceGameScreen
import com.aistudio.occollection.games.oclife.OcDressupChallengeGameScreen
import com.aistudio.occollection.games.oclife.OcPetGameScreen
import com.aistudio.occollection.games.oclife.OcRoomChallengeGameScreen
import com.aistudio.occollection.games.oclife.OcTheaterGameScreen
import com.aistudio.occollection.games.physics.BrickBreakerGameScreen
import com.aistudio.occollection.games.physics.SlingshotGameScreen
import com.aistudio.occollection.games.puzzle.ItemMergeGameScreen
import com.aistudio.occollection.games.puzzle.JellyTetrisGameScreen
import com.aistudio.occollection.games.puzzle.KlotskiGameScreen
import com.aistudio.occollection.games.puzzle.LinkMatchGameScreen
import com.aistudio.occollection.games.puzzle.MatchThreeGameScreen
import com.aistudio.occollection.games.puzzle.MinesweeperGameScreen
import com.aistudio.occollection.games.puzzle.TripleTileGameScreen
import com.aistudio.occollection.games.puzzle.WaterSortGameScreen
import com.aistudio.occollection.games.rhythm.RhythmDashGameScreen
import com.aistudio.occollection.games.rhythm.RhythmTapGameScreen
import com.aistudio.occollection.games.snake.JellySnakeGameScreen
import com.aistudio.occollection.games.suika.SuikaMergeGameScreen
import com.aistudio.occollection.games.whackamole.WhackAMoleGameScreen
import com.aistudio.occollection.shimeji.ShimejiOverlay
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import com.aistudio.occollection.shimeji.SingingPetOverlay
import com.aistudio.occollection.shimeji.rememberDesktopOverlayController
import com.aistudio.occollection.ui.ocroom.OcRoomScreen
import com.aistudio.occollection.ui.ocroom.RoomWardrobeScreen
import com.aistudio.occollection.ui.screens.CollectionSettingsScreen
import com.aistudio.occollection.ui.screens.ShimejiFrameEditorScreen
import com.aistudio.occollection.ui.screens.SingingPetPartEditorScreen
import com.aistudio.occollection.viewmodel.CollectionViewModel

private object CollectionRoutes {
    const val OC_ROOM = "collection_oc_room"
    const val WARDROBE = "collection_wardrobe"
    const val SETTINGS = "collection_settings"

    const val ARG_ROLE_ID = "roleId"
    const val ARG_TARGET_TYPE = "targetType"
    const val ARG_TARGET_KEY = "targetKey"
    const val ARG_CN_KEY = "cnKey"
    const val ARG_DISPLAY_TITLE = "title"

    const val SINGING_PART_EDITOR = "collection_singing_part_editor?$ARG_ROLE_ID={$ARG_ROLE_ID}"
    const val SHIMEJI_FRAME_EDITOR =
        "collection_shimeji_frame_editor?$ARG_ROLE_ID={$ARG_ROLE_ID}&$ARG_TARGET_TYPE={$ARG_TARGET_TYPE}&$ARG_TARGET_KEY={$ARG_TARGET_KEY}&$ARG_CN_KEY={$ARG_CN_KEY}&$ARG_DISPLAY_TITLE={$ARG_DISPLAY_TITLE}"

    const val ARG_GAME_ID = "gameId"
    const val PLAY_GAME = "collection_game/{$ARG_GAME_ID}"

    fun singingPartEditor(roleId: String) =
        "collection_singing_part_editor?$ARG_ROLE_ID=${Uri.encode(roleId)}"

    fun shimejiFrameEditor(
        roleId: String,
        targetType: String,
        targetKey: String,
        chineseFolderKey: String,
        displayTitle: String,
    ) =
        "collection_shimeji_frame_editor" +
            "?$ARG_ROLE_ID=${Uri.encode(roleId)}" +
            "&$ARG_TARGET_TYPE=${Uri.encode(targetType)}" +
            "&$ARG_TARGET_KEY=${Uri.encode(targetKey)}" +
            "&$ARG_CN_KEY=${Uri.encode(chineseFolderKey)}" +
            "&$ARG_DISPLAY_TITLE=${Uri.encode(displayTitle)}"

    fun playGame(gameId: String) = "collection_game/$gameId"
}

@Composable
fun CollectionNavHost(
    viewModel: CollectionViewModel,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val roleBPresent by viewModel.roleBPresent.collectAsStateWithLifecycle()
    val roleCPresent by viewModel.roleCPresent.collectAsStateWithLifecycle()
    val roleDPresent by viewModel.roleDPresent.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val assetRefreshTick by viewModel.assetRefreshTick.collectAsStateWithLifecycle()

    val backEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backEntry?.destination?.route

    val isInActiveGame = currentRoute?.startsWith("collection_game/") == true
    val activeGameId =
        if (isInActiveGame) {
            backEntry?.arguments?.getString(CollectionRoutes.ARG_GAME_ID)
        } else {
            null
        }

    val overlayController =
        rememberDesktopOverlayController(
            settings = state.shimejiSettings,
            singingSettings = state.singingPetSettings,
            activeOcId = state.ocRoomState.activeOcId,
            outfit = state.ocRoomState.outfit,
            customIdleActions = state.customShimejiIdleActions,
            onPermissionResultMessage = viewModel::postBanner,
        )

    // Keep system-wide floating desktop Shimeji synced; reload PNG frames when assetRefreshTick changes
    val lastReloadTick = remember { mutableIntStateOf(assetRefreshTick) }
    LaunchedEffect(
        state.shimejiSettings,
        state.roleCustomNames,
        state.customOcRoles,
        state.customShimejiIdleActions,
        overlayController.hasOverlayPermission,
        assetRefreshTick,
    ) {
        ShimejiRoleIds.syncCustomRoles(
            names = state.roleCustomNames,
            extraIds = state.customOcRoles.map { it.id },
        )
        val shouldReload = assetRefreshTick != lastReloadTick.intValue
        lastReloadTick.intValue = assetRefreshTick
        overlayController.syncDesktopPet(state.shimejiSettings, shouldReload)
    }

    // Keep simultaneous Singing Lip-Sync Desktop Pet synced with settings + live OC dress-up + custom parts
    LaunchedEffect(
        state.singingPetSettings,
        state.ocRoomState.activeOcId,
        state.ocRoomState.outfit,
        state.roleCustomNames,
        state.customOcRoles,
        overlayController.hasOverlayPermission,
        assetRefreshTick,
    ) {
        ShimejiRoleIds.syncCustomRoles(
            names = state.roleCustomNames,
            extraIds = state.customOcRoles.map { it.id },
        )
        overlayController.syncSingingPet(
            state.singingPetSettings,
            state.ocRoomState.activeOcId,
            state.ocRoomState.outfit,
        )
    }

    // Sync non-NightPatrol BGM when entering/leaving games
    LaunchedEffect(activeGameId, state.masterVolume, state.audioConfigsByGame) {
        if (activeGameId == null || activeGameId == GameRegistry.GAME_NIGHT_PATROL) {
            viewModel.syncActiveGameBgm(null)
        } else {
            viewModel.syncActiveGameBgm(activeGameId)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissStatusBanner()
        }
    }

    fun launchGame(gameId: String) {
        val def = GameRegistry.findById(gameId)
        if (def != null && def.status.isPlayable) {
            viewModel.recordGameStarted(gameId)
            navController.navigate(CollectionRoutes.playGame(gameId))
        }
    }

    val activeOc = GameRegistry.findCharacter(state, state.ocRoomState.activeOcId)

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(6.dp),
                        containerColor = PixelConsolePalette.PanelElevated,
                        contentColor = PixelConsolePalette.InkWhite,
                        actionColor = PixelConsolePalette.PixelYellow,
                    )
                }
            },
            containerColor = PixelConsolePalette.BodyBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            val contentMod =
                if (isInActiveGame) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(innerPadding)
                }

            NavHost(
                navController = navController,
                startDestination = CollectionRoutes.OC_ROOM,
                modifier = contentMod,
            ) {
                composable(CollectionRoutes.OC_ROOM) {
                    OcRoomScreen(
                        state = state,
                        assetRefreshTick = assetRefreshTick,
                        onUpdateRoom = viewModel::updateOcRoom,
                        onRenameRole = viewModel::renameRole,
                        onOpenWardrobe = {
                            navController.navigate(CollectionRoutes.WARDROBE) {
                                launchSingleTop = true
                            }
                        },
                        onOpenGame = ::launchGame,
                        onOpenSettings = {
                            navController.navigate(CollectionRoutes.SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        onNotify = viewModel::postBanner,
                        onPlayJellyClick = { viewModel.playJellyClick() },
                    )
                }

                composable(CollectionRoutes.WARDROBE) {
                    RoomWardrobeScreen(
                        room = state.ocRoomState,
                        onUpdateRoom = viewModel::updateOcRoom,
                        onNotify = viewModel::postBanner,
                        onPlayJellyClick = { viewModel.playJellyClick() },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(CollectionRoutes.SETTINGS) {
                    CollectionSettingsScreen(
                        state = state,
                        roleBPresent = roleBPresent,
                        roleCPresent = roleCPresent,
                        roleDPresent = roleDPresent,
                        hasOverlayPermission = overlayController.hasOverlayPermission,
                        hasAudioSpectrumPermission = overlayController.hasAudioSpectrumPermission,
                        assetRefreshTick = assetRefreshTick,
                        resolveAssets = viewModel::getResolvedAssets,
                        resolvePairPhasePreview = viewModel.assetPipeline::resolvePairPhasePreviewBitmap,
                        onSetMasterVolume = viewModel::setMasterVolume,
                        onSetJellyEnabled = viewModel::setJellyAnimationsEnabled,
                        onSetDefaultElasticity = viewModel::setDefaultElasticity,
                        onSetGameElasticity = viewModel::setGameElasticity,
                        onUpdateShimeji = viewModel::updateShimejiSettings,
                        onUpdateSingingPet = viewModel::updateSingingPetSettings,
                        onRequestDesktopOverlay = {
                            viewModel.updateShimejiSettings { it.copy(enabled = true) }
                            overlayController.requestEnableDesktopPet()
                        },
                        onRequestSingingOverlay = {
                            viewModel.updateSingingPetSettings { it.copy(enabled = true) }
                            overlayController.requestEnableSingingPet()
                        },
                        onRequestAudioSpectrum = overlayController.requestAudioSpectrumPermission,
                        onOpenShimejiFrameEditor = { roleId, targetType, targetKey, chineseKey, title ->
                            navController.navigate(
                                CollectionRoutes.shimejiFrameEditor(
                                    roleId = roleId,
                                    targetType = targetType,
                                    targetKey = targetKey,
                                    chineseFolderKey = chineseKey,
                                    displayTitle = title,
                                ),
                            )
                        },
                        onOpenSingingPartEditor = { roleId ->
                            navController.navigate(CollectionRoutes.singingPartEditor(roleId))
                        },
                        onUpsertCustomIdleAction = viewModel::upsertCustomIdleAction,
                        onDeleteCustomIdleAction = viewModel::deleteCustomIdleAction,
                        onRenameCustomIdleAction = viewModel::renameCustomIdleAction,
                        onAutoImportShimejiByFilename = viewModel::autoImportShimejiFramesByFilename,
                        onExportRoleAssetsZip = viewModel::exportRoleAssetsZip,
                        onRenameRole = viewModel::renameRole,
                        onCreateCustomRole = { name, shimeji, singing, primary, accent, hair ->
                            viewModel.createCustomRole(name, shimeji, singing, primary, accent, hair)
                        },
                        onDeleteCustomRole = viewModel::deleteCustomRole,
                        onSetGameBgmEnabled = viewModel::setGameBgmEnabled,
                        onSetGameSfxEnabled = viewModel::setGameSfxEnabled,
                        onSetGameBgmVolume = viewModel::setGameBgmVolume,
                        onSetGameSfxVolume = viewModel::setGameSfxVolume,
                        onImportAudio = viewModel::importGameAudio,
                        onPreviewAudio = viewModel::previewAudioSlot,
                        onRestoreDefaultGameAudio = viewModel::restoreDefaultGameAudio,
                        onSaveAudioPreset = viewModel::saveAudioSchemePreset,
                        onApplyAudioPreset = viewModel::applyAudioSchemePreset,
                        onImportAssetSlot = viewModel::importAssetSlot,
                        onResetAssetSlot = viewModel::resetAssetSlotToPlaceholder,
                        onPlayJellyClick = { viewModel.playJellyClick() },
                        onUpdateRoom = viewModel::updateOcRoom,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = CollectionRoutes.SINGING_PART_EDITOR,
                    arguments =
                        listOf(
                            navArgument(CollectionRoutes.ARG_ROLE_ID) {
                                type = NavType.StringType
                                defaultValue = ShimejiRoleIds.ROLE_A
                            },
                        ),
                ) { entry ->
                    val roleId = Uri.decode(entry.arguments?.getString(CollectionRoutes.ARG_ROLE_ID) ?: ShimejiRoleIds.ROLE_A)
                    SingingPetPartEditorScreen(
                        initialRoleId = roleId,
                        availableRoles = GameRegistry.allCharacters(state).map { it.id to it.name },
                        earStyleId = state.ocRoomState.earStyleId,
                        assetPipeline = viewModel.assetPipeline,
                        assetRefreshTick = assetRefreshTick,
                        onAssetsUpdated = { msg -> viewModel.notifyAssetsUpdated(msg) },
                        onPlayJellyClick = { viewModel.playJellyClick() },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = CollectionRoutes.SHIMEJI_FRAME_EDITOR,
                    arguments =
                        listOf(
                            navArgument(CollectionRoutes.ARG_ROLE_ID) {
                                type = NavType.StringType
                                defaultValue = ShimejiRoleIds.ROLE_A
                            },
                            navArgument(CollectionRoutes.ARG_TARGET_TYPE) {
                                type = NavType.StringType
                                defaultValue = "state"
                            },
                            navArgument(CollectionRoutes.ARG_TARGET_KEY) {
                                type = NavType.StringType
                                defaultValue = "stand"
                            },
                            navArgument(CollectionRoutes.ARG_CN_KEY) {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument(CollectionRoutes.ARG_DISPLAY_TITLE) {
                                type = NavType.StringType
                                defaultValue = "动作帧"
                            },
                        ),
                ) { entry ->
                    val roleId = Uri.decode(entry.arguments?.getString(CollectionRoutes.ARG_ROLE_ID) ?: ShimejiRoleIds.ROLE_A)
                    val targetType = Uri.decode(entry.arguments?.getString(CollectionRoutes.ARG_TARGET_TYPE) ?: "state")
                    val targetKey = Uri.decode(entry.arguments?.getString(CollectionRoutes.ARG_TARGET_KEY) ?: "stand")
                    val cnKey = Uri.decode(entry.arguments?.getString(CollectionRoutes.ARG_CN_KEY) ?: "")
                    val title = Uri.decode(entry.arguments?.getString(CollectionRoutes.ARG_DISPLAY_TITLE) ?: "动作帧")
                    ShimejiFrameEditorScreen(
                        roleId = roleId,
                        targetType = targetType,
                        targetKey = targetKey,
                        chineseFolderKey = cnKey,
                        displayTitle = title,
                        assetPipeline = viewModel.assetPipeline,
                        onSaved = { count, savedTitle ->
                            viewModel.notifyAssetsUpdated("已保存「$savedTitle」($count 帧)")
                        },
                        onPlayJellyClick = { viewModel.playJellyClick() },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = CollectionRoutes.PLAY_GAME,
                    arguments = listOf(navArgument(CollectionRoutes.ARG_GAME_ID) { type = NavType.StringType }),
                ) { entry ->
                    val gameId = entry.arguments?.getString(CollectionRoutes.ARG_GAME_ID) ?: ""
                    val gameElasticity = state.perGameElasticity[gameId] ?: state.defaultElasticity
                    val high = state.scoresByGame[gameId]?.highScore ?: 0

                    when (gameId) {
                        GameRegistry.GAME_NIGHT_PATROL -> {
                            NightPatrolWrapperScreen(
                                onSyncScoreToCollection = { s ->
                                    viewModel.submitGameResult(
                                        gameId = GameRegistry.GAME_NIGHT_PATROL,
                                        runId = "np_${System.currentTimeMillis()}",
                                        score = s,
                                    )
                                },
                                onExitToArcade = { navController.popBackStack() },
                            )
                        }

                        GameRegistry.GAME_SUIKA_MERGE -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                SuikaMergeGameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    initialResumeJson = state.resumePayloads[GameRegistry.GAME_SUIKA_MERGE],
                                    onSaveResumeJson = { payload ->
                                        viewModel.saveResumePayload(GameRegistry.GAME_SUIKA_MERGE, payload)
                                    },
                                    onPlayClickSfx = { viewModel.playJellyClick(GameRegistry.GAME_SUIKA_MERGE) },
                                    onPlayMergeSfx = { viewModel.playJellySuccess(GameRegistry.GAME_SUIKA_MERGE) },
                                    onPlayGameOverSfx = { viewModel.playJellyFail(GameRegistry.GAME_SUIKA_MERGE) },
                                    onSubmitResult = { s, runId, clear ->
                                        viewModel.submitGameResult(GameRegistry.GAME_SUIKA_MERGE, runId, s, clearResume = clear)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_2048 -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                Jelly2048GameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    initialResumeJson = state.resumePayloads[GameRegistry.GAME_2048],
                                    onSaveResumeJson = { payload ->
                                        viewModel.saveResumePayload(GameRegistry.GAME_2048, payload)
                                    },
                                    onPlayClickSfx = { viewModel.playJellyClick(GameRegistry.GAME_2048) },
                                    onPlayMergeSfx = { viewModel.playJellySuccess(GameRegistry.GAME_2048) },
                                    onSubmitResult = { s, runId, clear ->
                                        viewModel.submitGameResult(GameRegistry.GAME_2048, runId, s, clearResume = clear)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_WHACK_A_MOLE -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                WhackAMoleGameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayClickSfx = { viewModel.playJellyClick(GameRegistry.GAME_WHACK_A_MOLE) },
                                    onPlaySuccessSfx = { viewModel.playJellySuccess(GameRegistry.GAME_WHACK_A_MOLE) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_WHACK_A_MOLE, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_MEMORY_FLIP -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                MemoryFlipGameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayClickSfx = { viewModel.playJellyClick(GameRegistry.GAME_MEMORY_FLIP) },
                                    onPlaySuccessSfx = { viewModel.playJellySuccess(GameRegistry.GAME_MEMORY_FLIP) },
                                    onSubmitResult = { s, timeSec, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_MEMORY_FLIP, runId, s, timeSeconds = timeSec)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_JELLY_SNAKE -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                JellySnakeGameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayEatSfx = { viewModel.playJellySuccess(GameRegistry.GAME_JELLY_SNAKE) },
                                    onPlayCrashSfx = { viewModel.playJellyFail(GameRegistry.GAME_JELLY_SNAKE) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_JELLY_SNAKE, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_INFINITE_JUMP -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                InfiniteJumpGameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayJumpSfx = { viewModel.playJellyClick(GameRegistry.GAME_INFINITE_JUMP) },
                                    onPlayBonusSfx = { viewModel.playJellySuccess(GameRegistry.GAME_INFINITE_JUMP) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_INFINITE_JUMP, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_SIDE_RUNNER -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                SideRunnerGameScreen(
                                    highScore = high,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayJumpSfx = { viewModel.playJellyClick(GameRegistry.GAME_SIDE_RUNNER) },
                                    onPlayCoinSfx = { viewModel.playJellySuccess(GameRegistry.GAME_SIDE_RUNNER) },
                                    onPlayCrashSfx = { viewModel.playJellyFail(GameRegistry.GAME_SIDE_RUNNER) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_SIDE_RUNNER, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_RHYTHM_DASH -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                RhythmDashGameScreen(
                                    highScore = high,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayBeatJumpSfx = { viewModel.playJellyClick(GameRegistry.GAME_RHYTHM_DASH) },
                                    onPlayCrashSfx = { viewModel.playJellyFail(GameRegistry.GAME_RHYTHM_DASH) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_RHYTHM_DASH, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_BRICK_BREAKER -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                BrickBreakerGameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayBounceSfx = { viewModel.playJellyClick(GameRegistry.GAME_BRICK_BREAKER) },
                                    onPlayBreakSfx = { viewModel.playJellySuccess(GameRegistry.GAME_BRICK_BREAKER) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_BRICK_BREAKER, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_SLINGSHOT -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                SlingshotGameScreen(
                                    highScore = high,
                                    elasticity = gameElasticity,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayLaunchSfx = { viewModel.playJellyClick(GameRegistry.GAME_SLINGSHOT) },
                                    onPlayHitSfx = { viewModel.playJellySuccess(GameRegistry.GAME_SLINGSHOT) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_SLINGSHOT, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_STACK_TOWER -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                StackTowerGameScreen(
                                    highScore = high,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayPlaceSfx = { viewModel.playJellyClick(GameRegistry.GAME_STACK_TOWER) },
                                    onPlayPerfectSfx = { viewModel.playJellySuccess(GameRegistry.GAME_STACK_TOWER) },
                                    onPlayCrashSfx = { viewModel.playJellyFail(GameRegistry.GAME_STACK_TOWER) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_STACK_TOWER, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_TETRIS -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                JellyTetrisGameScreen(
                                    highScore = high,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayMoveSfx = { viewModel.playJellyClick(GameRegistry.GAME_TETRIS) },
                                    onPlayClearSfx = { viewModel.playJellySuccess(GameRegistry.GAME_TETRIS) },
                                    onPlayOverSfx = { viewModel.playJellyFail(GameRegistry.GAME_TETRIS) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_TETRIS, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_MATCH_THREE -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                MatchThreeGameScreen(
                                    highScore = high,
                                    onPlaySelectSfx = { viewModel.playJellyClick(GameRegistry.GAME_MATCH_THREE) },
                                    onPlayMatchSfx = { viewModel.playJellySuccess(GameRegistry.GAME_MATCH_THREE) },
                                    onPlayFailSfx = { viewModel.playJellyFail(GameRegistry.GAME_MATCH_THREE) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_MATCH_THREE, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_LINK_MATCH -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                LinkMatchGameScreen(
                                    highScore = high,
                                    onPlaySelectSfx = { viewModel.playJellyClick(GameRegistry.GAME_LINK_MATCH) },
                                    onPlayMatchSfx = { viewModel.playJellySuccess(GameRegistry.GAME_LINK_MATCH) },
                                    onPlayFailSfx = { viewModel.playJellyFail(GameRegistry.GAME_LINK_MATCH) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_LINK_MATCH, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_TRIPLE_TILE -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                TripleTileGameScreen(
                                    highScore = high,
                                    onPlayPickSfx = { viewModel.playJellyClick(GameRegistry.GAME_TRIPLE_TILE) },
                                    onPlayTripleSfx = { viewModel.playJellySuccess(GameRegistry.GAME_TRIPLE_TILE) },
                                    onPlayFailSfx = { viewModel.playJellyFail(GameRegistry.GAME_TRIPLE_TILE) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_TRIPLE_TILE, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_WATER_SORT -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                WaterSortGameScreen(
                                    highScore = high,
                                    onPlayPourSfx = { viewModel.playJellyClick(GameRegistry.GAME_WATER_SORT) },
                                    onPlayWinSfx = { viewModel.playJellySuccess(GameRegistry.GAME_WATER_SORT) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_WATER_SORT, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_ITEM_MERGE -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                ItemMergeGameScreen(
                                    highScore = high,
                                    onPlaySpawnSfx = { viewModel.playJellyClick(GameRegistry.GAME_ITEM_MERGE) },
                                    onPlayMergeSfx = { viewModel.playJellySuccess(GameRegistry.GAME_ITEM_MERGE) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_ITEM_MERGE, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_MINESWEEPER -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                MinesweeperGameScreen(
                                    highScore = high,
                                    onPlayTapSfx = { viewModel.playJellyClick(GameRegistry.GAME_MINESWEEPER) },
                                    onPlayWinSfx = { viewModel.playJellySuccess(GameRegistry.GAME_MINESWEEPER) },
                                    onPlayBoomSfx = { viewModel.playJellyFail(GameRegistry.GAME_MINESWEEPER) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_MINESWEEPER, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_KLOTSKI -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                KlotskiGameScreen(
                                    highScore = high,
                                    onPlaySlideSfx = { viewModel.playJellyClick(GameRegistry.GAME_KLOTSKI) },
                                    onPlayWinSfx = { viewModel.playJellySuccess(GameRegistry.GAME_KLOTSKI) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_KLOTSKI, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_RHYTHM_TAP -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                RhythmTapGameScreen(
                                    highScore = high,
                                    jellyEnabled = state.jellyAnimationsEnabled,
                                    onPlayPerfectSfx = { viewModel.playJellySuccess(GameRegistry.GAME_RHYTHM_TAP) },
                                    onPlayClickSfx = { viewModel.playJellyClick(GameRegistry.GAME_RHYTHM_TAP) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_RHYTHM_TAP, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_OC_PET -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                OcPetGameScreen(
                                    ocName = state.ocRoomState.ocName,
                                    activeOcId = state.ocRoomState.activeOcId,
                                    outfit = state.ocRoomState.outfit,
                                    roomMascotStyle = state.ocRoomState.roomMascotStyle,
                                    earStyleId = state.ocRoomState.earStyleId,
                                    highScore = high,
                                    onPlayCareSfx = { viewModel.playJellyClick(GameRegistry.GAME_OC_PET) },
                                    onPlayHappySfx = { viewModel.playJellySuccess(GameRegistry.GAME_OC_PET) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_OC_PET, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_OC_DANCE -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                OcDanceGameScreen(
                                    ocName = state.ocRoomState.ocName,
                                    activeOcId = state.ocRoomState.activeOcId,
                                    outfit = state.ocRoomState.outfit,
                                    roomMascotStyle = state.ocRoomState.roomMascotStyle,
                                    earStyleId = state.ocRoomState.earStyleId,
                                    highScore = high,
                                    onPlayMoveSfx = { viewModel.playJellyClick(GameRegistry.GAME_OC_DANCE) },
                                    onPlayBeatSfx = { viewModel.playJellySuccess(GameRegistry.GAME_OC_DANCE) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_OC_DANCE, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_OC_THEATER -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                OcTheaterGameScreen(
                                    ocName = state.ocRoomState.ocName,
                                    activeOcId = state.ocRoomState.activeOcId,
                                    outfit = state.ocRoomState.outfit,
                                    roomMascotStyle = state.ocRoomState.roomMascotStyle,
                                    earStyleId = state.ocRoomState.earStyleId,
                                    highScore = high,
                                    onPlayChoiceSfx = { viewModel.playJellyClick(GameRegistry.GAME_OC_THEATER) },
                                    onPlayEndingSfx = { viewModel.playJellySuccess(GameRegistry.GAME_OC_THEATER) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_OC_THEATER, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_OC_ROOM -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                OcRoomChallengeGameScreen(
                                    roomState = state.ocRoomState,
                                    highScore = high,
                                    onApplyThemeToRoom = { wallId, floorId ->
                                        viewModel.updateOcRoom { it.copy(wallpaperId = wallId, floorId = floorId) }
                                    },
                                    onPlayClickSfx = { viewModel.playJellyClick(GameRegistry.GAME_OC_ROOM) },
                                    onPlaySuccessSfx = { viewModel.playJellySuccess(GameRegistry.GAME_OC_ROOM) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_OC_ROOM, runId, s)
                                    },
                                    onOpenFullRoom = {
                                        navController.popBackStack(CollectionRoutes.OC_ROOM, inclusive = false)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        GameRegistry.GAME_OC_DRESSUP -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                OcDressupChallengeGameScreen(
                                    roomState = state.ocRoomState,
                                    highScore = high,
                                    onApplyOutfitToOc = { outfit ->
                                        viewModel.updateOcRoom { it.copy(outfit = outfit) }
                                    },
                                    onPlayClickSfx = { viewModel.playJellyClick(GameRegistry.GAME_OC_DRESSUP) },
                                    onPlaySuccessSfx = { viewModel.playJellySuccess(GameRegistry.GAME_OC_DRESSUP) },
                                    onSubmitResult = { s, runId ->
                                        viewModel.submitGameResult(GameRegistry.GAME_OC_DRESSUP, runId, s)
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        else -> {
                            LaunchedEffect(gameId) {
                                navController.popBackStack()
                            }
                        }
                    }
                }
            }
        }

        // In-app fallback desktop pets (simultaneous Shimeji + Singing Lip-Sync Pet) when overlay permission is not granted
        if (!isInActiveGame && !overlayController.hasOverlayPermission) {
            ShimejiOverlay(
                settings = state.shimejiSettings,
                roleBPresent = roleBPresent,
                roleCPresent = roleCPresent,
                roleDPresent = roleDPresent,
                customRoles = state.customOcRoles,
                customIdleActions = state.customShimejiIdleActions,
                primaryColor = Color(activeOc.primaryColorHex),
                hairColor = Color(activeOc.hairColorHex),
                accentColor = Color(activeOc.accentColorHex),
                onUpdateSettings = viewModel::updateShimejiSettings,
            )
            SingingPetOverlay(
                settings = state.singingPetSettings,
                activeOcId = state.ocRoomState.activeOcId,
                outfit = state.ocRoomState.outfit,
                earStyleId = state.ocRoomState.earStyleId,
                onUpdateSettings = viewModel::updateSingingPetSettings,
            )
        }
    }
}
