package com.spektrafilm.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomIcon
import com.spektrafilm.app.ui.theme.DarkroomMotion
import com.spektrafilm.app.ui.theme.DarkroomTypography
import kotlinx.coroutines.launch

/**
 * Pure Compose Foundation Apple-style modal bottom sheet overlay.
 *
 * Features:
 * - Animated dimmed scrim (`#99000000`) with tap-to-dismiss and drag-linked fade
 * - Interruptible spring slide-up container with `26.dp` top corners, `#161618` dark glass fill,
 *   AGSL sheen (API 33+), and top specular hairline border
 * - iOS grab pill (`36.dp × 4.dp`) + drag-down-to-dismiss with distance & velocity thresholds
 *   (compatible with both static and scrollable sheet content via `NestedScrollConnection`)
 * - Proper `imePadding()`, `navigationBarsPadding()`, and Android `BackHandler`
 */
@Composable
fun DarkroomBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String? = null,
    subtitle: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    BackHandler(enabled = visible) {
        currentOnDismiss()
    }

    val dragOffsetY = remember { Animatable(0f) }
    var rawDragTargetY by remember { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            rawDragTargetY = 0f
            dragOffsetY.snapTo(0f)
        }
    }

    val dismissVelocityPx = with(density) { 900.dp.toPx() }
    val minDismissDistancePx = with(density) { 104.dp.toPx() }

    val sheetSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
    }

    fun settleDrag(velocityY: Float) {
        val distanceThreshold = maxOf(sheetHeightPx * 0.28f, minDismissDistancePx)
        val shouldDismiss = rawDragTargetY > distanceThreshold ||
            (velocityY > dismissVelocityPx && rawDragTargetY > minDismissDistancePx * 0.12f)
        if (shouldDismiss) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            currentOnDismiss()
        } else {
            rawDragTargetY = 0f
            scope.launch {
                dragOffsetY.animateTo(0f, animationSpec = sheetSpring)
            }
        }
    }

    // Allows pulling down from the top of any scrollable content inside the sheet to dismiss.
    val nestedScrollConnection = remember(dismissVelocityPx, minDismissDistancePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && rawDragTargetY > 0f && available.y < 0f) {
                    val prev = rawDragTargetY
                    val next = (prev + available.y).coerceAtLeast(0f)
                    rawDragTargetY = next
                    scope.launch { dragOffsetY.snapTo(next) }
                    return Offset(0f, next - prev)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    val prev = rawDragTargetY
                    val next = (prev + available.y).coerceAtLeast(0f)
                    rawDragTargetY = next
                    scope.launch { dragOffsetY.snapTo(next) }
                    return Offset(0f, next - prev)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawDragTargetY > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val sheetShape = remember { RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 200)),
        exit = fadeOut(animationSpec = tween(durationMillis = 180)),
        modifier = Modifier.fillMaxSize(),
    ) {
        DisposableEffect(Unit) {
            onDispose {
                rawDragTargetY = 0f
                scope.launch { dragOffsetY.snapTo(0f) }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            // Dimmed backdrop scrim — smoothly lightens as user drags the sheet down.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val progress = if (sheetHeightPx > 1f) {
                            (dragOffsetY.value / sheetHeightPx).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        alpha = 1f - progress * 0.72f
                    }
                    .background(DarkroomColors.Scrim)
                    .pointerInput(Unit) {
                        detectTapGestures { currentOnDismiss() }
                    },
            )

            // Spring slide-up sheet container
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .imePadding()
                    .animateEnterExit(
                        enter = slideInVertically(
                            animationSpec = spring<IntOffset>(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            initialOffsetY = { fullHeight -> fullHeight },
                        ),
                        exit = slideOutVertically(
                            animationSpec = tween(durationMillis = 190),
                            targetOffsetY = { fullHeight -> fullHeight },
                        ),
                    )
                    .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                    .graphicsLayer {
                        translationY = dragOffsetY.value.coerceAtLeast(0f)
                    }
                    .darkroomGlassChrome(
                        shape = sheetShape,
                        fillColor = DarkroomColors.SheetBg,
                        borderColor = Color(0x33FFFFFF),
                        grainAlpha = 0.022f,
                        sheenAlpha = 0.065f,
                    )
                    // Absorb stray background taps inside the sheet without triggering scrim dismiss.
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nestedScroll(nestedScrollConnection)
                        .pointerInput(Unit) {
                            val velocityTracker = VelocityTracker()
                            var cumulativeDragY = 0f
                            detectVerticalDragGestures(
                                onDragStart = {
                                    velocityTracker.resetTracking()
                                    cumulativeDragY = rawDragTargetY
                                },
                                onDragCancel = {
                                    settleDrag(0f)
                                },
                                onDragEnd = {
                                    val velocityY = velocityTracker.calculateVelocity().y
                                    settleDrag(velocityY)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    cumulativeDragY = (cumulativeDragY + dragAmount).coerceAtLeast(0f)
                                    velocityTracker.addPosition(
                                        change.uptimeMillis,
                                        Offset(0f, cumulativeDragY),
                                    )
                                    rawDragTargetY = cumulativeDragY
                                    scope.launch { dragOffsetY.snapTo(cumulativeDragY) }
                                },
                            )
                        }
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp),
                ) {
                    // iOS grab pill (36dp × 4dp) with generous touch area
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = 10.dp,
                                bottom = if (title != null || subtitle != null || trailingAction != null) 8.dp else 14.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(Color(0x4DFFFFFF)),
                        )
                    }

                    if (title != null || subtitle != null || trailingAction != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (title != null) {
                                    BasicText(
                                        text = title,
                                        style = DarkroomTypography.HeroTitle.copy(fontSize = 18.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (subtitle != null) {
                                    BasicText(
                                        text = subtitle,
                                        style = DarkroomTypography.Caption,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (trailingAction != null) {
                                Spacer(Modifier.width(12.dp))
                                trailingAction()
                            }
                        }
                        SheetDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        Spacer(Modifier.height(10.dp))
                    }

                    // Caller content column
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

/**
 * Crisp iOS grouped section header for use inside [DarkroomBottomSheet].
 */
@Composable
fun SheetSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .padding(top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(
            text = title,
            style = DarkroomTypography.Caption.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                color = DarkroomColors.TextSecondary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingText != null) {
            BasicText(
                text = trailingText,
                style = DarkroomTypography.TabularSmall.copy(
                    color = DarkroomColors.TextTertiary,
                ),
                maxLines = 1,
            )
        }
    }
}

/**
 * Tactile iOS darkroom action/menu row for use inside [DarkroomBottomSheet].
 */
@Composable
fun SheetActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailingText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    destructive: Boolean = false,
    accent: Boolean = false,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.985f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "sheetRowScale",
    )
    val rowAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.38f,
        animationSpec = DarkroomMotion.StandardSpring,
        label = "sheetRowAlpha",
    )
    val bgColor by animateColorAsState(
        targetValue = if (pressed && enabled) DarkroomColors.Surface2 else DarkroomColors.Surface1,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "sheetRowBg",
    )

    val titleColor = when {
        destructive -> DarkroomColors.Danger
        accent -> DarkroomColors.Accent
        else -> DarkroomColors.TextPrimary
    }
    val iconTint = when {
        destructive -> DarkroomColors.Danger
        accent -> DarkroomColors.Accent
        else -> DarkroomColors.TextPrimary
    }
    val rowShape = remember { RoundedCornerShape(14.dp) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = rowAlpha
            }
            .defaultMinSize(minHeight = 50.dp)
            .clip(rowShape)
            .background(bgColor, rowShape)
            .border(width = 0.5.dp, color = Color(0x14FFFFFF), shape = rowShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            DarkroomIcon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                size = 20.dp,
            )
            Spacer(Modifier.width(13.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(
                text = title,
                style = DarkroomTypography.Subtitle.copy(
                    fontSize = 15.sp,
                    color = titleColor,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                BasicText(
                    text = subtitle,
                    style = DarkroomTypography.Caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (trailingText != null) {
            Spacer(Modifier.width(10.dp))
            BasicText(
                text = trailingText,
                style = DarkroomTypography.TabularValue.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkroomColors.TextSecondary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (trailingContent != null) {
            Spacer(Modifier.width(10.dp))
            trailingContent()
        }

        if (showChevron) {
            Spacer(Modifier.width(6.dp))
            DarkroomIcon(
                imageVector = DarkroomIcons.ChevronRight,
                contentDescription = null,
                tint = DarkroomColors.TextTertiary,
                size = 16.dp,
            )
        }
    }
}

/**
 * Key-value metadata row (e.g., EXIF camera/lens/exposure readouts) with tabular numerals.
 */
@Composable
fun SheetMetaRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(
            text = label,
            style = DarkroomTypography.Caption.copy(color = DarkroomColors.TextSecondary),
            maxLines = 1,
        )
        Spacer(Modifier.width(16.dp))
        BasicText(
            text = value,
            style = DarkroomTypography.TabularValue.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = DarkroomColors.TextPrimary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Hairline separator for sheet headers and grouped rows.
 */
@Composable
fun SheetDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(DarkroomColors.Separator),
    )
}
