package com.spektrafilm.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomMotion
import com.spektrafilm.app.ui.theme.DarkroomTypography
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Apple iOS `UISegmentedControl`-inspired pill bar with a spring-animated sliding capsule
 * indicator, automatic horizontal scrolling when items overflow, and tactile `CLOCK_TICK`
 * haptics on selection change.
 */
@Composable
fun <T> SegmentedPillBar(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (items.isEmpty()) return

    val view = LocalView.current
    val scrollState = rememberScrollState()
    val selectedIndex = items.indexOf(selected)

    // Item horizontal bounds (leftPx, widthPx) in the inner Row's coordinate space.
    val itemBounds = remember(items) { mutableStateMapOf<Int, Pair<Float, Float>>() }
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    val indicatorLeft = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    var hasInitialized by remember(items) { mutableStateOf(false) }

    val targetBounds = if (selectedIndex >= 0) itemBounds[selectedIndex] else null

    val capsuleSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
    }

    LaunchedEffect(selectedIndex, targetBounds) {
        val bounds = targetBounds ?: return@LaunchedEffect
        val (targetLeft, targetWidth) = bounds
        if (!hasInitialized) {
            indicatorLeft.snapTo(targetLeft)
            indicatorWidth.snapTo(targetWidth)
            hasInitialized = true
        } else {
            coroutineScope {
                launch { indicatorLeft.animateTo(targetLeft, animationSpec = capsuleSpring) }
                launch { indicatorWidth.animateTo(targetWidth, animationSpec = capsuleSpring) }
            }
        }
    }

    // Smoothly keep the selected pill comfortably centered when the bar overflows horizontally.
    LaunchedEffect(selectedIndex, targetBounds, viewportWidthPx) {
        val bounds = targetBounds ?: return@LaunchedEffect
        if (viewportWidthPx <= 0 || scrollState.maxValue <= 0) return@LaunchedEffect
        val (targetLeft, targetWidth) = bounds
        val desiredScroll = (targetLeft + targetWidth * 0.5f - viewportWidthPx * 0.5f)
            .roundToInt()
            .coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(desiredScroll, animationSpec = capsuleSpring)
    }

    val outerTrackBorder = remember {
        Brush.verticalGradient(
            listOf(Color(0x22FFFFFF), Color(0x0AFFFFFF)),
        )
    }

    val outerPadding = if (compact) 2.5.dp else 3.dp
    val itemHorizontalPadding = if (compact) 11.dp else 13.dp
    val itemVerticalPadding = if (compact) 5.dp else 6.5.dp
    val baseTextStyle = (if (compact) DarkroomTypography.Caption else DarkroomTypography.Label).copy(
        fontWeight = FontWeight.SemiBold,
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(DarkroomColors.Surface1, CircleShape)
            .border(width = 0.5.dp, brush = outerTrackBorder, shape = CircleShape)
            .onSizeChanged { viewportWidthPx = it.width }
            .padding(outerPadding),
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .drawBehind {
                    val left = if (hasInitialized) indicatorLeft.value else (targetBounds?.first ?: 0f)
                    val width = if (hasInitialized) indicatorWidth.value else (targetBounds?.second ?: 0f)
                    if (selectedIndex >= 0 && width > 1f) {
                        val radius = size.height / 2f
                        // Subtle contact shadow underneath active capsule
                        drawRoundRect(
                            color = Color(0x38000000),
                            topLeft = Offset(left, 1.dp.toPx()),
                            size = Size(width, size.height),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        // Elevated Apple pill fill
                        drawRoundRect(
                            color = DarkroomColors.Surface3,
                            topLeft = Offset(left, 0f),
                            size = Size(width, size.height),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        // Crisp top-to-bottom specular edge highlight
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0x2EFFFFFF), Color(0x06FFFFFF)),
                                startY = 0f,
                                endY = size.height,
                            ),
                            topLeft = Offset(left + 0.5f, 0.5f),
                            size = Size((width - 1f).coerceAtLeast(0f), (size.height - 1f).coerceAtLeast(0f)),
                            cornerRadius = CornerRadius(radius, radius),
                            style = Stroke(width = 0.6.dp.toPx()),
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) DarkroomColors.TextPrimary else DarkroomColors.TextSecondary,
                    animationSpec = DarkroomMotion.ColorSpring,
                    label = "segmentedTextColor",
                )
                val interactionSource = remember(index) { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .onPlaced { coords ->
                            val x = coords.positionInParent().x
                            val w = coords.size.width.toFloat()
                            val prev = itemBounds[index]
                            if (prev == null || prev.first != x || prev.second != w) {
                                itemBounds[index] = x to w
                            }
                        }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onSelect(item)
                                }
                            },
                        )
                        .padding(horizontal = itemHorizontalPadding, vertical = itemVerticalPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = label(item),
                        style = baseTextStyle.copy(color = textColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
