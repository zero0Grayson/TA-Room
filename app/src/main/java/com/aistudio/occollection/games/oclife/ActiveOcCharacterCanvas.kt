package com.aistudio.occollection.games.oclife

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.aistudio.occollection.shimeji.CozySittingOcRenderer
import com.aistudio.occollection.shimeji.OcAppearanceSpec
import com.aistudio.occollection.shimeji.ShimejiAnimState
import com.aistudio.occollection.shimeji.ShimejiFrameRepositoryCache
import com.aistudio.occollection.shimeji.SingingPetSpriteRepository
import com.aistudio.occollection.shimeji.VowelShape
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Unified OC character renderer shared by OC minigames so switching between
 * "Shimeji小人" and "换装/唱歌小人" in the living room stays synchronized everywhere.
 */
@Composable
fun ActiveOcCharacterCanvas(
    activeOcId: String,
    appearance: OcAppearanceSpec,
    roomMascotStyle: String,
    shimejiAnimState: ShimejiAnimState = ShimejiAnimState.STAND,
    vowel: VowelShape = VowelShape.CLOSED,
    isBlinking: Boolean = false,
    swayPhase: Float = 0f,
    singIntensity: Float = 0f,
    facingRight: Boolean = true,
    holdingConsole: Boolean = false,
    showMusicNotes: Boolean = false,
    earStyleId: String = "ears_none",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shimejiRepo = remember(context, activeOcId) { ShimejiFrameRepositoryCache.get(context, activeOcId) }
    val bitmapCache = remember(activeOcId) { HashMap<Int, ImageBitmap>() }

    Canvas(modifier = modifier) {
        if (roomMascotStyle != "singing") {
            val frames =
                shimejiRepo.getSpriteFrames(shimejiAnimState)
                    .ifEmpty { shimejiRepo.getSpriteFrames(ShimejiAnimState.STAND) }
            if (frames.isNotEmpty()) {
                val frameIdx = ((swayPhase * 1.4f).toInt().coerceAtLeast(0)) % frames.size
                val sprite = frames[frameIdx]
                val img =
                    bitmapCache.getOrPut(System.identityHashCode(sprite.bitmap)) {
                        sprite.bitmap.asImageBitmap()
                    }
                val bw = sprite.bitmap.width.toFloat().coerceAtLeast(1f)
                val bh = sprite.bitmap.height.toFloat().coerceAtLeast(1f)
                val rect = sprite.contentRect
                val contentBottomFrac = rect.bottom.toFloat() / bh
                val fitScale = minOf(size.width / bw, size.height / bh)
                val dstW = bw * fitScale
                val dstH = bh * fitScale
                val breathY = sin(swayPhase.toDouble()).toFloat() * size.height * 0.015f
                val left = (size.width - dstW) * 0.5f
                val top = size.height * 0.94f - dstH * contentBottomFrac + breathY
                scale(
                    scaleX = if (facingRight) -1f else 1f,
                    scaleY = 1f,
                    pivot = Offset(size.width * 0.5f, size.height * 0.5f),
                ) {
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(dstW.roundToInt(), dstH.roundToInt()),
                    )
                }
                return@Canvas
            }
        }

        drawIntoCanvas { canvas ->
            val drawn =
                SingingPetSpriteRepository.draw(
                    context = context,
                    canvas = canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    roleId = activeOcId,
                    vowel = vowel,
                    isBlinking = isBlinking,
                    swayPhase = swayPhase,
                    singIntensity = singIntensity,
                    facingRight = facingRight,
                    showMusicNotes = showMusicNotes,
                    bounceStrength = 0.55f,
                    earStyleId = earStyleId,
                )
            if (!drawn) {
                CozySittingOcRenderer.draw(
                    canvas = canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    appearance = appearance,
                    vowel = vowel,
                    isBlinking = isBlinking,
                    swayPhase = swayPhase,
                    singIntensity = singIntensity,
                    facingRight = facingRight,
                    holdingConsole = holdingConsole,
                    showMusicNotes = showMusicNotes,
                )
            }
        }
    }
}
