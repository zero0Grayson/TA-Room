package com.aistudio.occollection.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aistudio.occollection.core.jelly.OcArtImage
import com.aistudio.occollection.core.juice.PixelConsolePalette
import com.aistudio.occollection.core.juice.PixelTriColorBar
import com.aistudio.occollection.core.juice.pixelConsoleBackground
import com.aistudio.occollection.core.model.AssetKind
import com.aistudio.occollection.core.model.AssetSlotSpec
import com.aistudio.occollection.core.model.AssetStatus
import com.aistudio.occollection.core.model.AudioSlotKind
import com.aistudio.occollection.core.model.CollectionState
import com.aistudio.occollection.core.model.CustomShimejiIdleAction
import com.aistudio.occollection.core.model.GameAudioConfig
import com.aistudio.occollection.core.model.OcRoomState
import com.aistudio.occollection.core.model.ResolvedAssetEntry
import com.aistudio.occollection.core.model.ShimejiSettings
import com.aistudio.occollection.core.model.SingingPetSettings
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.ShimejiFrameRepositoryCache
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import com.aistudio.occollection.shimeji.SingingPetSpriteCatalog
import com.aistudio.occollection.shimeji.SingingPetSpriteRepository
import com.aistudio.occollection.shimeji.VowelShape
import com.aistudio.occollection.shimeji.enabledSingingRolesFrom
import com.aistudio.occollection.shimeji.maxConcurrentHugInitiators
import com.example.R

private object SettingsCream {
    val Bg = PixelConsolePalette.BodyBlack
    val Card = PixelConsolePalette.PanelDark
    val Soft = PixelConsolePalette.PanelElevated
    val Hairline = PixelConsolePalette.HairlineDark
    val Ink = PixelConsolePalette.InkWhite
    val InkSub = PixelConsolePalette.InkMuted
    val AccentMint = PixelConsolePalette.PixelGreen
    val HeroAmber = PixelConsolePalette.PixelYellow
    val AccentBlue = PixelConsolePalette.PixelBlue
    val AccentRed = PixelConsolePalette.PixelRed
}

private enum class SettingsCategory(val label: String) {
    CHARACTER("房间角色"),
    OVERLAY("桌宠"),
    AUDIO("声音"),
    ASSETS("素材"),
}

/**
 * Clean Accordion Settings & Asset Studio opened from the top-right Room Settings button.
 */
@Composable
fun CollectionSettingsScreen(
    state: CollectionState,
    roleBPresent: Boolean,
    roleCPresent: Boolean = false,
    roleDPresent: Boolean = false,
    hasOverlayPermission: Boolean,
    hasAudioSpectrumPermission: Boolean,
    assetRefreshTick: Int,
    resolveAssets: (String) -> List<ResolvedAssetEntry>,
    resolvePairPhasePreview: (roleId: String, partnerRoleId: String, phase: String) -> android.graphics.Bitmap? = { _, _, _ -> null },
    onSetMasterVolume: (Float) -> Unit,
    onSetJellyEnabled: (Boolean) -> Unit,
    onSetDefaultElasticity: (Float) -> Unit,
    onSetGameElasticity: (String, Float) -> Unit,
    onUpdateShimeji: ((ShimejiSettings) -> ShimejiSettings) -> Unit,
    onUpdateSingingPet: ((SingingPetSettings) -> SingingPetSettings) -> Unit,
    onRequestDesktopOverlay: () -> Unit,
    onRequestSingingOverlay: () -> Unit,
    onRequestAudioSpectrum: () -> Unit,
    onOpenShimejiFrameEditor: (roleId: String, targetType: String, targetKey: String, chineseFolderKey: String, displayTitle: String) -> Unit,
    onOpenSingingPartEditor: (roleId: String) -> Unit,
    onUpsertCustomIdleAction: (CustomShimejiIdleAction) -> Unit,
    onDeleteCustomIdleAction: (CustomShimejiIdleAction) -> Unit,
    onRenameCustomIdleAction: (String, String) -> Unit,
    onAutoImportShimejiByFilename: (roleId: String, uris: List<Uri>) -> Unit = { _, _ -> },
    onExportRoleAssetsZip: (roleId: String, roleName: String, outputUri: Uri) -> Unit = { _, _, _ -> },
    onRenameRole: (roleId: String, newName: String) -> Unit = { _, _ -> },
    onCreateCustomRole: (
        name: String,
        enableShimeji: Boolean,
        enableSingingPet: Boolean,
        primaryColorHex: Long,
        accentColorHex: Long,
        hairColorHex: Long,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteCustomRole: (roleId: String, roleName: String) -> Unit = { _, _ -> },
    onSetGameBgmEnabled: (String, Boolean) -> Unit,
    onSetGameSfxEnabled: (String, Boolean) -> Unit,
    onSetGameBgmVolume: (String, Float) -> Unit,
    onSetGameSfxVolume: (String, Float) -> Unit,
    onImportAudio: (Uri, String, AudioSlotKind) -> Unit,
    onPreviewAudio: (String, AudioSlotKind) -> Unit,
    onRestoreDefaultGameAudio: (String) -> Unit,
    onSaveAudioPreset: (String) -> Unit,
    onApplyAudioPreset: (String) -> Unit,
    onImportAssetSlot: (Uri, AssetSlotSpec) -> Unit,
    onResetAssetSlot: (AssetSlotSpec) -> Unit,
    onPlayJellyClick: () -> Unit,
    onUpdateRoom: ((OcRoomState) -> OcRoomState) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var selectedCategory by remember { mutableStateOf(SettingsCategory.CHARACTER) }
    var expandedIds by remember { mutableStateOf(emptySet<String>()) }

    fun toggleAccordion(id: String) {
        onPlayJellyClick()
        expandedIds = if (id in expandedIds) expandedIds - id else expandedIds + id
    }

    // Role selector for Quotes editor
    var quoteRoleId by remember { mutableStateOf(state.ocRoomState.activeOcId) }
    var quoteRoleDropdownOpen by remember { mutableStateOf(false) }
    var newQuoteInput by remember { mutableStateOf("") }

    // Role & Partner selectors for Shimeji Frame Editor
    var frameRoleId by remember { mutableStateOf(ShimejiRoleIds.ROLE_A) }
    var frameRoleDropdownOpen by remember { mutableStateOf(false) }
    var partnerRoleId by remember { mutableStateOf(ShimejiRoleIds.ROLE_B) }
    var partnerDropdownOpen by remember { mutableStateOf(false) }

    // Custom idle action dialogs & Custom Role dialogs
    var showNewIdleDialog by remember { mutableStateOf(false) }
    var newIdleName by remember { mutableStateOf("") }
    var renamingAction by remember { mutableStateOf<CustomShimejiIdleAction?>(null) }
    var renameActionInput by remember { mutableStateOf("") }

    var showCreateRoleDialog by remember { mutableStateOf(false) }
    var newRoleName by remember { mutableStateOf("") }
    var newRoleEnableShimeji by remember { mutableStateOf(true) }
    var newRoleEnableSinging by remember { mutableStateOf(true) }
    var newRoleColorIdx by remember { mutableIntStateOf(0) }
    var renamingRole by remember { mutableStateOf<Pair<String, String>?>(null) }
    var renameRoleInput by remember { mutableStateOf("") }

    val allCharacters =
        remember(state.customOcRoles, state.roleCustomNames) {
            GameRegistry.allCharacters(state)
        }

    val shimejiRepo =
        remember(context, frameRoleId, assetRefreshTick) {
            ShimejiFrameRepositoryCache.get(context, frameRoleId)
        }

    // Dropdown selection states
    var selectedAudioGameId by remember { mutableStateOf(GameRegistry.GAME_SUIKA_MERGE) }
    var audioGameDropdownOpen by remember { mutableStateOf(false) }
    var selectedAssetGameId by remember { mutableStateOf(GameRegistry.GAME_SUIKA_MERGE) }
    var assetGameDropdownOpen by remember { mutableStateOf(false) }
    var assetSubTab by remember { mutableIntStateOf(0) }

    val pageSize = 6
    var framesPage by remember { mutableIntStateOf(0) }
    var assetsPage by remember { mutableIntStateOf(0) }

    var pendingAudioSlot by remember { mutableStateOf<AudioSlotKind?>(null) }
    var pendingAssetSlot by remember { mutableStateOf<AssetSlotSpec?>(null) }
    var presetNameInput by remember { mutableStateOf("") }
    var exportRoleId by remember { mutableStateOf(state.ocRoomState.activeOcId) }
    var exportRoleDropdownOpen by remember { mutableStateOf(false) }

    val audioPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val slot = pendingAudioSlot
            pendingAudioSlot = null
            if (uri != null && slot != null) onImportAudio(uri, selectedAudioGameId, slot)
        }
    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            val spec = pendingAssetSlot
            pendingAssetSlot = null
            if (uri != null && spec != null) onImportAssetSlot(uri, spec)
        }
    val genericFilePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val spec = pendingAssetSlot
            pendingAssetSlot = null
            if (uri != null && spec != null) onImportAssetSlot(uri, spec)
        }
    val shimejiAutoImportPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) {
                onAutoImportShimejiByFilename(frameRoleId, uris)
            }
        }
    val exportZipLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                val targetName = allCharacters.find { it.id == exportRoleId }?.name ?: exportRoleId
                onExportRoleAssetsZip(exportRoleId, targetName, uri)
            }
        }

    val playableAudioGames = remember { GameRegistry.allGames.filter { it.id != GameRegistry.GAME_NIGHT_PATROL } }
    val currentAudioCfg = state.audioConfigsByGame[selectedAudioGameId] ?: GameAudioConfig(selectedAudioGameId)
    val currentAudioGameTitle = remember(selectedAudioGameId) { GameRegistry.findById(selectedAudioGameId)?.title ?: "选择游戏" }
    val currentAssetGameTitle = remember(selectedAssetGameId) { GameRegistry.findById(selectedAssetGameId)?.title ?: "选择游戏" }

    val allAssetsForGame = remember(selectedAssetGameId, assetRefreshTick) { resolveAssets(selectedAssetGameId) }
    val filteredAssets =
        remember(allAssetsForGame, assetSubTab) {
            when (assetSubTab) {
                1 -> allAssetsForGame.filter { it.spec.kind == AssetKind.IMAGE_PNG }
                2 -> allAssetsForGame.filter { it.spec.kind == AssetKind.AUDIO }
                else -> allAssetsForGame
            }
        }

    val customShimejiRoles = remember(state.customOcRoles) { state.customOcRoles.filter { it.hasShimeji } }
    val customSingingRoles = remember(state.customOcRoles) { state.customOcRoles.filter { it.hasSingingPet } }

    val loadedRolesCount =
        1 + (if (roleBPresent) 1 else 0) + (if (roleCPresent) 1 else 0) + (if (roleDPresent) 1 else 0) + customShimejiRoles.size
    val activeShimejiCount =
        if (!state.shimejiSettings.enabled) {
            0
        } else {
            (if (state.shimejiSettings.roleAEnabled) 1 else 0) +
                (if (roleBPresent && state.shimejiSettings.roleBEnabled) 1 else 0) +
                (if (roleCPresent && state.shimejiSettings.roleCEnabled) 1 else 0) +
                (if (roleDPresent && state.shimejiSettings.roleDEnabled) 1 else 0) +
                customShimejiRoles.count { state.shimejiSettings.isRoleEnabled(it.id) }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .pixelConsoleBackground()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Header with Back Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = {
                        onPlayJellyClick()
                        onBack()
                    },
                    modifier = Modifier.testTag("settings_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回房间", tint = SettingsCream.AccentBlue)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "CONSOLE // 设置与素材",
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = SettingsCream.Ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "点击分类展开 · 所有面板默认收起",
                        fontSize = 12.sp,
                        color = SettingsCream.InkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Arcade Console HUD Header Card
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = PixelConsolePalette.ConsoleMatte,
                border = BorderStroke(1.8.dp, PixelConsolePalette.PixelBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    PixelTriColorBar(heightDp = 3.dp)
                    Box(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                        OcArtImage(
                            resId = R.drawable.img_pixel_arcade_panel,
                            contentDescription = "复古街机控制面板",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(PixelConsolePalette.BodyBlack.copy(alpha = 0.45f))
                                    .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = "SYS // 桌宠 · 麦克风口型 · 素材工作台",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = PixelConsolePalette.PixelYellow,
                            )
                        }
                    }
                }
            }

            // Category Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val catColors =
                    listOf(
                        PixelConsolePalette.PixelBlue,
                        PixelConsolePalette.PixelRed,
                        PixelConsolePalette.PixelYellow,
                        PixelConsolePalette.PixelBlue,
                    )
                SettingsCategory.entries.forEachIndexed { idx, cat ->
                    val selected = selectedCategory == cat
                    val accent = catColors[idx % catColors.size]
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (selected) accent else SettingsCream.Card,
                        border = BorderStroke(1.5.dp, if (selected) accent else SettingsCream.Hairline),
                        modifier =
                            Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onPlayJellyClick()
                                    selectedCategory = cat
                                },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = cat.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (selected) PixelConsolePalette.BodyBlack else SettingsCream.InkSub,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 1. 房间角色选择 & 角色管理
            if (selectedCategory == SettingsCategory.CHARACTER) {
                val activeDisplayName = allCharacters.find { it.id == state.ocRoomState.activeOcId }?.name ?: state.ocRoomState.ocName
                AccordionPanel(
                    title = "房间角色选择与命名",
                    subtitle = "当前：$activeDisplayName · 共 ${allCharacters.size} 位角色",
                    expanded = "appearance" in expandedIds,
                    onToggle = { toggleAccordion("appearance") },
                    testTag = "accordion_appearance",
                ) {
                    Text(
                        text = "点击切换房间陪伴角色，点右侧画笔可修改任意角色名字：",
                        fontSize = 12.sp,
                        color = SettingsCream.InkSub,
                    )
                    allCharacters.forEach { ch ->
                        val selected = ch.id == state.ocRoomState.activeOcId
                        val isCustom = ch.id !in ShimejiRoleIds.defaultOrder
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SettingsCream.Soft else SettingsCream.Card,
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) SettingsCream.Ink else SettingsCream.Hairline),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        onUpdateRoom { it.copy(activeOcId = ch.id, ocName = ch.name) }
                                    },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(Color(ch.primaryColorHex)),
                                    )
                                    Text(
                                        text = ch.name,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = SettingsCream.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            onPlayJellyClick()
                                            renamingRole = ch.id to ch.name
                                            renameRoleInput = ch.name
                                        },
                                        modifier = Modifier.testTag("rename_role_btn_${ch.id}"),
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "编辑角色名字", tint = SettingsCream.InkSub, modifier = Modifier.size(18.dp))
                                    }
                                    if (isCustom) {
                                        IconButton(
                                            onClick = {
                                                onPlayJellyClick()
                                                onDeleteCustomRole(ch.id, ch.name)
                                            },
                                            modifier = Modifier.testTag("delete_role_btn_${ch.id}"),
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "删除角色", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ActionPillButton(
                        text = "新增桌宠角色",
                        icon = Icons.Filled.Add,
                        bgColor = SettingsCream.HeroAmber,
                        contentColor = PixelConsolePalette.BodyBlack,
                        borderColor = SettingsCream.HeroAmber,
                        onClick = {
                            onPlayJellyClick()
                            val nextIdx = allCharacters.size + 1
                            newRoleName = "角色 $nextIdx"
                            newRoleEnableShimeji = true
                            newRoleEnableSinging = true
                            showCreateRoleDialog = true
                        },
                        testTag = "settings_add_custom_role_btn",
                    )
                }
            }

            // 2. 点击台词编辑 (Custom Quotes per Role)
            if (selectedCategory == SettingsCategory.CHARACTER) {
                val quoteRoleSpec = allCharacters.find { it.id == quoteRoleId } ?: allCharacters.first()
                val customList = state.ocRoomState.customQuotesByRole[quoteRoleId]
                val effectiveLines = customList?.takeIf { it.isNotEmpty() } ?: quoteRoleSpec.quoteList
                AccordionPanel(
                    title = "点击台词编辑",
                    subtitle = "${quoteRoleSpec.name} · ${effectiveLines.size} 条台词",
                    expanded = "quotes_editor" in expandedIds,
                    onToggle = { toggleAccordion("quotes_editor") },
                    testTag = "accordion_quotes_editor",
                ) {
                    DropdownSelectorRow(
                        label = "选择角色",
                        selectedText = quoteRoleSpec.name,
                        expanded = quoteRoleDropdownOpen,
                        onToggle = { quoteRoleDropdownOpen = it },
                        items = allCharacters.map { it.id to it.name },
                        onSelect = { id ->
                            onPlayJellyClick()
                            quoteRoleId = id
                            quoteRoleDropdownOpen = false
                        },
                    )
                    effectiveLines.forEachIndexed { idx, line ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SettingsCream.Soft,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = line,
                                    fontSize = 12.sp,
                                    color = SettingsCream.Ink,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = {
                                        onPlayJellyClick()
                                        val next = effectiveLines.toMutableList().apply { removeAt(idx) }
                                        onUpdateRoom { cur ->
                                            cur.copy(customQuotesByRole = cur.customQuotesByRole + (quoteRoleId to next))
                                        }
                                    },
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "删除台词", tint = SettingsCream.AccentRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newQuoteInput,
                            onValueChange = { newQuoteInput = it.take(40) },
                            placeholder = { Text("输入新的互动台词", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SettingsCream.AccentBlue,
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val clean = newQuoteInput.trim()
                                        if (clean.isNotEmpty()) {
                                            onPlayJellyClick()
                                            val next = effectiveLines + clean
                                            onUpdateRoom { cur ->
                                                cur.copy(customQuotesByRole = cur.customQuotesByRole + (quoteRoleId to next))
                                            }
                                            newQuoteInput = ""
                                        }
                                    }.testTag("settings_add_quote_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text("添加", fontSize = 12.sp, fontWeight = FontWeight.Black, color = PixelConsolePalette.BodyBlack, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    if (!customList.isNullOrEmpty()) {
                        ActionPillButton(
                            text = "恢复该角色默认台词",
                            icon = Icons.Filled.Restore,
                            bgColor = SettingsCream.Soft,
                            onClick = {
                                onPlayJellyClick()
                                onUpdateRoom { cur ->
                                    cur.copy(customQuotesByRole = cur.customQuotesByRole - quoteRoleId)
                                }
                            },
                        )
                    }
                }
            }

            // 3. 房间主题
            if (selectedCategory == SettingsCategory.CHARACTER) {
                AccordionPanel(
                    title = "房间主题",
                    subtitle =
                        when (state.ocRoomState.wallpaperId) {
                            "wall_mint", "wall_mint_garden" -> "薄荷花房"
                            "wall_sunset", "wall_cream_sun" -> "暖阳奶油"
                            "wall_berry", "wall_sakura_tea" -> "樱花茶室"
                            else -> "晚风窗景"
                        },
                    expanded = "room_theme" in expandedIds,
                    onToggle = { toggleAccordion("room_theme") },
                    testTag = "accordion_room_theme",
                ) {
                    val themes =
                        listOf(
                            "wall_night_city" to "晚风窗景",
                            "wall_cream_sun" to "暖阳奶油",
                            "wall_sakura_tea" to "樱花茶室",
                            "wall_mint_garden" to "薄荷花房",
                        )
                    themes.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (id, label) ->
                                val selected = state.ocRoomState.wallpaperId == id
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) SettingsCream.AccentBlue else SettingsCream.Soft,
                                    border = BorderStroke(1.2.dp, if (selected) SettingsCream.AccentBlue else SettingsCream.Hairline),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                onPlayJellyClick()
                                                onUpdateRoom { it.copy(wallpaperId = id) }
                                            },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) PixelConsolePalette.BodyBlack else SettingsCream.Ink,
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

            // 4. Shimeji 桌宠 (Decoupled switches, clean titles)
            if (selectedCategory == SettingsCategory.OVERLAY) {
                val maxPairs = maxConcurrentHugInitiators(activeShimejiCount)
                AccordionPanel(
                    title = "Shimeji 桌宠",
                    subtitle = "已开启 $activeShimejiCount/$loadedRolesCount · 最多 $maxPairs 对抱抱",
                    expanded = "overlay_shimeji" in expandedIds,
                    onToggle = { toggleAccordion("overlay_shimeji") },
                    testTag = "accordion_shimeji",
                ) {
                    CompactSwitchRow(
                        label = "开启 Shimeji 桌面桌宠",
                        checked = state.shimejiSettings.enabled,
                        onCheckedChange = { v -> onUpdateShimeji { it.copy(enabled = v) } },
                        testTag = "settings_shimeji_master_switch",
                    )
                    RoleManageSwitchRow(
                        drawableRes = R.drawable.oc_nightwing_portrait,
                        swatchColor = Color(0xFF9EC4FF),
                        label = state.roleCustomNames[ShimejiRoleIds.ROLE_A] ?: "角色 1",
                        checked = state.shimejiSettings.roleAEnabled,
                        onCheckedChange = { v -> onUpdateShimeji { it.copy(roleAEnabled = v) } },
                        onRename = {
                            val cur = state.roleCustomNames[ShimejiRoleIds.ROLE_A] ?: "角色 1"
                            renamingRole = ShimejiRoleIds.ROLE_A to cur
                            renameRoleInput = cur
                        },
                        onEditArt = {
                            val cur = state.roleCustomNames[ShimejiRoleIds.ROLE_A] ?: "角色 1"
                            onOpenShimejiFrameEditor(ShimejiRoleIds.ROLE_A, "state", "stand", "站立", "$cur · 站立")
                        },
                        testTag = "settings_shimeji_role_a_switch",
                    )
                    if (roleBPresent) {
                        val bName = state.roleCustomNames[ShimejiRoleIds.ROLE_B] ?: "角色 2"
                        RoleManageSwitchRow(
                            drawableRes = R.drawable.img_shimeji_role_b_card,
                            swatchColor = Color(0xFFAEEFE0),
                            label = bName,
                            checked = state.shimejiSettings.roleBEnabled,
                            onCheckedChange = { v -> onUpdateShimeji { it.copy(roleBEnabled = v) } },
                            onRename = {
                                renamingRole = ShimejiRoleIds.ROLE_B to bName
                                renameRoleInput = bName
                            },
                            onEditArt = {
                                onOpenShimejiFrameEditor(ShimejiRoleIds.ROLE_B, "state", "stand", "站立", "$bName · 站立")
                            },
                            testTag = "settings_shimeji_role_b_switch",
                        )
                    }
                    if (roleCPresent) {
                        val cName = state.roleCustomNames[ShimejiRoleIds.ROLE_C] ?: "角色 3"
                        RoleManageSwitchRow(
                            drawableRes = R.drawable.img_shimeji_role_c_card,
                            swatchColor = Color(0xFFD9C2FF),
                            label = cName,
                            checked = state.shimejiSettings.roleCEnabled,
                            onCheckedChange = { v -> onUpdateShimeji { it.copy(roleCEnabled = v) } },
                            onRename = {
                                renamingRole = ShimejiRoleIds.ROLE_C to cName
                                renameRoleInput = cName
                            },
                            onEditArt = {
                                onOpenShimejiFrameEditor(ShimejiRoleIds.ROLE_C, "state", "stand", "站立", "$cName · 站立")
                            },
                            testTag = "settings_shimeji_role_c_switch",
                        )
                    }
                    if (roleDPresent) {
                        val dName = state.roleCustomNames[ShimejiRoleIds.ROLE_D] ?: "角色 4"
                        RoleManageSwitchRow(
                            drawableRes = R.drawable.img_shimeji_role_d_card,
                            swatchColor = Color(0xFFFFB8D0),
                            label = dName,
                            checked = state.shimejiSettings.roleDEnabled,
                            onCheckedChange = { v -> onUpdateShimeji { it.copy(roleDEnabled = v) } },
                            onRename = {
                                renamingRole = ShimejiRoleIds.ROLE_D to dName
                                renameRoleInput = dName
                            },
                            onEditArt = {
                                onOpenShimejiFrameEditor(ShimejiRoleIds.ROLE_D, "state", "stand", "站立", "$dName · 站立")
                            },
                            testTag = "settings_shimeji_role_d_switch",
                        )
                    }
                    customShimejiRoles.forEach { custom ->
                        val cName = state.roleCustomNames[custom.id] ?: custom.name
                        RoleManageSwitchRow(
                            drawableRes = null,
                            swatchColor = Color(custom.primaryColorHex),
                            label = cName,
                            checked = state.shimejiSettings.isRoleEnabled(custom.id),
                            onCheckedChange = { v -> onUpdateShimeji { it.withRoleEnabled(custom.id, v) } },
                            onRename = {
                                renamingRole = custom.id to cName
                                renameRoleInput = cName
                            },
                            onEditArt = {
                                onOpenShimejiFrameEditor(custom.id, "state", "stand", "站立", "$cName · 站立")
                            },
                            testTag = "settings_shimeji_${custom.id}_switch",
                        )
                    }
                    ActionPillButton(
                        text = "新增 Shimeji 桌宠角色",
                        icon = Icons.Filled.Add,
                        bgColor = SettingsCream.Soft,
                        onClick = {
                            onPlayJellyClick()
                            val nextIdx = allCharacters.size + 1
                            newRoleName = "角色 $nextIdx"
                            newRoleEnableShimeji = true
                            newRoleEnableSinging = true
                            showCreateRoleDialog = true
                        },
                    )
                    if (activeShimejiCount >= 2) {
                        SliderRow(
                            label = "双向互斥拥抱概率 ${(state.shimejiSettings.hugProbability * 100).toInt()}%",
                            value = state.shimejiSettings.hugProbability,
                            valueRange = 0f..0.8f,
                            onValueChange = { v -> onUpdateShimeji { it.copy(hugProbability = v.coerceIn(0f, 1f)) } },
                            testTag = "settings_shimeji_hug_prob_slider",
                        )
                    }
                    SliderRow(
                        label = "显示尺寸 ${state.shimejiSettings.sizeDp.toInt()} dp",
                        value = state.shimejiSettings.sizeDp,
                        valueRange = 48f..156f,
                        onValueChange = { v -> onUpdateShimeji { it.copy(sizeDp = v) } },
                    )
                    SliderRow(
                        label = "透明度 ${(state.shimejiSettings.opacity * 100).toInt()}%",
                        value = state.shimejiSettings.opacity,
                        valueRange = 0.15f..1.0f,
                        onValueChange = { v -> onUpdateShimeji { it.copy(opacity = v.coerceIn(0.15f, 1f)) } },
                    )
                    SliderRow(
                        label = "行动速度 ${String.format("%.1fx", state.shimejiSettings.speedMultiplier)}",
                        value = state.shimejiSettings.speedMultiplier,
                        valueRange = 0.6f..1.8f,
                        onValueChange = { v -> onUpdateShimeji { it.copy(speedMultiplier = v) } },
                    )
                    SliderRow(
                        label = "侧边探头概率 ${(state.shimejiSettings.peekProbability * 100).toInt()}%",
                        value = state.shimejiSettings.peekProbability,
                        valueRange = 0f..0.7f,
                        onValueChange = { v -> onUpdateShimeji { it.copy(peekProbability = v) } },
                    )
                    CompactSwitchRow(
                        label = "点击穿透",
                        checked = state.shimejiSettings.touchPassthrough,
                        onCheckedChange = { v -> onUpdateShimeji { it.copy(touchPassthrough = v) } },
                        testTag = "settings_shimeji_passthrough_switch",
                    )
                    ActionPillButton(
                        text = if (hasOverlayPermission) "同步并刷新桌面桌宠" else "申请悬浮窗权限并去桌面",
                        icon = Icons.Filled.Layers,
                        bgColor = if (hasOverlayPermission) Color(0xFF0E293D) else SettingsCream.HeroAmber,
                        contentColor = if (hasOverlayPermission) SettingsCream.AccentBlue else PixelConsolePalette.BodyBlack,
                        borderColor = if (hasOverlayPermission) SettingsCream.AccentBlue else SettingsCream.HeroAmber,
                        onClick = {
                            onPlayJellyClick()
                            onRequestDesktopOverlay()
                        },
                        testTag = "settings_request_overlay_button",
                    )
                }
            }

            // 5. 歌唱对口型桌宠
            if (selectedCategory == SettingsCategory.OVERLAY) {
                val activeSingingRoles =
                    remember(
                        state.singingPetSettings.roleAEnabled,
                        state.singingPetSettings.roleBEnabled,
                        state.singingPetSettings.roleCEnabled,
                        state.singingPetSettings.roleDEnabled,
                        state.singingPetSettings.extraEnabledRoles,
                    ) {
                        enabledSingingRolesFrom(state.singingPetSettings)
                    }
                val previewRoleId = activeSingingRoles.firstOrNull() ?: ShimejiRoleIds.ROLE_A
                val previewRoleName = allCharacters.find { it.id == previewRoleId }?.name ?: SingingPetSpriteCatalog.displayNameFor(previewRoleId)
                AccordionPanel(
                    title = "歌唱对口型桌宠",
                    subtitle = "已选 ${activeSingingRoles.size} 位 · 共享单路频谱",
                    expanded = "overlay_singing" in expandedIds,
                    onToggle = { toggleAccordion("overlay_singing") },
                    testTag = "accordion_singing",
                ) {
                    var previewPhase by remember { mutableFloatStateOf(0f) }
                    LaunchedEffect("singing_preview") {
                        var last = 0L
                        while (true) {
                            withFrameNanos { ns ->
                                if (last != 0L) previewPhase += ((ns - last) / 1_000_000_000f) * 3.8f
                                last = ns
                            }
                        }
                    }
                    val vowels = remember { listOf(VowelShape.A, VowelShape.E, VowelShape.I, VowelShape.O, VowelShape.U) }
                    val mouthPreviewOn = state.singingPetSettings.syncWithMusic || state.singingPetSettings.useMicLipSync
                    val previewVowel =
                        if (mouthPreviewOn) {
                            vowels[((previewPhase * 0.9f).toInt()) % vowels.size]
                        } else {
                            VowelShape.CLOSED
                        }
                    val previewBlink = (previewPhase % 7.5f) > 7.15f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawIntoCanvas { canvas ->
                                    SingingPetSpriteRepository.draw(
                                        context = context,
                                        canvas = canvas.nativeCanvas,
                                        width = size.width,
                                        height = size.height,
                                        roleId = previewRoleId,
                                        vowel = previewVowel,
                                        isBlinking = previewBlink,
                                        swayPhase = previewPhase,
                                        singIntensity = if (mouthPreviewOn) 0.72f else 0f,
                                        facingRight = true,
                                        showMusicNotes = mouthPreviewOn,
                                        earStyleId = state.ocRoomState.earStyleId,
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                previewRoleName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SettingsCream.Ink,
                            )
                            Text(
                                "口型：${previewVowel.label}",
                                fontSize = 11.sp,
                                color = SettingsCream.InkSub,
                            )
                        }
                    }

                    CompactSwitchRow(
                        label = "启用歌唱对口型桌宠",
                        checked = state.singingPetSettings.enabled,
                        onCheckedChange = { v -> onUpdateSingingPet { it.copy(enabled = v) } },
                        testTag = "settings_singing_pet_switch",
                    )

                    listOf(
                        Triple(ShimejiRoleIds.ROLE_A, R.drawable.img_singing_role_a_card, Color(0xFF9EC4FF)),
                        Triple(ShimejiRoleIds.ROLE_B, R.drawable.img_singing_role_b_card, Color(0xFFAEEFE0)),
                        Triple(ShimejiRoleIds.ROLE_C, R.drawable.img_singing_role_c_card, Color(0xFFD9C2FF)),
                        Triple(ShimejiRoleIds.ROLE_D, R.drawable.img_singing_role_d_card, Color(0xFFFFB8D0)),
                    ).forEach { (rid, drawableRes, swatch) ->
                        val rName = allCharacters.find { it.id == rid }?.name ?: ShimejiRoleIds.displayName(rid)
                        RoleManageSwitchRow(
                            drawableRes = drawableRes,
                            swatchColor = swatch,
                            label = rName,
                            checked = state.singingPetSettings.isRoleEnabled(rid),
                            onCheckedChange = { v -> onUpdateSingingPet { it.withRoleEnabled(rid, v) } },
                            onRename = {
                                renamingRole = rid to rName
                                renameRoleInput = rName
                            },
                            onEditArt = { onOpenSingingPartEditor(rid) },
                            testTag = "settings_singing_${rid}_switch",
                        )
                    }

                    customSingingRoles.forEach { custom ->
                        val rName = state.roleCustomNames[custom.id] ?: custom.name
                        RoleManageSwitchRow(
                            drawableRes = null,
                            swatchColor = Color(custom.primaryColorHex),
                            label = rName,
                            checked = state.singingPetSettings.isRoleEnabled(custom.id),
                            onCheckedChange = { v -> onUpdateSingingPet { it.withRoleEnabled(custom.id, v) } },
                            onRename = {
                                renamingRole = custom.id to rName
                                renameRoleInput = rName
                            },
                            onEditArt = { onOpenSingingPartEditor(custom.id) },
                            testTag = "settings_singing_${custom.id}_switch",
                        )
                    }

                    ActionPillButton(
                        text = "新增唱歌桌宠角色",
                        icon = Icons.Filled.Add,
                        bgColor = SettingsCream.Soft,
                        onClick = {
                            onPlayJellyClick()
                            val nextIdx = allCharacters.size + 1
                            newRoleName = "角色 $nextIdx"
                            newRoleEnableShimeji = true
                            newRoleEnableSinging = true
                            showCreateRoleDialog = true
                        },
                    )

                    SliderRow(
                        label = "尺寸 ${state.singingPetSettings.sizeDp.toInt()} dp",
                        value = state.singingPetSettings.sizeDp,
                        valueRange = 48f..156f,
                        onValueChange = { v -> onUpdateSingingPet { it.copy(sizeDp = v) } },
                    )
                    SliderRow(
                        label = "透明度 ${(state.singingPetSettings.opacity * 100).toInt()}%",
                        value = state.singingPetSettings.opacity,
                        valueRange = 0.15f..1.0f,
                        onValueChange = { v -> onUpdateSingingPet { it.copy(opacity = v.coerceIn(0.15f, 1f)) } },
                    )
                    CompactSwitchRow(
                        label = "随手机人声对口型 AEIOU（与麦克风互斥）",
                        checked = state.singingPetSettings.syncWithMusic && !state.singingPetSettings.useMicLipSync,
                        onCheckedChange = { v ->
                            onUpdateSingingPet { cur ->
                                val nextMap =
                                    cur.perRoleConfigs.mapValues { (_, rc) ->
                                        rc.copy(
                                            syncWithMusic = v,
                                            useMicLipSync = if (v) false else rc.useMicLipSync,
                                        )
                                    }
                                cur.copy(
                                    syncWithMusic = v,
                                    useMicLipSync = if (v) false else cur.useMicLipSync,
                                    perRoleConfigs = nextMap,
                                )
                            }
                        },
                    )
                    CompactSwitchRow(
                        label = "麦克风说话张嘴（与唱歌互斥）",
                        checked = state.singingPetSettings.useMicLipSync,
                        onCheckedChange = { v ->
                            if (v && !hasAudioSpectrumPermission) {
                                onRequestAudioSpectrum()
                            }
                            onUpdateSingingPet { cur ->
                                val nextMap =
                                    cur.perRoleConfigs.mapValues { (_, rc) ->
                                        rc.copy(
                                            useMicLipSync = v,
                                            syncWithMusic = if (v) false else rc.syncWithMusic,
                                        )
                                    }
                                cur.copy(
                                    useMicLipSync = v,
                                    syncWithMusic = if (v) false else cur.syncWithMusic,
                                    perRoleConfigs = nextMap,
                                )
                            }
                        },
                        testTag = "settings_singing_mic_switch",
                    )
                    CompactSwitchRow(
                        label = "自由散步",
                        checked = state.singingPetSettings.autoWander,
                        onCheckedChange = { v -> onUpdateSingingPet { it.copy(autoWander = v) } },
                    )
                    CompactSwitchRow(
                        label = "点击穿透",
                        checked = state.singingPetSettings.touchPassthrough,
                        onCheckedChange = { v -> onUpdateSingingPet { it.copy(touchPassthrough = v) } },
                        testTag = "settings_singing_passthrough_switch",
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            ActionPillButton(
                                text = if (hasOverlayPermission) "召唤 ${activeSingingRoles.size} 位" else "授权悬浮窗",
                                icon = Icons.Filled.MusicNote,
                                bgColor = Color(0xFF3A1220),
                                contentColor = PixelConsolePalette.InkWhite,
                                borderColor = PixelConsolePalette.PixelRed,
                                onClick = {
                                    onPlayJellyClick()
                                    onRequestSingingOverlay()
                                },
                                testTag = "settings_request_singing_overlay_button",
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            ActionPillButton(
                                text = if (hasAudioSpectrumPermission) "频谱/麦已开" else "授权麦克风",
                                icon = Icons.Filled.GraphicEq,
                                bgColor = if (hasAudioSpectrumPermission) Color(0xFF0E293D) else SettingsCream.HeroAmber,
                                contentColor = if (hasAudioSpectrumPermission) SettingsCream.AccentBlue else PixelConsolePalette.BodyBlack,
                                borderColor = if (hasAudioSpectrumPermission) SettingsCream.AccentBlue else SettingsCream.HeroAmber,
                                onClick = {
                                    onPlayJellyClick()
                                    onRequestAudioSpectrum()
                                },
                                testTag = "settings_request_spectrum_button",
                            )
                        }
                    }

                    ActionPillButton(
                        text = "编辑唱歌桌宠部件素材与实时预览",
                        icon = Icons.Filled.Edit,
                        bgColor = SettingsCream.Soft,
                        onClick = {
                            onPlayJellyClick()
                            onOpenSingingPartEditor(previewRoleId)
                        },
                        testTag = "settings_open_singing_part_editor_btn",
                    )
                }
            }

            // 6. Sound & Interaction
            if (selectedCategory == SettingsCategory.AUDIO) {
                AccordionPanel(
                    title = "声音与互动",
                    subtitle = "音量 ${(state.masterVolume * 100).toInt()}% · 弹性 ${(state.defaultElasticity * 100).toInt()}%",
                    expanded = "sound_interaction" in expandedIds,
                    onToggle = { toggleAccordion("sound_interaction") },
                    testTag = "accordion_sound",
                ) {
                    CompactSwitchRow(
                        label = "启用 Q 弹弹性动画",
                        checked = state.jellyAnimationsEnabled,
                        onCheckedChange = {
                            onPlayJellyClick()
                            onSetJellyEnabled(it)
                        },
                    )
                    SliderRow(
                        label = "全局弹性强度 ${(state.defaultElasticity * 100).toInt()}%",
                        value = state.defaultElasticity,
                        valueRange = 0.6f..1.4f,
                        onValueChange = onSetDefaultElasticity,
                    )
                    SliderRow(
                        label = "全局总音量 ${(state.masterVolume * 100).toInt()}%",
                        value = state.masterVolume,
                        valueRange = 0f..1f,
                        onValueChange = onSetMasterVolume,
                    )
                }
            }

            // 7. 分游戏独立音频
            if (selectedCategory == SettingsCategory.AUDIO) {
                AccordionPanel(
                    title = "分游戏独立音频",
                    subtitle = currentAudioGameTitle,
                    expanded = "game_audio" in expandedIds,
                    onToggle = { toggleAccordion("game_audio") },
                    testTag = "accordion_game_audio",
                ) {
                    DropdownSelectorRow(
                        label = "选择游戏",
                        selectedText = currentAudioGameTitle,
                        expanded = audioGameDropdownOpen,
                        onToggle = { audioGameDropdownOpen = it },
                        items = playableAudioGames.map { it.id to it.title },
                        onSelect = { id ->
                            onPlayJellyClick()
                            selectedAudioGameId = id
                            audioGameDropdownOpen = false
                        },
                    )
                    CompactSwitchRow(
                        label = "背景音乐开关",
                        checked = currentAudioCfg.bgmEnabled,
                        onCheckedChange = { onSetGameBgmEnabled(selectedAudioGameId, it) },
                    )
                    SliderRow(
                        label = "BGM 音量 ${(currentAudioCfg.bgmVolume * 100).toInt()}%",
                        value = currentAudioCfg.bgmVolume,
                        valueRange = 0f..1f,
                        onValueChange = { onSetGameBgmVolume(selectedAudioGameId, it) },
                    )
                    CompactSwitchRow(
                        label = "游戏音效开关",
                        checked = currentAudioCfg.sfxEnabled,
                        onCheckedChange = { onSetGameSfxEnabled(selectedAudioGameId, it) },
                    )
                    SliderRow(
                        label = "SFX 音量 ${(currentAudioCfg.sfxVolume * 100).toInt()}%",
                        value = currentAudioCfg.sfxVolume,
                        valueRange = 0f..1f,
                        onValueChange = { onSetGameSfxVolume(selectedAudioGameId, it) },
                    )
                    val perGameElast = state.perGameElasticity[selectedAudioGameId] ?: state.defaultElasticity
                    SliderRow(
                        label = "该游戏独立弹性 ${(perGameElast * 100).toInt()}%",
                        value = perGameElast,
                        valueRange = 0.6f..1.4f,
                        onValueChange = { onSetGameElasticity(selectedAudioGameId, it) },
                    )
                    listOf(
                        AudioSlotKind.MAIN_BGM,
                        AudioSlotKind.CLICK_SFX,
                        AudioSlotKind.COLLISION_SFX,
                        AudioSlotKind.SUCCESS_SFX,
                    ).forEach { slot ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(slot.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SettingsCream.Ink)
                                Text(
                                    currentAudioCfg.customDisplayNames[slot] ?: "默认合成音效",
                                    fontSize = 11.sp,
                                    color = SettingsCream.InkSub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row {
                                IconButton(onClick = { onPreviewAudio(selectedAudioGameId, slot) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "试听", tint = SettingsCream.Ink)
                                }
                                IconButton(
                                    onClick = {
                                        pendingAudioSlot = slot
                                        audioPicker.launch(arrayOf("audio/*"))
                                    },
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = "导入音频", tint = SettingsCream.Ink)
                                }
                            }
                        }
                    }
                    ActionPillButton(
                        text = "恢复该游戏默认配置",
                        icon = Icons.Filled.Restore,
                        bgColor = SettingsCream.Soft,
                        onClick = { onRestoreDefaultGameAudio(selectedAudioGameId) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = presetNameInput,
                            onValueChange = { presetNameInput = it },
                            placeholder = { Text("方案名", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SettingsCream.AccentBlue,
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onSaveAudioPreset(presetNameInput)
                                        presetNameInput = ""
                                    },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text("保存", fontSize = 12.sp, fontWeight = FontWeight.Black, color = PixelConsolePalette.BodyBlack, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MiniFilterChip(
                            label = "默认方案",
                            selected = state.activeAudioSchemeId == "default",
                            onClick = { onApplyAudioPreset("default") },
                        )
                        state.audioSchemes.forEach { preset ->
                            MiniFilterChip(
                                label = preset.name,
                                selected = state.activeAudioSchemeId == preset.id,
                                onClick = { onApplyAudioPreset(preset.id) },
                            )
                        }
                    }
                }
            }

            // 8. Shimeji 动作帧管理 (Role Dropdown -> Editor Screen, Multi-role Interactions, Custom Idle Actions)
            if (selectedCategory == SettingsCategory.ASSETS) {
                val frameRoleSpec = allCharacters.find { it.id == frameRoleId } ?: allCharacters.first()
                val partnerCandidates = allCharacters.filter { it.id != frameRoleId }
                val effectivePartnerId = if (partnerCandidates.any { it.id == partnerRoleId }) partnerRoleId else partnerCandidates.first().id
                val partnerSpec = allCharacters.find { it.id == effectivePartnerId } ?: partnerCandidates.first()

                val allAnims = ShimejiAnimState.entries
                val totalFramePages = ((allAnims.size + pageSize - 1) / pageSize).coerceAtLeast(1)
                val safeFramesPage = framesPage.coerceIn(0, totalFramePages - 1)
                val pageAnims = allAnims.drop(safeFramesPage * pageSize).take(pageSize)
                val customIdleList = state.customShimejiIdleActions.filter { it.roleId == frameRoleId }

                AccordionPanel(
                    title = "Shimeji 动作帧管理",
                    subtitle = "${frameRoleSpec.name} · 已载 ${shimejiRepo.loadedFrameCount()} 帧",
                    expanded = "frames" in expandedIds,
                    onToggle = { toggleAccordion("frames") },
                    testTag = "accordion_frames",
                ) {
                    DropdownSelectorRow(
                        label = "选择角色",
                        selectedText = frameRoleSpec.name,
                        expanded = frameRoleDropdownOpen,
                        onToggle = { frameRoleDropdownOpen = it },
                        items = allCharacters.map { it.id to it.name },
                        onSelect = { id ->
                            onPlayJellyClick()
                            frameRoleId = id
                            frameRoleDropdownOpen = false
                        },
                    )

                    ActionPillButton(
                        text = "一键多图按文件名自动导入",
                        icon = Icons.Filled.AutoAwesome,
                        bgColor = Color(0xFF0E293D),
                        contentColor = SettingsCream.AccentBlue,
                        borderColor = SettingsCream.AccentBlue,
                        onClick = {
                            onPlayJellyClick()
                            shimejiAutoImportPicker.launch(arrayOf("image/*"))
                        },
                        testTag = "settings_shimeji_auto_import_btn",
                    )
                    Text(
                        text = "可同时多选图片，按文件名（如 走路、站立、shime1..shime46、walk 等）自动分类放入对应动作。",
                        fontSize = 11.sp,
                        color = SettingsCream.InkSub,
                    )

                    Text("基础动作（点击进入预览与编辑）", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SettingsCream.InkSub)

                    pageAnims.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { animState ->
                                val count = shimejiRepo.frameCountFor(animState)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SettingsCream.Soft,
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 64.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                onPlayJellyClick()
                                                onOpenShimejiFrameEditor(
                                                    frameRoleId,
                                                    "state",
                                                    animState.folderKey,
                                                    animState.chineseFolderKey,
                                                    "${frameRoleSpec.name} · ${animState.chineseFolderKey}",
                                                )
                                            }.testTag("shimeji_action_tile_${animState.folderKey}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = animState.chineseFolderKey,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SettingsCream.Ink,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (count > 0) "已载 $count 帧 · 点此编辑" else "待配置 · 点此添加",
                                            fontSize = 10.sp,
                                            color = if (count > 0) SettingsCream.AccentMint else SettingsCream.InkSub,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    PaginationBar(
                        currentPage = safeFramesPage,
                        totalPages = totalFramePages,
                        onPrev = { framesPage = (safeFramesPage - 1).coerceAtLeast(0) },
                        onNext = { framesPage = (safeFramesPage + 1).coerceAtMost(totalFramePages - 1) },
                    )

                    HorizontalDivider(color = SettingsCream.Hairline, thickness = 1.dp)

                    // Multi-role interaction phases (Wait + Hug with bitmap previews; partner runs with WALK)
                    Text("多人互动", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SettingsCream.Ink)
                    DropdownSelectorRow(
                        label = "互动对象",
                        selectedText = partnerSpec.name,
                        expanded = partnerDropdownOpen,
                        onToggle = { partnerDropdownOpen = it },
                        items = partnerCandidates.map { it.id to it.name },
                        onSelect = { id ->
                            onPlayJellyClick()
                            partnerRoleId = id
                            partnerDropdownOpen = false
                        },
                    )
                    Text(
                        text = "跑来互动已默认复用角色走路动作，此处可预览并编辑「等待互动」与「拥抱互动」。",
                        fontSize = 11.sp,
                        color = SettingsCream.InkSub,
                    )
                    val pairKey = ShimejiRoleIds.pairKey(frameRoleId, effectivePartnerId)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("wait" to "等待互动", "hug" to "拥抱互动").forEach { (phase, label) ->
                            val previewBmp =
                                remember(frameRoleId, effectivePartnerId, phase, assetRefreshTick) {
                                    resolvePairPhasePreview(frameRoleId, effectivePartnerId, phase)
                                }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SettingsCream.Soft,
                                border = BorderStroke(1.2.dp, SettingsCream.AccentBlue.copy(alpha = 0.6f)),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 68.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onPlayJellyClick()
                                            onOpenShimejiFrameEditor(
                                                frameRoleId,
                                                "pair",
                                                "$pairKey|$phase",
                                                label,
                                                "${frameRoleSpec.name} & ${partnerSpec.name} · $label",
                                            )
                                        }.testTag("shimeji_pair_phase_$phase"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = PixelConsolePalette.ScreenVoid,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        if (previewBmp != null) {
                                            Image(
                                                bitmap = previewBmp.asImageBitmap(),
                                                contentDescription = "$label 预览",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize().padding(3.dp),
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                Text("空", fontSize = 10.sp, color = SettingsCream.InkSub)
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SettingsCream.Ink, maxLines = 1, softWrap = false)
                                        Text(
                                            text = if (previewBmp != null) "点此编辑帧" else "点击上传",
                                            fontSize = 10.sp,
                                            color = if (previewBmp != null) SettingsCream.AccentMint else SettingsCream.InkSub,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = SettingsCream.Hairline, thickness = 1.dp)

                    // Custom ground-idle actions
                    Text("自定义桌面待机动作", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SettingsCream.Ink)
                    customIdleList.forEach { act ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SettingsCream.Soft,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(act.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SettingsCream.Ink)
                                    val c = shimejiRepo.getCustomIdleFrames(act.id).size
                                    Text("$c 帧 · 地面待机随机播放", fontSize = 10.sp, color = SettingsCream.InkSub)
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            onPlayJellyClick()
                                            renamingAction = act
                                            renameActionInput = act.name
                                        },
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "重命名", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            onPlayJellyClick()
                                            onOpenShimejiFrameEditor(
                                                frameRoleId,
                                                "custom",
                                                act.id,
                                                act.name,
                                                "${frameRoleSpec.name} · ${act.name}",
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Filled.UploadFile, contentDescription = "编辑帧", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            onPlayJellyClick()
                                            onDeleteCustomIdleAction(act)
                                        },
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "删除", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    ActionPillButton(
                        text = "新增待机动作",
                        icon = Icons.Filled.Add,
                        bgColor = SettingsCream.HeroAmber,
                        contentColor = PixelConsolePalette.BodyBlack,
                        borderColor = SettingsCream.HeroAmber,
                        onClick = {
                            onPlayJellyClick()
                            newIdleName = ""
                            showNewIdleDialog = true
                        },
                        testTag = "settings_new_custom_idle_btn",
                    )
                }
            }

            // 9. Singing Pet Part Editor Shortcut
            if (selectedCategory == SettingsCategory.ASSETS) {
                AccordionPanel(
                    title = "唱歌桌宠素材管理",
                    subtitle = "256×256 部件预览 · 眨眼 · AEIOU 口型 · 兽耳层",
                    expanded = "singing_parts_shortcut" in expandedIds,
                    onToggle = { toggleAccordion("singing_parts_shortcut") },
                    testTag = "accordion_singing_parts",
                ) {
                    Text(
                        text = "查看或替换各角色基础立绘、眨眼、AEIOU 口型及自定义兽耳/头饰部件，支持实时预览。",
                        fontSize = 12.sp,
                        color = SettingsCream.InkSub,
                    )
                    ActionPillButton(
                        text = "进入唱歌桌宠素材编辑器",
                        icon = Icons.Filled.MusicNote,
                        bgColor = Color(0xFF3A1220),
                        contentColor = PixelConsolePalette.InkWhite,
                        borderColor = SettingsCream.AccentRed,
                        onClick = {
                            onPlayJellyClick()
                            onOpenSingingPartEditor(state.ocRoomState.activeOcId)
                        },
                        testTag = "settings_enter_singing_editor_btn",
                    )
                }
            }

            // 10. 一键导出角色图片压缩包 (ZIP)
            if (selectedCategory == SettingsCategory.ASSETS) {
                val exportRoleSpec = allCharacters.find { it.id == exportRoleId } ?: allCharacters.first()
                AccordionPanel(
                    title = "一键导出角色图片包",
                    subtitle = "${exportRoleSpec.name} · 分 3 个文件夹打包 ZIP",
                    expanded = "export_role_zip" in expandedIds,
                    onToggle = { toggleAccordion("export_role_zip") },
                    testTag = "accordion_export_zip",
                ) {
                    DropdownSelectorRow(
                        label = "导出角色",
                        selectedText = exportRoleSpec.name,
                        expanded = exportRoleDropdownOpen,
                        onToggle = { exportRoleDropdownOpen = it },
                        items = allCharacters.map { it.id to it.name },
                        onSelect = { id ->
                            onPlayJellyClick()
                            exportRoleId = id
                            exportRoleDropdownOpen = false
                        },
                    )
                    Text(
                        text = "导出 ZIP 包含「shimeji桌宠 / 唱歌桌宠 / 其余角色相关游戏素材」三个文件夹，完整保留原文件名。",
                        fontSize = 11.sp,
                        color = SettingsCream.InkSub,
                    )
                    ActionPillButton(
                        text = "一键导出「${exportRoleSpec.name}」ZIP 素材包",
                        icon = Icons.Filled.FolderZip,
                        bgColor = Color(0xFF0E293D),
                        contentColor = SettingsCream.AccentBlue,
                        borderColor = SettingsCream.AccentBlue,
                        onClick = {
                            onPlayJellyClick()
                            val safeName = exportRoleSpec.name.replace(Regex("""[\\/:*?"<>|]"""), "_")
                            exportZipLauncher.launch("${safeName}_素材包.zip")
                        },
                        testTag = "settings_export_role_zip_btn",
                    )
                }
            }

            // 11. 游戏素材清单
            if (selectedCategory == SettingsCategory.ASSETS) {
                val totalAssetPages = ((filteredAssets.size + pageSize - 1) / pageSize).coerceAtLeast(1)
                val safeAssetsPage = assetsPage.coerceIn(0, totalAssetPages - 1)
                val pageAssets = filteredAssets.drop(safeAssetsPage * pageSize).take(pageSize)

                AccordionPanel(
                    title = "游戏素材清单",
                    subtitle = "$currentAssetGameTitle · ${filteredAssets.size} 项",
                    expanded = "asset_inspector" in expandedIds,
                    onToggle = { toggleAccordion("asset_inspector") },
                    testTag = "settings_asset_inspector",
                ) {
                    DropdownSelectorRow(
                        label = "选择游戏",
                        selectedText = currentAssetGameTitle,
                        expanded = assetGameDropdownOpen,
                        onToggle = { assetGameDropdownOpen = it },
                        items = GameRegistry.allGames.map { it.id to it.title },
                        onSelect = { id ->
                            onPlayJellyClick()
                            selectedAssetGameId = id
                            assetsPage = 0
                            assetGameDropdownOpen = false
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("全部", "图片", "音频").forEachIndexed { idx, label ->
                            MiniFilterChip(
                                label = label,
                                selected = assetSubTab == idx,
                                onClick = {
                                    assetSubTab = idx
                                    assetsPage = 0
                                },
                            )
                        }
                    }
                    pageAssets.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.spec.displayName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SettingsCream.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${entry.status.label} · ${entry.spec.specHint}",
                                    fontSize = 10.sp,
                                    color = if (entry.status == AssetStatus.OFFICIAL) SettingsCream.AccentMint else SettingsCream.InkSub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (entry.spec.gameId != GameRegistry.GAME_NIGHT_PATROL) {
                                Row {
                                    if (entry.userFilePath != null) {
                                        IconButton(onClick = { onResetAssetSlot(entry.spec) }) {
                                            Icon(Icons.Filled.Restore, contentDescription = "恢复", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            pendingAssetSlot = entry.spec
                                            if (entry.spec.kind == AssetKind.IMAGE_PNG) {
                                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            } else {
                                                genericFilePicker.launch(arrayOf("*/*"))
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Filled.UploadFile, contentDescription = "上传", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    PaginationBar(
                        currentPage = safeAssetsPage,
                        totalPages = totalAssetPages,
                        onPrev = { assetsPage = (safeAssetsPage - 1).coerceAtLeast(0) },
                        onNext = { assetsPage = (safeAssetsPage + 1).coerceAtMost(totalAssetPages - 1) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }

    if (showNewIdleDialog) {
        val roleSpec = allCharacters.find { it.id == frameRoleId } ?: allCharacters.first()
        AlertDialog(
            onDismissRequest = { showNewIdleDialog = false },
            containerColor = PixelConsolePalette.ConsoleMatte,
            title = { Text("新增待机动作", fontWeight = FontWeight.Bold, color = SettingsCream.Ink) },
            text = {
                OutlinedTextField(
                    value = newIdleName,
                    onValueChange = { newIdleName = it.take(16) },
                    singleLine = true,
                    placeholder = { Text("例如：打哈欠 / 伸懒腰") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = newIdleName.trim().ifBlank { "自定义待机" }
                        val act =
                            CustomShimejiIdleAction(
                                id = "idle_${System.currentTimeMillis()}",
                                name = clean,
                                roleId = frameRoleId,
                            )
                        onUpsertCustomIdleAction(act)
                        showNewIdleDialog = false
                        onOpenShimejiFrameEditor(
                            frameRoleId,
                            "custom",
                            act.id,
                            clean,
                            "${roleSpec.name} · $clean",
                        )
                    },
                ) { Text("创建并选图", fontWeight = FontWeight.Bold, color = SettingsCream.HeroAmber) }
            },
            dismissButton = {
                TextButton(onClick = { showNewIdleDialog = false }) { Text("取消", color = SettingsCream.AccentBlue) }
            },
        )
    }

    renamingAction?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingAction = null },
            containerColor = PixelConsolePalette.ConsoleMatte,
            title = { Text("重命名动作", fontWeight = FontWeight.Bold, color = SettingsCream.Ink) },
            text = {
                OutlinedTextField(
                    value = renameActionInput,
                    onValueChange = { renameActionInput = it.take(16) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameCustomIdleAction(target.id, renameActionInput)
                        renamingAction = null
                    },
                ) { Text("保存", fontWeight = FontWeight.Bold, color = SettingsCream.HeroAmber) }
            },
            dismissButton = {
                TextButton(onClick = { renamingAction = null }) { Text("取消", color = SettingsCream.AccentBlue) }
            },
        )
    }

    if (showCreateRoleDialog) {
        val swatches =
            listOf(
                Triple(0xFFA5F3FC, 0xFF0EA5E9, 0xFF334155),
                Triple(0xFFFDE68A, 0xFFF59E0B, 0xFF78350F),
                Triple(0xFFFBCFE8, 0xFFEC4899, 0xFF831843),
                Triple(0xFFC4B5FD, 0xFF8B5CF6, 0xFF4C1D95),
                Triple(0xFFBBF7D0, 0xFF10B981, 0xFF064E3B),
                Triple(0xFFFECACA, 0xFFEF4444, 0xFF7F1D1D),
            )
        AlertDialog(
            onDismissRequest = { showCreateRoleDialog = false },
            containerColor = PixelConsolePalette.ConsoleMatte,
            title = { Text("新增桌宠角色", fontWeight = FontWeight.Bold, color = SettingsCream.Ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newRoleName,
                        onValueChange = { newRoleName = it.take(16) },
                        singleLine = true,
                        label = { Text("角色名字") },
                        placeholder = { Text("例如：角色 5") },
                        modifier = Modifier.fillMaxWidth().testTag("create_role_name_input"),
                    )
                    Text("代表色", fontSize = 11.sp, color = SettingsCream.InkSub)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        swatches.forEachIndexed { idx, (prim, _, _) ->
                            val active = newRoleColorIdx == idx
                            Box(
                                modifier =
                                    Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(prim))
                                        .clickable { newRoleColorIdx = idx },
                            ) {
                                if (active) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .align(Alignment.Center)
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(PixelConsolePalette.BodyBlack),
                                    )
                                }
                            }
                        }
                    }
                    CompactSwitchRow(
                        label = "开启 Shimeji 桌宠",
                        checked = newRoleEnableShimeji,
                        onCheckedChange = { newRoleEnableShimeji = it },
                    )
                    CompactSwitchRow(
                        label = "开启唱歌对口型桌宠",
                        checked = newRoleEnableSinging,
                        onCheckedChange = { newRoleEnableSinging = it },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val (p, a, h) = swatches.getOrElse(newRoleColorIdx) { swatches.first() }
                        onCreateCustomRole(
                            newRoleName,
                            newRoleEnableShimeji,
                            newRoleEnableSinging,
                            p,
                            a,
                            h,
                        )
                        showCreateRoleDialog = false
                    },
                    modifier = Modifier.testTag("confirm_create_role_btn"),
                ) { Text("创建", fontWeight = FontWeight.Bold, color = SettingsCream.HeroAmber) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoleDialog = false }) { Text("取消", color = SettingsCream.AccentBlue) }
            },
        )
    }

    renamingRole?.let { (targetRoleId, _) ->
        AlertDialog(
            onDismissRequest = { renamingRole = null },
            containerColor = PixelConsolePalette.ConsoleMatte,
            title = { Text("编辑角色名字", fontWeight = FontWeight.Bold, color = SettingsCream.Ink) },
            text = {
                OutlinedTextField(
                    value = renameRoleInput,
                    onValueChange = { renameRoleInput = it.take(16) },
                    singleLine = true,
                    placeholder = { Text("输入新名字") },
                    modifier = Modifier.fillMaxWidth().testTag("rename_role_dialog_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameRole(targetRoleId, renameRoleInput)
                        renamingRole = null
                    },
                    modifier = Modifier.testTag("confirm_rename_role_btn"),
                ) { Text("保存", fontWeight = FontWeight.Bold, color = SettingsCream.HeroAmber) }
            },
            dismissButton = {
                TextButton(onClick = { renamingRole = null }) { Text("取消", color = SettingsCream.AccentBlue) }
            },
        )
    }
}

@Composable
private fun AccordionPanel(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val rotation by animateFloatAsState(targetValue = if (expanded) 90f else 0f, label = "accordionArrow")
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SettingsCream.Card,
        border = BorderStroke(1.5.dp, if (expanded) SettingsCream.AccentBlue else SettingsCream.Hairline),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (expanded) {
                PixelTriColorBar(heightDp = 3.dp)
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 58.dp)
                        .clickable(onClick = onToggle)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SettingsCream.Ink,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = SettingsCream.InkSub,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = if (expanded) SettingsCream.AccentBlue else SettingsCream.InkSub,
                    modifier = Modifier.size(20.dp).rotate(rotation),
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = SettingsCream.Hairline, thickness = 1.dp)
                    content()
                }
            }
        }
    }
}

@Composable
private fun CompactSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = SettingsCream.Ink,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

@Composable
private fun RoleManageSwitchRow(
    drawableRes: Int?,
    swatchColor: Color,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onRename: () -> Unit,
    onEditArt: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (drawableRes != null) {
                if (LocalInspectionMode.current) {
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = "$label 预览",
                        modifier = Modifier.size(34.dp).clip(CircleShape),
                    )
                } else {
                    AsyncImage(
                        model = drawableRes,
                        contentDescription = "$label 预览",
                        placeholder = painterResource(id = drawableRes),
                        error = painterResource(id = drawableRes),
                        modifier = Modifier.size(34.dp).clip(CircleShape),
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(swatchColor),
                ) {
                    Text(
                        text = label.take(1),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = PixelConsolePalette.BodyBlack,
                    )
                }
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = SettingsCream.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onRename) {
                Icon(Icons.Filled.Edit, contentDescription = "编辑名字", tint = SettingsCream.InkSub, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onEditArt) {
                Icon(Icons.Filled.UploadFile, contentDescription = "编辑素材", tint = SettingsCream.InkSub, modifier = Modifier.size(17.dp))
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 12.sp, color = SettingsCream.InkSub, maxLines = 1, softWrap = false)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

@Composable
private fun ActionPillButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bgColor: Color,
    onClick: () -> Unit,
    contentColor: Color = SettingsCream.Ink,
    borderColor: Color = SettingsCream.Hairline,
    testTag: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.2.dp, borderColor),
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = contentColor, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun DropdownSelectorRow(
    label: String,
    selectedText: String,
    expanded: Boolean,
    onToggle: (Boolean) -> Unit,
    items: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SettingsCream.InkSub, maxLines = 1, softWrap = false)
        Box {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SettingsCream.Soft,
                border = BorderStroke(1.dp, SettingsCream.AccentBlue.copy(alpha = 0.6f)),
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggle(true) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(selectedText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SettingsCream.Ink, maxLines = 1, softWrap = false)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "选择", tint = SettingsCream.AccentBlue, modifier = Modifier.size(18.dp))
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onToggle(false) },
                modifier = Modifier.background(PixelConsolePalette.ConsoleMatte),
            ) {
                items.forEach { (id, title) ->
                    DropdownMenuItem(
                        text = { Text(title, fontSize = 13.sp, color = SettingsCream.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { onSelect(id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) SettingsCream.AccentBlue else SettingsCream.Soft,
        border = BorderStroke(1.dp, if (selected) SettingsCream.AccentBlue else SettingsCream.Hairline),
        modifier =
            Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) PixelConsolePalette.BodyBlack else SettingsCream.InkSub,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun PaginationBar(
    currentPage: Int,
    totalPages: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = SettingsCream.Soft,
            modifier =
                Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = currentPage > 0, onClick = onPrev),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(
                    "< 上一页",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (currentPage > 0) SettingsCream.Ink else SettingsCream.InkSub.copy(alpha = 0.45f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Text(
            text = "${currentPage + 1} / $totalPages",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = SettingsCream.Ink,
            maxLines = 1,
            softWrap = false,
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = SettingsCream.Soft,
            modifier =
                Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = currentPage < totalPages - 1, onClick = onNext),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(
                    "下一页 >",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (currentPage < totalPages - 1) SettingsCream.Ink else SettingsCream.InkSub.copy(alpha = 0.45f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
