package com.spektrafilm.app.ui.components

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CardSurface = Color(0xFF1C1C1E)
private val CardSurfaceDeep = Color(0xFF121214)
private val CardSurfaceSelected = Color(0xFF24201A)
private val CardBorderUnselected = Color(0x2AFFFFFF)
private val CardAccent = Color(0xFFF5A623)
private val CardAccentBright = Color(0xFFFFD60A)
private val CardTextPrimary = Color(0xFFF5F5F7)
private val CardTextSecondary = Color(0xFF98989F)
private val CardTextSubtleOnScrim = Color(0xFFC8C8CE)
private val CardPillGlass = Color(0xAD121215)
private val CardPillBorder = Color(0x28FFFFFF)

private val FilmThumbShape = RoundedCornerShape(12.dp)
private val StyleCardShape = RoundedCornerShape(14.dp)
private val FramePreviewShape = RoundedCornerShape(12.dp)
private val MicroPillShape = RoundedCornerShape(6.dp)

private val ArchivalWhite = Color(0xFFF3F1EC)
private val InstantIvory = Color(0xFFF1EFE8)
private val FilmRebateDark = Color(0xFF161412)
private val FilmRebateStroke = Color(0x38D8C29A)
private val FilmSprocketHole = Color(0xFF070708)
private val FilmEdgeInk = Color(0xAAD8C29A)
private val PhotoApertureTop = Color(0xFF3E424C)
private val PhotoApertureBottom = Color(0xFF23252B)
private val PhotoHorizonTint = Color(0x33F5A623)

/**
 * Compact 76×92dp vertical card for selecting a film stock emulsion.
 *
 * Displays a rounded 12dp live preview thumbnail (or a film-canister vector placeholder + ISO
 * badge while loading), a crisp 2dp amber selection border with spring press/selection scale,
 * and a single-line stock label underneath.
 */
@Composable
fun FilmStockCard(
    name: String,
    isoBadge: String,
    kindTag: String,
    thumb: Bitmap?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.94f
            selected -> 1.03f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "filmCardScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) CardAccent else CardBorderUnselected,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "filmCardBorder",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) CardTextPrimary else CardTextSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "filmCardLabel",
    )

    val imageBitmap = remember(thumb) {
        if (thumb != null && !thumb.isRecycled) thumb.asImageBitmap() else null
    }

    Column(
        modifier = modifier
            .size(width = 76.dp, height = 92.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 68.dp)
                .clip(FilmThumbShape)
                .background(CardSurface)
                .border(
                    width = if (selected) 2.dp else 0.75.dp,
                    color = borderColor,
                    shape = FilmThumbShape,
                ),
        ) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Subtle bottom scrim so kindTag micro-label stays legible over bright photos.
                if (kindTag.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color(0xB8000000),
                                ),
                            ),
                    )
                }
            } else {
                // Minimalist darkroom film canister schematic while thumbnail is loading.
                FilmCanisterPlaceholder(
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // ISO micro-badge (top-right).
            if (isoBadge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(MicroPillShape)
                        .background(CardPillGlass)
                        .border(0.5.dp, CardPillBorder, MicroPillShape)
                        .padding(horizontal = 4.5.dp, vertical = 1.5.dp),
                ) {
                    BasicText(
                        text = isoBadge,
                        style = TextStyle(
                            color = if (selected) CardAccentBright else CardTextPrimary,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            // Emulsion kind tag (bottom-left).
            if (kindTag.isNotBlank()) {
                BasicText(
                    text = kindTag,
                    style = TextStyle(
                        color = CardTextSubtleOnScrim,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        BasicText(
            text = name,
            style = TextStyle(
                color = labelColor,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 1.dp),
        )
    }
}

/**
 * Rich 88×108dp visual card for curated brand style filters and user-saved darkroom recipes.
 *
 * Renders a rounded 14dp preview thumbnail with a bottom contrast scrim, a top-left brand pill
 * featuring an [accentColor] dot, an optional custom recipe badge, crisp filter name & subtitle,
 * amber selection border, and [combinedClickable] long-press support for custom recipe management.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StyleFilterCard(
    name: String,
    subtitle: String,
    brandLabel: String,
    accentColor: Color,
    thumb: Bitmap?,
    selected: Boolean,
    isCustom: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.95f
            selected -> 1.03f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "styleCardScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) CardAccent else CardBorderUnselected,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "styleCardBorder",
    )
    val titleColor by animateColorAsState(
        targetValue = if (selected) CardAccentBright else CardTextPrimary,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "styleCardTitle",
    )

    val imageBitmap = remember(thumb) {
        if (thumb != null && !thumb.isRecycled) thumb.asImageBitmap() else null
    }

    Box(
        modifier = modifier
            .size(width = 88.dp, height = 108.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(StyleCardShape)
            .background(CardSurface)
            .border(
                width = if (selected) 2.dp else 0.75.dp,
                color = borderColor,
                shape = StyleCardShape,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
                onLongClick = onLongClick?.let { callback ->
                    {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        callback()
                    }
                },
            ),
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Atmospheric tinted darkroom placeholder before photo/thumbnail is ready.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to accentColor.copy(alpha = 0.28f),
                            0.55f to CardSurface,
                            1.0f to CardSurfaceDeep,
                        ),
                    ),
            )
        }

        // Smooth bottom contrast scrim so filter name & subtitle read crisply over any photo.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color(0x9E0A0A0C),
                        1.0f to Color(0xEB08080A),
                    ),
                ),
        )

        // Top row: compact frosted brand badge (with accent dot) + optional custom marker.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (brandLabel.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(MicroPillShape)
                        .background(CardPillGlass)
                        .border(0.5.dp, CardPillBorder, MicroPillShape)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                    Spacer(modifier = Modifier.width(3.5.dp))
                    BasicText(
                        text = brandLabel,
                        style = TextStyle(
                            color = CardTextPrimary,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            if (isCustom) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(CardAccent)
                        .border(1.dp, Color(0xCC000000), CircleShape),
                )
            }
        }

        // Bottom overlay: crisp filter title & short subtitle.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 7.dp, vertical = 6.dp),
        ) {
            BasicText(
                text = name,
                style = TextStyle(
                    color = titleColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 13.5.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                BasicText(
                    text = subtitle,
                    style = TextStyle(
                        color = CardTextSubtleOnScrim,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 11.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Compact 68×78dp frame selector card that draws a bespoke vector schematic of each border style
 * (`none`, `white`, `film35` with sprocket perforations, `film120` medium-format rebate, and
 * `instant` polaroid proportion) in Canvas.
 */
@Composable
fun FrameStyleCard(
    styleId: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.94f
            selected -> 1.04f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "frameCardScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) CardAccent else CardBorderUnselected,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "frameCardBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) CardSurfaceSelected else CardSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "frameCardBg",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) CardTextPrimary else CardTextSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "frameCardLabel",
    )

    Column(
        modifier = modifier
            .size(width = 68.dp, height = 78.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 68.dp, height = 54.dp)
                .clip(FramePreviewShape)
                .background(bgColor)
                .border(
                    width = if (selected) 2.dp else 0.75.dp,
                    color = borderColor,
                    shape = FramePreviewShape,
                )
                .padding(7.dp)
                .drawWithCache {
                    val photoBrush = Brush.verticalGradient(
                        0f to PhotoApertureTop,
                        1f to PhotoApertureBottom,
                    )
                    val dashedStroke = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()),
                            0f,
                        ),
                    )
                    val hairlineStroke = Stroke(width = 0.75.dp.toPx())
                    val cornerRadiusSm = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    val cornerRadiusXs = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    val bracketLen = 5.dp.toPx()
                    val bracketStroke = 1.3.dp.toPx()

                    onDrawBehind {
                        when (styleId) {
                            "none" -> drawNoneSchematic(
                                photoBrush = photoBrush,
                                dashedStroke = dashedStroke,
                                cornerRadius = cornerRadiusSm,
                                bracketLen = bracketLen,
                                bracketStroke = bracketStroke,
                                accentTint = if (selected) CardAccent else Color(0x88F5F5F7),
                            )
                            "white" -> drawWhiteBorderSchematic(
                                photoBrush = photoBrush,
                                outerRadius = cornerRadiusSm,
                                innerRadius = cornerRadiusXs,
                            )
                            "film35" -> drawFilm35Schematic(
                                photoBrush = photoBrush,
                                hairlineStroke = hairlineStroke,
                                outerRadius = cornerRadiusSm,
                                innerRadius = cornerRadiusXs,
                            )
                            "film120" -> drawFilm120Schematic(
                                photoBrush = photoBrush,
                                hairlineStroke = hairlineStroke,
                                outerRadius = cornerRadiusSm,
                                innerRadius = cornerRadiusXs,
                            )
                            "instant" -> drawInstantSchematic(
                                photoBrush = photoBrush,
                                outerRadius = cornerRadiusSm,
                                innerRadius = cornerRadiusXs,
                            )
                            else -> drawWhiteBorderSchematic(
                                photoBrush = photoBrush,
                                outerRadius = cornerRadiusSm,
                                innerRadius = cornerRadiusXs,
                            )
                        }
                    }
                },
        )

        Spacer(modifier = Modifier.height(5.dp))

        BasicText(
            text = label,
            style = TextStyle(
                color = labelColor,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Minimalist darkroom film canister vector drawn while thumbnails load. */
@Composable
private fun FilmCanisterPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.drawWithCache {
            val bgBrush = Brush.verticalGradient(
                0f to Color(0xFF262629),
                1f to Color(0xFF161618),
            )
            val canisterBrush = Brush.horizontalGradient(
                0f to Color(0xFF2C2C30),
                0.35f to Color(0xFF3E3E44),
                1f to Color(0xFF242428),
            )
            val leaderColor = Color(0xFF2B2722)
            val capColor = Color(0xFF4C4C52)
            val stripeColor = CardAccent.copy(alpha = 0.55f)
            val holeColor = Color(0xFF161618)

            val rMd = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            val rSm = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            val rXs = CornerRadius(0.8.dp.toPx(), 0.8.dp.toPx())

            onDrawBehind {
                drawRect(brush = bgBrush)

                val cx = size.width * 0.44f
                val cy = size.height * 0.54f
                val bodyW = size.width * 0.30f
                val bodyH = size.height * 0.52f
                val bodyLeft = cx - bodyW * 0.5f
                val bodyTop = cy - bodyH * 0.5f

                // Film leader tongue extending to the right with tiny sprockets.
                val tongueX = bodyLeft + bodyW - 1.dp.toPx()
                val tongueW = size.width * 0.28f
                val tongueH = bodyH * 0.72f
                val tongueTop = cy - tongueH * 0.5f
                drawRoundRect(
                    color = leaderColor,
                    topLeft = Offset(tongueX, tongueTop),
                    size = Size(tongueW, tongueH),
                    cornerRadius = rSm,
                )
                val holeW = 2.6.dp.toPx()
                val holeH = 1.8.dp.toPx()
                val holeGap = 4.6.dp.toPx()
                var hx = tongueX + 3.dp.toPx()
                while (hx + holeW <= tongueX + tongueW - 2.dp.toPx()) {
                    drawRoundRect(
                        color = holeColor,
                        topLeft = Offset(hx, tongueTop + 2.dp.toPx()),
                        size = Size(holeW, holeH),
                        cornerRadius = rXs,
                    )
                    drawRoundRect(
                        color = holeColor,
                        topLeft = Offset(hx, tongueTop + tongueH - 2.dp.toPx() - holeH),
                        size = Size(holeW, holeH),
                        cornerRadius = rXs,
                    )
                    hx += holeGap
                }

                // Spool knob at top of canister.
                val spoolW = bodyW * 0.44f
                val spoolH = 3.5.dp.toPx()
                drawRoundRect(
                    color = capColor,
                    topLeft = Offset(cx - spoolW * 0.5f, bodyTop - spoolH + 0.5.dp.toPx()),
                    size = Size(spoolW, spoolH),
                    cornerRadius = rXs,
                )

                // Metallic film canister cylinder + warm amber label band.
                drawRoundRect(
                    brush = canisterBrush,
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = rMd,
                )
                drawRect(
                    color = stripeColor,
                    topLeft = Offset(bodyLeft, bodyTop + bodyH * 0.24f),
                    size = Size(bodyW, bodyH * 0.22f),
                )
                // Top and bottom end caps.
                drawRoundRect(
                    color = capColor,
                    topLeft = Offset(bodyLeft - 0.8.dp.toPx(), bodyTop),
                    size = Size(bodyW + 1.6.dp.toPx(), 2.4.dp.toPx()),
                    cornerRadius = rXs,
                )
                drawRoundRect(
                    color = capColor,
                    topLeft = Offset(bodyLeft - 0.8.dp.toPx(), bodyTop + bodyH - 2.4.dp.toPx()),
                    size = Size(bodyW + 1.6.dp.toPx(), 2.4.dp.toPx()),
                    cornerRadius = rXs,
                )
            }
        },
    )
}

private fun DrawScope.drawPhotoPreviewWindow(
    topLeft: Offset,
    rectSize: Size,
    photoBrush: Brush,
    cornerRadius: CornerRadius,
) {
    drawRoundRect(
        brush = photoBrush,
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = cornerRadius,
    )
    // Minimal horizon highlight bar to suggest a framed photograph inside the aperture.
    val horizonY = topLeft.y + rectSize.height * 0.66f
    drawLine(
        color = PhotoHorizonTint,
        start = Offset(topLeft.x + rectSize.width * 0.14f, horizonY),
        end = Offset(topLeft.x + rectSize.width * 0.86f, horizonY),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawNoneSchematic(
    photoBrush: Brush,
    dashedStroke: Stroke,
    cornerRadius: CornerRadius,
    bracketLen: Float,
    bracketStroke: Float,
    accentTint: Color,
) {
    val inset = 2.dp.toPx()
    val rectW = size.width - inset * 2f
    val rectH = size.height - inset * 2f
    val topLeft = Offset(inset, inset)
    val rectSize = Size(rectW, rectH)

    drawPhotoPreviewWindow(topLeft, rectSize, photoBrush, cornerRadius)
    drawRoundRect(
        color = Color(0x45FFFFFF),
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = cornerRadius,
        style = dashedStroke,
    )

    // Minimalist viewfinder corner brackets indicating borderless full-bleed photo.
    val l = inset
    val t = inset
    val r = size.width - inset
    val b = size.height - inset
    drawLine(accentTint, Offset(l, t + bracketLen), Offset(l, t), bracketStroke, StrokeCap.Round)
    drawLine(accentTint, Offset(l, t), Offset(l + bracketLen, t), bracketStroke, StrokeCap.Round)
    drawLine(accentTint, Offset(r - bracketLen, t), Offset(r, t), bracketStroke, StrokeCap.Round)
    drawLine(accentTint, Offset(r, t), Offset(r, t + bracketLen), bracketStroke, StrokeCap.Round)
    drawLine(accentTint, Offset(l, b - bracketLen), Offset(l, b), bracketStroke, StrokeCap.Round)
    drawLine(accentTint, Offset(l, b), Offset(l + bracketLen, b), bracketStroke, StrokeCap.Round)
    drawLine(accentTint, Offset(r - bracketLen, b), Offset(r, b), bracketStroke, StrokeCap.Round)
    drawLine(accentTint, Offset(r, b), Offset(r, b - bracketLen), bracketStroke, StrokeCap.Round)
}

private fun DrawScope.drawWhiteBorderSchematic(
    photoBrush: Brush,
    outerRadius: CornerRadius,
    innerRadius: CornerRadius,
) {
    val padX = 3.dp.toPx()
    val padY = 1.5.dp.toPx()
    val cardW = size.width - padX * 2f
    val cardH = size.height - padY * 2f
    drawRoundRect(
        color = ArchivalWhite,
        topLeft = Offset(padX, padY),
        size = Size(cardW, cardH),
        cornerRadius = outerRadius,
    )
    val margin = 4.5.dp.toPx()
    drawPhotoPreviewWindow(
        topLeft = Offset(padX + margin, padY + margin),
        rectSize = Size((cardW - margin * 2f).coerceAtLeast(4f), (cardH - margin * 2f).coerceAtLeast(4f)),
        photoBrush = photoBrush,
        cornerRadius = innerRadius,
    )
}

private fun DrawScope.drawFilm35Schematic(
    photoBrush: Brush,
    hairlineStroke: Stroke,
    outerRadius: CornerRadius,
    innerRadius: CornerRadius,
) {
    val padX = 1.dp.toPx()
    val padY = 1.5.dp.toPx()
    val stripW = size.width - padX * 2f
    val stripH = size.height - padY * 2f

    // Dark 35mm film base with subtle warm edge hairline.
    drawRoundRect(
        color = FilmRebateDark,
        topLeft = Offset(padX, padY),
        size = Size(stripW, stripH),
        cornerRadius = outerRadius,
    )
    drawRoundRect(
        color = FilmRebateStroke,
        topLeft = Offset(padX, padY),
        size = Size(stripW, stripH),
        cornerRadius = outerRadius,
        style = hairlineStroke,
    )

    // 5 crisp rounded sprocket holes along both top and bottom rebates.
    val rebateH = stripH * 0.22f
    val holeCount = 5
    val holeW = 3.6.dp.toPx()
    val holeH = (rebateH * 0.56f).coerceAtLeast(2.2.dp.toPx())
    val holeYTop = padY + (rebateH - holeH) * 0.5f
    val holeYBot = padY + stripH - rebateH + (rebateH - holeH) * 0.5f
    val usableW = stripW - 6.dp.toPx()
    val stepX = if (holeCount > 1) (usableW - holeW) / (holeCount - 1) else 0f
    val startX = padX + 3.dp.toPx()
    val holeRadius = CornerRadius(0.9.dp.toPx(), 0.9.dp.toPx())

    for (i in 0 until holeCount) {
        val hx = startX + i * stepX
        drawRoundRect(
            color = FilmSprocketHole,
            topLeft = Offset(hx, holeYTop),
            size = Size(holeW, holeH),
            cornerRadius = holeRadius,
        )
        drawRoundRect(
            color = FilmRebateStroke,
            topLeft = Offset(hx, holeYTop),
            size = Size(holeW, holeH),
            cornerRadius = holeRadius,
            style = hairlineStroke,
        )
        drawRoundRect(
            color = FilmSprocketHole,
            topLeft = Offset(hx, holeYBot),
            size = Size(holeW, holeH),
            cornerRadius = holeRadius,
        )
        drawRoundRect(
            color = FilmRebateStroke,
            topLeft = Offset(hx, holeYBot),
            size = Size(holeW, holeH),
            cornerRadius = holeRadius,
            style = hairlineStroke,
        )
    }

    // Centered 3:2 inner photo frame between sprocket tracks.
    val sideGap = 3.5.dp.toPx()
    drawPhotoPreviewWindow(
        topLeft = Offset(padX + sideGap, padY + rebateH + 1.dp.toPx()),
        rectSize = Size(
            (stripW - sideGap * 2f).coerceAtLeast(4f),
            (stripH - rebateH * 2f - 2.dp.toPx()).coerceAtLeast(4f),
        ),
        photoBrush = photoBrush,
        cornerRadius = innerRadius,
    )
}

private fun DrawScope.drawFilm120Schematic(
    photoBrush: Brush,
    hairlineStroke: Stroke,
    outerRadius: CornerRadius,
    innerRadius: CornerRadius,
) {
    // Medium-format 120 film: cleaner, taller frame with no sprocket holes & subtle amber edge ticks.
    val padX = 5.dp.toPx()
    val padY = 1.dp.toPx()
    val stripW = size.width - padX * 2f
    val stripH = size.height - padY * 2f

    drawRoundRect(
        color = FilmRebateDark,
        topLeft = Offset(padX, padY),
        size = Size(stripW, stripH),
        cornerRadius = outerRadius,
    )
    drawRoundRect(
        color = FilmRebateStroke,
        topLeft = Offset(padX, padY),
        size = Size(stripW, stripH),
        cornerRadius = outerRadius,
        style = hairlineStroke,
    )

    val topBottomRebate = 5.5.dp.toPx()
    val sideRebate = 3.5.dp.toPx()
    drawPhotoPreviewWindow(
        topLeft = Offset(padX + sideRebate, padY + topBottomRebate),
        rectSize = Size(
            (stripW - sideRebate * 2f).coerceAtLeast(4f),
            (stripH - topBottomRebate * 2f).coerceAtLeast(4f),
        ),
        photoBrush = photoBrush,
        cornerRadius = innerRadius,
    )

    // Tiny warm amber rebate edge markings (representing 120 film stock + frame number).
    val inkStroke = 1.1.dp.toPx()
    val topInkY = padY + topBottomRebate * 0.5f
    val botInkY = padY + stripH - topBottomRebate * 0.5f
    drawLine(
        color = FilmEdgeInk,
        start = Offset(padX + sideRebate + 1.dp.toPx(), topInkY),
        end = Offset(padX + sideRebate + 5.dp.toPx(), topInkY),
        strokeWidth = inkStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = FilmEdgeInk,
        start = Offset(padX + stripW - sideRebate - 8.dp.toPx(), topInkY),
        end = Offset(padX + stripW - sideRebate - 1.dp.toPx(), topInkY),
        strokeWidth = inkStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = FilmEdgeInk,
        start = Offset(padX + sideRebate + 1.dp.toPx(), botInkY),
        end = Offset(padX + sideRebate + 11.dp.toPx(), botInkY),
        strokeWidth = inkStroke,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawInstantSchematic(
    photoBrush: Brush,
    outerRadius: CornerRadius,
    innerRadius: CornerRadius,
) {
    // Classic Polaroid / instant proportion: centered portrait card with generous signature bottom chin.
    val cardH = size.height
    val cardW = (cardH * 0.84f).coerceAtMost(size.width - 4.dp.toPx())
    val left = (size.width - cardW) * 0.5f
    val top = 0f

    drawRoundRect(
        color = InstantIvory,
        topLeft = Offset(left, top),
        size = Size(cardW, cardH),
        cornerRadius = outerRadius,
    )

    val sideMargin = 3.2.dp.toPx()
    val topMargin = 3.2.dp.toPx()
    val bottomChin = cardH * 0.25f
    val apertureW = (cardW - sideMargin * 2f).coerceAtLeast(4f)
    val apertureH = (cardH - topMargin - bottomChin).coerceAtLeast(4f)

    drawPhotoPreviewWindow(
        topLeft = Offset(left + sideMargin, top + topMargin),
        rectSize = Size(apertureW, apertureH),
        photoBrush = photoBrush,
        cornerRadius = innerRadius,
    )
}
