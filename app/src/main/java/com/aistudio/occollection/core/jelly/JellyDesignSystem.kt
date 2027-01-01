package com.aistudio.occollection.core.jelly

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import kotlin.math.PI
import kotlin.math.sin

object JellyPalette {
    val CreamCanvas = Color(0xFFFDF5FA)
    val PeachCream = Color(0xFFFFE5EE)
    val CardWhite = Color(0xFFFFFCFF)
    val DeepNavy = Color(0xFF252C48)
    val Periwinkle = Color(0xFF93B8FF)
    val CoralButton = Color(0xFFFF7A9A)
    val BlushBorder = Color(0xFFF3B3C8)
    val BerryPink = Color(0xFFFF7A9A)
    val BerrySoft = Color(0xFFFFE6EF)
    val MintJelly = Color(0xFF4CD3AE)
    val MintSoft = Color(0xFFD9F7EC)
    val SkyJelly = Color(0xFF69AEFF)
    val SkySoft = Color(0xFFE3F2FF)
    val LemonJelly = Color(0xFFFFCE54)
    val LemonSoft = Color(0xFFFFF4CC)
    val GrapeJelly = Color(0xFFA782F5)
    val GrapeSoft = Color(0xFFEDE6FF)
    val InkDeep = Color(0xFF262D47)
    val InkSoft = Color(0xFF666B85)
    val OutlineSoft = Color(0xFFD9CFE6)

    // Y2K Pastel Pocket OS & sticker-cutout tokens
    val InkOutline = Color(0xFF262D47)
    val LavenderWindow = Color(0xFFEEE7FF)
    val WindowHeaderPink = Color(0xFFFFD5E7)
    val WindowHeaderMint = Color(0xFFD1F6E8)
    val WindowHeaderSky = Color(0xFFD4EAFF)
    val WindowHeaderLemon = Color(0xFFFFF0BD)
    val StickerCream = Color(0xFFFFFBF6)

    val DarkCanvas = Color(0xFF171422)
    val DarkSurface = Color(0xFF231E33)
    val DarkCard = Color(0xFF2C2540)
    val DarkInk = Color(0xFFFAF3FF)
    val DarkInkSoft = Color(0xFFC5B8D9)
    val DarkOutline = Color(0xFF473D63)
}

private val LightJellyColorScheme =
    lightColorScheme(
        primary = JellyPalette.CoralButton,
        onPrimary = Color.White,
        primaryContainer = JellyPalette.PeachCream,
        onPrimaryContainer = JellyPalette.InkDeep,
        secondary = JellyPalette.MintJelly,
        onSecondary = Color(0xFF0A2E25),
        secondaryContainer = JellyPalette.MintSoft,
        onSecondaryContainer = JellyPalette.InkDeep,
        tertiary = JellyPalette.SkyJelly,
        onTertiary = Color.White,
        tertiaryContainer = JellyPalette.SkySoft,
        onTertiaryContainer = JellyPalette.InkDeep,
        background = JellyPalette.CreamCanvas,
        onBackground = JellyPalette.InkDeep,
        surface = JellyPalette.CardWhite,
        onSurface = JellyPalette.InkDeep,
        surfaceVariant = JellyPalette.PeachCream,
        onSurfaceVariant = JellyPalette.InkSoft,
        outline = JellyPalette.OutlineSoft,
        error = Color(0xFFE5486D),
        onError = Color.White,
    )

private val DarkJellyColorScheme =
    darkColorScheme(
        primary = Color(0xFFFF88B2),
        onPrimary = Color(0xFF330819),
        primaryContainer = Color(0xFF4D233B),
        onPrimaryContainer = Color(0xFFFFD8E7),
        secondary = Color(0xFF6BE3C4),
        onSecondary = Color(0xFF072B22),
        secondaryContainer = Color(0xFF1B453C),
        onSecondaryContainer = Color(0xFFD5FAF0),
        tertiary = Color(0xFF82C4FF),
        onTertiary = Color(0xFF0B2540),
        tertiaryContainer = Color(0xFF1D3A5C),
        onTertiaryContainer = Color(0xFFD8EEFF),
        background = JellyPalette.DarkCanvas,
        onBackground = JellyPalette.DarkInk,
        surface = JellyPalette.DarkSurface,
        onSurface = JellyPalette.DarkInk,
        surfaceVariant = JellyPalette.DarkCard,
        onSurfaceVariant = JellyPalette.DarkInkSoft,
        outline = JellyPalette.DarkOutline,
        error = Color(0xFFFF7A96),
        onError = Color(0xFF330814),
    )

private val JellyShapes =
    Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

private val JellyTypography =
    Typography(
        headlineMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            ),
    )

@Composable
fun OcCollectionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkJellyColorScheme else LightJellyColorScheme,
        shapes = JellyShapes,
        typography = JellyTypography,
        content = content,
    )
}

object JellyPhysics {
    fun bounceSpring(elasticity: Float = 1f) =
        spring<Float>(
            dampingRatio = (0.44f / elasticity.coerceIn(0.6f, 1.4f)).coerceIn(0.28f, 0.72f),
            stiffness = Spring.StiffnessMediumLow * elasticity.coerceIn(0.6f, 1.4f),
        )

    fun wobbleFactor(
        phaseRad: Float,
        amplitude: Float,
    ): Pair<Float, Float> {
        val wave = sin(phaseRad.toDouble()).toFloat() * amplitude
        val scaleX = (1f + wave).coerceIn(0.76f, 1.28f)
        val scaleY = (1f / scaleX).coerceIn(0.76f, 1.28f)
        return scaleX to scaleY
    }
}

fun Modifier.jellySquish(
    pressed: Boolean,
    enabled: Boolean = true,
    elasticity: Float = 1f,
): Modifier =
    composed {
        val targetX = if (pressed && enabled) 1f + 0.065f * elasticity else 1f
        val targetY = if (pressed && enabled) 1f - 0.075f * elasticity else 1f
        val scaleX by animateFloatAsState(
            targetValue = targetX,
            animationSpec = JellyPhysics.bounceSpring(elasticity),
            label = "jellyScaleX",
        )
        val scaleY by animateFloatAsState(
            targetValue = targetY,
            animationSpec = JellyPhysics.bounceSpring(elasticity),
            label = "jellyScaleY",
        )
        graphicsLayer {
            this.scaleX = scaleX
            this.scaleY = scaleY
        }
    }

@Composable
fun JellyCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    accentColor: Color = JellyPalette.InkOutline,
    cornerRadius: Dp = 10.dp,
    elasticity: Float = 1f,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(cornerRadius)
    val shadowColor =
        if (accentColor == MaterialTheme.colorScheme.primary || accentColor == JellyPalette.OutlineSoft) {
            JellyPalette.InkOutline
        } else {
            JellyPalette.InkOutline
        }
    val shiftDp = if (onClick != null && pressed) 3.dp else 0.dp
    val remShadow = (3.dp - shiftDp).coerceAtLeast(0.dp)

    Box(
        modifier =
            modifier
                .offset(x = shiftDp, y = shiftDp)
                .drawBehind {
                    if (remShadow.value > 0f) {
                        val cr = cornerRadius.toPx()
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(remShadow.toPx(), remShadow.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    }
                }.clip(shape)
                .background(containerColor)
                .border(BorderStroke(2.dp, JellyPalette.InkOutline), shape)
                .then(
                    if (onClick != null) {
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = onClick,
                            )
                    } else {
                        Modifier
                    },
                ).padding(contentPadding),
        content = content,
    )
}

@Composable
fun JellyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    backgroundColor: Color = Color(0xFFFFE600),
    contentColor: Color = Color(0xFF111827),
    enabled: Boolean = true,
    elasticity: Float = 1f,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cornerRadius = 10.dp
    val shape = RoundedCornerShape(cornerRadius)
    val baseColor = if (enabled) backgroundColor else backgroundColor.copy(alpha = 0.45f)
    val shiftDp = if (enabled && pressed) 3.dp else 0.dp
    val remShadow = if (enabled) (3.dp - shiftDp).coerceAtLeast(0.dp) else 0.dp

    Row(
        modifier =
            modifier
                .defaultMinSize(minHeight = 48.dp)
                .offset(x = shiftDp, y = shiftDp)
                .drawBehind {
                    if (remShadow.value > 0f) {
                        val cr = cornerRadius.toPx()
                        drawRoundRect(
                            color = Color(0xFF111827),
                            topLeft = Offset(remShadow.toPx(), remShadow.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    }
                }.clip(shape)
                .background(baseColor)
                .border(2.2.dp, Color(0xFF111827), shape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        com.aistudio.occollection.core.juice.triggerJuiceHaptic(context, 12L)
                        onClick()
                    },
                ).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
fun JellyPulseOrb(
    triggerKey: Any?,
    modifier: Modifier = Modifier,
    elasticity: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(triggerKey) {
        if (triggerKey != null) {
            scale.snapTo(1.16f)
            scale.animateTo(1f, JellyPhysics.bounceSpring(elasticity))
        }
    }
    Box(
        modifier =
            modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = (2f - scale.value).coerceIn(0.84f, 1.18f)
            },
        content = content,
    )
}

/**
 * Procedural Q-弹 geometric jelly circle with soft gradient, inner rim, and glossy highlight.
 */
fun DrawScope.drawJellySphere(
    center: Offset,
    radius: Float,
    color: Color,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    alpha: Float = 1f,
) {
    val rx = radius * scaleX
    val ry = radius * scaleY
    val topLeft = Offset(center.x - rx, center.y - ry)
    val ovalSize = Size(rx * 2f, ry * 2f)

    // Soft drop shadow
    drawOval(
        color = color.copy(alpha = 0.24f * alpha),
        topLeft = Offset(topLeft.x + 2f, topLeft.y + ry * 0.18f),
        size = ovalSize,
    )
    // Main jelly gradient body
    drawOval(
        brush =
            Brush.radialGradient(
                colors =
                    listOf(
                        Color.White.copy(alpha = 0.55f * alpha),
                        color.copy(alpha = 0.92f * alpha),
                        color.copy(alpha = 0.98f * alpha),
                    ),
                center = Offset(center.x - rx * 0.28f, center.y - ry * 0.32f),
                radius = radius * 1.45f,
            ),
        topLeft = topLeft,
        size = ovalSize,
    )
    // Soft translucent rim
    drawOval(
        color = Color.White.copy(alpha = 0.48f * alpha),
        topLeft = topLeft,
        size = ovalSize,
        style = Stroke(width = (radius * 0.09f).coerceAtLeast(1.8f)),
    )
    // Glossy specular pill
    drawOval(
        color = Color.White.copy(alpha = 0.72f * alpha),
        topLeft = Offset(center.x - rx * 0.48f, center.y - ry * 0.62f),
        size = Size(rx * 0.52f, ry * 0.28f),
    )
}

/**
 * Procedural Q-弹 geometric OC chibi placeholder avatar (replaceable by formal PNG art).
 */
fun DrawScope.drawJellyOcPlaceholder(
    center: Offset,
    radius: Float,
    bodyColor: Color,
    hairColor: Color,
    accentColor: Color,
    expressionId: String = "happy",
    facingRight: Boolean = false,
    squashX: Float = 1f,
    squashY: Float = 1f,
) {
    val rx = radius * squashX
    val ry = radius * squashY
    val dir = if (facingRight) 1f else -1f

    // Hair ears / jelly tufts
    drawJellySphere(
        center = Offset(center.x - rx * 0.46f, center.y - ry * 0.62f),
        radius = radius * 0.28f,
        color = hairColor,
        scaleX = squashX,
        scaleY = squashY,
    )
    drawJellySphere(
        center = Offset(center.x + rx * 0.46f, center.y - ry * 0.62f),
        radius = radius * 0.28f,
        color = hairColor,
        scaleX = squashX,
        scaleY = squashY,
    )

    // Main jelly chibi head/body
    drawJellySphere(
        center = center,
        radius = radius * 0.78f,
        color = bodyColor,
        scaleX = squashX,
        scaleY = squashY,
    )

    // Hair fringe arc
    drawArc(
        color = hairColor,
        startAngle = 195f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(center.x - rx * 0.68f, center.y - ry * 0.74f),
        size = Size(rx * 1.36f, ry * 0.85f),
        style = Stroke(width = radius * 0.22f, cap = StrokeCap.Round),
    )

    // Cute star hair clip
    drawCircle(
        color = accentColor,
        radius = radius * 0.14f,
        center = Offset(center.x + dir * rx * 0.42f, center.y - ry * 0.42f),
    )

    // Eyes
    val eyeY = center.y + ry * 0.04f
    val eyeOffsetX = rx * 0.26f
    val eyeCenterShift = dir * rx * 0.05f
    if (expressionId == "sleepy" || expressionId == "sleep") {
        val eyeStroke = (radius * 0.07f).coerceAtLeast(2f)
        drawLine(
            color = JellyPalette.InkDeep,
            start = Offset(center.x - eyeOffsetX - rx * 0.10f, eyeY),
            end = Offset(center.x - eyeOffsetX + rx * 0.10f, eyeY),
            strokeWidth = eyeStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = JellyPalette.InkDeep,
            start = Offset(center.x + eyeOffsetX - rx * 0.10f, eyeY),
            end = Offset(center.x + eyeOffsetX + rx * 0.10f, eyeY),
            strokeWidth = eyeStroke,
            cap = StrokeCap.Round,
        )
    } else {
        val eyeR = radius * 0.11f
        drawCircle(JellyPalette.InkDeep, eyeR, Offset(center.x - eyeOffsetX + eyeCenterShift, eyeY))
        drawCircle(JellyPalette.InkDeep, eyeR, Offset(center.x + eyeOffsetX + eyeCenterShift, eyeY))
        drawCircle(
            Color.White,
            eyeR * 0.38f,
            Offset(center.x - eyeOffsetX + eyeCenterShift - eyeR * 0.25f, eyeY - eyeR * 0.25f),
        )
        drawCircle(
            Color.White,
            eyeR * 0.38f,
            Offset(center.x + eyeOffsetX + eyeCenterShift - eyeR * 0.25f, eyeY - eyeR * 0.25f),
        )
    }

    // Rosy jelly cheeks
    drawOval(
        color = Color(0xFFFF7AA2).copy(alpha = 0.45f),
        topLeft = Offset(center.x - rx * 0.52f, center.y + ry * 0.16f),
        size = Size(rx * 0.24f, ry * 0.13f),
    )
    drawOval(
        color = Color(0xFFFF7AA2).copy(alpha = 0.45f),
        topLeft = Offset(center.x + rx * 0.28f, center.y + ry * 0.16f),
        size = Size(rx * 0.24f, ry * 0.13f),
    )

    // Mouth
    val mouthPath = Path()
    val mx = center.x + eyeCenterShift
    val my = center.y + ry * 0.26f
    when (expressionId) {
        "surprised" -> {
            drawCircle(
                color = JellyPalette.InkDeep,
                radius = radius * 0.08f,
                center = Offset(mx, my + ry * 0.03f),
            )
        }
        else -> {
            mouthPath.moveTo(mx - rx * 0.12f, my)
            mouthPath.quadraticTo(mx, my + ry * 0.12f, mx + rx * 0.12f, my)
            drawPath(
                path = mouthPath,
                color = JellyPalette.InkDeep,
                style = Stroke(width = (radius * 0.06f).coerceAtLeast(2f), cap = StrokeCap.Round),
            )
        }
    }
}

fun waveOffset(phaseRad: Float): Float = sin(phaseRad * 2.0 * PI).toFloat()

/**
 * Returns the generated glossy chibi sticker drawable resource for each OC character.
 */
@DrawableRes
fun ocChibiArtDrawable(ocId: String): Int =
    when (ocId) {
        "oc_nightwing" -> R.drawable.img_oc_nightwing_chibi
        "oc_mochi" -> R.drawable.img_oc_arcade_mascot
        else -> R.drawable.img_oc_main_chibi
    }

/**
 * Coil 2 drawable image loader with preview-mode fallback so Compose previews always render cleanly.
 */
@Composable
fun OcArtImage(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (LocalInspectionMode.current) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        AsyncImage(
            model = resId,
            contentDescription = contentDescription,
            contentScale = contentScale,
            placeholder = painterResource(id = resId),
            error = painterResource(id = resId),
            modifier = modifier,
        )
    }
}

/**
 * Soft dreamy pastel Y2K dot-grid canvas background (lavender + blush + cream).
 */
fun Modifier.pastelDotGridBackground(): Modifier =
    this
        .background(
            Brush.verticalGradient(
                listOf(
                    Color(0xFFF6EEFF),
                    Color(0xFFFDF3F8),
                    Color(0xFFFFF8EE),
                ),
            ),
        ).drawBehind {
            val step = 22.dp.toPx()
            val dotR = 1.6.dp.toPx()
            val dotColor = Color(0xFFC9B8EC).copy(alpha = 0.42f)
            var y = step * 0.5f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = dotR, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }

/**
 * Hard comic/sticker offset shadow modifier matching Y2K glossy pocket UI cards.
 */
fun Modifier.stickerShadow(
    cornerRadius: Dp = 20.dp,
    offsetX: Dp = 3.dp,
    offsetY: Dp = 4.dp,
    shadowColor: Color = JellyPalette.InkOutline.copy(alpha = 0.22f),
): Modifier =
    drawBehind {
        val r = cornerRadius.toPx()
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(offsetX.toPx(), offsetY.toPx()),
            size = size,
            cornerRadius = CornerRadius(r, r),
        )
    }

/**
 * Retro pastel Y2K desktop window card with crisp ink border, hard sticker drop shadow,
 * and optional miniature window title bar featuring 3 pastel control dots.
 */
@Composable
fun PocketWindowCard(
    modifier: Modifier = Modifier,
    windowTitle: String? = null,
    headerColor: Color = JellyPalette.WindowHeaderPink,
    bodyColor: Color = JellyPalette.StickerCream,
    borderColor: Color = JellyPalette.InkOutline,
    cornerRadius: Dp = 20.dp,
    shadowColor: Color = JellyPalette.InkOutline.copy(alpha = 0.24f),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier =
            modifier
                .then(
                    if (onClick != null) {
                        Modifier.offset(
                            x = if (pressed) 3.dp else 0.dp,
                            y = if (pressed) 3.dp else 0.dp,
                        )
                    } else {
                        Modifier
                    },
                ).stickerShadow(
                    cornerRadius = cornerRadius,
                    offsetX = if (onClick != null && pressed) 0.dp else 3.dp,
                    offsetY = if (onClick != null && pressed) 0.dp else 4.dp,
                    shadowColor = borderColor,
                ).clip(shape)
                .background(bodyColor)
                .border(BorderStroke(2.5.dp, borderColor), shape)
                .then(
                    if (onClick != null) {
                        Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = onClick,
                            )
                    } else {
                        Modifier
                    },
                ),
    ) {
        androidx.compose.foundation.layout.Column {
            if (windowTitle != null) {
                Row(
                    modifier =
                        Modifier
                            .background(headerColor)
                            .border(
                                width = 0.dp,
                                color = Color.Transparent,
                            ).drawBehind {
                                drawLine(
                                    color = borderColor,
                                    start = Offset(0f, size.height),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = 2.dp.toPx(),
                                )
                            }.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WindowDot(Color(0xFFFF7A9A), borderColor)
                    WindowDot(Color(0xFFFFD15C), borderColor)
                    WindowDot(Color(0xFF55DEB4), borderColor)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = windowTitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = borderColor,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "✦",
                        fontSize = 11.sp,
                        color = borderColor.copy(alpha = 0.72f),
                    )
                }
            }
            Box(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
private fun WindowDot(
    fill: Color,
    outline: Color,
) {
    Box(
        modifier =
            Modifier
                .size(10.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(fill)
                .border(1.4.dp, outline, androidx.compose.foundation.shape.CircleShape),
    )
}
