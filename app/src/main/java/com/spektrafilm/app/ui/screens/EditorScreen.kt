package com.spektrafilm.app.ui.screens

import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.spektrafilm.app.EditState
import com.spektrafilm.app.EditorTab
import com.spektrafilm.app.FilterBrand
import com.spektrafilm.app.RenderController
import com.spektrafilm.app.ZoomImageView
import com.spektrafilm.app.ui.components.darkroomGlassChrome
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomIcon
import com.spektrafilm.app.ui.theme.DarkroomMotion
import com.spektrafilm.app.ui.theme.DarkroomTypography

/**
 * Root Apple Photos / Pro Camera darkroom editor screen.
 *
 * Uses [BoxWithConstraints] + [movableContentOf] so the native [ZoomImageView] photo stage
 * preserves its exact zoom/pan state seamlessly across Portrait <-> Landscape transitions.
 */
@Composable
fun EditorScreen(
    controller: RenderController,
    onPickPhoto: () -> Unit,
    onPickRaw: () -> Unit,
    onShareUri: (Uri) -> Unit,
) {
    var currentTab by rememberSaveable { mutableStateOf(EditorTab.LOOKS) }
    var selectedBrand by rememberSaveable { mutableStateOf(FilterBrand.RECOMMENDED) }
    var showAdvancedAdjust by rememberSaveable { mutableStateOf(false) }
    var showAdvancedOptics by rememberSaveable { mutableStateOf(false) }
    var selectedAdjustKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedOpticsKey by rememberSaveable { mutableStateOf<String?>(null) }
    var immersiveMode by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<ActiveSheet>(ActiveSheet.None) }
    var showContactSheet by remember { mutableStateOf(false) }
    var lastSourceUriKey by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(controller.sourceUri) {
        val nextKey = controller.sourceUri?.toString()
        if (nextKey != null && nextKey != lastSourceUriKey) {
            lastSourceUriKey = nextKey
            selectedBrand = FilterBrand.RECOMMENDED
            showContactSheet = false
        }
    }

    BackHandler(enabled = immersiveMode && activeSheet == ActiveSheet.None && !showContactSheet) {
        immersiveMode = false
    }

    // Schedule live Style Filter / Recipe thumbnails when viewing LOOKS tab.
    LaunchedEffect(
        controller.hasImage,
        controller.engineReady,
        controller.rawOriginal,
        controller.sceneAnalysis,
        currentTab,
        selectedBrand,
        showContactSheet,
        controller.userRecipes.size,
    ) {
        if (!showContactSheet) {
            controller.cancelContactSheetThumbnails()
        }
        if (controller.hasImage && controller.engineReady && currentTab == EditorTab.LOOKS && !showContactSheet) {
            controller.scheduleFilterThumbnails(selectedBrand)
        }
    }

    // Schedule live Film Stock thumbnails when viewing FILM tab or when non-film params change.
    val filmThumbDeps = remember(controller.editState) {
        controller.editState.copy(film = "", paper = "", activeFilterId = null).toParamsJson(false)
    }
    LaunchedEffect(
        controller.hasImage,
        controller.engineReady,
        controller.rawOriginal,
        currentTab,
        filmThumbDeps,
    ) {
        if (controller.hasImage && controller.engineReady && currentTab == EditorTab.FILM) {
            controller.scheduleFilmThumbnails()
        }
    }

    val toggleImmersiveState = rememberUpdatedState(newValue = {
        immersiveMode = !immersiveMode
    })

    // Single movable ZoomImageView stage preserved across Portrait <-> Landscape orientation swaps.
    val photoStage = remember(controller) {
        movableContentOf {
            val displayedBitmap = if (controller.comparing || controller.shownPreview == null) {
                controller.shownOriginal
            } else {
                controller.shownPreview
            }
            val version = controller.previewVersion
            AndroidView(
                factory = { ctx ->
                    ZoomImageView(ctx).apply {
                        onHold = { holding -> controller.setComparing(holding) }
                        onSingleTap = { toggleImmersiveState.value.invoke() }
                    }
                },
                update = { view ->
                    view.onHold = { holding -> controller.setComparing(holding) }
                    view.onSingleTap = { toggleImmersiveState.value.invoke() }
                    if (version >= 0) {
                        view.setBitmapKeepZoom(displayedBitmap)
                        controller.onPreviewBound(displayedBitmap)
                        view.invalidate()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkroomColors.CanvasBlack),
    ) {
        if (!controller.hasImage) {
            EmptyState(
                engineReady = controller.engineReady,
                backendName = controller.backendName,
                initError = controller.initError,
                onPickPhoto = onPickPhoto,
                onPickRaw = onPickRaw,
            )

            // Floating status / toast overlays while loading initial photo from EmptyState
            StatusOverlays(
                comparing = false,
                busyMessage = controller.busyMessage,
                toastMessage = controller.toastMessage,
                topOffsetDp = 16,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding(),
            )
        } else {
            val state = controller.editState
            val currentFilm = controller.currentFilmProfile()
            val (_, isScanFilm) = controller.resolvedPaper()
            val lookTitle = controller.currentLookTitle()
            val paperLabel = controller.currentPaperLabel()

            val panelContent: @Composable () -> Unit = {
                when (currentTab) {
                    EditorTab.LOOKS -> LooksPanel(
                        selectedBrand = selectedBrand,
                        onSelectBrand = { selectedBrand = it },
                        activeFilterId = state.activeFilterId,
                        userRecipes = controller.userRecipes,
                        filterThumbs = controller.filterThumbs,
                        sceneAnalysis = controller.sceneAnalysis,
                        onOpenContactSheet = {
                            activeSheet = ActiveSheet.None
                            showContactSheet = true
                        },
                        onSelectFilter = controller::applyFilter,
                        onSaveRecipeClick = { activeSheet = ActiveSheet.SaveRecipe(null) },
                        onManageRecipeLongClick = { recipe ->
                            activeSheet = ActiveSheet.ManageRecipe(recipe)
                        },
                    )

                    EditorTab.FILM -> FilmPanel(
                        films = controller.films,
                        selectedFilmId = state.film,
                        paperLabel = paperLabel,
                        filmThumbs = controller.filmThumbs,
                        engineReady = controller.engineReady,
                        onSelectFilm = { film -> controller.selectFilm(film.id) },
                        onOpenPaperSheet = { activeSheet = ActiveSheet.Paper },
                    )

                    EditorTab.ADJUST -> AdjustAndOpticsPanel(
                        tab = EditorTab.ADJUST,
                        state = state,
                        currentFilm = currentFilm,
                        isScanFilm = isScanFilm,
                        showAdvanced = showAdvancedAdjust,
                        onShowAdvancedChange = { showAdvancedAdjust = it },
                        selectedKey = selectedAdjustKey,
                        onSelectKey = { selectedAdjustKey = it },
                        onSetParam = controller::setParam,
                        onCommitSnapshot = controller::commitSnapshot,
                        onToggleBypass = controller::toggleBypass,
                        onResetParam = controller::resetParam,
                        onResetTab = { controller.resetTab(EditorTab.ADJUST) },
                        onDisabledTap = controller::showToast,
                    )

                    EditorTab.OPTICS -> AdjustAndOpticsPanel(
                        tab = EditorTab.OPTICS,
                        state = state,
                        currentFilm = currentFilm,
                        isScanFilm = isScanFilm,
                        showAdvanced = showAdvancedOptics,
                        onShowAdvancedChange = { showAdvancedOptics = it },
                        selectedKey = selectedOpticsKey,
                        onSelectKey = { selectedOpticsKey = it },
                        onSetParam = controller::setParam,
                        onCommitSnapshot = controller::commitSnapshot,
                        onToggleBypass = controller::toggleBypass,
                        onResetParam = controller::resetParam,
                        onResetTab = { controller.resetTab(EditorTab.OPTICS) },
                        onDisabledTap = controller::showToast,
                    )

                    EditorTab.FRAME -> FramePanel(
                        state = state,
                        onSetParam = controller::setParam,
                        onCommitSnapshot = controller::commitSnapshot,
                        onResetParam = controller::resetParam,
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

                if (isLandscape) {
                    // ---- Landscape split layout: Photo stage left, compact 340dp side dock right ----
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(DarkroomColors.CanvasBlack),
                        ) {
                            photoStage()

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !immersiveMode,
                                enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 2 },
                                exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 2 },
                                modifier = Modifier.align(Alignment.TopCenter),
                            ) {
                                EditorTopBar(
                                    lookTitle = lookTitle,
                                    paperSubtitle = paperLabel,
                                    canUndo = controller.canUndo,
                                    canRedo = controller.canRedo,
                                    comparing = controller.comparing,
                                    exporting = controller.exporting,
                                    hasImage = controller.hasImage,
                                    onImportClick = { activeSheet = ActiveSheet.Import },
                                    onUndo = controller::undo,
                                    onRedo = controller::redo,
                                    onPaperClick = { activeSheet = ActiveSheet.Paper },
                                    onComparingChange = controller::setComparing,
                                    onExportClick = { activeSheet = ActiveSheet.Export },
                                    onInspectorClick = { activeSheet = ActiveSheet.Inspector },
                                )
                            }

                            StatusOverlays(
                                comparing = controller.comparing,
                                busyMessage = controller.busyMessage,
                                toastMessage = controller.toastMessage,
                                topOffsetDp = if (immersiveMode) 16 else 62,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding(),
                            )
                        }

                        AnimatedVisibility(
                            visible = !immersiveMode,
                            enter = fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it },
                            exit = fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { it },
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(340.dp)
                                    .fillMaxHeight()
                                    .background(DarkroomColors.PanelBg),
                            ) {
                                // Hairline left separator
                                Box(
                                    modifier = Modifier
                                        .width(0.5.dp)
                                        .fillMaxHeight()
                                        .background(DarkroomColors.Separator),
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .statusBarsPadding()
                                        .navigationBarsPadding(),
                                ) {
                                    DarkroomTabStrip(
                                        selectedTab = currentTab,
                                        state = state,
                                        onSelectTab = { currentTab = it },
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(0.5.dp)
                                            .background(DarkroomColors.Separator),
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        panelContent()
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // ---- Portrait layout: OLED photo canvas + floating top bar + bottom darkroom dock ----
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(DarkroomColors.CanvasBlack),
                        ) {
                            photoStage()

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !immersiveMode,
                                enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 2 },
                                exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 2 },
                                modifier = Modifier.align(Alignment.TopCenter),
                            ) {
                                EditorTopBar(
                                    lookTitle = lookTitle,
                                    paperSubtitle = paperLabel,
                                    canUndo = controller.canUndo,
                                    canRedo = controller.canRedo,
                                    comparing = controller.comparing,
                                    exporting = controller.exporting,
                                    hasImage = controller.hasImage,
                                    onImportClick = { activeSheet = ActiveSheet.Import },
                                    onUndo = controller::undo,
                                    onRedo = controller::redo,
                                    onPaperClick = { activeSheet = ActiveSheet.Paper },
                                    onComparingChange = controller::setComparing,
                                    onExportClick = { activeSheet = ActiveSheet.Export },
                                    onInspectorClick = { activeSheet = ActiveSheet.Inspector },
                                )
                            }

                            StatusOverlays(
                                comparing = controller.comparing,
                                busyMessage = controller.busyMessage,
                                toastMessage = controller.toastMessage,
                                topOffsetDp = if (immersiveMode) 16 else 62,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding(),
                            )
                        }

                        AnimatedVisibility(
                            visible = !immersiveMode,
                            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it },
                            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkroomColors.PanelBg)
                                    .navigationBarsPadding(),
                            ) {
                                // Subtle 0.5dp top glass edge separating photo canvas from dock
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.5.dp)
                                        .background(DarkroomColors.Separator),
                                )

                                panelContent()

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .height(0.5.dp)
                                        .background(Color(0x14FFFFFF)),
                                )

                                DarkroomTabStrip(
                                    selectedTab = currentTab,
                                    state = state,
                                    onSelectTab = { currentTab = it },
                                )
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // Modal Bottom Sheets (always layered above portrait & landscape chrome)
        // =====================================================================

        ImportSheet(
            visible = activeSheet is ActiveSheet.Import,
            onDismiss = { activeSheet = ActiveSheet.None },
            onPickPhoto = onPickPhoto,
            onPickRaw = onPickRaw,
        )

        PaperSheet(
            visible = activeSheet is ActiveSheet.Paper,
            onDismiss = { activeSheet = ActiveSheet.None },
            currentFilm = controller.currentFilmProfile(),
            currentFilmId = controller.editState.film,
            selectedPaperId = controller.editState.paper,
            profiles = controller.profiles,
            onSelectPaper = controller::selectPaper,
        )

        ExportSheet(
            visible = activeSheet is ActiveSheet.Export,
            onDismiss = { activeSheet = ActiveSheet.None },
            initialEdge = controller.exportEdge,
            initialQuality = controller.exportQuality,
            initialKeepExif = controller.preserveExif,
            hasExif = controller.exifSnapshot?.hasAnyData == true,
            exporting = controller.exporting,
            onExport = { edge, quality, keepExif, shareAfter ->
                controller.export(
                    edge = edge,
                    quality = quality,
                    keepExif = keepExif,
                    shareAfter = shareAfter,
                    onShareReady = onShareUri,
                )
            },
        )

        val saveSheet = activeSheet as? ActiveSheet.SaveRecipe
        val activeParamCount = remember(controller.editState) {
            controller.editState.effectiveValues().count { !it.key.startsWith("ui.frame_") }
        }
        RecipeSaveSheet(
            visible = saveSheet != null,
            renaming = saveSheet?.renaming,
            recipePreviewSummary = "${controller.currentLookTitle()} · ${controller.currentPaperLabel()} · $activeParamCount 项调节",
            onDismiss = { activeSheet = ActiveSheet.None },
            onConfirm = { name, renamingId ->
                if (renamingId != null) {
                    controller.renameRecipe(renamingId, name)
                } else {
                    controller.createRecipe(name)
                    selectedBrand = FilterBrand.CUSTOM
                }
            },
        )

        val manageSheet = activeSheet as? ActiveSheet.ManageRecipe
        RecipeManageSheet(
            visible = manageSheet != null,
            recipe = manageSheet?.recipe,
            onDismiss = { activeSheet = ActiveSheet.None },
            onRenameClick = { target ->
                activeSheet = ActiveSheet.SaveRecipe(renaming = target)
            },
            onDeleteClick = { target ->
                controller.deleteRecipe(target.id)
            },
        )

        InspectorSheet(
            visible = activeSheet is ActiveSheet.Inspector,
            onDismiss = { activeSheet = ActiveSheet.None },
            hasImage = controller.hasImage,
            sourceDisplayName = controller.sourceDisplayName,
            sourceIsRaw = controller.sourceIsRaw,
            exif = controller.exifSnapshot,
            backendName = controller.backendName,
            telemetry = controller.lastTelemetry,
            useGpu = controller.useGpu,
            sessionGpuDisabled = controller.sessionGpuDisabled,
            onUseGpuChange = controller::setUseGpu,
            onResetAll = { controller.resetAll(keepFilm = true) },
        )

        // =====================================================================
        // Full-Screen Darkroom Contact Sheet Lightbox (topmost overlay)
        // =====================================================================

        StyleContactSheet(
            visible = showContactSheet && controller.hasImage,
            sceneAnalysis = controller.sceneAnalysis,
            activeFilterId = controller.editState.activeFilterId,
            userRecipes = controller.userRecipes,
            originalBitmap = controller.rawOriginal ?: controller.shownOriginal,
            contactThumbs = controller.contactThumbs,
            filterThumbs = controller.filterThumbs,
            onSelectFilter = controller::applyFilter,
            onRequestThumbnails = controller::scheduleContactSheetThumbnails,
            onDismiss = {
                showContactSheet = false
                controller.cancelContactSheetThumbnails()
            },
        )
    }
}

/**
 * 5 evenly-spaced fixed-width Apple darkroom bottom tabs with SF-style icons & amber modified dots.
 */
@Composable
private fun DarkroomTabStrip(
    selectedTab: EditorTab,
    state: EditState,
    onSelectTab: (EditorTab) -> Unit,
) {
    val view = LocalView.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (tab in EditorTab.entries) {
            val selected = tab == selectedTab
            val modified = when (tab) {
                EditorTab.LOOKS -> state.activeFilterId != null
                EditorTab.FILM -> state.paper.isNotEmpty()
                EditorTab.ADJUST -> state.hasModifiedInTab(EditorTab.ADJUST)
                EditorTab.OPTICS -> state.hasModifiedInTab(EditorTab.OPTICS)
                EditorTab.FRAME -> state.hasModifiedInTab(EditorTab.FRAME)
            }
            val icon = when (tab) {
                EditorTab.LOOKS -> DarkroomIcons.TabLooks
                EditorTab.FILM -> DarkroomIcons.TabFilm
                EditorTab.ADJUST -> DarkroomIcons.TabAdjust
                EditorTab.OPTICS -> DarkroomIcons.TabOptics
                EditorTab.FRAME -> DarkroomIcons.TabFrame
            }

            val interactionSource = remember(tab) { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.92f else 1f,
                animationSpec = DarkroomMotion.PressSpring,
                label = "tabScale",
            )
            val tint by animateColorAsState(
                targetValue = if (selected) DarkroomColors.Accent else DarkroomColors.TextSecondary,
                animationSpec = DarkroomMotion.ColorSpring,
                label = "tabTint",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = {
                            if (!selected) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelectTab(tab)
                            }
                        },
                    )
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                DarkroomIcon(
                    imageVector = icon,
                    contentDescription = tab.title,
                    tint = tint,
                    size = 20.dp,
                )
                BasicText(
                    text = tab.title,
                    style = DarkroomTypography.Micro.copy(
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                    ),
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier.height(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (modified) {
                        Box(
                            modifier = Modifier
                                .size(3.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) DarkroomColors.AccentYellow else DarkroomColors.Accent.copy(alpha = 0.85f),
                                ),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating top overlays: Apple yellow "原图" badge during hold-to-compare, delayed frosted
 * loading pill, and auto-dismissing subtle toast banner.
 */
@Composable
private fun StatusOverlays(
    comparing: Boolean,
    busyMessage: String?,
    toastMessage: String?,
    topOffsetDp: Int,
    modifier: Modifier = Modifier,
) {
    var lastBusy by remember { mutableStateOf("") }
    if (busyMessage != null) lastBusy = busyMessage
    var lastToast by remember { mutableStateOf("") }
    if (toastMessage != null) lastToast = toastMessage

    Column(
        modifier = modifier
            .padding(top = topOffsetDp.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Apple Photos yellow "原图" badge while comparing
        AnimatedVisibility(
            visible = comparing,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.9f, animationSpec = tween(140)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f, animationSpec = tween(120)),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(DarkroomColors.AccentYellow, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                BasicText(
                    text = "原图",
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = DarkroomColors.AccentOnFill,
                    ),
                    maxLines = 1,
                )
            }
        }

        // Delayed frosted loading pill
        AnimatedVisibility(
            visible = busyMessage != null && !comparing,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140)),
        ) {
            Row(
                modifier = Modifier
                    .darkroomGlassChrome(
                        shape = CircleShape,
                        fillColor = Color(0xCC141417),
                        borderColor = DarkroomColors.GlassBorder,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DarkroomSpinner()
                BasicText(
                    text = lastBusy,
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkroomColors.TextPrimary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Subtle auto-dismissing toast banner
        AnimatedVisibility(
            visible = toastMessage != null && !comparing,
            enter = fadeIn(tween(160)) + slideInVertically(tween(180)) { -it / 3 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 },
        ) {
            Row(
                modifier = Modifier
                    .darkroomGlassChrome(
                        shape = CircleShape,
                        fillColor = Color(0xD91A1A1E),
                        borderColor = Color(0x44F5A623),
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(DarkroomColors.Accent),
                )
                BasicText(
                    text = lastToast,
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkroomColors.TextPrimary,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DarkroomSpinner(
    modifier: Modifier = Modifier,
    color: Color = DarkroomColors.Accent,
) {
    val transition = rememberInfiniteTransition(label = "darkroomSpinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
        ),
        label = "spinnerAngle",
    )
    Canvas(modifier = modifier.size(13.dp)) {
        val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(
            color = color.copy(alpha = 0.24f),
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 108f,
            useCenter = false,
            style = stroke,
        )
    }
}
