package com.aistudio.occollection.core.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.aistudio.occollection.core.model.AssetKind
import com.aistudio.occollection.core.model.AssetSlotSpec
import com.aistudio.occollection.core.model.AssetStatus
import com.aistudio.occollection.core.model.ResolvedAssetEntry
import com.aistudio.occollection.core.registry.GameRegistry
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.ShimejiRoleIds
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class AssetImportOutcome {
    data class Success(
        val filePath: String,
        val displayName: String,
    ) : AssetImportOutcome()

    data class Failure(
        val message: String,
    ) : AssetImportOutcome()
}

/**
 * Resolves assets by strict priority:
 * 1. User-imported official file in internal storage (filesDir/oc_assets)
 * 2. Bundled official file in APK assets (assets/art_upload)
 * 3. Procedural geometric placeholder (never disguised as official art)
 */
class AssetPipeline(
    private val context: Context,
) {
    private val appContext = context.applicationContext

    private val userAssetsRoot: File by lazy {
        File(appContext.filesDir, "oc_assets").apply { mkdirs() }
    }

    private val userAudioLibraryDir: File by lazy {
        File(appContext.filesDir, "oc_audio_library").apply { mkdirs() }
    }

    fun resolveGameAssets(gameId: String): List<ResolvedAssetEntry> {
        val game = GameRegistry.findById(gameId) ?: return emptyList()
        return game.assetSlots.map { spec ->
            resolveSlot(spec, isPlayableGame = game.status.isPlayable)
        }
    }

    fun resolveSlot(
        spec: AssetSlotSpec,
        isPlayableGame: Boolean = true,
    ): ResolvedAssetEntry {
        // Night Patrol keeps its own built-in drawable resources + custom upload prefs
        if (spec.gameId == GameRegistry.GAME_NIGHT_PATROL) {
            return ResolvedAssetEntry(
                spec = spec,
                status = AssetStatus.OFFICIAL,
                bundledPath = "night_patrol_internal_res",
            )
        }

        val userFile = findUserSlotFile(spec.gameId, spec.slotKey)
        if (userFile != null && userFile.isFile && userFile.length() > 0L) {
            return ResolvedAssetEntry(
                spec = spec,
                status = AssetStatus.OFFICIAL,
                userFilePath = userFile.absolutePath,
            )
        }

        val bundled = findBundledAssetPath(spec)
        if (bundled != null) {
            return ResolvedAssetEntry(
                spec = spec,
                status = AssetStatus.OFFICIAL,
                bundledPath = bundled,
            )
        }

        val fallbackStatus =
            when {
                spec.required && !isPlayableGame -> AssetStatus.REQUIRED_MISSING
                isPlayableGame -> AssetStatus.PLACEHOLDER
                spec.required -> AssetStatus.PENDING
                else -> AssetStatus.OPTIONAL
            }
        return ResolvedAssetEntry(spec = spec, status = fallbackStatus)
    }

    fun loadBitmapOrNull(
        gameId: String,
        slotKey: String,
    ): Bitmap? {
        val userFile = findUserSlotFile(gameId, slotKey)
        if (userFile != null && userFile.isFile) {
            runCatching { BitmapFactory.decodeFile(userFile.absolutePath) }
                .getOrNull()
                ?.let { return it }
        }
        val bundledCandidates =
            listOf(
                "art_upload/$gameId/$slotKey.png",
                "art_upload/$gameId/$slotKey.webp",
                "art_upload/$gameId/$slotKey.jpg",
            )
        for (assetPath in bundledCandidates) {
            val bmp =
                runCatching {
                    appContext.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            if (bmp != null) return bmp
        }
        return null
    }

    fun hasShimejiRoleBAssets(): Boolean = hasShimejiRoleAssets("role_b")

    fun hasShimejiRoleAssets(roleId: String): Boolean {
        val userRole = File(userAssetsRoot, "shimeji/$roleId")
        if (userRole.isDirectory && (userRole.listFiles()?.isNotEmpty() == true)) {
            return true
        }
        val bundledRole =
            runCatching { appContext.assets.list("art_upload/shimeji/$roleId") }.getOrNull()
        return !bundledRole.isNullOrEmpty()
    }

    suspend fun importSlotAsset(
        uri: Uri,
        spec: AssetSlotSpec,
    ): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = queryDisplayName(uri) ?: "${spec.slotKey}.dat"
                val bytes =
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext AssetImportOutcome.Failure("无法读取所选文件")
                if (bytes.isEmpty()) {
                    return@withContext AssetImportOutcome.Failure("所选文件为空")
                }

                when (spec.kind) {
                    AssetKind.IMAGE_PNG -> {
                        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            ?: return@withContext AssetImportOutcome.Failure("图片解码失败，请选择 PNG / JPG / WEBP")
                        decoded.recycle()
                        val slotDir = File(userAssetsRoot, spec.gameId).apply { mkdirs() }
                        deleteMatchingPrefix(slotDir, "${spec.slotKey}.")
                        val outFile = File(slotDir, "${spec.slotKey}.png")
                        outFile.writeBytes(bytes)
                        AssetImportOutcome.Success(outFile.absolutePath, displayName)
                    }

                    AssetKind.ANIMATION_GIF -> {
                        if (bytes.size > 5 * 1024 * 1024) {
                            return@withContext AssetImportOutcome.Failure("GIF 体积超过 5 MB 限制")
                        }
                        val slotDir = File(userAssetsRoot, spec.gameId).apply { mkdirs() }
                        deleteMatchingPrefix(slotDir, "${spec.slotKey}.")
                        val outFile = File(slotDir, "${spec.slotKey}.gif")
                        outFile.writeBytes(bytes)
                        AssetImportOutcome.Success(outFile.absolutePath, displayName)
                    }

                    AssetKind.AUDIO -> {
                        importAudioFileToLibrary(uri).let { outcome ->
                            if (outcome is AssetImportOutcome.Success) {
                                val slotDir = File(userAssetsRoot, spec.gameId).apply { mkdirs() }
                                deleteMatchingPrefix(slotDir, "${spec.slotKey}.")
                                val ext = outcome.filePath.substringAfterLast('.', "mp3")
                                val slotFile = File(slotDir, "${spec.slotKey}.$ext")
                                slotFile.writeBytes(bytes)
                            }
                            outcome
                        }
                    }
                }
            }.getOrElse { err ->
                AssetImportOutcome.Failure(err.message ?: "素材导入失败")
            }
        }

    suspend fun importAudioFileToLibrary(uri: Uri): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = queryDisplayName(uri) ?: "custom_audio.mp3"
                val bytes =
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext AssetImportOutcome.Failure("无法读取音频文件")
                if (bytes.isEmpty()) {
                    return@withContext AssetImportOutcome.Failure("所选音频文件为空")
                }
                val ext = detectAudioExt(displayName, bytes)
                    ?: return@withContext AssetImportOutcome.Failure("仅支持 MP3 / WAV / OGG 音频格式")
                val safeName = "user_${System.currentTimeMillis()}.$ext"
                val outFile = File(userAudioLibraryDir, safeName)
                outFile.writeBytes(bytes)
                AssetImportOutcome.Success(outFile.absolutePath, displayName)
            }.getOrElse { err ->
                AssetImportOutcome.Failure(err.message ?: "音频导入失败")
            }
        }

    suspend fun resetSlotToPlaceholder(spec: AssetSlotSpec) =
        withContext(Dispatchers.IO) {
            val slotDir = File(userAssetsRoot, spec.gameId)
            if (slotDir.isDirectory) {
                deleteMatchingPrefix(slotDir, "${spec.slotKey}.")
            }
        }

    fun shimejiFrameDir(roleId: String, folderKey: String): File =
        File(userAssetsRoot, "shimeji/$roleId/$folderKey")

    fun shimejiPairPhaseDir(pairKey: String, phase: String): File =
        File(userAssetsRoot, "shimeji/pair_hugs/$pairKey/$phase")

    fun singingPartFile(roleId: String, partKey: String): File =
        File(userAssetsRoot, "singing_parts/$roleId/$partKey.png")

    fun listShimejiUserFrameFiles(dir: File): List<File> =
        if (!dir.isDirectory) {
            emptyList()
        } else {
            dir.listFiles { f ->
                f.isFile && (f.name.endsWith(".png", true) || f.name.endsWith(".webp", true) || f.name.endsWith(".jpg", true))
            }?.sortedBy { it.name }.orEmpty()
        }

    suspend fun appendShimejiFrames(
        targetDir: File,
        uris: List<Uri>,
    ): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                if (uris.isEmpty()) return@withContext AssetImportOutcome.Failure("未选择任何图片")
                targetDir.mkdirs()
                val existing = listShimejiUserFrameFiles(targetDir)
                var nextIdx = existing.size + 1
                var saved = 0
                uris.forEach { uri ->
                    val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty()) {
                        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (decoded != null) {
                            decoded.recycle()
                            val file = File(targetDir, "frame_${nextIdx.toString().padStart(3, '0')}_${System.currentTimeMillis() % 10000}.png")
                            file.writeBytes(bytes)
                            nextIdx++
                            saved++
                        }
                    }
                }
                if (saved == 0) {
                    AssetImportOutcome.Failure("未能解码有效图片")
                } else {
                    AssetImportOutcome.Success(targetDir.absolutePath, "已添加 $saved 帧")
                }
            }.getOrElse { AssetImportOutcome.Failure(it.message ?: "导入失败") }
        }

    suspend fun saveOrderedShimejiFrames(
        targetDir: File,
        orderedFiles: List<File>,
    ): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                targetDir.mkdirs()
                val tempDir = File(targetDir.parentFile, "${targetDir.name}_tmp_${System.currentTimeMillis()}").apply { mkdirs() }
                orderedFiles.forEachIndexed { idx, src ->
                    if (src.isFile) {
                        val dst = File(tempDir, "frame_${(idx + 1).toString().padStart(3, '0')}.png")
                        src.copyTo(dst, overwrite = true)
                    }
                }
                targetDir.listFiles()?.forEach { it.delete() }
                tempDir.listFiles()?.forEach { f ->
                    f.copyTo(File(targetDir, f.name), overwrite = true)
                    f.delete()
                }
                tempDir.delete()
                AssetImportOutcome.Success(targetDir.absolutePath, "已保存 ${orderedFiles.size} 帧")
            }.getOrElse { AssetImportOutcome.Failure(it.message ?: "保存失败") }
        }

    suspend fun seedUserFramesFromBundledIfEmpty(
        roleId: String,
        folderKey: String,
        chineseFolderKey: String,
        targetDir: File,
    ): List<File> =
        withContext(Dispatchers.IO) {
            val current = listShimejiUserFrameFiles(targetDir)
            if (current.isNotEmpty()) return@withContext current
            val roots =
                if (roleId == "role_a") {
                    listOf("art_upload/shimeji/$roleId", "shimeji")
                } else {
                    listOf("art_upload/shimeji/$roleId")
                }
            val folders = listOf(folderKey, chineseFolderKey)
            for (root in roots) {
                for (folder in folders) {
                    val assetDir = "$root/$folder"
                    val names =
                        runCatching { appContext.assets.list(assetDir) }
                            .getOrNull()
                            ?.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) }
                            ?.sorted()
                            .orEmpty()
                    if (names.isNotEmpty()) {
                        targetDir.mkdirs()
                        names.forEachIndexed { idx, name ->
                            runCatching {
                                val bytes = appContext.assets.open("$assetDir/$name").use { it.readBytes() }
                                File(targetDir, "frame_${(idx + 1).toString().padStart(3, '0')}.png").writeBytes(bytes)
                            }
                        }
                        return@withContext listShimejiUserFrameFiles(targetDir)
                    }
                }
            }
            emptyList()
        }

    suspend fun clearDirFrames(targetDir: File) =
        withContext(Dispatchers.IO) {
            if (targetDir.isDirectory) {
                targetDir.listFiles()?.forEach { it.delete() }
            }
        }

    suspend fun importSingingPart(
        roleId: String,
        partKey: String,
        uri: Uri,
    ): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes =
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext AssetImportOutcome.Failure("无法读取图片")
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@withContext AssetImportOutcome.Failure("图片解码失败")
                decoded.recycle()
                val out = singingPartFile(roleId, partKey)
                out.parentFile?.mkdirs()
                out.writeBytes(bytes)
                AssetImportOutcome.Success(out.absolutePath, queryDisplayName(uri) ?: "$partKey.png")
            }.getOrElse { AssetImportOutcome.Failure(it.message ?: "导入失败") }
        }

    suspend fun clearSingingPart(roleId: String, partKey: String) =
        withContext(Dispatchers.IO) {
            singingPartFile(roleId, partKey).delete()
        }

    suspend fun importShimejiFrames(
        uris: List<Uri>,
        folderKey: String,
        roleId: String = "role_a",
    ): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                if (uris.isEmpty()) {
                    return@withContext AssetImportOutcome.Failure("未选择任何图片帧")
                }
                val targetDir = shimejiFrameDir(roleId, folderKey).apply { mkdirs() }
                targetDir.listFiles()?.forEach { it.delete() }
                var savedCount = 0
                uris.forEachIndexed { idx, uri ->
                    val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty()) {
                        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (decoded != null) {
                            decoded.recycle()
                            val name = "frame_${(idx + 1).toString().padStart(3, '0')}.png"
                            File(targetDir, name).writeBytes(bytes)
                            savedCount++
                        }
                    }
                }
                if (savedCount == 0) {
                    AssetImportOutcome.Failure("未能解码任何有效 PNG/WEBP 帧图")
                } else {
                    AssetImportOutcome.Success(targetDir.absolutePath, "已导入 $savedCount 帧")
                }
            }.getOrElse { err ->
                AssetImportOutcome.Failure(err.message ?: "桌宠帧图导入失败")
            }
        }

    suspend fun clearShimejiFrames(folderKey: String, roleId: String = "role_a") =
        clearDirFrames(shimejiFrameDir(roleId, folderKey))

    private fun findUserSlotFile(
        gameId: String,
        slotKey: String,
    ): File? {
        val dir = File(userAssetsRoot, gameId)
        if (!dir.isDirectory) return null
        return dir.listFiles()?.firstOrNull { it.name.startsWith("$slotKey.") && it.isFile }
    }

    private fun findBundledAssetPath(spec: AssetSlotSpec): String? {
        val folder = "art_upload/${spec.gameId}"
        val list = runCatching { appContext.assets.list(folder) }.getOrNull() ?: return null
        val match = list.firstOrNull { it.startsWith("${spec.slotKey}.") } ?: return null
        return "$folder/$match"
    }

    private fun deleteMatchingPrefix(
        dir: File,
        prefix: String,
    ) {
        dir.listFiles { file -> file.name.startsWith(prefix) }?.forEach { it.delete() }
    }

    private fun queryDisplayName(uri: Uri): String? =
        runCatching {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()

    private fun detectAudioExt(
        fileName: String,
        bytes: ByteArray,
    ): String? {
        if (bytes.size >= 4) {
            val header = String(bytes.copyOfRange(0, 4), Charsets.US_ASCII)
            if (header == "RIFF") return "wav"
            if (header == "OggS") return "ogg"
            if (header.startsWith("ID3")) return "mp3"
            if ((bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xE0) == 0xE0) return "mp3"
        }
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".mp3") -> "mp3"
            lower.endsWith(".wav") -> "wav"
            lower.endsWith(".ogg") -> "ogg"
            else -> null
        }
    }

    fun resolveSingingPartPreviewBitmap(
        roleId: String,
        partKey: String,
    ): Bitmap? {
        val userFile = singingPartFile(roleId, partKey)
        if (userFile.isFile && userFile.length() > 0L) {
            decodeThumbnailFile(userFile)?.let { return it }
        }
        val bundledCandidates =
            listOf(
                "art_upload/singing_pet/$roleId/$partKey.png",
                "art_upload/singing_pet/$roleId/$partKey.webp",
                "art_upload/singing_pet/$roleId/$partKey.jpg",
            )
        for (assetPath in bundledCandidates) {
            decodeThumbnailAsset(assetPath)?.let { return it }
        }
        return null
    }

    fun resolvePairPhasePreviewBitmap(
        roleId: String,
        partnerRoleId: String,
        phase: String,
    ): Bitmap? {
        val pairKey = ShimejiRoleIds.pairKey(roleId, partnerRoleId)
        if (phase == "hug") {
            val phaseFiles = listShimejiUserFrameFiles(shimejiPairPhaseDir(pairKey, "hug"))
            phaseFiles.firstOrNull()?.let { decodeThumbnailFile(it)?.let { bmp -> return bmp } }
            val legacyPairDir = File(userAssetsRoot, "shimeji/pair_hugs/$pairKey")
            listShimejiUserFrameFiles(legacyPairDir).firstOrNull()?.let { decodeThumbnailFile(it)?.let { bmp -> return bmp } }
            val bundledDir = "art_upload/shimeji/pair_hugs/$pairKey"
            val names =
                runCatching { appContext.assets.list(bundledDir) }
                    .getOrNull()
                    ?.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) }
                    ?.sorted()
                    .orEmpty()
            names.firstOrNull()?.let { decodeThumbnailAsset("$bundledDir/$it")?.let { bmp -> return bmp } }
            return resolveShimejiActionPreviewBitmap(roleId, ShimejiAnimState.HUG)
        } else {
            val waitFiles = listShimejiUserFrameFiles(shimejiPairPhaseDir(pairKey, "wait"))
            waitFiles.firstOrNull()?.let { decodeThumbnailFile(it)?.let { bmp -> return bmp } }
            return resolveShimejiActionPreviewBitmap(roleId, ShimejiAnimState.INTERACT_WAIT)
                ?: resolveShimejiActionPreviewBitmap(roleId, ShimejiAnimState.STAND)
        }
    }

    fun resolveShimejiActionPreviewBitmap(
        roleId: String,
        state: ShimejiAnimState,
    ): Bitmap? {
        val folders = listOf(state.folderKey, state.chineseFolderKey)
        for (folder in folders) {
            val dir = shimejiFrameDir(roleId, folder)
            listShimejiUserFrameFiles(dir).firstOrNull()?.let { f ->
                decodeThumbnailFile(f)?.let { return it }
            }
        }
        val roots =
            if (roleId == ShimejiRoleIds.ROLE_A) {
                listOf("art_upload/shimeji/$roleId", "shimeji")
            } else {
                listOf("art_upload/shimeji/$roleId")
            }
        for (root in roots) {
            for (folder in folders) {
                val assetDir = "$root/$folder"
                val names =
                    runCatching { appContext.assets.list(assetDir) }
                        .getOrNull()
                        ?.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) }
                        ?.sorted()
                        .orEmpty()
                names.firstOrNull()?.let { n ->
                    decodeThumbnailAsset("$assetDir/$n")?.let { return it }
                }
            }
        }
        return null
    }

    suspend fun seedPairPhaseFramesFromBundledIfEmpty(
        pairKey: String,
        roleId: String,
        phase: String,
        targetDir: File,
    ): List<File> =
        withContext(Dispatchers.IO) {
            val current = listShimejiUserFrameFiles(targetDir)
            if (current.isNotEmpty()) return@withContext current

            if (phase == "hug") {
                val bundledDir = "art_upload/shimeji/pair_hugs/$pairKey"
                val names =
                    runCatching { appContext.assets.list(bundledDir) }
                        .getOrNull()
                        ?.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) }
                        ?.sorted()
                        .orEmpty()
                if (names.isNotEmpty()) {
                    targetDir.mkdirs()
                    names.forEachIndexed { idx, name ->
                        runCatching {
                            val bytes = appContext.assets.open("$bundledDir/$name").use { it.readBytes() }
                            File(targetDir, "frame_${(idx + 1).toString().padStart(3, '0')}.png").writeBytes(bytes)
                        }
                    }
                    return@withContext listShimejiUserFrameFiles(targetDir)
                }
                return@withContext seedUserFramesFromBundledIfEmpty(
                    roleId = roleId,
                    folderKey = ShimejiAnimState.HUG.folderKey,
                    chineseFolderKey = ShimejiAnimState.HUG.chineseFolderKey,
                    targetDir = targetDir,
                )
            } else {
                val waitFrames =
                    seedUserFramesFromBundledIfEmpty(
                        roleId = roleId,
                        folderKey = ShimejiAnimState.INTERACT_WAIT.folderKey,
                        chineseFolderKey = ShimejiAnimState.INTERACT_WAIT.chineseFolderKey,
                        targetDir = targetDir,
                    )
                if (waitFrames.isNotEmpty()) return@withContext waitFrames
                return@withContext seedUserFramesFromBundledIfEmpty(
                    roleId = roleId,
                    folderKey = ShimejiAnimState.STAND.folderKey,
                    chineseFolderKey = ShimejiAnimState.STAND.chineseFolderKey,
                    targetDir = targetDir,
                )
            }
        }

    suspend fun autoImportShimejiFramesByFilename(
        roleId: String,
        uris: List<Uri>,
    ): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                if (uris.isEmpty()) {
                    return@withContext AssetImportOutcome.Failure("未选择任何图片")
                }
                var imported = 0
                var skipped = 0
                val matchedStates = LinkedHashSet<ShimejiAnimState>()
                uris.forEach { uri ->
                    val rawName = queryDisplayName(uri) ?: "frame.png"
                    val targetState = classifyShimejiFilename(rawName)
                    if (targetState == null) {
                        skipped++
                        return@forEach
                    }
                    val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes == null || bytes.isEmpty()) {
                        skipped++
                        return@forEach
                    }
                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (decoded == null) {
                        skipped++
                        return@forEach
                    }
                    decoded.recycle()
                    val targetDir = shimejiFrameDir(roleId, targetState.folderKey).apply { mkdirs() }
                    val outFile = uniqueSanitizedTargetFile(targetDir, rawName)
                    outFile.writeBytes(bytes)
                    imported++
                    matchedStates.add(targetState)
                }
                if (imported == 0) {
                    AssetImportOutcome.Failure("未识别到可匹配的动作文件名（共跳过 $skipped 张）")
                } else {
                    val skippedNote = if (skipped > 0) "，跳过 $skipped 张未识别" else ""
                    AssetImportOutcome.Success(
                        filePath = File(userAssetsRoot, "shimeji/$roleId").absolutePath,
                        displayName = "已自动归类导入 $imported 帧（${matchedStates.size} 个动作$skippedNote）",
                    )
                }
            }.getOrElse { err ->
                AssetImportOutcome.Failure(err.message ?: "自动导入失败")
            }
        }

    suspend fun exportRoleAssetsZip(
        roleId: String,
        roleDisplayName: String,
        outputUri: Uri,
    ): AssetImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                val outStream =
                    appContext.contentResolver.openOutputStream(outputUri)
                        ?: return@withContext AssetImportOutcome.Failure("无法打开导出位置")
                var fileCount = 0
                val writtenEntries = HashSet<String>()

                fun ZipOutputStream.writeBytesEntry(entryPath: String, bytes: ByteArray) {
                    val clean = entryPath.trimStart('/')
                    if (!writtenEntries.add(clean)) return
                    putNextEntry(ZipEntry(clean))
                    write(bytes)
                    closeEntry()
                    fileCount++
                }

                ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
                    // 1. shimeji桌宠/<actionFolder>/<fileName>
                    ShimejiAnimState.entries.forEach { state ->
                        val folderLabel = state.chineseFolderKey
                        val userFiles =
                            listOf(state.folderKey, state.chineseFolderKey)
                                .flatMap { k -> listShimejiUserFrameFiles(shimejiFrameDir(roleId, k)) }
                                .distinctBy { it.name }
                        if (userFiles.isNotEmpty()) {
                            userFiles.forEach { f ->
                                zos.writeBytesEntry("shimeji桌宠/$folderLabel/${f.name}", f.readBytes())
                            }
                        } else {
                            val roots =
                                if (roleId == ShimejiRoleIds.ROLE_A) {
                                    listOf("art_upload/shimeji/$roleId", "shimeji")
                                } else {
                                    listOf("art_upload/shimeji/$roleId")
                                }
                            var copiedBundled = false
                            for (root in roots) {
                                if (copiedBundled) break
                                for (folder in listOf(state.folderKey, state.chineseFolderKey)) {
                                    val assetDir = "$root/$folder"
                                    val names =
                                        runCatching { appContext.assets.list(assetDir) }
                                            .getOrNull()
                                            ?.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) || it.endsWith(".jpg", true) }
                                            ?.sorted()
                                            .orEmpty()
                                    if (names.isNotEmpty()) {
                                        names.forEach { n ->
                                            runCatching { appContext.assets.open("$assetDir/$n").use { it.readBytes() } }
                                                .getOrNull()
                                                ?.let { bytes -> zos.writeBytesEntry("shimeji桌宠/$folderLabel/$n", bytes) }
                                        }
                                        copiedBundled = true
                                        break
                                    }
                                }
                            }
                        }
                    }

                    // 1b. Custom idle actions + pair interactions involving roleId
                    val roleUserRoot = File(userAssetsRoot, "shimeji/$roleId")
                    if (roleUserRoot.isDirectory) {
                        roleUserRoot.listFiles { d -> d.isDirectory && d.name.startsWith("custom_") }?.forEach { customDir ->
                            listShimejiUserFrameFiles(customDir).forEach { f ->
                                zos.writeBytesEntry("shimeji桌宠/${customDir.name}/${f.name}", f.readBytes())
                            }
                        }
                    }
                    val userPairRoot = File(userAssetsRoot, "shimeji/pair_hugs")
                    if (userPairRoot.isDirectory) {
                        userPairRoot.listFiles { d -> d.isDirectory && d.name.contains(roleId) }?.forEach { pairDir ->
                            pairDir.walkTopDown().filter { it.isFile }.forEach { f ->
                                val rel = f.relativeTo(userPairRoot).invariantSeparatorsPath
                                zos.writeBytesEntry("shimeji桌宠/多人互动/$rel", f.readBytes())
                            }
                        }
                    }
                    val bundledPairNames = runCatching { appContext.assets.list("art_upload/shimeji/pair_hugs") }.getOrNull().orEmpty()
                    bundledPairNames.filter { it.contains(roleId) }.forEach { pairName ->
                        val pairDir = "art_upload/shimeji/pair_hugs/$pairName"
                        val files = runCatching { appContext.assets.list(pairDir) }.getOrNull().orEmpty()
                        files.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) }.forEach { n ->
                            runCatching { appContext.assets.open("$pairDir/$n").use { it.readBytes() } }
                                .getOrNull()
                                ?.let { bytes -> zos.writeBytesEntry("shimeji桌宠/多人互动/$pairName/hug/$n", bytes) }
                        }
                    }

                    // 2. 唱歌桌宠/<fileName>
                    val userSingingDir = File(userAssetsRoot, "singing_parts/$roleId")
                    val exportedSingingNames = HashSet<String>()
                    if (userSingingDir.isDirectory) {
                        userSingingDir.listFiles { f -> f.isFile }?.sortedBy { it.name }?.forEach { f ->
                            exportedSingingNames.add(f.name)
                            zos.writeBytesEntry("唱歌桌宠/${f.name}", f.readBytes())
                        }
                    }
                    val bundledSingingDir = "art_upload/singing_pet/$roleId"
                    val bundledSinging = runCatching { appContext.assets.list(bundledSingingDir) }.getOrNull().orEmpty()
                    bundledSinging.filter { it !in exportedSingingNames }.forEach { n ->
                        runCatching { appContext.assets.open("$bundledSingingDir/$n").use { it.readBytes() } }
                            .getOrNull()
                            ?.let { bytes -> zos.writeBytesEntry("唱歌桌宠/$n", bytes) }
                    }

                    // 3. 其余角色相关游戏素材/<slotOrGameId>/<fileName>
                    val rolePortraitRes: List<Pair<String, Int>> =
                        when (roleId) {
                            ShimejiRoleIds.ROLE_A ->
                                listOf(
                                    "oc_nightwing_portrait.png" to R.drawable.oc_nightwing_portrait,
                                    "img_singing_role_a_card.jpg" to R.drawable.img_singing_role_a_card,
                                    "img_oc_main_chibi.jpg" to R.drawable.img_oc_main_chibi,
                                )
                            ShimejiRoleIds.ROLE_B ->
                                listOf(
                                    "img_shimeji_role_b_card.jpg" to R.drawable.img_shimeji_role_b_card,
                                    "img_singing_role_b_card.jpg" to R.drawable.img_singing_role_b_card,
                                )
                            ShimejiRoleIds.ROLE_C ->
                                listOf(
                                    "img_shimeji_role_c_card.jpg" to R.drawable.img_shimeji_role_c_card,
                                    "img_singing_role_c_card.jpg" to R.drawable.img_singing_role_c_card,
                                )
                            ShimejiRoleIds.ROLE_D ->
                                listOf(
                                    "img_shimeji_role_d_card.jpg" to R.drawable.img_shimeji_role_d_card,
                                    "img_singing_role_d_card.jpg" to R.drawable.img_singing_role_d_card,
                                )
                            else -> emptyList()
                        }
                    rolePortraitRes.forEach { (name, resId) ->
                        runCatching { appContext.resources.openRawResource(resId).use { it.readBytes() } }
                            .getOrNull()
                            ?.let { bytes -> zos.writeBytesEntry("其余角色相关游戏素材/角色立绘卡片/$name", bytes) }
                    }

                    val roomDrawables =
                        listOf(
                            "img_room_computer.png" to R.drawable.img_room_computer,
                            "img_room_wardrobe.png" to R.drawable.img_room_wardrobe,
                            "img_room_snacks.png" to R.drawable.img_room_snacks,
                            "img_room_pet_cushion.png" to R.drawable.img_room_pet_cushion,
                        )
                    roomDrawables.forEach { (name, resId) ->
                        runCatching { appContext.resources.openRawResource(resId).use { it.readBytes() } }
                            .getOrNull()
                            ?.let { bytes -> zos.writeBytesEntry("其余角色相关游戏素材/小屋家具/$name", bytes) }
                    }

                    // Include any user-imported game/OC slot images (excluding shimeji & singing_parts already exported above)
                    userAssetsRoot.listFiles { f ->
                        f.isDirectory && f.name != "shimeji" && f.name != "singing_parts"
                    }?.forEach { gameDir ->
                        gameDir.listFiles { f -> f.isFile }?.sortedBy { it.name }?.forEach { f ->
                            zos.writeBytesEntry("其余角色相关游戏素材/${gameDir.name}/${f.name}", f.readBytes())
                        }
                    }

                    // Also include bundled art_upload game slots outside shimeji/singing_pet if any
                    val bundledGroups = runCatching { appContext.assets.list("art_upload") }.getOrNull().orEmpty()
                    bundledGroups.filter { it != "shimeji" && it != "singing_pet" && it != "manifest.json" }.forEach { gameId ->
                        val items = runCatching { appContext.assets.list("art_upload/$gameId") }.getOrNull().orEmpty()
                        items.forEach { itemName ->
                            runCatching { appContext.assets.open("art_upload/$gameId/$itemName").use { it.readBytes() } }
                                .getOrNull()
                                ?.let { bytes -> zos.writeBytesEntry("其余角色相关游戏素材/$gameId/$itemName", bytes) }
                        }
                    }
                }

                if (fileCount == 0) {
                    AssetImportOutcome.Failure("「$roleDisplayName」暂无可导出的图片素材")
                } else {
                    AssetImportOutcome.Success(outputUri.toString(), "已导出「$roleDisplayName」素材包（共 $fileCount 个文件）")
                }
            }.getOrElse { err ->
                AssetImportOutcome.Failure(err.message ?: "导出素材压缩包失败")
            }
        }

    private fun decodeThumbnailFile(file: File): Bitmap? =
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while ((opts.outWidth / sample) > 256 || (opts.outHeight / sample) > 256) {
                sample *= 2
            }
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )
        }.getOrNull()

    private fun decodeThumbnailAsset(assetPath: String): Bitmap? =
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while ((opts.outWidth / sample) > 256 || (opts.outHeight / sample) > 256) {
                sample *= 2
            }
            appContext.assets.open(assetPath).use {
                BitmapFactory.decodeStream(
                    it,
                    null,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                )
            }
        }.getOrNull()

    private fun uniqueSanitizedTargetFile(dir: File, rawFileName: String): File {
        val cleanBase = rawFileName.substringAfterLast('/').substringAfterLast('\\').replace(Regex("""[<>:"|?*]"""), "_")
        val candidate = File(dir, cleanBase)
        if (!candidate.exists()) return candidate
        val dot = cleanBase.lastIndexOf('.')
        val stem = if (dot > 0) cleanBase.substring(0, dot) else cleanBase
        val ext = if (dot > 0) cleanBase.substring(dot) else ".png"
        var idx = 2
        while (true) {
            val numbered = File(dir, "${stem}_$idx$ext")
            if (!numbered.exists()) return numbered
            idx++
        }
    }

    companion object {
        private val SHIME_NUM_REGEX = Regex("""(?:^|[^a-z0-9])shime[_-]?0*(\d{1,2})(?:[^0-9]|$)""")

        /**
         * Classifies a user-selected Shimeji frame filename (Chinese keywords, English folder keys,
         * or classic `shime1..shime46` numbering) into the matching [ShimejiAnimState].
         */
        fun classifyShimejiFilename(fileName: String): ShimejiAnimState? {
            val baseName =
                fileName
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .substringBeforeLast('.')
                    .trim()
            if (baseName.isEmpty()) return null
            val lower = baseName.lowercase()

            // 1. Specific multi-character Chinese action names (longest matches first)
            val chineseKeywords =
                listOf(
                    "悬挂爬动悬停" to ShimejiAnimState.HANG_IDLE,
                    "悬挂悬停" to ShimejiAnimState.HANG_IDLE,
                    "悬挂爬动" to ShimejiAnimState.HANG_CLIMB,
                    "坐下晃腿" to ShimejiAnimState.SIT_SWING_LEGS,
                    "晃腿" to ShimejiAnimState.SIT_SWING_LEGS,
                    "提起挣扎" to ShimejiAnimState.STRUGGLE,
                    "挣扎" to ShimejiAnimState.STRUGGLE,
                    "侧边探头" to ShimejiAnimState.PEEK_SIDE,
                    "侧探头" to ShimejiAnimState.PEEK_SIDE,
                    "下方探头" to ShimejiAnimState.PEEK_BOTTOM,
                    "下探头" to ShimejiAnimState.PEEK_BOTTOM,
                    "趴下睡觉" to ShimejiAnimState.SLEEP,
                    "睡觉" to ShimejiAnimState.SLEEP,
                    "等待互动" to ShimejiAnimState.INTERACT_WAIT,
                    "拥抱互动" to ShimejiAnimState.HUG,
                    "拥抱" to ShimejiAnimState.HUG,
                    "抱抱" to ShimejiAnimState.HUG,
                    "跑来互动" to ShimejiAnimState.WALK,
                    "转棍子" to ShimejiAnimState.IDLE_SPIN,
                    "撞棍子" to ShimejiAnimState.IDLE_SPIN,
                    "转棍" to ShimejiAnimState.IDLE_SPIN,
                    "侧爬墙" to ShimejiAnimState.WALL_CLIMB,
                    "爬墙" to ShimejiAnimState.WALL_CLIMB,
                    "爬行" to ShimejiAnimState.CRAWL,
                    "悬挂" to ShimejiAnimState.HANG,
                    "坐下" to ShimejiAnimState.SIT,
                    "提起" to ShimejiAnimState.PICK_UP,
                    "出场" to ShimejiAnimState.APPEAR,
                    "走路" to ShimejiAnimState.WALK,
                    "跑步" to ShimejiAnimState.WALK,
                    "散步" to ShimejiAnimState.WALK,
                    "站立" to ShimejiAnimState.STAND,
                    "待机" to ShimejiAnimState.STAND,
                    "起跳" to ShimejiAnimState.JUMP,
                    "跳跃" to ShimejiAnimState.JUMP,
                    "下落" to ShimejiAnimState.FALL,
                    "落地" to ShimejiAnimState.LAND,
                )
            chineseKeywords.firstOrNull { (kw, _) -> baseName.contains(kw) }?.let { return it.second }

            // 2. English folder keys (longest first)
            val normalizedEng = lower.replace('-', '_').replace(' ', '_')
            val englishBySpecificity = ShimejiAnimState.entries.sortedByDescending { it.folderKey.length }
            englishBySpecificity.firstOrNull { st ->
                normalizedEng == st.folderKey ||
                    normalizedEng.startsWith("${st.folderKey}_") ||
                    normalizedEng.contains("_${st.folderKey}") ||
                    normalizedEng.contains(st.folderKey)
            }?.let { return it }

            // 3. Classic shimeji numbering (shime1 .. shime46)
            val match = SHIME_NUM_REGEX.find(lower) ?: return null
            val num = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
            return when (num) {
                1 -> ShimejiAnimState.STAND
                2, 3 -> ShimejiAnimState.WALK
                4 -> ShimejiAnimState.FALL
                in 5..10 -> ShimejiAnimState.STRUGGLE
                in 11..14 -> ShimejiAnimState.WALL_CLIMB
                in 15..17 -> ShimejiAnimState.SIT_SWING_LEGS
                18, 19 -> ShimejiAnimState.LAND
                20, 21 -> ShimejiAnimState.CRAWL
                22 -> ShimejiAnimState.JUMP
                in 23..25 -> ShimejiAnimState.HANG_CLIMB
                26 -> ShimejiAnimState.SIT
                in 27..29 -> ShimejiAnimState.IDLE_SPIN
                in 30..33 -> ShimejiAnimState.PEEK_SIDE
                in 34..37 -> ShimejiAnimState.SLEEP
                in 38..41 -> ShimejiAnimState.PEEK_BOTTOM
                in 42..44 -> ShimejiAnimState.HANG_IDLE
                45, 46 -> ShimejiAnimState.APPEAR
                else -> null
            }
        }
    }
}
