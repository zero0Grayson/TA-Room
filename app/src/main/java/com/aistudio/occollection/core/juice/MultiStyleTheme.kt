package com.aistudio.occollection.core.juice

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Multi-style dynamic visual system matching different screens and minigame genres.
 * Zero blurry shadows, zero generic SaaS glassmorphism, crisp borders + hard offset shadows.
 */
enum class VisualStyle {
    RETRO_OS,       // Style A: Y2K Retro OS / Cute Popup Windows
    PIXEL_JOURNAL,  // Style B: Healing Pixel Journal / E-Desk
    NEO_BRUTAL,     // Style C: Street Trendy / Cyber Mecha (Neo-Brutalism)
    DARK_POP,       // Style D: Dark Pop / Cyber Street Collage
    ANIME_HUD,      // Style E: Classic Anime Mobile Game Lobby HUD
}

object StyleA {
    // Y2K Retro OS / Macaron Popup
    val BgSky = Color(0xFFE0F2FE)
    val BgPink = Color(0xFFFCE7F3)
    val BgButter = Color(0xFFFEF9C3)
    val GridLineBlue = Color(0xFFBAE6FD)
    val GridLinePink = Color(0xFFFBCFE8)
    val WindowBody = Color(0xFFFFFDF7)
    val HeaderSky = Color(0xFF7DD3FC)
    val HeaderPink = Color(0xFFF9A8D4)
    val HeaderViolet = Color(0xFFC4B5FD)
    val HeaderMint = Color(0xFF6EE7B7)
    val HeaderLemon = Color(0xFFFDE047)
    val BorderBlue = Color(0xFF1D4ED8)
    val BorderViolet = Color(0xFF5B21B6)
    val BorderInk = Color(0xFF1E1B4B)
    val Ink = Color(0xFF1E1B4B)
    val InkSub = Color(0xFF475569)
}

object StyleB {
    // Healing Pixel Journal / E-Desk
    val BgMist = Color(0xFFDBEAFE)
    val PaperWhite = Color(0xFFF8FAFC)
    val TaroLavender = Color(0xFFE9D5FF)
    val MintNote = Color(0xFFD1FAE5)
    val PeachNote = Color(0xFFFEE2E2)
    val BorderSlate = Color(0xFF475569)
    val InkSlate = Color(0xFF1E293B)
    val InkMuted = Color(0xFF64748B)
    val TapeYellow = Color(0xFFFEF08A)
}

object StyleC {
    // Neo-Brutalism Street / Cyber Mecha
    val BgCream = Color(0xFFF5F2E8)
    val BgCharcoal = Color(0xFF18181B)
    val AcidGreen = Color(0xFFCCFF00)
    val HotPink = Color(0xFFFF4D94)
    val ElectricCyan = Color(0xFF00E5FF)
    val BrightYellow = Color(0xFFFFE600)
    val Black = Color(0xFF09090B)
    val White = Color(0xFFFFFFFF)
}

object StyleD {
    // Dark Pop / Cyber Street Collage
    val BgDeep = Color(0xFF0F0A19)
    val CardDark = Color(0xFF1D1330)
    val NeonPurple = Color(0xFF9333EA)
    val NeonYellow = Color(0xFFFACC15)
    val NeonMagenta = Color(0xFFF43F5E)
    val NeonCyan = Color(0xFF06B6D4)
    val NeonLime = Color(0xFFA3E635)
    val InkLight = Color(0xFFFAF5FF)
    val InkSub = Color(0xFFC4B5FD)
}

object StyleE {
    // Classic Anime Mobile Game Lobby HUD
    val HeroYellow = Color(0xFFFFE600)
    val CandyPink = Color(0xFFFF6BA8)
    val CandySky = Color(0xFF38BDF8)
    val CandyMint = Color(0xFF34D399)
    val CandyViolet = Color(0xFFA78BFA)
    val AlertRed = Color(0xFFEF4444)
    val InkBlack = Color(0xFF111827)
    val Cream = Color(0xFFFFFBF0)
}

object PixelConsolePalette {
    val BodyBlack = Color(0xFF090B11)
    val ConsoleMatte = Color(0xFF111520)
    val PanelDark = Color(0xFF161C2B)
    val PanelElevated = Color(0xFF1F273B)
    val ScreenVoid = Color(0xFF05070C)
    val PixelBlue = Color(0xFF38BDF8)
    val CobaltTrim = Color(0xFF2563EB)
    val PixelRed = Color(0xFFFF3355)
    val PixelYellow = Color(0xFFFFE600)
    val PixelGreen = Color(0xFF22C55E)
    val HairlineDark = Color(0xFF2B3550)
    val InkWhite = Color(0xFFF8FAFC)
    val InkMuted = Color(0xFF94A3B8)
    val PureBlack = Color(0xFF000000)
}

/**
 * 20dp x 20dp crisp graph-paper grid background for Style A (Y2K Retro OS).
 */
fun Modifier.retroGraphPaperBackground(
    baseColor: Color = StyleA.BgSky,
    lineColor: Color = StyleA.GridLineBlue,
    cellDp: Dp = 20.dp,
): Modifier =
    this
        .background(baseColor)
        .drawBehind {
            val step = cellDp.toPx()
            val stroke = 1.dp.toPx()
            var x = 0f
            while (x <= size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
                y += step
            }
        }

/**
 * Pixel-journal dotted notebook background for Style B.
 */
fun Modifier.pixelJournalBackground(
    baseColor: Color = StyleB.BgMist,
    dotColor: Color = StyleB.BorderSlate.copy(alpha = 0.22f),
    cellDp: Dp = 18.dp,
): Modifier =
    this
        .background(baseColor)
        .drawBehind {
            val step = cellDp.toPx()
            val r = 1.4.dp.toPx()
            var y = step * 0.5f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(dotColor, r, Offset(x, y))
                    x += step
                }
                y += step
            }
        }

/**
 * Diagonal hazard/street stripe texture for Style C (Neo-Brutalism).
 */
fun Modifier.neoBrutalStripeBackground(
    baseColor: Color = StyleC.BgCream,
    stripeColor: Color = Color(0x12000000),
    spacingDp: Dp = 18.dp,
): Modifier =
    this
        .background(baseColor)
        .drawBehind {
            val step = spacingDp.toPx()
            val w = 6.dp.toPx()
            var startX = -size.height
            while (startX < size.width + size.height) {
                drawLine(
                    color = stripeColor,
                    start = Offset(startX, 0f),
                    end = Offset(startX + size.height, size.height),
                    strokeWidth = w,
                )
                startX += step
            }
        }

/**
 * Dark Pop halftone dot matrix background for Style D.
 */
fun Modifier.darkPopHalftoneBackground(
    baseColor: Color = StyleD.BgDeep,
    dotColor: Color = StyleD.NeonPurple.copy(alpha = 0.20f),
    spacingDp: Dp = 18.dp,
): Modifier =
    this
        .background(baseColor)
        .drawBehind {
            val step = spacingDp.toPx()
            val r = 2.dp.toPx()
            var row = 0
            var y = step * 0.5f
            while (y < size.height) {
                val shift = if (row % 2 == 0) 0f else step * 0.5f
                var x = shift
                while (x < size.width) {
                    drawCircle(dotColor, r, Offset(x, y))
                    x += step
                }
                y += step
                row++
            }
        }

/**
 * Zero-blur solid hard offset shadow (classic comic / Y2K / Neo-Brutalism).
 */
fun Modifier.hardShadow(
    offsetX: Dp = 4.dp,
    offsetY: Dp = 4.dp,
    color: Color = StyleC.Black,
    cornerRadius: Dp = 12.dp,
): Modifier =
    drawBehind {
        if (offsetX.value == 0f && offsetY.value == 0f) return@drawBehind
        val cr = cornerRadius.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(offsetX.toPx(), offsetY.toPx()),
            size = size,
            cornerRadius = CornerRadius(cr, cr),
        )
    }

/**
 * Physical press-sink button with zero-blur hard shadow that collapses to (0, 0) on press.
 * Guarantees >= 48dp hit target and triggers crisp micro-vibration on tap.
 */
@Composable
fun TactileButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = StyleE.HeroYellow,
    contentColor: Color = StyleC.Black,
    borderColor: Color = StyleC.Black,
    shadowColor: Color = StyleC.Black,
    cornerRadius: Dp = 10.dp,
    borderWidth: Dp = 2.5.dp,
    shadowOffset: Dp = 4.dp,
    hapticMs: Long = 12L,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shift by animateDpAsState(
        targetValue = if (pressed && enabled) shadowOffset else 0.dp,
        animationSpec = tween(durationMillis = 55),
        label = "tactileShift",
    )
    val remainingShadow = (shadowOffset - shift).coerceAtLeast(0.dp)
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)

    Box(
        modifier =
            modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .offset(x = shift, y = shift)
                .hardShadow(
                    offsetX = remainingShadow,
                    offsetY = remainingShadow,
                    color = if (enabled) shadowColor else shadowColor.copy(alpha = 0.25f),
                    cornerRadius = cornerRadius,
                ).clip(shape)
                .background(bg)
                .border(BorderStroke(borderWidth, borderColor), shape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        if (hapticMs > 0L) triggerJuiceHaptic(context, hapticMs)
                        onClick()
                    },
                ).padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Convenience label + optional icon tactile button.
 */
@Composable
fun TactileLabelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = StyleE.HeroYellow,
    contentColor: Color = StyleC.Black,
    borderColor: Color = StyleC.Black,
    cornerRadius: Dp = 10.dp,
    shadowOffset: Dp = 4.dp,
    fontSizeSp: Float = 13f,
    badgeDot: Boolean = false,
    enabled: Boolean = true,
) {
    Box(modifier = modifier) {
        TactileButton(
            onClick = onClick,
            containerColor = containerColor,
            contentColor = contentColor,
            borderColor = borderColor,
            shadowColor = borderColor,
            cornerRadius = cornerRadius,
            shadowOffset = shadowOffset,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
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
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = text,
                    color = contentColor,
                    fontWeight = FontWeight.Black,
                    fontSize = fontSizeSp.sp,
                    maxLines = 1,
                )
            }
        }
        if (badgeDot) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-3).dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(StyleE.AlertRed)
                        .border(1.8.dp, StyleC.Black, CircleShape),
            )
        }
    }
}

/**
 * Style A: Y2K Retro OS / Cute Popup Window with colored title bar & 3 control buttons.
 */
@Composable
fun RetroWindowPanel(
    windowTitle: String,
    modifier: Modifier = Modifier,
    headerColor: Color = StyleA.HeaderPink,
    bodyColor: Color = StyleA.WindowBody,
    borderColor: Color = StyleA.BorderInk,
    shadowOffset: Dp = 4.dp,
    cornerRadius: Dp = 8.dp,
    onCloseClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier =
            modifier
                .hardShadow(
                    offsetX = shadowOffset,
                    offsetY = shadowOffset,
                    color = borderColor,
                    cornerRadius = cornerRadius,
                ).clip(shape)
                .background(bodyColor)
                .border(BorderStroke(2.5.dp, borderColor), shape),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .drawBehind {
                        drawLine(
                            color = borderColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = "★ $windowTitle",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                color = borderColor,
                modifier = Modifier.weight(1f),
            )
            RetroSquareDot(Color(0xFFFDE047), borderColor)
            RetroSquareDot(Color(0xFF6EE7B7), borderColor)
            if (onCloseClick != null) {
                Box(
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFFF6B8A))
                            .border(1.5.dp, borderColor, RoundedCornerShape(3.dp))
                            .clickable(onClick = onCloseClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", fontSize = 12.sp, fontWeight = FontWeight.Black, color = borderColor)
                }
            } else {
                RetroSquareDot(Color(0xFFFF6B8A), borderColor)
            }
        }
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
private fun RetroSquareDot(
    fill: Color,
    borderColor: Color,
) {
    Box(
        modifier =
            Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(fill)
                .border(1.5.dp, borderColor, RoundedCornerShape(2.dp)),
    )
}

/**
 * Style B: Healing Pixel Journal card with sharp/2dp corners & solid bottom border edge.
 */
@Composable
fun JournalNoteCard(
    modifier: Modifier = Modifier,
    bgColor: Color = StyleB.PaperWhite,
    borderColor: Color = StyleB.BorderSlate,
    tapeColor: Color? = StyleB.TapeYellow,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .hardShadow(offsetX = 0.dp, offsetY = 4.dp, color = borderColor, cornerRadius = 4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(bgColor)
                    .border(BorderStroke(2.dp, borderColor), RoundedCornerShape(4.dp))
                    .padding(contentPadding),
            content = content,
        )
        if (tapeColor != null) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-6).dp)
                        .size(width = 48.dp, height = 12.dp)
                        .rotate(-2f)
                        .background(tapeColor.copy(alpha = 0.88f))
                        .border(1.dp, borderColor.copy(alpha = 0.5f)),
            )
        }
    }
}

/**
 * Style C: Skewed high-contrast Neo-Brutal tag badge.
 */
@Composable
fun BrutalSkewTag(
    text: String,
    modifier: Modifier = Modifier,
    bgColor: Color = StyleC.AcidGreen,
    textColor: Color = StyleC.Black,
    skewDeg: Float = -10f,
) {
    Box(
        modifier =
            modifier
                .graphicsLayer {
                    rotationZ = -2f
                }.hardShadow(offsetX = 3.dp, offsetY = 3.dp, color = StyleC.Black, cornerRadius = 2.dp)
                .background(bgColor)
                .border(2.dp, StyleC.Black)
                .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 11.sp,
        )
    }
}

/**
 * Style D: Rotated neon magazine sticker title.
 */
@Composable
fun PopStickerBadge(
    text: String,
    modifier: Modifier = Modifier,
    bgColor: Color = StyleD.NeonYellow,
    textColor: Color = StyleD.BgDeep,
    rotationDeg: Float = -2f,
) {
    val borderScale by animateFloatAsState(1f, label = "popStatic")
    Box(
        modifier =
            modifier
                .graphicsLayer {
                    rotationZ = rotationDeg
                    scaleX = borderScale
                    scaleY = borderScale
                }.hardShadow(offsetX = 3.dp, offsetY = 3.dp, color = StyleD.NeonPurple, cornerRadius = 4.dp)
                .background(bgColor, RoundedCornerShape(4.dp))
                .border(2.dp, StyleC.Black, RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 12.sp,
            color = textColor,
        )
    }
}

/**
 * Style E: Compact candy HUD resource capsule for the lobby top status bar.
 */
@Composable
fun CandyHudPill(
    valueText: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    bgColor: Color = StyleE.Cream,
    onPlusClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier =
            modifier
                .hardShadow(offsetX = 2.dp, offsetY = 3.dp, color = StyleE.InkBlack, cornerRadius = 999.dp)
                .clip(shape)
                .background(bgColor)
                .border(2.dp, StyleE.InkBlack, shape)
                .padding(start = 8.dp, end = if (onPlusClick != null) 4.dp else 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Text(
            text = valueText,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 12.sp,
            color = StyleE.InkBlack,
        )
        if (onPlusClick != null) {
            Box(
                modifier =
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(StyleE.HeroYellow)
                        .border(1.5.dp, StyleE.InkBlack, CircleShape)
                        .clickable(onClick = onPlusClick),
                contentAlignment = Alignment.Center,
            ) {
                Text("+", fontWeight = FontWeight.Black, fontSize = 13.sp, color = StyleE.InkBlack)
            }
        }
    }
}

/**
 * Matte-black retro pixel console backdrop with fine dark CRT scanlines & faint arcade corner grid.
 */
fun Modifier.pixelConsoleBackground(
    baseColor: Color = PixelConsolePalette.BodyBlack,
    gridColor: Color = PixelConsolePalette.HairlineDark.copy(alpha = 0.24f),
    cellDp: Dp = 18.dp,
): Modifier =
    this
        .background(baseColor)
        .drawBehind {
            val step = cellDp.toPx()
            val stroke = 1.dp.toPx()
            var x = 0f
            while (x <= size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
                y += step
            }
        }

/**
 * Crisp 3-color retro arcade decorative trim bar (Electric Blue / Crimson Red / Arcade Yellow).
 */
@Composable
fun PixelTriColorBar(
    modifier: Modifier = Modifier,
    heightDp: Dp = 3.dp,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(heightDp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(modifier = Modifier.weight(1f).height(heightDp).background(PixelConsolePalette.PixelBlue))
        Box(modifier = Modifier.weight(1f).height(heightDp).background(PixelConsolePalette.PixelRed))
        Box(modifier = Modifier.weight(1f).height(heightDp).background(PixelConsolePalette.PixelYellow))
    }
}

/**
 * Matte-black retro console panel with crisp colored bezel border and hard pixel shadow.
 */
@Composable
fun PixelConsolePanel(
    modifier: Modifier = Modifier,
    borderColor: Color = PixelConsolePalette.PixelBlue,
    bodyColor: Color = PixelConsolePalette.PanelDark,
    cornerRadius: Dp = 6.dp,
    shadowOffset: Dp = 3.dp,
    showTriColorTrim: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(10.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier =
            modifier
                .hardShadow(
                    offsetX = shadowOffset,
                    offsetY = shadowOffset,
                    color = PixelConsolePalette.PureBlack,
                    cornerRadius = cornerRadius,
                ).clip(shape)
                .background(bodyColor)
                .border(BorderStroke(1.8.dp, borderColor), shape),
    ) {
        if (showTriColorTrim) {
            PixelTriColorBar(heightDp = 3.dp)
        }
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

