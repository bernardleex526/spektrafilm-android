package com.spektrafilm.app.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.ui.components.DarkroomGlassSurface
import com.spektrafilm.app.ui.components.darkroomGlassChrome
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomIcon
import com.spektrafilm.app.ui.theme.DarkroomMotion
import com.spektrafilm.app.ui.theme.DarkroomTypography

private data class BrandPreviewDot(
    val label: String,
    val color: Color,
)

private val BrandStripItems = listOf(
    BrandPreviewDot("富士", Color(0xFF3E9C73)),
    BrandPreviewDot("徕卡", Color(0xFFD93025)),
    BrandPreviewDot("哈苏", Color(0xFFFF8C24)),
    BrandPreviewDot("理光 GR", Color(0xFF2E86DE)),
    BrandPreviewDot("电影胶片", Color(0xFFF5A623)),
)

/**
 * Pure OLED black editorial darkroom landing screen displayed before a photo is opened.
 */
@Composable
fun EmptyState(
    engineReady: Boolean,
    backendName: String,
    initError: String?,
    onPickPhoto: () -> Unit,
    onPickRaw: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkroomColors.CanvasBlack)
            .drawBehind {
                // Whisper-subtle warm darkroom safelight radial glow behind the masthead.
                val center = Offset(size.width * 0.5f, size.height * 0.24f)
                val radius = maxOf(size.width, size.height) * 0.58f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0x1DF5A623),
                        0.42f to Color(0x09F5A623),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(12.dp))

            // ---- Centerpiece Editorial Masthead + Brand Strip + Action Cards ----
            Column(
                modifier = Modifier.widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Minimalist aperture badge
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .darkroomGlassChrome(
                            shape = RoundedCornerShape(16.dp),
                            fillColor = Color(0xCC18181B),
                            borderColor = Color(0x44F5A623),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    DarkroomIcon(
                        imageVector = DarkroomIcons.TabOptics,
                        contentDescription = null,
                        tint = DarkroomColors.Accent,
                        size = 26.dp,
                    )
                }

                Spacer(Modifier.height(18.dp))

                BasicText(
                    text = "Spektrafilm",
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        lineHeight = 42.sp,
                        letterSpacing = (-0.6).sp,
                        color = DarkroomColors.TextPrimary,
                        textAlign = TextAlign.Center,
                    ),
                )

                Spacer(Modifier.height(6.dp))

                BasicText(
                    text = "物理光谱胶片暗房",
                    style = DarkroomTypography.Subtitle.copy(
                        fontSize = 14.sp,
                        letterSpacing = 1.6.sp,
                        color = DarkroomColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    ),
                )

                Spacer(Modifier.height(20.dp))

                // Curated brand look preview pill strip
                BrandLookStrip()

                Spacer(Modifier.height(34.dp))

                // Primary frosted accent action card: Gallery Photo
                EmptyActionCard(
                    title = "从相册选取照片",
                    subtitle = "JPEG / HEIF · 支持直出照片快速模拟",
                    icon = DarkroomIcons.PhotoPlus,
                    accent = true,
                    onClick = onPickPhoto,
                )

                Spacer(Modifier.height(12.dp))

                // Secondary frosted glass action card: RAW (DNG)
                EmptyActionCard(
                    title = "导入 RAW (DNG)",
                    subtitle = "16-bit 线性底片 · 真实高光滚降与宽容度",
                    icon = DarkroomIcons.RawBadge,
                    accent = false,
                    onClick = onPickRaw,
                )

                Spacer(Modifier.height(16.dp))

                BasicText(
                    text = "提示：手机专业模式拍摄的 RAW (DNG) 为线性数据，色彩与高光滚降最接近真实胶片",
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = DarkroomColors.TextTertiary,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            Spacer(Modifier.height(28.dp))

            // ---- Bottom Engine Readiness Indicator ----
            EngineStatusBadge(
                engineReady = engineReady,
                backendName = backendName,
                initError = initError,
            )
        }
    }
}

@Composable
private fun BrandLookStrip() {
    Box(
        modifier = Modifier
            .darkroomGlassChrome(
                shape = CircleShape,
                fillColor = Color(0x9E161619),
                borderColor = DarkroomColors.GlassBorder,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrandStripItems.forEachIndexed { index, item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(item.color),
                    )
                    BasicText(
                        text = item.label,
                        style = DarkroomTypography.Micro.copy(
                            fontSize = 10.5.sp,
                            color = DarkroomColors.TextPrimary.copy(alpha = 0.86f),
                            letterSpacing = 0.1.sp,
                        ),
                        maxLines = 1,
                    )
                }
                if (index < BrandStripItems.lastIndex) {
                    BasicText(
                        text = "·",
                        style = DarkroomTypography.Micro.copy(
                            color = DarkroomColors.TextTertiary,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Boolean,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "emptyCardScale",
    )

    val cardShape = remember { RoundedCornerShape(20.dp) }
    val fillColor = if (accent) Color(0xD8221B11) else DarkroomColors.GlassFill
    val borderColor = if (accent) Color(0x70F5A623) else DarkroomColors.GlassBorder

    DarkroomGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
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
        shape = cardShape,
        fillColor = fillColor,
        borderColor = borderColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (accent) DarkroomColors.Accent else DarkroomColors.Surface2)
                    .border(
                        width = 0.5.dp,
                        color = if (accent) Color(0x55FFFFFF) else DarkroomColors.GlassBorder,
                        shape = RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                DarkroomIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (accent) DarkroomColors.AccentOnFill else DarkroomColors.TextPrimary,
                    size = 21.dp,
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                BasicText(
                    text = title,
                    style = DarkroomTypography.Title.copy(
                        fontSize = 15.5.sp,
                        color = if (accent) DarkroomColors.AccentYellow else DarkroomColors.TextPrimary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BasicText(
                    text = subtitle,
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 12.sp,
                        color = DarkroomColors.TextSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(8.dp))

            DarkroomIcon(
                imageVector = DarkroomIcons.ChevronRight,
                contentDescription = null,
                tint = if (accent) DarkroomColors.Accent else DarkroomColors.TextTertiary,
                size = 16.dp,
            )
        }
    }
}

@Composable
private fun EngineStatusBadge(
    engineReady: Boolean,
    backendName: String,
    initError: String?,
) {
    val pulse = if (!engineReady && initError == null) {
        val transition = rememberInfiniteTransition(label = "enginePulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "engineDotAlpha",
        ).value
    } else {
        1f
    }

    val dotColor = when {
        initError != null -> DarkroomColors.Danger
        engineReady -> DarkroomColors.Success
        else -> DarkroomColors.Accent
    }
    val statusText = when {
        initError != null -> "光谱引擎初始化失败：$initError"
        engineReady -> "光谱引擎就绪 · $backendName"
        else -> "正在初始化光谱引擎…"
    }

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0x99141416))
            .border(0.5.dp, Color(0x1EFFFFFF), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .graphicsLayer { alpha = pulse }
                .clip(CircleShape)
                .background(dotColor),
        )
        BasicText(
            text = statusText,
            style = DarkroomTypography.Micro.copy(
                fontSize = 11.sp,
                color = if (initError != null) DarkroomColors.Danger else DarkroomColors.TextSecondary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
