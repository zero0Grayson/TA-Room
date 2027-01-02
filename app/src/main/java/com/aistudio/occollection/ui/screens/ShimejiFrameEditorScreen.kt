package com.aistudio.occollection.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.occollection.core.assets.AssetImportOutcome
import com.aistudio.occollection.core.assets.AssetPipeline
import com.aistudio.occollection.core.juice.PixelConsolePalette
import com.aistudio.occollection.core.juice.PixelTriColorBar
import com.aistudio.occollection.core.juice.pixelConsoleBackground
import com.aistudio.occollection.shimeji.ShimejiFrameRepositoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Interactive Shimeji Animation Frame Editor:
 * Matte Black + Blue/Red/Yellow Pixel Console frame with bright dark-slate frame viewports.
 */
@Composable
fun ShimejiFrameEditorScreen(
    roleId: String,
    targetType: String, // "state", "pair", "custom"
    targetKey: String,
    chineseFolderKey: String,
    displayTitle: String,
    assetPipeline: AssetPipeline,
    onSaved: (Int, String) -> Unit,
    onPlayJellyClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val targetDir =
        remember(roleId, targetType, targetKey) {
            when (targetType) {
                "pair" -> {
                    val parts = targetKey.split("|")
                    val pairKey = parts.getOrElse(0) { "role_a__role_b" }
                    val phase = parts.getOrElse(1) { "hug" }
                    assetPipeline.shimejiPairPhaseDir(pairKey, phase)
                }
                "custom" -> assetPipeline.shimejiFrameDir(roleId, "custom_$targetKey")
                else -> assetPipeline.shimejiFrameDir(roleId, targetKey)
            }
        }

    var frameFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var thumbnails by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var isPlaying by remember { mutableStateOf(true) }
    var fps by remember { mutableFloatStateOf(6f) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    suspend fun reloadLocalFrames() {
        val list =
            withContext(Dispatchers.IO) {
                when (targetType) {
                    "state" ->
                        assetPipeline.seedUserFramesFromBundledIfEmpty(
                            roleId = roleId,
                            folderKey = targetKey,
                            chineseFolderKey = chineseFolderKey,
                            targetDir = targetDir,
                        )
                    "pair" -> {
                        val parts = targetKey.split("|")
                        val pairKey = parts.getOrElse(0) { "role_a__role_b" }
                        val phase = parts.getOrElse(1) { "hug" }
                        assetPipeline.seedPairPhaseFramesFromBundledIfEmpty(
                            pairKey = pairKey,
                            roleId = roleId,
                            phase = phase,
                            targetDir = targetDir,
                        )
                    }
                    else -> assetPipeline.listShimejiUserFrameFiles(targetDir)
                }
            }
        val decodedMap =
            withContext(Dispatchers.IO) {
                val map = LinkedHashMap<String, ImageBitmap>(list.size)
                list.forEach { file ->
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, opts)
                        var sample = 1
                        while ((opts.outWidth / sample) > 512 || (opts.outHeight / sample) > 512) {
                            sample *= 2
                        }
                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            BitmapFactory.Options().apply { inSampleSize = sample },
                        )?.asImageBitmap()
                    }.getOrNull()?.let { bmp -> map[file.absolutePath] = bmp }
                }
                map
            }
        frameFiles = list
        thumbnails = decodedMap
        currentIndex = 0
    }

    LaunchedEffect(targetDir) {
        reloadLocalFrames()
    }

    LaunchedEffect(isPlaying, fps, frameFiles.size) {
        while (isPlaying && frameFiles.isNotEmpty()) {
            delay((1000f / fps.coerceIn(1f, 20f)).roundToInt().toLong())
            currentIndex = (currentIndex + 1) % frameFiles.size
        }
    }

    val multiPhotoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(24)) { uris ->
            if (uris.isNotEmpty()) {
                scope.launch {
                    when (val outcome = assetPipeline.appendShimejiFrames(targetDir, uris)) {
                        is AssetImportOutcome.Success -> {
                            reloadLocalFrames()
                            statusMessage = outcome.displayName
                        }
                        is AssetImportOutcome.Failure -> {
                            statusMessage = outcome.message
                        }
                    }
                }
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .pixelConsoleBackground(PixelConsolePalette.BodyBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = {
                            onPlayJellyClick()
                            onBack()
                        },
                        modifier = Modifier.testTag("frame_editor_back_btn"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = PixelConsolePalette.InkWhite,
                        )
                    }
                    Column {
                        Text(
                            text = displayTitle,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.InkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusMessage ?: "共 ${frameFiles.size} 帧",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = PixelConsolePalette.PixelBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PixelConsolePalette.PixelYellow,
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onPlayJellyClick()
                                scope.launch {
                                    assetPipeline.saveOrderedShimejiFrames(targetDir, frameFiles)
                                    ShimejiFrameRepositoryCache.reloadAll()
                                    onSaved(frameFiles.size, displayTitle)
                                    onBack()
                                }
                            }.testTag("frame_editor_save_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = PixelConsolePalette.BodyBlack,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "保存",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = PixelConsolePalette.BodyBlack,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Upper half: Live looping preview
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PixelConsolePalette.ConsoleMatte,
                border = BorderStroke(2.dp, PixelConsolePalette.PixelBlue),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    PixelTriColorBar(heightDp = 3.dp)
                    Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        val activeFile = frameFiles.getOrNull(currentIndex.coerceIn(0, (frameFiles.size - 1).coerceAtLeast(0)))
                        val activeBmp = activeFile?.let { thumbnails[it.absolutePath] }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF232C44),
                            border = BorderStroke(1.5.dp, PixelConsolePalette.HairlineDark),
                            modifier = Modifier.size(190.dp).align(Alignment.Center).padding(bottom = 18.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (activeBmp != null) {
                                    Canvas(modifier = Modifier.size(166.dp)) {
                                        val bw = activeBmp.width.toFloat().coerceAtLeast(1f)
                                        val bh = activeBmp.height.toFloat().coerceAtLeast(1f)
                                        val s = minOf(size.width / bw, size.height / bh)
                                        val dstW = (bw * s).roundToInt().coerceAtLeast(1)
                                        val dstH = (bh * s).roundToInt().coerceAtLeast(1)
                                        drawImage(
                                            image = activeBmp,
                                            dstOffset = IntOffset(((size.width - dstW) * 0.5f).roundToInt(), ((size.height - dstH) * 0.5f).roundToInt()),
                                            dstSize = IntSize(dstW, dstH),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "暂无动作帧\n点击下方上传",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PixelConsolePalette.InkMuted,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(onClick = { isPlaying = !isPlaying }) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "暂停" else "播放",
                                    tint = PixelConsolePalette.PixelYellow,
                                )
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                Text(
                                    text = "播放帧率 ${fps.roundToInt()} FPS · 第 ${if (frameFiles.isEmpty()) 0 else currentIndex + 1}/${frameFiles.size} 帧",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PixelConsolePalette.InkWhite,
                                )
                                Slider(
                                    value = fps,
                                    onValueChange = { fps = it },
                                    valueRange = 2f..14f,
                                    colors =
                                        SliderDefaults.colors(
                                            thumbColor = PixelConsolePalette.PixelYellow,
                                            activeTrackColor = PixelConsolePalette.PixelBlue,
                                            inactiveTrackColor = PixelConsolePalette.HairlineDark,
                                        ),
                                )
                            }
                        }
                    }
                }
            }

            // Lower half: Ordered frame thumbnails (reorder / delete / upload / clear)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PixelConsolePalette.ConsoleMatte,
                border = BorderStroke(2.dp, PixelConsolePalette.PixelRed),
                modifier = Modifier.fillMaxWidth().weight(0.9f),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "帧序列调整（可前后移动顺序或删除单帧）",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelConsolePalette.InkMuted,
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        itemsIndexed(frameFiles, key = { idx, f -> "${idx}_${f.absolutePath}" }) { idx, file ->
                            val bmp = thumbnails[file.absolutePath]
                            val selected = idx == currentIndex
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) PixelConsolePalette.PanelElevated else PixelConsolePalette.PanelDark,
                                border =
                                    BorderStroke(
                                        if (selected) 2.dp else 1.2.dp,
                                        if (selected) PixelConsolePalette.PixelYellow else PixelConsolePalette.HairlineDark,
                                    ),
                                modifier = Modifier.width(126.dp).height(152.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (selected) PixelConsolePalette.PixelYellow else PixelConsolePalette.InkWhite,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF28324B),
                                        modifier =
                                            Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    isPlaying = false
                                                    currentIndex = idx
                                                },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp,
                                                    contentDescription = "第 ${idx + 1} 帧",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize().padding(2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable(enabled = idx > 0) {
                                                        val mutable = frameFiles.toMutableList()
                                                        val tmp = mutable[idx - 1]
                                                        mutable[idx - 1] = mutable[idx]
                                                        mutable[idx] = tmp
                                                        frameFiles = mutable
                                                        currentIndex = idx - 1
                                                    },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = "前移",
                                                tint = if (idx > 0) PixelConsolePalette.InkWhite else PixelConsolePalette.HairlineDark,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        val next = frameFiles.toMutableList().apply { removeAt(idx) }
                                                        frameFiles = next
                                                        currentIndex = currentIndex.coerceIn(0, (next.size - 1).coerceAtLeast(0))
                                                    },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "删除帧",
                                                tint = PixelConsolePalette.PixelRed,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable(enabled = idx < frameFiles.size - 1) {
                                                        val mutable = frameFiles.toMutableList()
                                                        val tmp = mutable[idx + 1]
                                                        mutable[idx + 1] = mutable[idx]
                                                        mutable[idx] = tmp
                                                        frameFiles = mutable
                                                        currentIndex = idx + 1
                                                    },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "后移",
                                                tint = if (idx < frameFiles.size - 1) PixelConsolePalette.InkWhite else PixelConsolePalette.HairlineDark,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PixelConsolePalette.PixelBlue,
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }.testTag("frame_editor_upload_btn"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = PixelConsolePalette.BodyBlack,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "上传图片帧",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = PixelConsolePalette.BodyBlack,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PixelConsolePalette.PanelElevated,
                            border = BorderStroke(1.5.dp, PixelConsolePalette.PixelRed),
                            modifier =
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onPlayJellyClick()
                                        scope.launch {
                                            assetPipeline.clearDirFrames(targetDir)
                                            frameFiles = emptyList()
                                            thumbnails = emptyMap()
                                            currentIndex = 0
                                            ShimejiFrameRepositoryCache.reloadAll()
                                            statusMessage = "已清空"
                                        }
                                    }.testTag("frame_editor_clear_btn"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    "清空",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = PixelConsolePalette.PixelRed,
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
