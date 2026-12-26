package com.spektrafilm.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sign

private val DialFillDefault = Color(0xFF2C2C2E)
private val DialFillSelected = Color(0xFF343438)
private val DialFillBypassed = Color(0xFF1C1C1E)
private val DialRingDefault = Color(0xFF48484A)
private val DialRingSelected = Color(0xFFB4B4BC)
private val DialRingModifiedTrack = Color(0xFF56472E)
private val DialRingBypassed = Color(0xFF3A3A3C)
private val DialAccent = Color(0xFFF5A623)
private val DialAccentBright = Color(0xFFFFD60A)
private val DialTextPrimary = Color(0xFFF5F5F7)
private val DialTextSecondary = Color(0xFF98989F)
private val DialTextDim = Color(0xFF636366)
private val DialIconDefault = Color(0xFFD6D6DC)
private val DialSlashColor = Color(0xCC98989F)

/**
 * Apple Photos-inspired 52dp circular parameter dial button.
 *
 * Displays an animated amber-gold arc from 12 o'clock when [modified] and active (clockwise for
 * positive [normalizedProgress], counter-clockwise for negative, or a full 360° ring for
 * toggles/choices). Shows [shortValue] inside the dial when modified and active, or a dimmed ring
 * with a diagonal strikethrough and preserved-value indicator dot when [bypassed].
 */
@Composable
fun CircularDial(
    label: String,
    icon: ImageVector,
    shortValue: String?,
    normalizedProgress: Float,
    selected: Boolean,
    modified: Boolean,
    bypassed: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val targetScale = when {
        !enabled -> 1f
        pressed -> 0.93f
        selected -> 1.06f
        else -> 1f
    }
    val dialScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "dialScale",
    )

    val containerAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.35f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "dialEnabledAlpha",
    )

    // Compute signed sweep angle in degrees (-360..360) starting from 12 o'clock (-90°).
    val clampedProgress = normalizedProgress.coerceIn(-1f, 1f)
    val preservedSweep = when {
        !modified -> 0f
        abs(clampedProgress) < 0.001f -> 360f // Full ring for modified toggles / choices
        abs(clampedProgress) >= 0.999f -> 360f * sign(clampedProgress)
        else -> sign(clampedProgress) * (abs(clampedProgress) * 360f).coerceAtLeast(16f)
    }

    val animatedSweepState = animateFloatAsState(
        targetValue = if (modified && !bypassed) preservedSweep else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dialSweep",
    )

    val bypassFractionState = animateFloatAsState(
        targetValue = if (bypassed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "dialBypass",
    )

    val fillColor by animateColorAsState(
        targetValue = when {
            bypassed -> DialFillBypassed
            selected -> DialFillSelected
            else -> DialFillDefault
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dialFillColor",
    )

    val ringColor by animateColorAsState(
        targetValue = when {
            bypassed -> DialRingBypassed
            selected && modified -> DialRingModifiedTrack
            selected -> DialRingSelected
            modified -> DialRingModifiedTrack.copy(alpha = 0.7f)
            else -> DialRingDefault
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dialRingColor",
    )

    val arcColor by animateColorAsState(
        targetValue = if (selected) DialAccentBright else DialAccent,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dialArcColor",
    )

    val labelColor by animateColorAsState(
        targetValue = when {
            selected -> DialTextPrimary
            bypassed -> DialTextDim
            modified -> Color(0xFFDADAE0)
            else -> DialTextSecondary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dialLabelColor",
    )

    val dotAlpha by animateFloatAsState(
        targetValue = if (modified && bypassed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dialBypassDot",
    )

    Column(
        modifier = modifier
            .width(68.dp)
            .alpha(containerAlpha)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Fixed-height indicator slot above ring: lights up amber when value is modified & bypassed.
        Box(
            modifier = Modifier.height(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(DialAccent),
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Signature 52dp circular dial ring with progress arc, center icon/value & foreground bypass slash.
        Box(
            modifier = Modifier
                .size(52.dp)
                .graphicsLayer {
                    scaleX = dialScale
                    scaleY = dialScale
                }
                .drawWithCache {
                    val diameter = size.minDimension
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val baseStrokePx = 1.25.dp.toPx()
                    val selectedStrokePx = 1.6.dp.toPx()
                    val arcStrokePx = 2.5.dp.toPx()

                    val baseStroke = Stroke(width = baseStrokePx)
                    val selectedStroke = Stroke(width = selectedStrokePx)
                    val arcStroke = Stroke(width = arcStrokePx, cap = StrokeCap.Round)

                    val fillRadius = diameter * 0.5f - baseStrokePx
                    val ringRadius = diameter * 0.5f - arcStrokePx * 0.5f
                    val arcInset = arcStrokePx * 0.5f
                    val arcTopLeft = Offset(arcInset, arcInset)
                    val arcSize = Size(diameter - arcStrokePx, diameter - arcStrokePx)

                    // Subtle 12 o'clock reference notch on the ring.
                    val notchOuterY = arcInset - 0.5.dp.toPx()
                    val notchInnerY = arcInset + 2.5.dp.toPx()
                    val notchStrokePx = 1.2.dp.toPx()

                    // Diagonal bypass slash coordinates (inset cleanly inside ring perimeter).
                    val slashInset = diameter * 0.22f
                    val slashStart = Offset(slashInset, diameter - slashInset)
                    val slashEnd = Offset(diameter - slashInset, slashInset)
                    val slashWidthPx = 1.65.dp.toPx()
                    val slashCasingPx = 3.6.dp.toPx()

                    onDrawWithContent {
                        val sweep = animatedSweepState.value
                        val bypassProgress = bypassFractionState.value

                        // 1. Dark circular dial fill.
                        drawCircle(
                            color = fillColor,
                            radius = fillRadius,
                            center = center,
                        )

                        // 2. Hairline perimeter track ring.
                        drawCircle(
                            color = ringColor,
                            radius = ringRadius,
                            center = center,
                            style = if (selected && !modified) selectedStroke else baseStroke,
                        )

                        // 3. Preserved ghost arc when bypassed so muted magnitude remains legible.
                        if (bypassProgress > 0.01f && abs(preservedSweep) > 0.5f) {
                            drawArc(
                                color = DialAccent.copy(alpha = 0.24f * bypassProgress),
                                startAngle = -90f,
                                sweepAngle = preservedSweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = arcStroke,
                            )
                        }

                        // 4. Active animated amber-gold progress arc from 12 o'clock.
                        if (abs(sweep) > 0.5f) {
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = arcStroke,
                            )
                            // Subtle 12 o'clock origin tick on partial arcs.
                            if (abs(sweep) < 352f) {
                                drawLine(
                                    color = DialAccentBright.copy(alpha = 0.8f),
                                    start = Offset(center.x, notchOuterY),
                                    end = Offset(center.x, notchInnerY),
                                    strokeWidth = notchStrokePx,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // Draw center icon or numeric readout.
                        drawContent()

                        // 5. Diagonal strikethrough drawn over the dimmed icon when bypassed.
                        if (bypassProgress > 0.01f) {
                            val currentEnd = Offset(
                                x = slashStart.x + (slashEnd.x - slashStart.x) * bypassProgress,
                                y = slashStart.y + (slashEnd.y - slashStart.y) * bypassProgress,
                            )
                            drawLine(
                                color = DialFillBypassed.copy(alpha = 0.92f * bypassProgress),
                                start = slashStart,
                                end = currentEnd,
                                strokeWidth = slashCasingPx,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = DialSlashColor.copy(alpha = 0.88f * bypassProgress),
                                start = slashStart,
                                end = currentEnd,
                                strokeWidth = slashWidthPx,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Center readout: compact tabular value when modified & active, crisp vector icon otherwise.
            val displayValue = if (modified && !bypassed) shortValue?.takeIf { it.isNotEmpty() } else null
            if (displayValue != null) {
                val valueFontSize = when {
                    displayValue.length <= 3 -> 13.sp
                    displayValue.length == 4 -> 11.5.sp
                    else -> 10.sp
                }
                BasicText(
                    text = displayValue,
                    style = TextStyle(
                        color = if (selected) DialAccentBright else DialTextPrimary,
                        fontSize = valueFontSize,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.2).sp,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.padding(horizontal = 5.dp),
                )
            } else {
                val iconTint = when {
                    bypassed -> DialTextDim
                    selected -> DialTextPrimary
                    modified -> DialAccent
                    else -> DialIconDefault
                }
                Image(
                    painter = rememberVectorPainter(icon),
                    contentDescription = label,
                    colorFilter = ColorFilter.tint(iconTint),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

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
        )
    }
}
