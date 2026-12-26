package com.spektrafilm.app.ui.theme

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Apple iOS Photos / Pro Camera inspired OLED darkroom color system.
 * Pure Compose UI Graphics — zero Material3 dependencies.
 */
object DarkroomColors {
    val CanvasBlack = Color(0xFF000000)
    val PanelBg = Color(0xFF0D0D0F)
    val SurfaceElevated = Color(0xFF141416)
    val SheetBg = Color(0xFF161618)
    val Surface1 = Color(0xFF1C1C1E)
    val Surface2 = Color(0xFF2C2C2E)
    val Surface3 = Color(0xFF3A3A3C)

    val GlassFill = Color(0xB818181B)
    val GlassBorder = Color(0x2AFFFFFF)
    val GlassHighlight = Color(0x1AFFFFFF)
    val Separator = Color(0x1FFFFFFF)
    val Scrim = Color(0x99000000)

    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF98989F)
    val TextTertiary = Color(0xFF636366)

    val Accent = Color(0xFFF5A623)
    val AccentYellow = Color(0xFFFFD60A)
    val AccentDim = Color(0x33F5A623)
    val AccentOnFill = Color(0xFF0A0A0C)

    val Danger = Color(0xFFFF453A)
    val Success = Color(0xFF30D158)
}

/**
 * Shared interruptible spring physics matching Apple's fluid darkroom feel.
 */
object DarkroomMotion {
    val PressSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )
    val StandardSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
    val ColorSpring = spring<Color>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
}

/**
 * Crisp Apple-style typographic hierarchy with tabular numerals (`tnum`) for
 * zero-jitter numeric readouts.
 */
object DarkroomTypography {
    val HeroTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.3).sp,
        color = DarkroomColors.TextPrimary,
    )

    val Title = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
        color = DarkroomColors.TextPrimary,
    )

    val Subtitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.1).sp,
        color = DarkroomColors.TextSecondary,
    )

    val Label = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp,
        color = DarkroomColors.TextPrimary,
    )

    val Caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        color = DarkroomColors.TextSecondary,
    )

    val Micro = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.25.sp,
        color = DarkroomColors.TextSecondary,
    )

    val TabularValue = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
        color = DarkroomColors.TextPrimary,
    )

    val TabularSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
        color = DarkroomColors.TextPrimary,
    )
}

val LocalDarkroomContentColor = compositionLocalOf { DarkroomColors.TextPrimary }

/**
 * Lightweight root theme wrapper establishing darkroom content color context.
 */
@Composable
fun DarkroomTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDarkroomContentColor provides DarkroomColors.TextPrimary) {
        content()
    }
}

/**
 * Pure Foundation icon renderer (no Material/Material3 dependency).
 */
@Composable
fun DarkroomIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalDarkroomContentColor.current,
    size: Dp = 20.dp,
) {
    Image(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}

/**
 * Frosted dark glass pill button with Apple-style tactile press scale (0.94f),
 * 0.5dp specular hairline border, and optional accent / destructive / disabled states.
 */
@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    hapticFeedback: Boolean = true,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "glassPillScale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.38f,
        animationSpec = DarkroomMotion.StandardSpring,
        label = "glassPillAlpha",
    )

    val targetFill = when {
        accent -> if (pressed && enabled) Color(0xFFE0951B) else DarkroomColors.Accent
        destructive -> if (pressed && enabled) Color(0x38FF453A) else Color(0x24FF453A)
        else -> if (pressed && enabled) Color(0xD626262A) else DarkroomColors.GlassFill
    }
    val fillColor by animateColorAsState(
        targetValue = targetFill,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "glassPillFill",
    )

    val targetInk = when {
        accent -> DarkroomColors.AccentOnFill
        destructive -> DarkroomColors.Danger
        else -> DarkroomColors.TextPrimary
    }
    val inkColor by animateColorAsState(
        targetValue = targetInk,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "glassPillInk",
    )

    val borderBrush = remember(accent, destructive) {
        when {
            accent -> Brush.verticalGradient(
                listOf(Color(0x55FFFFFF), Color(0x00FFFFFF)),
            )
            destructive -> Brush.verticalGradient(
                listOf(Color(0x66FF453A), Color(0x26FF453A)),
            )
            else -> Brush.verticalGradient(
                listOf(DarkroomColors.GlassBorder, Color(0x0DFFFFFF)),
            )
        }
    }

    val padding = if (compact) {
        PaddingValues(horizontal = 11.dp, vertical = 6.dp)
    } else {
        PaddingValues(horizontal = 15.dp, vertical = 8.dp)
    }
    val minHeight = if (compact) 30.dp else 36.dp
    val textStyle = (if (compact) DarkroomTypography.Caption else DarkroomTypography.Label).copy(
        fontWeight = FontWeight.SemiBold,
        color = inkColor,
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            }
            .defaultMinSize(minHeight = minHeight)
            .clip(CircleShape)
            .background(fillColor, CircleShape)
            .border(width = 0.5.dp, brush = borderBrush, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticFeedback) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    onClick()
                },
            )
            .padding(padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            DarkroomIcon(
                imageVector = icon,
                contentDescription = null,
                tint = inkColor,
                size = if (compact) 14.dp else 16.dp,
            )
            if (text.isNotEmpty()) {
                Spacer(Modifier.width(if (compact) 5.dp else 6.dp))
            }
        }
        if (text.isNotEmpty()) {
            BasicText(
                text = text,
                style = textStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Circular frosted dark glass icon button with tactile spring press (0.94f),
 * specular 0.5dp rim highlight, and active/accent/disabled states.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    active: Boolean = false,
    accent: Boolean = false,
    enabled: Boolean = true,
    hapticFeedback: Boolean = true,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "glassIconScale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.34f,
        animationSpec = DarkroomMotion.StandardSpring,
        label = "glassIconAlpha",
    )

    val targetFill = when {
        accent -> if (pressed && enabled) Color(0xFFE0951B) else DarkroomColors.Accent
        active -> if (pressed && enabled) Color(0x4DF5A623) else DarkroomColors.AccentDim
        else -> if (pressed && enabled) Color(0xD628282C) else DarkroomColors.GlassFill
    }
    val fillColor by animateColorAsState(
        targetValue = targetFill,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "glassIconFill",
    )

    val targetTint = when {
        accent -> DarkroomColors.AccentOnFill
        active -> DarkroomColors.Accent
        else -> DarkroomColors.TextPrimary
    }
    val tintColor by animateColorAsState(
        targetValue = targetTint,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "glassIconTint",
    )

    val borderBrush = remember(active, accent) {
        when {
            accent -> Brush.verticalGradient(
                listOf(Color(0x55FFFFFF), Color(0x00FFFFFF)),
            )
            active -> Brush.verticalGradient(
                listOf(Color(0x88F5A623), Color(0x33F5A623)),
            )
            else -> Brush.verticalGradient(
                listOf(DarkroomColors.GlassBorder, Color(0x0DFFFFFF)),
            )
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            }
            .clip(CircleShape)
            .background(fillColor, CircleShape)
            .border(width = 0.5.dp, brush = borderBrush, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (hapticFeedback) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        DarkroomIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tintColor,
            size = iconSize,
        )
    }
}

/**
 * Crisp iOS-style pill toggle switch with spring thumb glide, subtle press stretch,
 * soft thumb elevation shadow, and haptic click feedback.
 */
@Composable
fun DarkroomSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeTrackColor: Color = DarkroomColors.Success,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = DarkroomMotion.StandardSpring,
        label = "switchThumbProgress",
    )
    val pressStretch by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "switchThumbStretch",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeTrackColor else DarkroomColors.Surface3,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "switchTrackColor",
    )
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.4f,
        animationSpec = DarkroomMotion.StandardSpring,
        label = "switchAlpha",
    )

    Canvas(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { next ->
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onCheckedChange(next)
                },
            ),
    ) {
        val trackRadius = size.height / 2f
        val inset = 2.dp.toPx()
        val thumbHeight = size.height - inset * 2f
        val stretchPx = 3.5.dp.toPx() * pressStretch
        val thumbWidth = thumbHeight + stretchPx

        // Track fill
        drawRoundRect(
            color = trackColor,
            cornerRadius = CornerRadius(trackRadius, trackRadius),
        )

        // Hairline rim on inactive track so it reads sharply on pure dark surfaces
        if (!checked || thumbProgress < 0.98f) {
            drawRoundRect(
                color = Color(0x18FFFFFF).copy(alpha = 0.10f * (1f - thumbProgress)),
                topLeft = Offset(0.5f, 0.5f),
                size = Size(size.width - 1f, size.height - 1f),
                cornerRadius = CornerRadius(trackRadius, trackRadius),
                style = Stroke(width = 0.75.dp.toPx()),
            )
        }

        // Thumb travels smoothly from left inset to right inset
        val travel = size.width - inset * 2f - thumbWidth
        val thumbLeft = inset + travel * thumbProgress
        val thumbRadius = thumbHeight / 2f

        // Subtle multi-ring drop shadow under thumb
        drawRoundRect(
            color = Color(0x28000000),
            topLeft = Offset(thumbLeft, inset + 1.5.dp.toPx()),
            size = Size(thumbWidth, thumbHeight),
            cornerRadius = CornerRadius(thumbRadius, thumbRadius),
        )
        drawRoundRect(
            color = Color(0x14000000),
            topLeft = Offset(thumbLeft - 0.5.dp.toPx(), inset + 0.5.dp.toPx()),
            size = Size(thumbWidth + 1.dp.toPx(), thumbHeight + 1.5.dp.toPx()),
            cornerRadius = CornerRadius(thumbRadius, thumbRadius),
        )

        // Crisp white pill thumb
        drawRoundRect(
            color = Color(0xFFFFFFFF),
            topLeft = Offset(thumbLeft, inset),
            size = Size(thumbWidth, thumbHeight),
            cornerRadius = CornerRadius(thumbRadius, thumbRadius),
        )
    }
}
