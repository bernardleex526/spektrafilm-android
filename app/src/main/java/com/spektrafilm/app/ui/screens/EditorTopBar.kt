package com.spektrafilm.app.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.ui.components.DarkroomGlassSurface
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomIcon
import com.spektrafilm.app.ui.theme.DarkroomMotion
import com.spektrafilm.app.ui.theme.DarkroomTypography
import com.spektrafilm.app.ui.theme.GlassIconButton
import com.spektrafilm.app.ui.theme.GlassPillButton

/**
 * Floating 3-part translucent glass top bar for the darkroom editor.
 *
 * Left: Import + Undo + Redo
 * Center: Tappable Look / Paper frosted pill (opens PaperSheet)
 * Right: Press-and-hold Compare + Export accent pill + Inspector menu
 */
@Composable
fun EditorTopBar(
    lookTitle: String,
    paperSubtitle: String,
    canUndo: Boolean,
    canRedo: Boolean,
    comparing: Boolean,
    exporting: Boolean,
    hasImage: Boolean,
    onImportClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPaperClick: () -> Unit,
    onComparingChange: (Boolean) -> Unit,
    onExportClick: () -> Unit,
    onInspectorClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topScrim = remember {
        Brush.verticalGradient(
            0.0f to Color(0xC2000000),
            0.65f to Color(0x55000000),
            1.0f to Color.Transparent,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(topScrim)
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // ---- Left cluster: Open, Undo, Redo ----
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            GlassIconButton(
                icon = DarkroomIcons.PhotoPlus,
                contentDescription = "打开照片",
                onClick = onImportClick,
                size = 34.dp,
                iconSize = 17.dp,
            )
            GlassIconButton(
                icon = DarkroomIcons.Undo,
                contentDescription = "撤销",
                onClick = onUndo,
                enabled = canUndo,
                size = 34.dp,
                iconSize = 17.dp,
            )
            GlassIconButton(
                icon = DarkroomIcons.Redo,
                contentDescription = "重做",
                onClick = onRedo,
                enabled = canRedo,
                size = 34.dp,
                iconSize = 17.dp,
            )
        }

        // ---- Center: Clickable frosted title + paper pill ----
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            TitlePaperGlassPill(
                title = lookTitle,
                subtitle = paperSubtitle,
                onClick = onPaperClick,
            )
        }

        // ---- Right cluster: Hold-to-compare, Export, More ----
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            HoldCompareIconButton(
                comparing = comparing,
                enabled = hasImage,
                onComparingChange = onComparingChange,
                size = 34.dp,
                iconSize = 17.dp,
            )
            GlassPillButton(
                text = if (exporting) "导出中" else "导出",
                onClick = onExportClick,
                accent = true,
                compact = true,
                enabled = hasImage && !exporting,
            )
            GlassIconButton(
                icon = DarkroomIcons.MoreDots,
                contentDescription = "更多设置与信息",
                onClick = onInspectorClick,
                size = 34.dp,
                iconSize = 17.dp,
            )
        }
    }
}

@Composable
private fun TitlePaperGlassPill(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "titlePillScale",
    )
    val shape = remember { RoundedCornerShape(18.dp) }

    DarkroomGlassSurface(
        modifier = Modifier
            .widthIn(min = 72.dp, max = 188.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            ),
        shape = shape,
        fillColor = Color(0xBA18181C),
        borderColor = DarkroomColors.GlassBorder,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                text = title,
                style = DarkroomTypography.Label.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 16.sp,
                    color = DarkroomColors.TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                BasicText(
                    text = subtitle,
                    style = DarkroomTypography.Micro.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = DarkroomColors.TextSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(2.dp))
                DarkroomIcon(
                    imageVector = DarkroomIcons.ChevronDown,
                    contentDescription = null,
                    tint = DarkroomColors.TextSecondary,
                    size = 10.dp,
                )
            }
        }
    }
}

@Composable
private fun HoldCompareIconButton(
    comparing: Boolean,
    enabled: Boolean,
    onComparingChange: (Boolean) -> Unit,
    size: Dp = 34.dp,
    iconSize: Dp = 17.dp,
) {
    val view = LocalView.current
    val latestOnComparingChange by rememberUpdatedState(onComparingChange)

    val scale by animateFloatAsState(
        targetValue = if (comparing && enabled) 0.92f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "compareHoldScale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.34f,
        animationSpec = DarkroomMotion.StandardSpring,
        label = "compareHoldAlpha",
    )
    val fillColor by animateColorAsState(
        targetValue = if (comparing) DarkroomColors.AccentDim else DarkroomColors.GlassFill,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "compareHoldFill",
    )
    val tintColor by animateColorAsState(
        targetValue = if (comparing) DarkroomColors.AccentYellow else DarkroomColors.TextPrimary,
        animationSpec = DarkroomMotion.ColorSpring,
        label = "compareHoldTint",
    )
    val borderBrush = remember(comparing) {
        if (comparing) {
            Brush.verticalGradient(listOf(Color(0x99FFD60A), Color(0x40F5A623)))
        } else {
            Brush.verticalGradient(listOf(DarkroomColors.GlassBorder, Color(0x0DFFFFFF)))
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            }
            .clip(CircleShape)
            .background(fillColor, CircleShape)
            .border(width = 0.5.dp, brush = borderBrush, shape = CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    latestOnComparingChange(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        latestOnComparingChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        DarkroomIcon(
            imageVector = DarkroomIcons.Compare,
            contentDescription = "按住对比原图",
            tint = tintColor,
            size = iconSize,
        )
    }
}
