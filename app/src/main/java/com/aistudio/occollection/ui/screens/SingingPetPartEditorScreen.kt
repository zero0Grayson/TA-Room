package com.aistudio.occollection.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.assets.AssetImportOutcome
import com.aistudio.occollection.core.assets.AssetPipeline
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import com.aistudio.occollection.shimeji.SingingPetSpriteRepository
import com.aistudio.occollection.shimeji.VowelShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow

private data class SingingPartSlotSpec(
    val key: String,
    val label: String,
)

private val SINGING_PART_SLOTS =
    listOf(
        SingingPartSlotSpec("base", "基础身体立绘"),
        SingingPartSlotSpec("blink", "闭眼眨眼帧"),
        SingingPartSlotSpec("mouth_a", "口型 A"),
        SingingPartSlotSpec("mouth_e", "口型 E"),
        SingingPartSlotSpec("mouth_i", "口型 I"),
        SingingPartSlotSpec("mouth_o", "口型 O"),
        SingingPartSlotSpec("mouth_u", "口型 U"),
        SingingPartSlotSpec("accessory_ears", "兽耳与头饰层"),
    )

/**
 * Singing Pet Parts & Live Preview Editor:
 * - Upper half: live animated preview with Vowel selector (闭嘴/A/E/I/O/U), blink test, Q-bounce slider.
 * - Lower half: clearly labeled part upload slots with instant refresh.
 */
@Composable
fun SingingPetPartEditorScreen(
    initialRoleId: String = ShimejiRoleIds.ROLE_A,
    availableRoles: List<Pair<String, String>> = GameRegistry.ocCharacters.map { it.id to it.name },
    earStyleId: String = "ears_none",
    assetPipeline: AssetPipeline,
    assetRefreshTick: Int,
    onAssetsUpdated: (String) -> Unit,
    onPlayJellyClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedRoleId by remember { mutableStateOf(initialRoleId) }
    var roleDropdownOpen by remember { mutableStateOf(false) }
    var previewVowel by remember { mutableStateOf(VowelShape.A) }
    var forceBlinkPreview by remember { mutableStateOf(false) }
    var bounceStrength by remember { mutableFloatStateOf(0.55f) }
    var swayPhase by remember { mutableFloatStateOf(0f) }
    var pendingPartKey by remember { mutableStateOf<String?>(null) }

    val roleName =
        availableRoles.find { it.first == selectedRoleId }?.second
            ?: ShimejiRoleIds.displayName(selectedRoleId)

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    swayPhase += ((ns - lastNs) / 1_000_000_000f) * 3.4f
                }
                lastNs = ns
            }
        }
    }

    val partPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            val key = pendingPartKey
            pendingPartKey = null
            if (uri != null && key != null) {
                scope.launch {
                    when (val outcome = assetPipeline.importSingingPart(selectedRoleId, key, uri)) {
                        is AssetImportOutcome.Success -> {
                            SingingPetSpriteRepository.reloadRole(selectedRoleId)
                            onAssetsUpdated("已更新「$roleName」部件素材")
                        }
                        is AssetImportOutcome.Failure -> {
                            onAssetsUpdated(outcome.message)
                        }
                    }
                }
            }
        }

    val isBlinking = forceBlinkPreview || ((swayPhase % 5.4f) > 5.15f)

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color(0xFFF7F8FC))
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar + role selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            onPlayJellyClick()
                            onBack()
                        },
                        modifier = Modifier.testTag("singing_editor_back_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color(0xFF1E2433))
                    }
                    Text(
                        text = "唱歌桌宠素材",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E2433),
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Box {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                        modifier =
                            Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { roleDropdownOpen = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(roleName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E2433))
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "切换角色", tint = Color(0xFF1E2433), modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(expanded = roleDropdownOpen, onDismissRequest = { roleDropdownOpen = false }) {
                        availableRoles.forEach { (id, name) ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    onPlayJellyClick()
                                    selectedRoleId = id
                                    roleDropdownOpen = false
                                },
                            )
                        }
                    }
                }
            }

            // Upper live preview + controls
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val hasOwnSprite =
                        remember(selectedRoleId, assetRefreshTick) {
                            SingingPetSpriteRepository.hasSpriteAsset(context, selectedRoleId)
                        }
                    Canvas(modifier = Modifier.size(144.dp)) {
                        drawIntoCanvas { canvas ->
                            val drawn =
                                SingingPetSpriteRepository.draw(
                                    context = context,
                                    canvas = canvas.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    roleId = selectedRoleId,
                                    vowel = previewVowel,
                                    isBlinking = isBlinking,
                                    swayPhase = swayPhase,
                                    singIntensity = if (previewVowel == VowelShape.CLOSED) 0f else 0.78f,
                                    facingRight = true,
                                    showMusicNotes = previewVowel != VowelShape.CLOSED,
                                    bounceStrength = bounceStrength,
                                    earStyleId = earStyleId,
                                )
                            if (!drawn && selectedRoleId != ShimejiRoleIds.ROLE_A) {
                                SingingPetSpriteRepository.draw(
                                    context = context,
                                    canvas = canvas.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    roleId = ShimejiRoleIds.ROLE_A,
                                    vowel = previewVowel,
                                    isBlinking = isBlinking,
                                    swayPhase = swayPhase,
                                    singIntensity = if (previewVowel == VowelShape.CLOSED) 0f else 0.78f,
                                    facingRight = true,
                                    showMusicNotes = false,
                                    bounceStrength = bounceStrength,
                                    earStyleId = earStyleId,
                                )
                            }
                        }
                    }
                    if (!hasOwnSprite) {
                        Text(
                            text = "尚未上传「$roleName」基础立绘，请点击下方第一项上传",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFB45309),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VowelShape.entries.forEach { v ->
                            val active = previewVowel == v
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) Color(0xFF1E2433) else Color(0xFFF1F4FA),
                                modifier =
                                    Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            onPlayJellyClick()
                                            previewVowel = v
                                        },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = if (v == VowelShape.CLOSED) "闭嘴" else v.name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else Color(0xFF647087),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("闭眼测试", fontSize = 12.sp, color = Color(0xFF647087))
                            Switch(checked = forceBlinkPreview, onCheckedChange = { forceBlinkPreview = it })
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Q 弹幅度 ${(bounceStrength * 100).roundToInt()}%", fontSize = 11.sp, color = Color(0xFF647087))
                            Slider(value = bounceStrength, onValueChange = { bounceStrength = it }, valueRange = 0f..1f)
                        }
                    }
                }
            }

            // Spec note banner for canvas size & custom ear layer
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFEEF4FF),
                border = BorderStroke(1.dp, Color(0xFFD6E4FF)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "画布规格：全部 8 个部件统一为 256×256 透明底 PNG，位置对齐画布。",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E2433),
                    )
                    Text(
                        text = "「兽耳与头饰层」为可选自定义兽耳/头饰部件，上传后会覆盖房间默认兽耳并随呼吸微动。",
                        fontSize = 11.sp,
                        color = Color(0xFF475569),
                    )
                }
            }

            // Lower list of part slots with actual thumbnail previews
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SINGING_PART_SLOTS.forEach { slot ->
                    val hasCustom =
                        remember(selectedRoleId, slot.key, assetRefreshTick) {
                            SingingPetSpriteRepository.hasCustomPart(context, selectedRoleId, slot.key)
                        }
                    val previewBmp =
                        remember(selectedRoleId, slot.key, assetRefreshTick) {
                            assetPipeline.resolveSingingPartPreviewBitmap(selectedRoleId, slot.key)
                        }
                    val statusLabel =
                        when {
                            hasCustom -> "已自定义"
                            previewBmp != null -> "默认素材"
                            else -> "未上传"
                        }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF1F4FA),
                                    border = BorderStroke(1.dp, Color(0xFFE5E9F2)),
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp.asImageBitmap(),
                                            contentDescription = "${slot.label} 预览图",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(3.dp),
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Text(
                                                text = "空",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFF94A3B8),
                                            )
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = slot.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E2433),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = statusLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color =
                                            when {
                                                hasCustom -> Color(0xFF10B981)
                                                previewBmp != null -> Color(0xFF475569)
                                                else -> Color(0xFF94A3B8)
                                            },
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (hasCustom) {
                                    IconButton(
                                        onClick = {
                                            onPlayJellyClick()
                                            scope.launch {
                                                assetPipeline.clearSingingPart(selectedRoleId, slot.key)
                                                SingingPetSpriteRepository.reloadRole(selectedRoleId)
                                                onAssetsUpdated("已恢复「${slot.label}」默认外观")
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Filled.Restore, contentDescription = "恢复默认", tint = Color(0xFF647087))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onPlayJellyClick()
                                        pendingPartKey = slot.key
                                        partPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.testTag("singing_part_upload_${slot.key}"),
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = "上传", tint = Color(0xFF1E2433))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
