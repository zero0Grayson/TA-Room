package com.aistudio.occollection.shimeji

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.aistudio.occollection.core.model.OcOutfitConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class VowelShape(
    val label: String,
) {
    CLOSED("—"),
    A("A"),
    E("E"),
    I("I"),
    O("O"),
    U("U"),
}

data class OcAppearanceSpec(
    val activeOcId: String = "role_a",
    val hairColorInt: Int = Color.parseColor("#23283A"),
    val primaryColorInt: Int = Color.parseColor("#9EC4FF"),
    val accentColorInt: Int = Color.parseColor("#3B82F6"),
    val outfit: OcOutfitConfig = OcOutfitConfig(),
) {
    companion object {
        fun fromOcId(
            ocId: String,
            outfit: OcOutfitConfig,
        ): OcAppearanceSpec =
            when (ocId) {
                "role_b", "oc_mint" ->
                    OcAppearanceSpec(
                        activeOcId = "role_b",
                        hairColorInt = Color.parseColor("#3FB89B"),
                        primaryColorInt = Color.parseColor("#AEEFE0"),
                        accentColorInt = Color.parseColor("#5CAEFF"),
                        outfit = outfit,
                    )
                "role_c", "oc_taro" ->
                    OcAppearanceSpec(
                        activeOcId = "role_c",
                        hairColorInt = Color.parseColor("#7E57C2"),
                        primaryColorInt = Color.parseColor("#D9C2FF"),
                        accentColorInt = Color.parseColor("#FF9EBB"),
                        outfit = outfit,
                    )
                "role_d", "oc_mochi" ->
                    OcAppearanceSpec(
                        activeOcId = "role_d",
                        hairColorInt = Color.parseColor("#FF7AA2"),
                        primaryColorInt = Color.parseColor("#FFB8D0"),
                        accentColorInt = Color.parseColor("#FFC94D"),
                        outfit = outfit,
                    )
                else ->
                    if (ocId == "role_a" || ocId == "oc_nightwing" || ocId == "oc_fish_snack") {
                        OcAppearanceSpec(
                            activeOcId = "role_a",
                            hairColorInt = Color.parseColor("#23283A"),
                            primaryColorInt = Color.parseColor("#9EC4FF"),
                            accentColorInt = Color.parseColor("#3B82F6"),
                            outfit = outfit,
                        )
                    } else {
                        OcAppearanceSpec(
                            activeOcId = ocId,
                            hairColorInt = Color.parseColor("#334155"),
                            primaryColorInt = Color.parseColor("#A5F3FC"),
                            accentColorInt = Color.parseColor("#0EA5E9"),
                            outfit = outfit,
                        )
                    }
            }
    }
}

/**
 * Shared cozy sitting chibi OC character renderer used by:
 * 1) Desktop Floating Singing Pet (SingingPetDesktopService)
 * 2) In-App Singing Pet Overlay (SingingPetOverlay)
 * 3) Interactive OC Room & Dress-up Showcase (OcRoomScreen)
 *
 * Syncs live with OcOutfitConfig (hair, top, bottom, shoes, accessories),
 * blinks naturally, supports AEIOU vowel lip-syncing, and shows cozy sitting posture.
 */
object CozySittingOcRenderer {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

    // Reusable scratch geometry & cached colors to avoid GC pressure on every frame at large sizes
    private val tmpRect = RectF()
    private val tmpRect2 = RectF()
    private val tmpPath = Path()

    private val colorInk = Color.parseColor("#23293A")
    private val colorSkin = Color.parseColor("#FFE8DC")
    private val colorBlush = Color.argb(140, 255, 145, 168)
    private val colorShadow = Color.argb(42, 28, 34, 52)
    private val colorSailorBow = Color.parseColor("#FF5D8F")
    private val colorGoldStar = Color.parseColor("#F7D05A")
    private val colorConsoleBody = Color.parseColor("#3B455E")
    private val colorConsoleScreen = Color.parseColor("#87CEFA")
    private val colorMouthOuter = Color.parseColor("#8A2D42")
    private val colorTonguePink = Color.parseColor("#FF8AA8")
    private val colorEarPink = Color.parseColor("#FFB6C8")
    private val colorBunnyOuter = Color.parseColor("#FFF8FC")
    private val colorBunnyInner = Color.parseColor("#FFADCA")
    private val colorStarClip = Color.parseColor("#FFD95A")
    private val colorBatPin = Color.parseColor("#F5C342")
    private val colorSoftWhite = Color.argb(140, 255, 255, 255)

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        appearance: OcAppearanceSpec,
        vowel: VowelShape,
        isBlinking: Boolean,
        swayPhase: Float,
        singIntensity: Float,
        facingRight: Boolean,
        holdingConsole: Boolean = false,
        showMusicNotes: Boolean = false,
        bounceStrength: Float = 0.5f,
    ) {
        val unit = minOf(width, height)
        if (unit <= 1f) return

        val cx = width * 0.5f
        val baseY = height * 0.88f
        val headR = unit * 0.25f
        val bounce = bounceStrength.coerceIn(0f, 1.0f)
        val scaleB = if (bounce <= 0.005f) 0f else bounce * (0.7f + 0.3f * bounce)
        val bobY = sin(swayPhase.toDouble()).toFloat() * unit * (0.022f + singIntensity * 0.038f) * scaleB
        val tiltDeg = sin((swayPhase * 0.5f).toDouble()).toFloat() * (3.6f + singIntensity * 6.0f) * scaleB
        val legSwing = sin((swayPhase * 1.3f).toDouble()).toFloat() * unit * 0.036f * scaleB

        val inkColor = colorInk
        val skinColor = colorSkin
        val blushColor = colorBlush

        val topColors = resolveTopColors(appearance.outfit.topId, appearance.primaryColorInt, appearance.accentColorInt)
        val bottomColor = resolveBottomColor(appearance.outfit.bottomId)
        val shoeColor = resolveShoeColor(appearance.outfit.shoesId)

        // Soft shadow on seat/floor
        fillPaint.color = colorShadow
        tmpRect.set(cx - headR * 1.05f, baseY - unit * 0.04f, cx + headR * 1.05f, baseY + unit * 0.055f)
        canvas.drawOval(tmpRect, fillPaint)

        canvas.save()
        if (facingRight) {
            canvas.scale(-1f, 1f, cx, baseY)
        }

        // 1. Cozy sitting cushion/beanbag hint only when holding console in room, else sleek self-contained sitting silhouette
        val torsoTopY = baseY - unit * 0.34f + bobY * 0.6f
        val seatY = baseY - unit * 0.12f + bobY * 0.2f

        // 2. Back hair layer for long / twin-tail hairstyles
        val hairColor = appearance.hairColorInt
        if (appearance.outfit.hairId == "hair_twin_tails") {
            fillPaint.color = hairColor
            val headCyPreview = torsoTopY - headR * 0.72f + bobY
            canvas.drawOval(
                RectF(cx - headR * 1.42f, headCyPreview - headR * 0.15f, cx - headR * 0.72f, headCyPreview + headR * 1.15f),
                fillPaint,
            )
            canvas.drawOval(
                RectF(cx + headR * 0.72f, headCyPreview - headR * 0.15f, cx + headR * 1.42f, headCyPreview + headR * 1.15f),
                fillPaint,
            )
            strokePaint.color = inkColor
            strokePaint.strokeWidth = unit * 0.018f
            canvas.drawOval(
                RectF(cx - headR * 1.42f, headCyPreview - headR * 0.15f, cx - headR * 0.72f, headCyPreview + headR * 1.15f),
                strokePaint,
            )
            canvas.drawOval(
                RectF(cx + headR * 0.72f, headCyPreview - headR * 0.15f, cx + headR * 1.42f, headCyPreview + headR * 1.15f),
                strokePaint,
            )
        }

        // 3. Relaxed sitting legs & shoes (stretched gently forward/slightly dangling)
        val legLeftX = cx - headR * 0.42f
        val legRightX = cx + headR * 0.42f
        val footY = baseY - unit * 0.02f

        // Bottom garment (pants / shorts / pleated skirt)
        fillPaint.color = bottomColor
        if (appearance.outfit.bottomId == "bottom_skirt_berry") {
            val skirtPath =
                Path().apply {
                    moveTo(cx - headR * 0.56f, seatY - unit * 0.04f)
                    lineTo(cx + headR * 0.56f, seatY - unit * 0.04f)
                    lineTo(cx + headR * 0.78f, seatY + unit * 0.08f)
                    lineTo(cx - headR * 0.78f, seatY + unit * 0.08f)
                    close()
                }
            canvas.drawPath(skirtPath, fillPaint)
            strokePaint.color = inkColor
            strokePaint.strokeWidth = unit * 0.018f
            canvas.drawPath(skirtPath, strokePaint)
        } else {
            val pantsRect = RectF(cx - headR * 0.56f, seatY - unit * 0.04f, cx + headR * 0.56f, seatY + unit * 0.07f)
            canvas.drawRoundRect(pantsRect, headR * 0.25f, headR * 0.25f, fillPaint)
        }

        // Left & right bent sitting legs
        val legLen = headR * 0.56f
        val leftKneeX = legLeftX - headR * 0.18f
        val rightKneeX = legRightX + headR * 0.18f
        fillPaint.color = if (appearance.outfit.bottomId == "bottom_pants_dark") bottomColor else skinColor
        canvas.drawRoundRect(
            RectF(leftKneeX - headR * 0.22f, seatY, leftKneeX + headR * 0.22f, footY - headR * 0.08f + legSwing * 0.3f),
            headR * 0.18f,
            headR * 0.18f,
            fillPaint,
        )
        canvas.drawRoundRect(
            RectF(rightKneeX - headR * 0.22f, seatY, rightKneeX + headR * 0.22f, footY - headR * 0.08f - legSwing * 0.3f),
            headR * 0.18f,
            headR * 0.18f,
            fillPaint,
        )

        // Shoes resting cozy
        fillPaint.color = shoeColor
        val leftShoeRect = RectF(leftKneeX - headR * 0.34f, footY - headR * 0.26f + legSwing * 0.4f, leftKneeX + headR * 0.24f, footY + legSwing * 0.4f)
        val rightShoeRect = RectF(rightKneeX - headR * 0.24f, footY - headR * 0.26f - legSwing * 0.4f, rightKneeX + headR * 0.34f, footY - legSwing * 0.4f)
        canvas.drawRoundRect(leftShoeRect, headR * 0.16f, headR * 0.16f, fillPaint)
        canvas.drawRoundRect(rightShoeRect, headR * 0.16f, headR * 0.16f, fillPaint)
        strokePaint.color = inkColor
        strokePaint.strokeWidth = unit * 0.017f
        canvas.drawRoundRect(leftShoeRect, headR * 0.16f, headR * 0.16f, strokePaint)
        canvas.drawRoundRect(rightShoeRect, headR * 0.16f, headR * 0.16f, strokePaint)
        if (appearance.outfit.shoesId == "shoes_slipper_cat") {
            fillPaint.color = Color.WHITE
            canvas.drawCircle(leftShoeRect.centerX(), leftShoeRect.centerY(), headR * 0.07f, fillPaint)
            canvas.drawCircle(rightShoeRect.centerX(), rightShoeRect.centerY(), headR * 0.07f, fillPaint)
        }

        // 4. Torso / Top Clothing
        val torsoRect = RectF(cx - headR * 0.62f, torsoTopY, cx + headR * 0.62f, seatY + unit * 0.03f)
        fillPaint.color = topColors.first
        canvas.drawRoundRect(torsoRect, headR * 0.34f, headR * 0.34f, fillPaint)
        strokePaint.color = inkColor
        strokePaint.strokeWidth = unit * 0.020f
        canvas.drawRoundRect(torsoRect, headR * 0.34f, headR * 0.34f, strokePaint)

        // Top clothing details
        when (appearance.outfit.topId) {
            "top_sailor_berry" -> {
                // Sailor collar & bow
                fillPaint.color = Color.WHITE
                val collar =
                    Path().apply {
                        moveTo(cx - headR * 0.48f, torsoTopY + headR * 0.05f)
                        lineTo(cx, torsoTopY + headR * 0.36f)
                        lineTo(cx + headR * 0.48f, torsoTopY + headR * 0.05f)
                        close()
                    }
                canvas.drawPath(collar, fillPaint)
                fillPaint.color = Color.parseColor("#FF5D8F")
                canvas.drawCircle(cx, torsoTopY + headR * 0.36f, headR * 0.12f, fillPaint)
            }
            "top_star_hoodie" -> {
                // Cape trim & gold star brooch
                fillPaint.color = Color.parseColor("#F7D05A")
                drawStar(canvas, cx, torsoTopY + headR * 0.42f, headR * 0.16f, fillPaint)
            }
            "top_hoodie_mint" -> {
                fillPaint.color = topColors.second
                canvas.drawRoundRect(
                    RectF(cx - headR * 0.32f, torsoTopY + headR * 0.48f, cx + headR * 0.32f, seatY - unit * 0.01f),
                    headR * 0.14f,
                    headR * 0.14f,
                    fillPaint,
                )
            }
            else -> {
                // Cozy hoodie pocket & crest
                fillPaint.color = topColors.second
                canvas.drawCircle(cx, torsoTopY + headR * 0.40f, headR * 0.11f, fillPaint)
                strokePaint.color = Color.argb(140, 255, 255, 255)
                strokePaint.strokeWidth = unit * 0.012f
                canvas.drawLine(cx - headR * 0.14f, torsoTopY + headR * 0.12f, cx - headR * 0.14f, torsoTopY + headR * 0.30f, strokePaint)
                canvas.drawLine(cx + headR * 0.14f, torsoTopY + headR * 0.12f, cx + headR * 0.14f, torsoTopY + headR * 0.30f, strokePaint)
            }
        }

        // Cozy resting arms
        fillPaint.color = topColors.first
        val armAngle = sin((swayPhase + 0.5f).toDouble()).toFloat() * 6f
        canvas.save()
        canvas.rotate(-12f + armAngle, cx - headR * 0.56f, torsoTopY + headR * 0.18f)
        val leftArm = RectF(cx - headR * 0.84f, torsoTopY + headR * 0.12f, cx - headR * 0.46f, torsoTopY + headR * 0.68f)
        canvas.drawRoundRect(leftArm, headR * 0.18f, headR * 0.18f, fillPaint)
        strokePaint.color = inkColor
        strokePaint.strokeWidth = unit * 0.017f
        canvas.drawRoundRect(leftArm, headR * 0.18f, headR * 0.18f, strokePaint)
        fillPaint.color = skinColor
        canvas.drawCircle(leftArm.centerX(), leftArm.bottom, headR * 0.14f, fillPaint)
        canvas.restore()

        fillPaint.color = topColors.first
        canvas.save()
        canvas.rotate(12f - armAngle, cx + headR * 0.56f, torsoTopY + headR * 0.18f)
        val rightArm = RectF(cx + headR * 0.46f, torsoTopY + headR * 0.12f, cx + headR * 0.84f, torsoTopY + headR * 0.68f)
        canvas.drawRoundRect(rightArm, headR * 0.18f, headR * 0.18f, fillPaint)
        strokePaint.color = inkColor
        strokePaint.strokeWidth = unit * 0.017f
        canvas.drawRoundRect(rightArm, headR * 0.18f, headR * 0.18f, strokePaint)
        fillPaint.color = skinColor
        canvas.drawCircle(rightArm.centerX(), rightArm.bottom, headR * 0.14f, fillPaint)
        canvas.restore()

        if (holdingConsole) {
            val conW = headR * 0.92f
            val conH = headR * 0.44f
            val conRect = RectF(cx - conW * 0.5f, torsoTopY + headR * 0.36f, cx + conW * 0.5f, torsoTopY + headR * 0.36f + conH)
            fillPaint.color = Color.parseColor("#3B455E")
            canvas.drawRoundRect(conRect, headR * 0.12f, headR * 0.12f, fillPaint)
            strokePaint.color = inkColor
            strokePaint.strokeWidth = unit * 0.016f
            canvas.drawRoundRect(conRect, headR * 0.12f, headR * 0.12f, strokePaint)
            fillPaint.color = Color.parseColor("#87CEFA")
            canvas.drawRoundRect(
                RectF(conRect.left + conW * 0.24f, conRect.top + conH * 0.18f, conRect.right - conW * 0.24f, conRect.bottom - conH * 0.18f),
                headR * 0.05f,
                headR * 0.05f,
                fillPaint,
            )
        }

        // 5. Head (with rhythmic head bob & tilt when singing)
        val headCy = torsoTopY - headR * 0.72f + bobY
        canvas.save()
        canvas.rotate(tiltDeg, cx, torsoTopY)

        // Accessory behind hair (cat ears / bunny ears / bat wings)
        drawAccessoryBack(canvas, cx, headCy, headR, appearance.outfit.accessoryId, hairColor, inkColor, unit)

        // Head base oval
        val headRect = RectF(cx - headR * 1.04f, headCy - headR * 0.94f, cx + headR * 1.04f, headCy + headR * 0.92f)
        fillPaint.color = skinColor
        canvas.drawOval(headRect, fillPaint)
        strokePaint.color = inkColor
        strokePaint.strokeWidth = unit * 0.020f
        canvas.drawOval(headRect, strokePaint)

        // Rosy cheeks
        fillPaint.color = blushColor
        canvas.drawOval(
            RectF(cx - headR * 0.68f, headCy + headR * 0.18f, cx - headR * 0.34f, headCy + headR * 0.34f),
            fillPaint,
        )
        canvas.drawOval(
            RectF(cx + headR * 0.34f, headCy + headR * 0.18f, cx + headR * 0.68f, headCy + headR * 0.34f),
            fillPaint,
        )

        // Eyes (blinking or expressive open eyes)
        drawEyes(canvas, cx, headCy, headR, isBlinking, singIntensity, inkColor, appearance.accentColorInt, unit)

        // Lip-sync AEIOU Mouth
        drawMouth(canvas, cx, headCy + headR * 0.42f, headR, vowel, inkColor, unit)

        // Front Hair Bangs & Style
        drawFrontHair(canvas, cx, headCy, headR, appearance.outfit.hairId, hairColor, inkColor, unit)

        // Front Accessories (star hair clip, bat pin)
        drawAccessoryFront(canvas, cx, headCy, headR, appearance.outfit.accessoryId, inkColor, unit)

        canvas.restore() // head rotation

        canvas.restore() // facing flip

        // 6. Floating music notes when singing!
        if (showMusicNotes && singIntensity > 0.08f) {
            val noteAlpha = (singIntensity * 255).toInt().coerceIn(70, 240)
            fillPaint.color = Color.argb(noteAlpha, 255, 118, 165)
            val n1X = cx + unit * 0.34f
            val n1Y = height * 0.24f - sin((swayPhase * 1.4f).toDouble()).toFloat() * unit * 0.05f
            drawMusicNote(canvas, n1X, n1Y, unit * 0.065f, fillPaint)

            fillPaint.color = Color.argb(noteAlpha, 115, 178, 255)
            val n2X = cx - unit * 0.35f
            val n2Y = height * 0.19f + cos((swayPhase * 1.2f).toDouble()).toFloat() * unit * 0.05f
            drawMusicNote(canvas, n2X, n2Y, unit * 0.055f, fillPaint)
        }
    }

    private fun drawEyes(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headR: Float,
        isBlinking: Boolean,
        singIntensity: Float,
        inkColor: Int,
        eyeGlowColor: Int,
        unit: Float,
    ) {
        val eyeY = headCy + headR * 0.08f
        val leftX = cx - headR * 0.38f
        val rightX = cx + headR * 0.38f

        if (isBlinking) {
            strokePaint.color = inkColor
            strokePaint.strokeWidth = unit * 0.022f
            if (singIntensity > 0.45f) {
                tmpPath.reset()
                tmpPath.moveTo(leftX - headR * 0.15f, eyeY + headR * 0.04f)
                tmpPath.quadTo(leftX, eyeY - headR * 0.12f, leftX + headR * 0.15f, eyeY + headR * 0.04f)
                canvas.drawPath(tmpPath, strokePaint)
                tmpPath.reset()
                tmpPath.moveTo(rightX - headR * 0.15f, eyeY + headR * 0.04f)
                tmpPath.quadTo(rightX, eyeY - headR * 0.12f, rightX + headR * 0.15f, eyeY + headR * 0.04f)
                canvas.drawPath(tmpPath, strokePaint)
            } else {
                canvas.drawLine(leftX - headR * 0.15f, eyeY, leftX + headR * 0.15f, eyeY, strokePaint)
                canvas.drawLine(rightX - headR * 0.15f, eyeY, rightX + headR * 0.15f, eyeY, strokePaint)
            }
        } else {
            val eyeW = headR * 0.16f
            val eyeH = headR * 0.21f
            fillPaint.color = inkColor
            tmpRect.set(leftX - eyeW, eyeY - eyeH, leftX + eyeW, eyeY + eyeH)
            canvas.drawOval(tmpRect, fillPaint)
            tmpRect.set(rightX - eyeW, eyeY - eyeH, rightX + eyeW, eyeY + eyeH)
            canvas.drawOval(tmpRect, fillPaint)

            fillPaint.color = Color.argb(140, Color.red(eyeGlowColor), Color.green(eyeGlowColor), Color.blue(eyeGlowColor))
            tmpRect.set(leftX - eyeW * 0.65f, eyeY + eyeH * 0.1f, leftX + eyeW * 0.65f, eyeY + eyeH * 0.78f)
            canvas.drawOval(tmpRect, fillPaint)
            tmpRect.set(rightX - eyeW * 0.65f, eyeY + eyeH * 0.1f, rightX + eyeW * 0.65f, eyeY + eyeH * 0.78f)
            canvas.drawOval(tmpRect, fillPaint)

            fillPaint.color = Color.WHITE
            canvas.drawCircle(leftX - eyeW * 0.35f, eyeY - eyeH * 0.35f, eyeW * 0.38f, fillPaint)
            canvas.drawCircle(rightX - eyeW * 0.35f, eyeY - eyeH * 0.35f, eyeW * 0.38f, fillPaint)
        }
    }

    private fun drawMouth(
        canvas: Canvas,
        cx: Float,
        mouthY: Float,
        headR: Float,
        vowel: VowelShape,
        inkColor: Int,
        unit: Float,
    ) {
        val mouthOuter = colorMouthOuter
        val tonguePink = colorTonguePink
        strokePaint.color = inkColor
        strokePaint.strokeWidth = unit * 0.017f

        when (vowel) {
            VowelShape.CLOSED -> {
                val p =
                    Path().apply {
                        moveTo(cx - headR * 0.13f, mouthY - headR * 0.02f)
                        quadTo(cx, mouthY + headR * 0.07f, cx + headR * 0.13f, mouthY - headR * 0.02f)
                    }
                canvas.drawPath(p, strokePaint)
            }
            VowelShape.A -> {
                // Wide cheerful oval 'A' mouth with tongue
                val r = RectF(cx - headR * 0.18f, mouthY - headR * 0.10f, cx + headR * 0.18f, mouthY + headR * 0.22f)
                fillPaint.color = mouthOuter
                canvas.drawOval(r, fillPaint)
                fillPaint.color = tonguePink
                canvas.drawOval(RectF(cx - headR * 0.11f, mouthY + headR * 0.06f, cx + headR * 0.11f, mouthY + headR * 0.20f), fillPaint)
                canvas.drawOval(r, strokePaint)
            }
            VowelShape.E -> {
                // Medium horizontal open 'E' mouth
                val r = RectF(cx - headR * 0.21f, mouthY - headR * 0.07f, cx + headR * 0.21f, mouthY + headR * 0.13f)
                fillPaint.color = mouthOuter
                canvas.drawRoundRect(r, headR * 0.10f, headR * 0.10f, fillPaint)
                fillPaint.color = tonguePink
                canvas.drawRoundRect(
                    RectF(cx - headR * 0.12f, mouthY + headR * 0.03f, cx + headR * 0.12f, mouthY + headR * 0.12f),
                    headR * 0.06f,
                    headR * 0.06f,
                    fillPaint,
                )
                canvas.drawRoundRect(r, headR * 0.10f, headR * 0.10f, strokePaint)
            }
            VowelShape.I -> {
                // Wide bright 'I' smile showing white teeth strip
                val r = RectF(cx - headR * 0.23f, mouthY - headR * 0.05f, cx + headR * 0.23f, mouthY + headR * 0.09f)
                fillPaint.color = Color.WHITE
                canvas.drawRoundRect(r, headR * 0.07f, headR * 0.07f, fillPaint)
                canvas.drawRoundRect(r, headR * 0.07f, headR * 0.07f, strokePaint)
            }
            VowelShape.O -> {
                // Round open 'O' mouth
                val rx = headR * 0.14f
                val ry = headR * 0.16f
                val r = RectF(cx - rx, mouthY - ry * 0.55f, cx + rx, mouthY + ry * 1.15f)
                fillPaint.color = mouthOuter
                canvas.drawOval(r, fillPaint)
                canvas.drawOval(r, strokePaint)
            }
            VowelShape.U -> {
                // Small puckered 'U' mouth
                val rx = headR * 0.09f
                val ry = headR * 0.10f
                val r = RectF(cx - rx, mouthY - ry * 0.3f, cx + rx, mouthY + ry * 1.1f)
                fillPaint.color = mouthOuter
                canvas.drawOval(r, fillPaint)
                canvas.drawOval(r, strokePaint)
            }
        }
    }

    private fun drawFrontHair(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headR: Float,
        hairId: String,
        hairColor: Int,
        inkColor: Int,
        unit: Float,
    ) {
        fillPaint.color = hairColor
        strokePaint.color = inkColor
        strokePaint.strokeWidth = unit * 0.018f

        // Top crown dome
        val crownRect = RectF(cx - headR * 1.10f, headCy - headR * 1.06f, cx + headR * 1.10f, headCy + headR * 0.16f)
        canvas.drawArc(crownRect, 180f, 180f, true, fillPaint)

        // Side locks framing face
        val leftLock =
            Path().apply {
                moveTo(cx - headR * 1.08f, headCy - headR * 0.35f)
                quadTo(cx - headR * 1.15f, headCy + headR * 0.35f, cx - headR * 0.85f, headCy + headR * 0.72f)
                lineTo(cx - headR * 0.74f, headCy + headR * 0.15f)
                close()
            }
        val rightLock =
            Path().apply {
                moveTo(cx + headR * 1.08f, headCy - headR * 0.35f)
                quadTo(cx + headR * 1.15f, headCy + headR * 0.35f, cx + headR * 0.85f, headCy + headR * 0.72f)
                lineTo(cx + headR * 0.74f, headCy + headR * 0.15f)
                close()
            }
        canvas.drawPath(leftLock, fillPaint)
        canvas.drawPath(rightLock, fillPaint)

        // Bangs variations
        val bangs = Path()
        when (hairId) {
            "hair_spiky_night" -> {
                bangs.moveTo(cx - headR * 1.06f, headCy - headR * 0.30f)
                bangs.lineTo(cx - headR * 0.56f, headCy + headR * 0.14f)
                bangs.lineTo(cx - headR * 0.25f, headCy - headR * 0.12f)
                bangs.lineTo(cx + headR * 0.05f, headCy + headR * 0.20f)
                bangs.lineTo(cx + headR * 0.42f, headCy - headR * 0.08f)
                bangs.lineTo(cx + headR * 0.76f, headCy + headR * 0.14f)
                bangs.lineTo(cx + headR * 1.06f, headCy - headR * 0.30f)
                bangs.lineTo(cx + headR * 0.90f, headCy - headR * 0.72f)
                bangs.lineTo(cx - headR * 0.90f, headCy - headR * 0.72f)
                bangs.close()
            }
            "hair_jelly_bob" -> {
                bangs.moveTo(cx - headR * 1.04f, headCy - headR * 0.25f)
                bangs.quadTo(cx - headR * 0.50f, headCy + headR * 0.04f, cx, headCy - headR * 0.02f)
                bangs.quadTo(cx + headR * 0.50f, headCy + headR * 0.04f, cx + headR * 1.04f, headCy - headR * 0.25f)
                bangs.lineTo(cx + headR * 0.85f, headCy - headR * 0.70f)
                bangs.lineTo(cx - headR * 0.85f, headCy - headR * 0.70f)
                bangs.close()
            }
            else -> {
                // Fluffy messy bangs ("小鱼干" style)
                bangs.moveTo(cx - headR * 1.06f, headCy - headR * 0.24f)
                bangs.lineTo(cx - headR * 0.68f, headCy + headR * 0.06f)
                bangs.lineTo(cx - headR * 0.44f, headCy - headR * 0.10f)
                bangs.lineTo(cx - headR * 0.14f, headCy + headR * 0.10f)
                bangs.lineTo(cx + headR * 0.14f, headCy - headR * 0.08f)
                bangs.lineTo(cx + headR * 0.45f, headCy + headR * 0.08f)
                bangs.lineTo(cx + headR * 0.72f, headCy - headR * 0.12f)
                bangs.lineTo(cx + headR * 1.06f, headCy - headR * 0.24f)
                bangs.lineTo(cx + headR * 0.90f, headCy - headR * 0.72f)
                bangs.lineTo(cx - headR * 0.90f, headCy - headR * 0.72f)
                bangs.close()
            }
        }
        canvas.drawPath(bangs, fillPaint)
        canvas.drawArc(crownRect, 180f, 180f, false, strokePaint)

        // Cute ahoge hair tuft on top
        val ahoge =
            Path().apply {
                moveTo(cx, headCy - headR * 0.98f)
                quadTo(cx + headR * 0.18f, headCy - headR * 1.38f, cx + headR * 0.42f, headCy - headR * 1.24f)
            }
        strokePaint.color = hairColor
        strokePaint.strokeWidth = unit * 0.028f
        canvas.drawPath(ahoge, strokePaint)
    }

    private fun drawAccessoryBack(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headR: Float,
        accessoryId: String,
        hairColor: Int,
        inkColor: Int,
        unit: Float,
    ) {
        when (accessoryId) {
            "acc_cat_ears" -> {
                // Cute plush cat ears matching hair color + pink inner ear
                val earPink = Color.parseColor("#FFB6C8")
                listOf(-1f, 1f).forEach { dir ->
                    val outer =
                        Path().apply {
                            moveTo(cx + dir * headR * 0.34f, headCy - headR * 0.78f)
                            lineTo(cx + dir * headR * 0.88f, headCy - headR * 1.28f)
                            lineTo(cx + dir * headR * 0.94f, headCy - headR * 0.56f)
                            close()
                        }
                    fillPaint.color = hairColor
                    canvas.drawPath(outer, fillPaint)
                    strokePaint.color = inkColor
                    strokePaint.strokeWidth = unit * 0.018f
                    canvas.drawPath(outer, strokePaint)

                    val inner =
                        Path().apply {
                            moveTo(cx + dir * headR * 0.48f, headCy - headR * 0.78f)
                            lineTo(cx + dir * headR * 0.82f, headCy - headR * 1.12f)
                            lineTo(cx + dir * headR * 0.84f, headCy - headR * 0.66f)
                            close()
                        }
                    fillPaint.color = earPink
                    canvas.drawPath(inner, fillPaint)
                }
            }
            "acc_bunny_ears" -> {
                listOf(-1f, 1f).forEach { dir ->
                    val earX = cx + dir * headR * 0.48f
                    val earRect = RectF(earX - headR * 0.22f, headCy - headR * 1.56f, earX + headR * 0.22f, headCy - headR * 0.72f)
                    canvas.save()
                    canvas.rotate(dir * 12f, earX, headCy - headR * 0.75f)
                    fillPaint.color = Color.parseColor("#FFF8FC")
                    canvas.drawOval(earRect, fillPaint)
                    strokePaint.color = inkColor
                    strokePaint.strokeWidth = unit * 0.018f
                    canvas.drawOval(earRect, strokePaint)
                    fillPaint.color = Color.parseColor("#FFADCA")
                    canvas.drawOval(
                        RectF(earRect.left + headR * 0.09f, earRect.top + headR * 0.14f, earRect.right - headR * 0.09f, earRect.bottom - headR * 0.10f),
                        fillPaint,
                    )
                    canvas.restore()
                }
            }
        }
    }

    private fun drawAccessoryFront(
        canvas: Canvas,
        cx: Float,
        headCy: Float,
        headR: Float,
        accessoryId: String,
        inkColor: Int,
        unit: Float,
    ) {
        when (accessoryId) {
            "acc_star_clip" -> {
                fillPaint.color = Color.parseColor("#FFD95A")
                drawStar(canvas, cx - headR * 0.62f, headCy - headR * 0.42f, headR * 0.19f, fillPaint)
                strokePaint.color = inkColor
                strokePaint.strokeWidth = unit * 0.012f
                drawStar(canvas, cx - headR * 0.62f, headCy - headR * 0.42f, headR * 0.19f, strokePaint)
            }
            "acc_bat_pin" -> {
                val bx = cx + headR * 0.62f
                val by = headCy - headR * 0.48f
                fillPaint.color = Color.parseColor("#F5C342")
                val bat =
                    Path().apply {
                        moveTo(bx - headR * 0.24f, by - headR * 0.06f)
                        lineTo(bx - headR * 0.08f, by)
                        lineTo(bx, by - headR * 0.10f)
                        lineTo(bx + headR * 0.08f, by)
                        lineTo(bx + headR * 0.24f, by - headR * 0.06f)
                        lineTo(bx + headR * 0.14f, by + headR * 0.10f)
                        lineTo(bx, by + headR * 0.05f)
                        lineTo(bx - headR * 0.14f, by + headR * 0.10f)
                        close()
                    }
                canvas.drawPath(bat, fillPaint)
            }
        }
    }

    private fun drawStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        paint: Paint,
    ) {
        tmpPath.reset()
        for (i in 0 until 10) {
            val rad = if (i % 2 == 0) r else r * 0.45f
            val angle = -PI / 2.0 + i * PI / 5.0
            val x = cx + cos(angle).toFloat() * rad
            val y = cy + sin(angle).toFloat() * rad
            if (i == 0) tmpPath.moveTo(x, y) else tmpPath.lineTo(x, y)
        }
        tmpPath.close()
        canvas.drawPath(tmpPath, paint)
    }

    private fun drawMusicNote(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        paint: Paint,
    ) {
        tmpRect.set(cx - size * 0.7f, cy, cx + size * 0.2f, cy + size * 0.65f)
        canvas.drawOval(tmpRect, paint)
        canvas.drawRect(cx + size * 0.05f, cy - size * 1.1f, cx + size * 0.26f, cy + size * 0.35f, paint)
        tmpPath.reset()
        tmpPath.moveTo(cx + size * 0.20f, cy - size * 1.1f)
        tmpPath.quadTo(cx + size * 0.85f, cy - size * 0.8f, cx + size * 0.55f, cy - size * 0.35f)
        strokePaint.color = paint.color
        strokePaint.strokeWidth = size * 0.22f
        canvas.drawPath(tmpPath, strokePaint)
    }

    private fun resolveTopColors(
        topId: String,
        fallbackPrimary: Int,
        fallbackAccent: Int,
    ): Pair<Int, Int> =
        when (topId) {
            "top_hoodie_black" -> topBlackPair
            "top_hoodie_mint" -> topMintPair
            "top_sailor_berry" -> topSailorPair
            "top_star_hoodie" -> topStarPair
            else -> fallbackPrimary to fallbackAccent
        }

    private fun resolveBottomColor(bottomId: String): Int =
        when (bottomId) {
            "bottom_shorts_cream" -> bottomCream
            "bottom_pants_dark" -> bottomDark
            "bottom_skirt_berry" -> bottomBerry
            else -> bottomDefault
        }

    private fun resolveShoeColor(shoesId: String): Int =
        when (shoesId) {
            "shoes_sneaker_berry" -> shoeBerry
            "shoes_boots_night" -> shoeNight
            "shoes_slipper_cat" -> shoeCat
            else -> bottomDefault
        }

    private val topBlackPair = Color.parseColor("#282C3C") to Color.parseColor("#F3CA62")
    private val topMintPair = Color.parseColor("#8FE3C9") to Color.WHITE
    private val topSailorPair = Color.parseColor("#FFA9C2") to Color.WHITE
    private val topStarPair = Color.parseColor("#2E3E66") to Color.parseColor("#FFD76A")
    private val bottomCream = Color.parseColor("#EFE5D8")
    private val bottomDark = Color.parseColor("#212636")
    private val bottomBerry = Color.parseColor("#FF7CA3")
    private val bottomDefault = Color.parseColor("#3B4562")
    private val shoeBerry = Color.parseColor("#FF7DA6")
    private val shoeNight = Color.parseColor("#23283A")
    private val shoeCat = Color.parseColor("#FFF2DE")
}
