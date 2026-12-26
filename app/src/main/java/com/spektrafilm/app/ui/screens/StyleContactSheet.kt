package com.spektrafilm.app.ui.screens

import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.FilterBrand
import com.spektrafilm.app.SceneAnalysis
import com.spektrafilm.app.StyleFilter
import com.spektrafilm.app.StyleFilters
import com.spektrafilm.app.StyleMatch
import com.spektrafilm.app.ui.components.SegmentedPillBar
import com.spektrafilm.app.ui.components.darkroomGlassChrome
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomIcon
import com.spektrafilm.app.ui.theme.DarkroomMotion
import com.spektrafilm.app.ui.theme.DarkroomTypography
import com.spektrafilm.app.ui.theme.GlassIconButton

private enum class ContactSheetMode {
    RECOMMENDED,
    ALL,
    CUSTOM,
}

private val LightboxBackdrop = Color(0xF508080A)
private val TileShape = RoundedCornerShape(16.dp)
private val MicroBadgeShape = RoundedCornerShape(8.dp)
private val TileBorderIdle = Color(0x2BFFFFFF)
private val TileBadgeGlass = Color(0xC2101014)
private val TileBadgeBorder = Color(0x2EFFFFFF)
private val TopMatchBadgeFill = Color(0xDB2A1D0B)
private val TopMatchBadgeBorder = Color(0x88F5A623)

/**
 * Full-screen Apple-darkroom Contact Sheet Lightbox ("多风格选片灯箱").
 *
 * Displays live 420px spectral style previews side-by-side (falling back instantly to already
 * rendered 192px thumbnails while 420px renders complete), supports press-and-hold on any tile
 * to compare against the original photograph, and applies the chosen style on single tap.
 */
@Composable
fun StyleContactSheet(
    visible: Boolean,
    sceneAnalysis: SceneAnalysis?,
    activeFilterId: String?,
    userRecipes: List<StyleFilter>,
    originalBitmap: Bitmap?,
    contactThumbs: Map<String, Bitmap>,
    filterThumbs: Map<String, Bitmap>,
    onSelectFilter: (StyleFilter) -> Unit,
    onRequestThumbnails: (List<StyleFilter>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnRequestThumbnails by rememberUpdatedState(onRequestThumbnails)

    BackHandler(enabled = visible) {
        currentOnDismiss()
    }

    val modes = remember(userRecipes.isNotEmpty()) {
        if (userRecipes.isNotEmpty()) {
            listOf(ContactSheetMode.RECOMMENDED, ContactSheetMode.ALL, ContactSheetMode.CUSTOM)
        } else {
            listOf(ContactSheetMode.RECOMMENDED, ContactSheetMode.ALL)
        }
    }
    var selectedMode by remember { mutableStateOf(ContactSheetMode.RECOMMENDED) }

    LaunchedEffect(visible) {
        if (visible) {
            selectedMode = ContactSheetMode.RECOMMENDED
        }
    }
    LaunchedEffect(modes) {
        if (selectedMode !in modes) {
            selectedMode = ContactSheetMode.RECOMMENDED
        }
    }

    val matchesById = remember(sceneAnalysis) {
        sceneAnalysis?.matches?.mapIndexed { index, match ->
            match.filter.id to (index to match)
        }?.toMap().orEmpty()
    }
    val recommendedFilters = remember(sceneAnalysis, userRecipes) {
        sceneAnalysis?.matches?.map { it.filter }
            ?.ifEmpty { null }
            ?: StyleFilters.forBrand(FilterBrand.RECOMMENDED, userRecipes)
    }
    val visibleFilters = remember(selectedMode, recommendedFilters, userRecipes) {
        when (selectedMode) {
            ContactSheetMode.RECOMMENDED -> recommendedFilters
            ContactSheetMode.ALL -> StyleFilters.builtIn + userRecipes
            ContactSheetMode.CUSTOM -> userRecipes
        }
    }

    LaunchedEffect(visible, visibleFilters) {
        if (visible && visibleFilters.isNotEmpty()) {
            currentOnRequestThumbnails(visibleFilters)
        }
    }

    val tileAspectRatio = remember(originalBitmap) {
        if (originalBitmap != null && !originalBitmap.isRecycled &&
            originalBitmap.width > 0 && originalBitmap.height > 0
        ) {
            (originalBitmap.width.toFloat() / originalBitmap.height.toFloat()).coerceIn(0.72f, 1.45f)
        } else {
            0.85f
        }
    }

    val blurRadiusPx = with(LocalDensity.current) { 10.dp.toPx() }
    val placeholderBlurEffect = remember(blurRadiusPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadiusPx >= 0.5f) {
            runCatching { createContactBlurEffect(blurRadiusPx) }.getOrNull()
        } else {
            null
        }
    }

    val enterSpec = remember {
        fadeIn(animationSpec = tween(durationMillis = 200)) + scaleIn(
            initialScale = 0.96f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    val exitSpec = remember {
        fadeOut(animationSpec = tween(durationMillis = 160)) + scaleOut(
            targetScale = 0.97f,
            animationSpec = tween(durationMillis = 160),
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = enterSpec,
        exit = exitSpec,
        modifier = modifier.fillMaxSize(),
    ) {
        val gridState = rememberLazyGridState()
        LaunchedEffect(selectedMode) {
            gridState.scrollToItem(0)
        }

        val hdReadyCount = visibleFilters.count { contactThumbs.containsKey(it.id) }
        val isRenderingHd = visibleFilters.isNotEmpty() && hdReadyCount < visibleFilters.size

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LightboxBackdrop)
                // Absorb stray background touches so nothing leaks to ZoomImageView underneath.
                .pointerInput(Unit) {
                    detectTapGestures { }
                },
        ) {
            // ---- Top Bar: Scene DNA Badge + Close ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .darkroomGlassChrome(
                                shape = CircleShape,
                                fillColor = Color(0x2EF5A623),
                                borderColor = Color(0x70F5A623),
                                sheenAlpha = 0.1f,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        DarkroomIcon(
                            imageVector = DarkroomIcons.Sparkle,
                            contentDescription = null,
                            tint = DarkroomColors.AccentYellow,
                            size = 17.dp,
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        BasicText(
                            text = if (sceneAnalysis != null) {
                                "✦ 智能匹配 · ${sceneAnalysis.sceneTitle}"
                            } else {
                                "✦ 智能匹配 · 选片灯箱"
                            },
                            style = DarkroomTypography.Title.copy(
                                fontSize = 15.5.sp,
                                lineHeight = 19.sp,
                                color = DarkroomColors.TextPrimary,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        BasicText(
                            text = sceneAnalysis?.sceneDetail?.ifBlank { null }
                                ?: "实时光学胶片与暗房印放多风格对比",
                            style = DarkroomTypography.Caption.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = DarkroomColors.TextSecondary,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                GlassIconButton(
                    icon = DarkroomIcons.Close,
                    contentDescription = "关闭选片灯箱",
                    onClick = currentOnDismiss,
                    size = 36.dp,
                    iconSize = 17.dp,
                )
            }

            // ---- Compact Mode Switcher Row ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SegmentedPillBar(
                    items = modes,
                    selected = selectedMode,
                    label = { mode ->
                        when (mode) {
                            ContactSheetMode.RECOMMENDED -> "智能推荐 (${recommendedFilters.size})"
                            ContactSheetMode.ALL -> "全部风格"
                            ContactSheetMode.CUSTOM -> "我的配方"
                        }
                    },
                    onSelect = { selectedMode = it },
                    compact = true,
                    modifier = Modifier.weight(1f, fill = false),
                )

                Spacer(Modifier.width(10.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x8A18181C), CircleShape)
                        .border(0.5.dp, Color(0x22FFFFFF), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (isRenderingHd) {
                        ContactProgressRing(sizeDp = 10f)
                        BasicText(
                            text = "$hdReadyCount/${visibleFilters.size}",
                            style = DarkroomTypography.TabularSmall.copy(
                                fontSize = 10.5.sp,
                                color = DarkroomColors.TextSecondary,
                            ),
                            maxLines = 1,
                        )
                    } else {
                        BasicText(
                            text = "${visibleFilters.size} 款风格",
                            style = DarkroomTypography.TabularSmall.copy(
                                fontSize = 10.5.sp,
                                color = DarkroomColors.TextSecondary,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            // Subtle hairline divider below header controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(DarkroomColors.Separator),
            )

            // ---- Main Contact Sheet Grid (2 cols Portrait, 3 cols Landscape) ----
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val columns = if (maxWidth > maxHeight) 3 else 2

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = visibleFilters,
                        key = { it.id },
                    ) { filter ->
                        val matchInfo = if (selectedMode == ContactSheetMode.RECOMMENDED) {
                            matchesById[filter.id]
                        } else {
                            null
                        }
                        ContactSheetTile(
                            filter = filter,
                            matchRank = matchInfo?.first,
                            match = matchInfo?.second,
                            selected = filter.id == activeFilterId,
                            aspectRatio = tileAspectRatio,
                            originalBitmap = originalBitmap,
                            styledBitmap = contactThumbs[filter.id] ?: filterThumbs[filter.id],
                            placeholderBlurEffect = placeholderBlurEffect,
                            onSelect = {
                                onSelectFilter(filter)
                                currentOnDismiss()
                            },
                        )
                    }
                }
            }

            // ---- Bottom Gesture Hint Strip ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(DarkroomColors.Separator),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "轻点应用风格 · 长按任意卡片对比原图",
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 11.5.sp,
                        color = DarkroomColors.TextSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ContactSheetTile(
    filter: StyleFilter,
    matchRank: Int?,
    match: StyleMatch?,
    selected: Boolean,
    aspectRatio: Float,
    originalBitmap: Bitmap?,
    styledBitmap: Bitmap?,
    placeholderBlurEffect: androidx.compose.ui.graphics.RenderEffect?,
    onSelect: () -> Unit,
) {
    val view = LocalView.current
    val latestOnSelect by rememberUpdatedState(onSelect)

    var isPressed by remember { mutableStateOf(false) }
    var holdingOriginal by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            isPressed = false
            holdingOriginal = false
        }
    }

    val scale by animateFloatAsState(
        targetValue = when {
            holdingOriginal -> 0.975f
            isPressed -> 0.96f
            else -> 1f
        },
        animationSpec = DarkroomMotion.PressSpring,
        label = "contactTileScale",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            holdingOriginal -> DarkroomColors.AccentYellow
            selected -> DarkroomColors.Accent
            else -> TileBorderIdle
        },
        animationSpec = DarkroomMotion.ColorSpring,
        label = "contactTileBorder",
    )

    val safeOriginal = originalBitmap?.takeUnless { it.isRecycled }
    val safeStyled = styledBitmap?.takeUnless { it.isRecycled }
    val originalImage = remember(safeOriginal) { safeOriginal?.asImageBitmap() }
    val styledImage = remember(safeStyled) { safeStyled?.asImageBitmap() }

    val styledRevealAlpha by animateFloatAsState(
        targetValue = if (styledImage != null) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "contactTileReveal",
    )

    val isTopMatch = matchRank == 0 && match != null
    val badgeLabel = when {
        match != null && matchRank == 0 -> "#1 最匹配 · ${match.reason}"
        match != null -> match.reason
        else -> filter.brand.title
    }
    val accentColor = remember(filter.accentHex) { Color(filter.accentHex) }

    val bottomScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.40f to Color(0xA608080A),
            1.0f to Color(0xF0060608),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(TileShape)
            .background(DarkroomColors.Surface1)
            .border(
                width = if (selected || holdingOriginal) 2.dp else 0.75.dp,
                color = borderColor,
                shape = TileShape,
            )
            .pointerInput(filter.id) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            isPressed = false
                            holdingOriginal = false
                        }
                    },
                    onLongPress = {
                        holdingOriginal = true
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    },
                    onTap = {
                        performContactConfirmHaptic(view)
                        latestOnSelect()
                    },
                )
            },
    ) {
        // ---- Base Original Layer (crisp during hold-compare, softly dimmed/blurred while rendering) ----
        val showOriginalUnderlay = holdingOriginal || styledImage == null || styledRevealAlpha < 0.99f
        if (originalImage != null && showOriginalUnderlay) {
            val isPlaceholderState = styledImage == null && !holdingOriginal
            Image(
                bitmap = originalImage,
                contentDescription = if (holdingOriginal) "${filter.name} 原图对比" else filter.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isPlaceholderState) {
                            if (placeholderBlurEffect != null) {
                                renderEffect = placeholderBlurEffect
                                alpha = 0.50f
                            } else {
                                alpha = 0.34f
                            }
                        } else {
                            alpha = 1f
                        }
                    },
            )
        } else if (styledImage == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to accentColor.copy(alpha = 0.24f),
                            0.6f to DarkroomColors.Surface1,
                            1.0f to DarkroomColors.PanelBg,
                        ),
                    ),
            )
        }

        // ---- Stylized Preview Layer (420px contact thumb, or 192px instant placeholder) ----
        if (styledImage != null) {
            Image(
                bitmap = styledImage,
                contentDescription = filter.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (holdingOriginal) 0f else styledRevealAlpha
                    },
            )
        }

        // ---- Rendering Indicator when neither 420px nor 192px render is ready yet ----
        if (styledImage == null && !holdingOriginal) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .darkroomGlassChrome(
                        shape = CircleShape,
                        fillColor = Color(0xCC121216),
                        borderColor = DarkroomColors.GlassBorder,
                        sheenAlpha = 0.06f,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ContactProgressRing(sizeDp = 12f)
                BasicText(
                    text = "风格化中…",
                    style = DarkroomTypography.Micro.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkroomColors.TextPrimary,
                    ),
                    maxLines = 1,
                )
            }
        }

        // ---- Top Overlay Row: Brand/Match Micro-Badge (left) + Active Check / "原图" Pill (right) ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(MicroBadgeShape)
                    .background(if (isTopMatch) TopMatchBadgeFill else TileBadgeGlass)
                    .border(
                        width = 0.5.dp,
                        color = if (isTopMatch) TopMatchBadgeBorder else TileBadgeBorder,
                        shape = MicroBadgeShape,
                    )
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(5.5.dp)
                        .clip(CircleShape)
                        .background(if (isTopMatch) DarkroomColors.AccentYellow else accentColor),
                )
                Spacer(Modifier.width(4.5.dp))
                BasicText(
                    text = badgeLabel,
                    style = DarkroomTypography.Micro.copy(
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isTopMatch) DarkroomColors.AccentYellow else DarkroomColors.TextPrimary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(6.dp))

            Box(contentAlignment = Alignment.CenterEnd) {
                // Active style checkmark badge (hidden momentarily while showing "原图" pill)
                if (selected && !holdingOriginal) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(DarkroomColors.Accent, CircleShape)
                            .border(1.dp, Color(0x66000000), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        DarkroomIcon(
                            imageVector = DarkroomIcons.Check,
                            contentDescription = "当前风格",
                            tint = DarkroomColors.AccentOnFill,
                            size = 12.dp,
                        )
                    }
                }

                // Floating Apple yellow "原图" mini-pill during hold-to-compare
                androidx.compose.animation.AnimatedVisibility(
                    visible = holdingOriginal,
                    enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.88f, animationSpec = tween(100)),
                    exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.90f, animationSpec = tween(90)),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DarkroomColors.AccentYellow, CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.5.dp),
                    ) {
                        BasicText(
                            text = "原图",
                            style = DarkroomTypography.Micro.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkroomColors.AccentOnFill,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // ---- Bottom Gradient Scrim + Crisp Filter Name & Subtitle ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .align(Alignment.BottomCenter)
                .background(bottomScrim),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.5.dp),
        ) {
            BasicText(
                text = filter.name,
                style = DarkroomTypography.Label.copy(
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) DarkroomColors.AccentYellow else DarkroomColors.TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (filter.subtitle.isNotBlank()) {
                BasicText(
                    text = filter.subtitle,
                    style = DarkroomTypography.Micro.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color(0xFFC8C8CE),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ContactProgressRing(
    sizeDp: Float = 12f,
    color: Color = DarkroomColors.Accent,
) {
    val transition = rememberInfiniteTransition(label = "contactSpinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
        ),
        label = "contactSpinnerAngle",
    )
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(
            color = color.copy(alpha = 0.24f),
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 110f,
            useCenter = false,
            style = stroke,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun createContactBlurEffect(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect =
    RenderEffect
        .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()

private fun performContactConfirmHaptic(view: View) {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(code)
}
