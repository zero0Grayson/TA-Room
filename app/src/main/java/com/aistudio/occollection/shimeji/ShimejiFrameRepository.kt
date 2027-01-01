package com.aistudio.occollection.shimeji

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import java.io.File

/**
 * Decoded sprite frame paired with its tight non-transparent pixel bounds
 * so Shimeji feet/hands/head can sit flush against the physical screen edge.
 */
data class ShimejiSpriteFrame(
    val bitmap: Bitmap,
    val contentRect: Rect,
)

/**
 * Final destination rectangle in view-local pixels (before horizontal mirror around its center).
 */
data class SpritePlacement(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * Computes exact draw placement so the frame's opaque pixel bounding box hugs the anchored edge.
 */
fun computeFlushSpritePlacement(
    viewW: Float,
    viewH: Float,
    bmpW: Int,
    bmpH: Int,
    contentLeft: Int,
    contentTop: Int,
    contentRight: Int,
    contentBottom: Int,
    facingRight: Boolean,
    anchor: ShimejiAnchor,
    animState: ShimejiAnimState,
    isOnLeftEdge: Boolean,
): SpritePlacement {
    val bw = bmpW.toFloat().coerceAtLeast(1f)
    val bh = bmpH.toFloat().coerceAtLeast(1f)
    val l = contentLeft.coerceIn(0, bmpW - 1).toFloat()
    val t = contentTop.coerceIn(0, bmpH - 1).toFloat()
    val r = contentRight.coerceIn(contentLeft + 1, bmpW).toFloat()
    val b = contentBottom.coerceIn(contentTop + 1, bmpH).toFloat()

    // Scale to fit the window while ensuring the opaque character fills nicely without clipping.
    val scale = minOf(viewW / bw, viewH / bh)
    val dstW = bw * scale
    val dstH = bh * scale

    // Opaque box coordinates relative to the drawn bitmap AFTER optional horizontal mirroring.
    val visLeft = if (facingRight) (bw - r) * scale else l * scale
    val visRight = if (facingRight) (bw - l) * scale else r * scale
    val visTop = t * scale
    val visBottom = b * scale
    val visW = (visRight - visLeft).coerceAtLeast(1f)
    val visH = (visBottom - visTop).coerceAtLeast(1f)

    val left =
        when {
            anchor == ShimejiAnchor.LEFT_WALL -> -visLeft
            anchor == ShimejiAnchor.RIGHT_WALL -> viewW - visRight
            animState == ShimejiAnimState.PEEK_SIDE && isOnLeftEdge -> -visLeft
            animState == ShimejiAnimState.PEEK_SIDE && !isOnLeftEdge -> viewW - visRight
            else -> (viewW - visW) * 0.5f - visLeft
        }

    val top =
        when {
            anchor == ShimejiAnchor.CEILING -> -visTop
            anchor == ShimejiAnchor.FLOOR -> viewH - visBottom
            animState == ShimejiAnimState.PEEK_BOTTOM -> viewH - visBottom
            else -> (viewH - visH) * 0.5f - visTop
        }

    return SpritePlacement(left = left, top = top, width = dstW, height = dstH)
}

/**
 * Loads user-imported or bundled PNG frames for any Shimeji character (`role_a`, `role_b`, etc.).
 * Only left-facing frames are required; right-facing is horizontally mirrored at render time.
 */
class ShimejiFrameRepository(
    context: Context,
    val roleId: String = ShimejiRoleIds.ROLE_A,
) {
    private val appContext = context.applicationContext
    private val spriteCache = HashMap<ShimejiAnimState, List<ShimejiSpriteFrame>>()
    private val pairHugCache = HashMap<String, List<ShimejiSpriteFrame>>()
    private val customIdleCache = HashMap<String, List<ShimejiSpriteFrame>>()
    private var isLoaded = false

    fun ensureLoaded() {
        if (!isLoaded) reload()
    }

    fun reload() {
        spriteCache.clear()
        pairHugCache.clear()
        customIdleCache.clear()
        ShimejiAnimState.entries.forEach { state ->
            val frames =
                loadFramesForState(state).map { bmp ->
                    ShimejiSpriteFrame(bitmap = bmp, contentRect = computeOpaqueBounds(bmp))
                }
            if (frames.isNotEmpty()) {
                spriteCache[state] = frames
            }
        }
        isLoaded = true
    }

    fun getSpriteFrames(state: ShimejiAnimState): List<ShimejiSpriteFrame> {
        ensureLoaded()
        return spriteCache[state].orEmpty()
    }

    fun getCustomIdleFrames(customId: String?): List<ShimejiSpriteFrame> {
        if (customId.isNullOrBlank()) return emptyList()
        ensureLoaded()
        val cached = customIdleCache[customId]
        if (cached != null) return cached
        val folder = "custom_$customId"
        val dir = File(appContext.filesDir, "oc_assets/shimeji/$roleId/$folder")
        val loaded =
            if (dir.isDirectory) {
                dir.listFiles { f ->
                    f.isFile && (f.name.endsWith(".png", true) || f.name.endsWith(".webp", true) || f.name.endsWith(".jpg", true))
                }?.sortedWith(compareBy { naturalSortKey(it.name) })
                    ?.mapNotNull { decodeScaledFile(it) }
                    ?.map { bmp -> ShimejiSpriteFrame(bitmap = bmp, contentRect = computeOpaqueBounds(bmp)) }
                    .orEmpty()
            } else {
                emptyList()
            }
        customIdleCache[customId] = loaded
        return loaded
    }

    fun getAvailableCustomIdleIds(): List<String> {
        val roleDir = File(appContext.filesDir, "oc_assets/shimeji/$roleId")
        if (!roleDir.isDirectory) return emptyList()
        return roleDir.listFiles { f -> f.isDirectory && f.name.startsWith("custom_") }
            ?.filter { dir ->
                dir.listFiles { img ->
                    img.isFile && (img.name.endsWith(".png", true) || img.name.endsWith(".webp", true) || img.name.endsWith(".jpg", true))
                }?.isNotEmpty() == true
            }
            ?.map { it.name.removePrefix("custom_") }
            ?.sorted()
            .orEmpty()
    }

    /**
     * Loads the exact composite hug sprite frames for `(this.roleId, partnerRoleId)` if present
     * (e.g. `pair_hugs/role_a__role_c/hug` or `pair_hugs/role_a__role_c/`), falling back to the role's default HUG frames.
     */
    fun getPairHugFrames(partnerRoleId: String?): List<ShimejiSpriteFrame> {
        ensureLoaded()
        if (partnerRoleId.isNullOrBlank()) return spriteCache[ShimejiAnimState.HUG].orEmpty()
        val key = ShimejiRoleIds.pairKey(roleId, partnerRoleId)
        val cached = pairHugCache[key]
        if (cached != null) return cached
        val loaded =
            loadPairHugBitmaps(key).map { bmp ->
                ShimejiSpriteFrame(bitmap = bmp, contentRect = computeOpaqueBounds(bmp))
            }
        val finalFrames = loaded.ifEmpty { spriteCache[ShimejiAnimState.HUG].orEmpty() }
        pairHugCache[key] = finalFrames
        return finalFrames
    }

    fun getPairPhaseFrames(partnerRoleId: String?, phase: String, fallbackState: ShimejiAnimState): List<ShimejiSpriteFrame> {
        ensureLoaded()
        if (partnerRoleId.isNullOrBlank()) return spriteCache[fallbackState].orEmpty()
        val key = ShimejiRoleIds.pairKey(roleId, partnerRoleId)
        val cacheKey = "${key}__$phase"
        pairHugCache[cacheKey]?.let { if (it.isNotEmpty()) return it }
        val phaseDir = File(appContext.filesDir, "oc_assets/shimeji/pair_hugs/$key/$phase")
        val loaded =
            if (phaseDir.isDirectory) {
                phaseDir.listFiles { f ->
                    f.isFile && (f.name.endsWith(".png", true) || f.name.endsWith(".webp", true) || f.name.endsWith(".jpg", true))
                }?.sortedWith(compareBy { naturalSortKey(it.name) })
                    ?.mapNotNull { decodeScaledFile(it) }
                    ?.map { bmp -> ShimejiSpriteFrame(bitmap = bmp, contentRect = computeOpaqueBounds(bmp)) }
                    .orEmpty()
            } else {
                emptyList()
            }
        if (loaded.isNotEmpty()) {
            pairHugCache[cacheKey] = loaded
            return loaded
        }
        val base = spriteCache[fallbackState].orEmpty()
        if (base.isNotEmpty()) return base
        return if (fallbackState == ShimejiAnimState.INTERACT_WAIT) {
            spriteCache[ShimejiAnimState.STAND].orEmpty()
        } else {
            emptyList()
        }
    }

    fun getFrames(state: ShimejiAnimState): List<Bitmap> = getSpriteFrames(state).map { it.bitmap }

    fun hasAnyCustomFrames(): Boolean {
        ensureLoaded()
        return spriteCache.values.any { it.isNotEmpty() }
    }

    fun loadedFrameCount(): Int {
        ensureLoaded()
        return spriteCache.values.sumOf { it.size }
    }

    fun frameCountFor(state: ShimejiAnimState): Int {
        ensureLoaded()
        return spriteCache[state]?.size ?: 0
    }

    private fun computeOpaqueBounds(bmp: Bitmap): Rect {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return Rect(0, 0, 1, 1)
        return runCatching {
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            var minX = w
            var minY = h
            var maxX = -1
            var maxY = -1
            val threshold = 16
            var idx = 0
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val alpha = (pixels[idx++] ushr 24) and 0xFF
                    if (alpha > threshold) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            if (maxX < minX || maxY < minY) {
                Rect(0, 0, w, h)
            } else {
                Rect(minX, minY, maxX + 1, maxY + 1)
            }
        }.getOrElse { Rect(0, 0, w, h) }
    }

    fun hasUserImportedFrames(state: ShimejiAnimState): Boolean {
        val folders = listOf(state.folderKey, state.chineseFolderKey)
        return folders.any { folder ->
            val dir = File(appContext.filesDir, "oc_assets/shimeji/$roleId/$folder")
            dir.isDirectory &&
                (dir.listFiles { f -> f.isFile && (f.name.endsWith(".png", true) || f.name.endsWith(".webp", true)) }?.isNotEmpty() == true)
        }
    }

    private fun loadFramesForState(state: ShimejiAnimState): List<Bitmap> {
        val folders = listOf(state.folderKey, state.chineseFolderKey)
        // Priority 1: User imported frames in filesDir/oc_assets/shimeji/<roleId>/<folder>/
        for (folder in folders) {
            val dir = File(appContext.filesDir, "oc_assets/shimeji/$roleId/$folder")
            if (dir.isDirectory) {
                val files =
                    dir
                        .listFiles { f ->
                            f.isFile && (f.name.endsWith(".png", true) || f.name.endsWith(".webp", true))
                        }?.sortedWith(compareBy { naturalSortKey(it.name) })
                        .orEmpty()
                if (files.isNotEmpty()) {
                    val bitmaps = files.mapNotNull { decodeScaledFile(it) }
                    if (bitmaps.isNotEmpty()) return bitmaps
                }
            }
        }

        // Priority 2 & 3: Bundled frames in assets/art_upload/shimeji/<roleId>/<folder>/ (plus legacy role_a path)
        val assetRoots =
            if (roleId == ShimejiRoleIds.ROLE_A) {
                listOf("art_upload/shimeji/$roleId", "shimeji")
            } else {
                listOf("art_upload/shimeji/$roleId")
            }
        for (base in assetRoots) {
            for (folder in folders) {
                val assetDir = "$base/$folder"
                val names =
                    runCatching { appContext.assets.list(assetDir) }
                        .getOrNull()
                        ?.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) }
                        ?.sortedWith(compareBy { naturalSortKey(it) })
                        .orEmpty()
                if (names.isNotEmpty()) {
                    val bitmaps = names.mapNotNull { name -> decodeScaledAsset("$assetDir/$name") }
                    if (bitmaps.isNotEmpty()) return bitmaps
                }
            }
        }

        return emptyList()
    }

    private fun loadPairHugBitmaps(pairKey: String): List<Bitmap> {
        val candidateDirs =
            listOf(
                File(appContext.filesDir, "oc_assets/shimeji/pair_hugs/$pairKey/hug"),
                File(appContext.filesDir, "oc_assets/shimeji/pair_hugs/$pairKey"),
            )
        for (userDir in candidateDirs) {
            if (userDir.isDirectory) {
                val files =
                    userDir
                        .listFiles { f ->
                            f.isFile && (f.name.endsWith(".png", true) || f.name.endsWith(".webp", true) || f.name.endsWith(".jpg", true))
                        }?.sortedWith(compareBy { naturalSortKey(it.name) })
                        .orEmpty()
                if (files.isNotEmpty()) {
                    val bitmaps = files.mapNotNull { decodeScaledFile(it) }
                    if (bitmaps.isNotEmpty()) return bitmaps
                }
            }
        }
        // Priority 2: Bundled pair hug sprites
        val assetDir = "art_upload/shimeji/pair_hugs/$pairKey"
        val names =
            runCatching { appContext.assets.list(assetDir) }
                .getOrNull()
                ?.filter { it.endsWith(".png", true) || it.endsWith(".webp", true) }
                ?.sortedWith(compareBy { naturalSortKey(it) })
                .orEmpty()
        if (names.isNotEmpty()) {
            return names.mapNotNull { name -> decodeScaledAsset("$assetDir/$name") }
        }
        return emptyList()
    }

    private fun decodeScaledFile(file: File): Bitmap? =
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            val sample = computeSampleSize(opts.outWidth, opts.outHeight, 256)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        }.getOrNull()

    private fun decodeScaledAsset(assetPath: String): Bitmap? =
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
            val sample = computeSampleSize(opts.outWidth, opts.outHeight, 256)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            appContext.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }.getOrNull()

    private fun computeSampleSize(
        w: Int,
        h: Int,
        targetMax: Int,
    ): Int {
        var sample = 1
        while ((w / sample) > targetMax * 2 || (h / sample) > targetMax * 2) {
            sample *= 2
        }
        return sample
    }

    private fun naturalSortKey(name: String): String {
        val digits = name.filter { it.isDigit() }
        return if (digits.isNotEmpty()) digits.padStart(6, '0') + "_" + name else name
    }
}

/**
 * Shared lazy cache of [ShimejiFrameRepository] instances keyed by roleId so in-app previews
 * and floating desktop windows never decode/scan the same character PNGs twice.
 */
object ShimejiFrameRepositoryCache {
    private val repos = HashMap<String, ShimejiFrameRepository>()

    @Synchronized
    fun get(context: Context, roleId: String): ShimejiFrameRepository {
        val existing = repos[roleId]
        if (existing != null) return existing
        return ShimejiFrameRepository(context.applicationContext, roleId).also {
            it.ensureLoaded()
            repos[roleId] = it
        }
    }

    @Synchronized
    fun reloadAll() {
        repos.values.forEach { it.reload() }
    }

    @Synchronized
    fun reloadRole(roleId: String) {
        repos[roleId]?.reload()
    }

    @Synchronized
    fun clear() {
        repos.clear()
    }
}
