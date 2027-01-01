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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
}
