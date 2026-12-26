package com.spektrafilm.app.ui.screens

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.FilterBrand
import com.spektrafilm.app.ProfileInfo
import com.spektrafilm.app.SceneAnalysis
import com.spektrafilm.app.StyleFilter
import com.spektrafilm.app.StyleFilters
import com.spektrafilm.app.ui.components.FilmStockCard
import com.spektrafilm.app.ui.components.SegmentedPillBar
import com.spektrafilm.app.ui.components.StyleFilterCard
import com.spektrafilm.app.ui.components.darkroomGlassChrome
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomIcon
import com.spektrafilm.app.ui.theme.DarkroomMotion
import com.spektrafilm.app.ui.theme.DarkroomTypography
import com.spektrafilm.app.ui.theme.GlassIconButton
import com.spektrafilm.app.ui.theme.GlassPillButton

private enum class FilmCategory(val title: String) {
    ALL("全部"),
    COLOR_NEG("彩负"),
    SLIDE("反转"),
    BW("黑白"),
}

/**
 * Curated brand looks, smart scene-matched recommendations, & user custom recipes panel.
 */
@Composable
fun LooksPanel(
    selectedBrand: FilterBrand,
    onSelectBrand: (FilterBrand) -> Unit,
    activeFilterId: String?,
    userRecipes: List<StyleFilter>,
    filterThumbs: Map<String, Bitmap>,
    sceneAnalysis: SceneAnalysis?,
    onOpenContactSheet: () -> Unit,
    onSelectFilter: (StyleFilter) -> Unit,
    onSaveRecipeClick: () -> Unit,
    onManageRecipeLongClick: (StyleFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val matchLookup = remember(sceneAnalysis) {
        sceneAnalysis?.matches?.mapIndexed { index, match ->
            match.filter.id to (index to match)
        }?.toMap().orEmpty()
    }
    val filters = remember(selectedBrand, userRecipes, sceneAnalysis) {
        if (selectedBrand == FilterBrand.RECOMMENDED) {
            sceneAnalysis?.matches?.map { it.filter }
                ?.ifEmpty { null }
                ?: StyleFilters.forBrand(FilterBrand.RECOMMENDED, userRecipes)
        } else {
            StyleFilters.forBrand(selectedBrand, userRecipes)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedBrand, sceneAnalysis) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
    ) {
        // Top row: Brand segmented pill bar + Contact Sheet lightbox button + Save Recipe button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedPillBar(
                items = FilterBrand.entries,
                selected = selectedBrand,
                label = { it.title },
                onSelect = onSelectBrand,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            ContactSheetTriggerPill(
                highlighted = sceneAnalysis != null,
                onClick = onOpenContactSheet,
            )
            Spacer(Modifier.width(6.dp))
            GlassIconButton(
                icon = DarkroomIcons.BookmarkPlus,
                contentDescription = "保存当前配方",
                onClick = onSaveRecipeClick,
                size = 32.dp,
                iconSize = 16.dp,
                active = selectedBrand == FilterBrand.CUSTOM,
            )
        }

        if (selectedBrand == FilterBrand.RECOMMENDED && sceneAnalysis != null) {
            Spacer(Modifier.height(7.dp))
            SceneDnaBar(
                sceneTitle = sceneAnalysis.sceneTitle,
                sceneDetail = sceneAnalysis.sceneDetail,
                onClick = onOpenContactSheet,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            Spacer(Modifier.height(7.dp))
        } else {
            Spacer(Modifier.height(10.dp))
        }

        if (selectedBrand == FilterBrand.CUSTOM && filters.isEmpty()) {
            // Empty prompt for user custom recipes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .padding(horizontal = 14.dp)
                    .darkroomGlassChrome(
                        shape = RoundedCornerShape(16.dp),
                        fillColor = DarkroomColors.Surface1,
                        borderColor = DarkroomColors.GlassBorder,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        BasicText(
                            text = "尚未保存自定义配方",
                            style = DarkroomTypography.Label.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = DarkroomColors.TextPrimary,
                            ),
                            maxLines = 1,
                        )
                        BasicText(
                            text = "将当前胶片、相纸与暗房参数存为专属风格",
                            style = DarkroomTypography.Caption.copy(
                                fontSize = 11.5.sp,
                                color = DarkroomColors.TextSecondary,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassPillButton(
                        text = "保存当前配方",
                        icon = DarkroomIcons.BookmarkPlus,
                        accent = true,
                        compact = true,
                        onClick = onSaveRecipeClick,
                    )
                }
            }
        } else {
            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(
                    items = filters,
                    key = { it.id },
                ) { filter ->
                    val matchInfo = if (selectedBrand == FilterBrand.RECOMMENDED) {
                        matchLookup[filter.id]
                    } else {
                        null
                    }
                    val cardSubtitle = matchInfo?.second?.reason?.ifBlank { null } ?: filter.subtitle
                    val cardBrandLabel = if (matchInfo != null && matchInfo.first == 0) {
                        "最匹配"
                    } else {
                        filter.brand.title
                    }
                    StyleFilterCard(
                        name = filter.name,
                        subtitle = cardSubtitle,
                        brandLabel = cardBrandLabel,
                        accentColor = Color(filter.accentHex),
                        thumb = filterThumbs[filter.id],
                        selected = filter.id == activeFilterId,
                        isCustom = filter.isUserRecipe,
                        onClick = { onSelectFilter(filter) },
                        onLongClick = if (filter.isUserRecipe) {
                            { onManageRecipeLongClick(filter) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

/**
 * Film stock selector panel with category filter, paper/scan shortcut pill, and live stock thumbs.
 */
@Composable
fun FilmPanel(
    films: List<ProfileInfo>,
    selectedFilmId: String,
    paperLabel: String,
    filmThumbs: Map<String, Bitmap>,
    engineReady: Boolean,
    onSelectFilm: (ProfileInfo) -> Unit,
    onOpenPaperSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by rememberSaveable { mutableStateOf(FilmCategory.ALL) }
    val filteredFilms = remember(films, selectedCategory) {
        when (selectedCategory) {
            FilmCategory.ALL -> films
            FilmCategory.COLOR_NEG -> films.filter { !it.isBw && !it.isPositive }
            FilmCategory.SLIDE -> films.filter { it.isPositive }
            FilmCategory.BW -> films.filter { it.isBw }
        }
    }

    val listState = rememberLazyListState()
    var hasInitialScrolled by remember { mutableStateOf(false) }

    // Gently center the currently active film only when this tab first mounts (never jumping on tap).
    LaunchedEffect(films.isNotEmpty()) {
        if (!hasInitialScrolled && filteredFilms.isNotEmpty()) {
            val idx = filteredFilms.indexOfFirst { it.id == selectedFilmId }
            if (idx >= 0) {
                listState.scrollToItem((idx - 1).coerceAtLeast(0))
            }
            hasInitialScrolled = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
    ) {
        // Top row: Film category pill bar + compact clickable Paper/Scan shortcut pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedPillBar(
                items = FilmCategory.entries,
                selected = selectedCategory,
                label = { it.title },
                onSelect = { selectedCategory = it },
                compact = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            PaperShortcutPill(
                label = paperLabel,
                onClick = onOpenPaperSheet,
            )
        }

        Spacer(Modifier.height(10.dp))

        if (!engineReady && films.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "正在加载胶片光谱库…",
                    style = DarkroomTypography.Caption,
                )
            }
        } else {
            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(
                    items = filteredFilms,
                    key = { it.id },
                ) { film ->
                    val kindTag = when {
                        film.isBw && film.isPositive -> "黑白反转"
                        film.isBw -> "黑白"
                        film.isPositive -> "反转"
                        else -> "彩负"
                    }
                    FilmStockCard(
                        name = film.shortName,
                        isoBadge = film.isoBadge,
                        kindTag = kindTag,
                        thumb = filmThumbs[film.id],
                        selected = film.id == selectedFilmId,
                        onClick = { onSelectFilm(film) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PaperShortcutPill(
    label: String,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "paperShortcutScale",
    )

    Row(
        modifier = Modifier
            .widthIn(max = 128.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .darkroomGlassChrome(
                shape = CircleShape,
                fillColor = DarkroomColors.Surface1,
                borderColor = DarkroomColors.GlassBorder,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        BasicText(
            text = label,
            style = DarkroomTypography.Caption.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = DarkroomColors.TextPrimary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        DarkroomIcon(
            imageVector = DarkroomIcons.ChevronDown,
            contentDescription = "选择相纸",
            tint = DarkroomColors.TextSecondary,
            size = 11.dp,
        )
    }
}

@Composable
private fun ContactSheetTriggerPill(
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "contactTriggerScale",
    )

    Row(
        modifier = Modifier
            .height(32.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .darkroomGlassChrome(
                shape = CircleShape,
                fillColor = if (highlighted) Color(0x2EF5A623) else DarkroomColors.GlassFill,
                borderColor = if (highlighted) Color(0x70F5A623) else DarkroomColors.GlassBorder,
                sheenAlpha = if (highlighted) 0.11f else 0.08f,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            )
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DarkroomIcon(
            imageVector = DarkroomIcons.GridCompare,
            contentDescription = "打开选片灯箱",
            tint = if (highlighted) DarkroomColors.AccentYellow else DarkroomColors.TextPrimary,
            size = 14.dp,
        )
        BasicText(
            text = "选片",
            style = DarkroomTypography.Caption.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) DarkroomColors.AccentYellow else DarkroomColors.TextPrimary,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun SceneDnaBar(
    sceneTitle: String,
    sceneDetail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = DarkroomMotion.PressSpring,
        label = "sceneDnaBarScale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .darkroomGlassChrome(
                shape = CircleShape,
                fillColor = Color(0x1FF5A623),
                borderColor = Color(0x4DF5A623),
                sheenAlpha = 0.08f,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            )
            .padding(horizontal = 10.dp, vertical = 4.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            DarkroomIcon(
                imageVector = DarkroomIcons.Sparkle,
                contentDescription = null,
                tint = DarkroomColors.AccentYellow,
                size = 12.dp,
            )
            BasicText(
                text = if (sceneDetail.isNotBlank()) "$sceneTitle · $sceneDetail" else sceneTitle,
                style = DarkroomTypography.Micro.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkroomColors.TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(
                text = "选片墙",
                style = DarkroomTypography.Micro.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DarkroomColors.AccentYellow,
                ),
                maxLines = 1,
            )
            DarkroomIcon(
                imageVector = DarkroomIcons.ChevronRight,
                contentDescription = null,
                tint = DarkroomColors.AccentYellow,
                size = 11.dp,
            )
        }
    }
}

