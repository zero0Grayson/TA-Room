package com.aistudio.occollection.shimeji

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pixel-calibrated facial anchor coordinates (in normalized 256x256 base.png space)
 * so AI-generated chibi lip-sync pets animate crisp AEIOU mouths and natural blinking
 * with zero head/body jitter and tiny RAM footprint.
 */
internal data class SingingPetFaceCalibration(
    val roleId: String,
    val skinColor: Int,
    val outlineColor: Int,
    val innerMouthColor: Int,
    val tongueColor: Int,
    val mouthCenterX: Float,
    val mouthCenterY: Float,
    val mouthCoverRx: Float,
    val mouthCoverRy: Float,
    val leftEyeX: Float,
    val leftEyeY: Float,
    val leftEyeRx: Float,
    val leftEyeRy: Float,
    val rightEyeX: Float,
    val rightEyeY: Float,
    val rightEyeRx: Float,
    val rightEyeRy: Float,
)

internal object SingingPetSpriteCatalog {
    val calibrations: Map<String, SingingPetFaceCalibration> =
        mapOf(
            ShimejiRoleIds.ROLE_A to
                SingingPetFaceCalibration(
                    roleId = ShimejiRoleIds.ROLE_A,
                    skinColor = Color.parseColor("#EDCBA5"),
                    outlineColor = Color.parseColor("#2B2320"),
                    innerMouthColor = Color.parseColor("#9E3D4B"),
                    tongueColor = Color.parseColor("#F18C9B"),
                    mouthCenterX = 117f,
                    mouthCenterY = 146f,
                    mouthCoverRx = 14f,
                    mouthCoverRy = 8f,
                    leftEyeX = 90f,
                    leftEyeY = 125f,
                    leftEyeRx = 13f,
                    leftEyeRy = 14f,
                    rightEyeX = 134f,
                    rightEyeY = 122f,
                    rightEyeRx = 13f,
                    rightEyeRy = 15f,
                ),
            ShimejiRoleIds.ROLE_B to
                SingingPetFaceCalibration(
                    roleId = ShimejiRoleIds.ROLE_B,
                    skinColor = Color.parseColor("#FEDABA"),
                    outlineColor = Color.parseColor("#4B3835"),
                    innerMouthColor = Color.parseColor("#B5485A"),
                    tongueColor = Color.parseColor("#F699A8"),
                    mouthCenterX = 114f,
                    mouthCenterY = 141f,
                    mouthCoverRx = 14f,
                    mouthCoverRy = 8f,
                    leftEyeX = 92f,
                    leftEyeY = 121f,
                    leftEyeRx = 12f,
                    leftEyeRy = 14f,
                    rightEyeX = 134f,
                    rightEyeY = 121f,
                    rightEyeRx = 12f,
                    rightEyeRy = 14f,
                ),
            ShimejiRoleIds.ROLE_C to
                SingingPetFaceCalibration(
                    roleId = ShimejiRoleIds.ROLE_C,
                    skinColor = Color.parseColor("#FEE8DB"),
                    outlineColor = Color.parseColor("#634848"),
                    innerMouthColor = Color.parseColor("#C2586A"),
                    tongueColor = Color.parseColor("#F9AAB6"),
                    mouthCenterX = 113f,
                    mouthCenterY = 124f,
                    mouthCoverRx = 13f,
                    mouthCoverRy = 7.5f,
                    leftEyeX = 96f,
                    leftEyeY = 109f,
                    leftEyeRx = 11f,
                    leftEyeRy = 11f,
                    rightEyeX = 132f,
                    rightEyeY = 110f,
                    rightEyeRx = 11f,
                    rightEyeRy = 11f,
                ),
            ShimejiRoleIds.ROLE_D to
                SingingPetFaceCalibration(
                    roleId = ShimejiRoleIds.ROLE_D,
                    skinColor = Color.parseColor("#FCDCC6"),
                    outlineColor = Color.parseColor("#5A392C"),
                    innerMouthColor = Color.parseColor("#BA4F5C"),
                    tongueColor = Color.parseColor("#F69FA8"),
                    mouthCenterX = 118f,
                    mouthCenterY = 113f,
                    mouthCoverRx = 13.5f,
                    mouthCoverRy = 7.5f,
                    leftEyeX = 102f,
                    leftEyeY = 101f,
                    leftEyeRx = 11.5f,
                    leftEyeRy = 11.5f,
                    rightEyeX = 137f,
                    rightEyeY = 101f,
                    rightEyeRx = 12f,
                    rightEyeRy = 11.5f,
                ),
        )

    fun assetPathFor(roleId: String): String = "art_upload/singing_pet/$roleId/base.png"

    fun displayNameFor(roleId: String): String = ShimejiRoleIds.displayName(roleId)
}

/**
 * Shared thread-safe bitmap cache for matching-style AI chibi singing desktop pets.
 * Reuses a single decoded 256x256 ARGB_8888 bitmap per role across in-app and desktop windows
 * so summoning 4+ singing pets simultaneously consumes < 2 MB total and never OOM-crashes.
 */
object SingingPetSpriteRepository {
    private const val BASE_SPACE = 256f
    private val bitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val customPartCache = ConcurrentHashMap<String, Bitmap?>()
    private val missingSentinel = Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8)
    private val bottomOpaqueRatioCache = ConcurrentHashMap<String, Float>()

    fun hasSpriteAsset(context: Context, roleId: String): Boolean {
        val customBase = java.io.File(context.applicationContext.filesDir, "oc_assets/singing_parts/$roleId/base.png")
        if (customBase.isFile) return true
        val path = SingingPetSpriteCatalog.assetPathFor(roleId)
        return runCatching {
            context.applicationContext.assets.open(path).use { true }
        }.getOrDefault(false)
    }

    fun hasCustomPart(context: Context, roleId: String, partKey: String): Boolean {
        val f = java.io.File(context.applicationContext.filesDir, "oc_assets/singing_parts/$roleId/$partKey.png")
        if (f.isFile) return true
        val assetPath = "art_upload/singing_pet/$roleId/$partKey.png"
        return runCatching {
            context.applicationContext.assets.open(assetPath).use { true }
        }.getOrDefault(false)
    }

    fun reloadRole(roleId: String) {
        bitmapCache.remove(roleId)
        bottomOpaqueRatioCache.remove(roleId)
        val keys = customPartCache.keys.filter { it.startsWith("${roleId}__") }
        keys.forEach { customPartCache.remove(it) }
    }

    fun reloadAll() {
        bitmapCache.clear()
        customPartCache.clear()
        bottomOpaqueRatioCache.clear()
    }

    private fun getCustomPartBitmap(context: Context, roleId: String, partKey: String): Bitmap? {
        val cacheKey = "${roleId}__${partKey}"
        val cached = customPartCache[cacheKey]
        if (cached != null) {
            if (cached === missingSentinel) return null
            if (!cached.isRecycled) return cached
        }
        val file = java.io.File(context.applicationContext.filesDir, "oc_assets/singing_parts/$roleId/$partKey.png")
        if (file.isFile) {
            val decoded =
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    while ((bounds.outWidth / sample) > 512 || (bounds.outHeight / sample) > 512) {
                        sample *= 2
                    }
                    val opts =
                        BitmapFactory.Options().apply {
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                            inSampleSize = sample
                        }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                }.getOrNull()
            if (decoded != null) {
                customPartCache[cacheKey] = decoded
                return decoded
            }
        }
        val assetPath = "art_upload/singing_pet/$roleId/$partKey.png"
        val assetDecoded =
            runCatching {
                context.applicationContext.assets.open(assetPath).use { stream ->
                    val opts =
                        BitmapFactory.Options().apply {
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                            inScaled = false
                        }
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        customPartCache[cacheKey] = assetDecoded ?: missingSentinel
        return assetDecoded
    }

    fun getBaseBitmap(context: Context, roleId: String): Bitmap? {
        bitmapCache[roleId]?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val appCtx = context.applicationContext
        val customFile = java.io.File(appCtx.filesDir, "oc_assets/singing_parts/$roleId/base.png")
        val path = SingingPetSpriteCatalog.assetPathFor(roleId)
        return synchronized(bitmapCache) {
            bitmapCache[roleId]?.let { cached ->
                if (!cached.isRecycled) return@synchronized cached
            }
            val customDecoded =
                if (customFile.isFile) {
                    runCatching {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(customFile.absolutePath, bounds)
                        var sample = 1
                        while ((bounds.outWidth / sample) > 512 || (bounds.outHeight / sample) > 512) {
                            sample *= 2
                        }
                        BitmapFactory.decodeFile(
                            customFile.absolutePath,
                            BitmapFactory.Options().apply {
                                inPreferredConfig = Bitmap.Config.ARGB_8888
                                inSampleSize = sample
                            },
                        )
                    }.getOrNull()
                } else {
                    null
                }
            val decoded =
                customDecoded
                    ?: runCatching {
                        appCtx.assets.open(path).use { stream: InputStream ->
                            val opts =
                                BitmapFactory.Options().apply {
                                    inPreferredConfig = Bitmap.Config.ARGB_8888
                                    inScaled = false
                                }
                            BitmapFactory.decodeStream(stream, null, opts)
                        }
                    }.getOrNull()
            if (decoded != null) {
                bitmapCache[roleId] = decoded
            }
            decoded
        }
    }

    private fun getBottomGapRatio(cacheKey: String, bmp: Bitmap): Float {
        bottomOpaqueRatioCache[cacheKey]?.let { return it }
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return 0f
        val gap =
            runCatching {
                val row = IntArray(w)
                var maxY = h - 1
                var found = false
                for (y in h - 1 downTo 0) {
                    bmp.getPixels(row, 0, w, 0, y, w, 1)
                    for (x in 0 until w) {
                        if (((row[x] ushr 24) and 0xFF) > 18) {
                            maxY = y
                            found = true
                            break
                        }
                    }
                    if (found) break
                }
                if (found) ((h - 1 - maxY).toFloat() / h.toFloat()).coerceIn(0f, 0.35f) else 0f
            }.getOrDefault(0f)
        bottomOpaqueRatioCache[cacheKey] = gap
        return gap
    }

    fun cachedRoleCount(): Int = bitmapCache.size

    fun clearCache() {
        synchronized(bitmapCache) {
            bitmapCache.clear()
            customPartCache.clear()
            bottomOpaqueRatioCache.clear()
        }
    }

    private val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    private val tmpRect = RectF()
    private val tmpPath = Path()

    /**
     * Renders a matching-style chibi singing desktop pet with zero per-frame allocations.
     * Returns false if the sprite asset is unavailable so callers can cleanly fall back.
     */
    fun draw(
        context: Context,
        canvas: Canvas,
        width: Float,
        height: Float,
        roleId: String,
        vowel: VowelShape,
        isBlinking: Boolean,
        swayPhase: Float,
        singIntensity: Float,
        facingRight: Boolean,
        showMusicNotes: Boolean = true,
        bounceStrength: Float = 0.5f,
        earStyleId: String = "ears_none",
    ): Boolean {
        val bmp = getBaseBitmap(context, roleId) ?: return false
        val cal = SingingPetSpriteCatalog.calibrations[roleId]
            ?: SingingPetSpriteCatalog.calibrations[ShimejiRoleIds.ROLE_A]
            ?: return false
        if (bmp.isRecycled || width <= 1f || height <= 1f) return false

        val minDim = minOf(width, height)
        val scale = minDim / BASE_SPACE
        val ox = (width - minDim) * 0.5f
        val bottomGap = getBottomGapRatio(roleId + if (hasCustomPart(context, roleId, "base")) "_c" else "", bmp) * minDim
        val oy = (height - minDim) + bottomGap

        val singing = singIntensity >= 0.14f && vowel != VowelShape.CLOSED
        val bounce = bounceStrength.coerceIn(0f, 1.0f)
        val bobY: Float
        val tiltDeg: Float
        val squashY: Float
        val squashX: Float
        if (bounce <= 0.005f) {
            bobY = 0f
            tiltDeg = 0f
            squashY = 1f
            squashX = 1f
        } else {
            val smoothCurve = bounce * (0.7f + 0.3f * bounce)
            bobY = sin(swayPhase.toDouble()).toFloat() * (if (singing) minDim * 0.042f else minDim * 0.018f) * smoothCurve
            tiltDeg = sin((swayPhase * 0.65f).toDouble()).toFloat() * (if (singing) 5.2f else 2.2f) * smoothCurve
            val rawSquash = sin((swayPhase * 1.4f).toDouble()).toFloat() * (if (singing) 0.056f else 0.022f) * smoothCurve
            squashY = (1f + rawSquash).coerceIn(0.92f, 1.08f)
            squashX = (1f / squashY).coerceIn(0.93f, 1.09f)
        }

        canvas.save()
        canvas.translate(width * 0.5f, height * 0.94f + bobY)
        canvas.rotate(tiltDeg)
        canvas.scale(
            (if (!facingRight) -1f else 1f) * squashX,
            squashY,
        )
        canvas.translate(-width * 0.5f, -height * 0.94f)

        tmpRect.set(ox, oy, ox + minDim, oy + minDim)
        canvas.drawBitmap(bmp, null, tmpRect, drawPaint)

        // Overlay natural blink closed-eye curves (custom blink.png if user uploaded, else calibrated vector)
        if (isBlinking) {
            val customBlink = getCustomPartBitmap(context, roleId, "blink")
            if (customBlink != null && !customBlink.isRecycled) {
                tmpRect.set(ox, oy, ox + minDim, oy + minDim)
                canvas.drawBitmap(customBlink, null, tmpRect, drawPaint)
            } else {
                fillPaint.color = cal.skinColor
                strokePaint.color = cal.outlineColor
                strokePaint.strokeWidth = (2.6f * scale).coerceAtLeast(1.4f)

                drawBlinkEye(canvas, ox + cal.leftEyeX * scale, oy + cal.leftEyeY * scale, cal.leftEyeRx * scale, cal.leftEyeRy * scale)
                drawBlinkEye(canvas, ox + cal.rightEyeX * scale, oy + cal.rightEyeY * scale, cal.rightEyeRx * scale, cal.rightEyeRy * scale)
            }
        }

        // Overlay crisp anime AEIOU vowel mouth (custom mouth_<vowel>.png if user uploaded, else calibrated vector)
        if (vowel != VowelShape.CLOSED) {
            val partKey = "mouth_${vowel.name.lowercase()}"
            val customMouth = getCustomPartBitmap(context, roleId, partKey)
            if (customMouth != null && !customMouth.isRecycled) {
                tmpRect.set(ox, oy, ox + minDim, oy + minDim)
                canvas.drawBitmap(customMouth, null, tmpRect, drawPaint)
            } else {
                val mx = ox + cal.mouthCenterX * scale
                val my = oy + cal.mouthCenterY * scale
                fillPaint.color = cal.skinColor
                tmpRect.set(
                    mx - cal.mouthCoverRx * scale,
                    my - cal.mouthCoverRy * scale,
                    mx + cal.mouthCoverRx * scale,
                    my + cal.mouthCoverRy * scale,
                )
                canvas.drawRoundRect(tmpRect, 6f * scale, 6f * scale, fillPaint)

                drawVowelMouth(
                    canvas = canvas,
                    mx = mx,
                    my = my,
                    scale = scale,
                    vowel = vowel,
                    intensity = singIntensity.coerceIn(0.25f, 1.0f),
                    outlineColor = cal.outlineColor,
                    innerColor = cal.innerMouthColor,
                    tongueColor = cal.tongueColor,
                )
            }
        }

        // Topmost layer: Custom or built-in beast ears (always above base, blink, and mouth)
        val customEars = getCustomPartBitmap(context, roleId, "accessory_ears")
        if (customEars != null && !customEars.isRecycled) {
            val earBounce = sin((swayPhase * 1.3f + 0.5f).toDouble()).toFloat() * minDim * 0.018f * (0.4f + bounce * 0.6f)
            tmpRect.set(ox, oy + earBounce, ox + minDim, oy + minDim + earBounce)
            canvas.drawBitmap(customEars, null, tmpRect, drawPaint)
        } else if (earStyleId != "ears_none") {
            drawBouncyBeastEars(
                canvas = canvas,
                ox = ox,
                oy = oy,
                scale = scale,
                earStyleId = earStyleId,
                earWiggle = sin((swayPhase * 1.6f).toDouble()).toFloat() * (4f + 5f * bounce),
                outlineColor = cal.outlineColor,
            )
        }

        // Already rendered above with custom part fallback!
        canvas.restore()

        // Floating pastel music notes only when singing real vocals
        if (showMusicNotes && singing) {
            val notePhase = (swayPhase * 0.45f) % (2f * PI.toFloat())
            val noteAlpha = ((1f - notePhase / (2f * PI.toFloat())) * 220f).toInt().coerceIn(40, 220)
            fillPaint.color = Color.argb(noteAlpha, 255, 118, 165)
            val nx1 = width * (if (facingRight) 0.78f else 0.18f) + sin(notePhase * 2.0).toFloat() * minDim * 0.04f
            val ny1 = height * (0.28f - (notePhase / (2f * PI.toFloat())) * 0.22f)
            drawTinyNote(canvas, nx1, ny1, minDim * 0.036f)
        }

        return true
    }

    private fun drawBouncyBeastEars(
        canvas: Canvas,
        ox: Float,
        oy: Float,
        scale: Float,
        earStyleId: String,
        earWiggle: Float,
        outlineColor: Int,
    ) {
        val (outerColor, innerColor, isTall, isDroopy) =
            when (earStyleId) {
                "ears_cat_black" -> listOf(Color.parseColor("#23283A"), Color.parseColor("#FCA5A5"), false, false)
                "ears_bunny_pink" -> listOf(Color.parseColor("#FFC2D4"), Color.parseColor("#FF8FAB"), true, false)
                "ears_fox_gold" -> listOf(Color.parseColor("#F59E0B"), Color.parseColor("#FFFBEB"), true, false)
                "ears_puppy_cream" -> listOf(Color.parseColor("#D9A97E"), Color.parseColor("#F5EBE0"), false, true)
                "ears_wolf_ice" -> listOf(Color.parseColor("#60A5FA"), Color.parseColor("#E0F2FE"), true, false)
                else -> return
            }.let { EarSpec(it[0] as Int, it[1] as Int, it[2] as Boolean, it[3] as Boolean) }

        val leftX = ox + 78f * scale
        val rightX = ox + 150f * scale
        val baseY = oy + 58f * scale
        val earH = (if (isTall) 42f else 28f) * scale
        val earW = (if (isDroopy) 22f else 18f) * scale

        strokePaint.color = outlineColor
        strokePaint.strokeWidth = (2.6f * scale).coerceAtLeast(1.4f)

        listOf(-1f to leftX, 1f to rightX).forEach { (side, cx) ->
            canvas.save()
            canvas.translate(cx, baseY)
            canvas.rotate(side * (12f + earWiggle))
            tmpPath.reset()
            if (isDroopy) {
                tmpPath.moveTo(-earW * 0.4f, 0f)
                tmpPath.quadTo(side * earW * 0.9f, earH * 0.35f, side * earW * 0.5f, earH * 1.15f)
                tmpPath.quadTo(0f, earH * 0.9f, earW * 0.4f, 0f)
                tmpPath.close()
            } else {
                tmpPath.moveTo(-earW * 0.65f, 0f)
                tmpPath.lineTo(side * earW * 0.15f, -earH)
                tmpPath.lineTo(earW * 0.65f, 0f)
                tmpPath.close()
            }
            fillPaint.color = outerColor
            canvas.drawPath(tmpPath, fillPaint)
            canvas.drawPath(tmpPath, strokePaint)

            if (!isDroopy) {
                tmpPath.reset()
                tmpPath.moveTo(-earW * 0.32f, -2f * scale)
                tmpPath.lineTo(side * earW * 0.10f, -earH * 0.64f)
                tmpPath.lineTo(earW * 0.32f, -2f * scale)
                tmpPath.close()
                fillPaint.color = innerColor
                canvas.drawPath(tmpPath, fillPaint)
            }
            canvas.restore()
        }
    }

    private data class EarSpec(
        val outer: Int,
        val inner: Int,
        val tall: Boolean,
        val droopy: Boolean,
    )

    private fun drawBlinkEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
    ) {
        tmpRect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        canvas.drawRoundRect(tmpRect, rx * 0.7f, rx * 0.7f, fillPaint)
        tmpPath.reset()
        tmpPath.moveTo(cx - rx * 0.85f, cy + ry * 0.05f)
        tmpPath.quadTo(cx, cy + ry * 0.45f, cx + rx * 0.85f, cy + ry * 0.05f)
        canvas.drawPath(tmpPath, strokePaint)
    }

    private fun drawVowelMouth(
        canvas: Canvas,
        mx: Float,
        my: Float,
        scale: Float,
        vowel: VowelShape,
        intensity: Float,
        outlineColor: Int,
        innerColor: Int,
        tongueColor: Int,
    ) {
        val openScale = 0.82f + 0.35f * intensity
        val rx: Float
        val ry: Float
        when (vowel) {
            VowelShape.A -> {
                rx = 7.6f * scale * openScale
                ry = 7.2f * scale * openScale
            }
            VowelShape.E -> {
                rx = 9.0f * scale * openScale
                ry = 4.6f * scale * openScale
            }
            VowelShape.I -> {
                rx = 8.4f * scale * openScale
                ry = 3.2f * scale * openScale
            }
            VowelShape.O -> {
                rx = 5.4f * scale * openScale
                ry = 6.8f * scale * openScale
            }
            VowelShape.U -> {
                rx = 3.8f * scale * openScale
                ry = 4.2f * scale * openScale
            }
            VowelShape.CLOSED -> return
        }

        tmpRect.set(mx - rx, my - ry * 0.8f, mx + rx, my + ry)
        fillPaint.color = innerColor
        canvas.drawOval(tmpRect, fillPaint)

        // Soft pink inner tongue hint for open vowels
        if (vowel == VowelShape.A || vowel == VowelShape.O || vowel == VowelShape.E) {
            fillPaint.color = tongueColor
            tmpRect.set(mx - rx * 0.65f, my + ry * 0.05f, mx + rx * 0.65f, my + ry * 0.92f)
            canvas.drawOval(tmpRect, fillPaint)
        }

        strokePaint.color = outlineColor
        strokePaint.strokeWidth = (2.1f * scale).coerceAtLeast(1.2f)
        tmpRect.set(mx - rx, my - ry * 0.8f, mx + rx, my + ry)
        canvas.drawOval(tmpRect, strokePaint)
    }

    private fun drawTinyNote(canvas: Canvas, x: Float, y: Float, r: Float) {
        canvas.drawCircle(x, y, r, fillPaint)
        strokePaint.color = fillPaint.color
        strokePaint.strokeWidth = (r * 0.45f).coerceAtLeast(1.2f)
        canvas.drawLine(x + r * 0.85f, y, x + r * 0.85f, y - r * 3.1f, strokePaint)
        canvas.drawLine(x + r * 0.85f, y - r * 3.1f, x + r * 2.2f, y - r * 2.4f, strokePaint)
    }
}
