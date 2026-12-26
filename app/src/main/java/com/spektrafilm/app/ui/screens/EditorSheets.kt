package com.spektrafilm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.EditState
import com.spektrafilm.app.EditorStore
import com.spektrafilm.app.ExifSnapshot
import com.spektrafilm.app.ProfileInfo
import com.spektrafilm.app.RenderTelemetry
import com.spektrafilm.app.StyleFilter
import com.spektrafilm.app.ui.components.DarkroomBottomSheet
import com.spektrafilm.app.ui.components.SegmentedPillBar
import com.spektrafilm.app.ui.components.SheetActionRow
import com.spektrafilm.app.ui.components.SheetDivider
import com.spektrafilm.app.ui.components.SheetMetaRow
import com.spektrafilm.app.ui.components.SheetSectionHeader
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomIcon
import com.spektrafilm.app.ui.theme.DarkroomSwitch
import com.spektrafilm.app.ui.theme.DarkroomTypography
import com.spektrafilm.app.ui.theme.GlassPillButton

/** Modal sheet currently presented over the darkroom editor. */
sealed interface ActiveSheet {
    data object None : ActiveSheet
    data object Import : ActiveSheet
    data object Paper : ActiveSheet
    data object Export : ActiveSheet
    data class SaveRecipe(val renaming: StyleFilter? = null) : ActiveSheet
    data class ManageRecipe(val recipe: StyleFilter) : ActiveSheet
    data object Inspector : ActiveSheet
}

private val ExportSizes = listOf(4096, 6144, 8192, 0)
private val ExportQualities = listOf(85, 92, 95, 98)

/**
 * 1. Import sheet: pick standard gallery photo or linear RAW (DNG) file.
 */
@Composable
fun ImportSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickRaw: () -> Unit,
) {
    DarkroomBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "打开照片",
        subtitle = "选择相册照片或线性 RAW 原始底片",
    ) {
        SheetActionRow(
            title = "相册照片（JPEG / HEIF）",
            subtitle = "从系统相册选取照片快速模拟",
            icon = DarkroomIcons.PhotoPlus,
            showChevron = true,
            accent = true,
            onClick = {
                onDismiss()
                onPickPhoto()
            },
        )
        Spacer(Modifier.height(8.dp))
        SheetActionRow(
            title = "导入 RAW (DNG)",
            subtitle = "线性传感数据，高光滚降最接近真实胶片",
            icon = DarkroomIcons.RawBadge,
            showChevron = true,
            onClick = {
                onDismiss()
                onPickRaw()
            },
        )
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * 2. Paper & output path sheet: Auto recommendation, compatible print papers, and direct film scan.
 */
@Composable
fun PaperSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    currentFilm: ProfileInfo?,
    currentFilmId: String,
    selectedPaperId: String,
    profiles: List<ProfileInfo>,
    onSelectPaper: (String) -> Unit,
) {
    val compatiblePapers = remember(currentFilm, profiles) {
        EditorStore.papersFor(currentFilm, profiles)
    }
    val (autoPaper, autoScan) = remember(currentFilmId, profiles) {
        EditorStore.resolvePaper(EditState(film = currentFilmId, paper = ""), profiles)
    }
    val autoSubtitle = remember(autoPaper, autoScan, profiles) {
        if (autoScan) {
            "默认路径：直接光学扫描"
        } else {
            val paperName = profiles.firstOrNull { it.id == autoPaper }?.name ?: autoPaper
            "默认推荐相纸：$paperName"
        }
    }
    val scrollState = rememberScrollState()

    DarkroomBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "输出路径与相纸",
        subtitle = currentFilm?.let { "${it.name} · ${it.kindLabel}" },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Auto recommendation
            SheetActionRow(
                title = "自动推荐",
                subtitle = autoSubtitle,
                icon = DarkroomIcons.Sparkle,
                accent = selectedPaperId.isEmpty(),
                trailingContent = if (selectedPaperId.isEmpty()) {
                    {
                        DarkroomIcon(
                            imageVector = DarkroomIcons.Check,
                            contentDescription = "已选中",
                            tint = DarkroomColors.Accent,
                            size = 18.dp,
                        )
                    }
                } else {
                    null
                },
                onClick = {
                    onSelectPaper("")
                    onDismiss()
                },
            )

            // Compatible enlarger print papers
            if (compatiblePapers.isNotEmpty()) {
                SheetSectionHeader(
                    title = "暗房放大机相纸",
                    trailingText = "${compatiblePapers.size} 款可用",
                )
                for (paper in compatiblePapers) {
                    val isSelected = selectedPaperId == paper.id
                    SheetActionRow(
                        title = paper.shortName,
                        subtitle = paper.name.takeIf { it != paper.shortName },
                        accent = isSelected,
                        trailingContent = if (isSelected) {
                            {
                                DarkroomIcon(
                                    imageVector = DarkroomIcons.Check,
                                    contentDescription = "已选中",
                                    tint = DarkroomColors.Accent,
                                    size = 18.dp,
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            onSelectPaper(paper.id)
                            onDismiss()
                        },
                    )
                }
            }

            // Direct film scan
            SheetSectionHeader(title = "底片直接扫描")
            val scanSelected = selectedPaperId == EditState.SCAN_FILM
            val isPositive = currentFilm?.isPositive == true
            SheetActionRow(
                title = if (isPositive) "直接扫描（反转正像）" else "扫描底片（原始负像）",
                subtitle = if (isPositive) {
                    "直接对反转片进行光谱扫描输出"
                } else {
                    "跳过放大机与相纸印放，直接扫描负片片基"
                },
                accent = scanSelected,
                trailingContent = if (scanSelected) {
                    {
                        DarkroomIcon(
                            imageVector = DarkroomIcons.Check,
                            contentDescription = "已选中",
                            tint = DarkroomColors.Accent,
                            size = 18.dp,
                        )
                    }
                } else {
                    null
                },
                onClick = {
                    onSelectPaper(EditState.SCAN_FILM)
                    onDismiss()
                },
            )

            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * 3. Export sheet: resolution (4096 / 6144 / 8192 / 原图), JPEG quality (85 / 92 / 95 / 98),
 * EXIF preservation toggle, Save to Gallery, and Export & Share actions.
 */
@Composable
fun ExportSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    initialEdge: Int,
    initialQuality: Int,
    initialKeepExif: Boolean,
    hasExif: Boolean,
    exporting: Boolean,
    onExport: (edge: Int, quality: Int, keepExif: Boolean, shareAfter: Boolean) -> Unit,
) {
    var edge by remember { mutableIntStateOf(initialEdge) }
    var quality by remember { mutableIntStateOf(initialQuality) }
    var keepExif by remember { mutableStateOf(initialKeepExif) }

    LaunchedEffect(visible) {
        if (visible) {
            edge = if (initialEdge in ExportSizes) initialEdge else 4096
            quality = if (initialQuality in ExportQualities) initialQuality else 95
            keepExif = initialKeepExif
        }
    }

    val edgeDescription = when (edge) {
        4096 -> "长边 4096 px · 约 1200 万像素，均衡速度与画质"
        6144 -> "长边 6144 px · 约 2800 万像素，细腻银盐颗粒"
        8192 -> "长边 8192 px · 约 5000 万像素，大幅面冲印"
        else -> "保留原图完整像素尺寸（大文件耗时较长）"
    }

    val scrollState = rememberScrollState()

    DarkroomBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "导出照片",
        subtitle = "输出 sRGB JPEG 至相册 Pictures / Spektrafilm",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            SheetSectionHeader(
                title = "输出尺寸",
                trailingText = if (edge == 0) "原图" else "${edge} px",
            )
            SegmentedPillBar(
                items = ExportSizes,
                selected = edge,
                label = { if (it == 0) "原图" else it.toString() },
                onSelect = { edge = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = edgeDescription,
                style = DarkroomTypography.Caption.copy(
                    fontSize = 11.5.sp,
                    color = DarkroomColors.TextTertiary,
                ),
                modifier = Modifier.padding(horizontal = 6.dp),
            )

            Spacer(Modifier.height(8.dp))

            SheetSectionHeader(
                title = "JPEG 质量",
                trailingText = "$quality%",
            )
            SegmentedPillBar(
                items = ExportQualities,
                selected = quality,
                label = { "$it%" },
                onSelect = { quality = it },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            SheetActionRow(
                title = "保留 EXIF 信息",
                subtitle = if (hasExif) {
                    "保留相机、镜头、曝光与拍摄时间，并写入配方备注"
                } else {
                    "写入软件标识与当前暗房配方备注"
                },
                trailingContent = {
                    DarkroomSwitch(
                        checked = keepExif,
                        onCheckedChange = { keepExif = it },
                    )
                },
                onClick = { keepExif = !keepExif },
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassPillButton(
                    text = "导出并分享",
                    icon = DarkroomIcons.Share,
                    enabled = !exporting,
                    onClick = {
                        onDismiss()
                        onExport(edge, quality, keepExif, true)
                    },
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    text = "保存到相册",
                    icon = DarkroomIcons.Export,
                    accent = true,
                    enabled = !exporting,
                    onClick = {
                        onDismiss()
                        onExport(edge, quality, keepExif, false)
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * 4a. Save new custom recipe or rename an existing recipe sheet using pure Foundation BasicTextField.
 */
@Composable
fun RecipeSaveSheet(
    visible: Boolean,
    renaming: StyleFilter?,
    recipePreviewSummary: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, renamingId: String?) -> Unit,
) {
    var lastRenaming by remember { mutableStateOf<StyleFilter?>(null) }
    if (visible) {
        lastRenaming = renaming
    }
    val target = if (visible) renaming else lastRenaming

    var nameInput by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(visible, renaming?.id) {
        if (visible) {
            nameInput = renaming?.name ?: ""
        }
    }

    val isRename = target != null
    val canConfirm = nameInput.trim().isNotEmpty()
    val inputShape = remember { RoundedCornerShape(14.dp) }

    fun submit() {
        val trimmed = nameInput.trim()
        if (trimmed.isNotEmpty()) {
            onConfirm(trimmed, target?.id)
            onDismiss()
        }
    }

    DarkroomBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = if (isRename) "重命名配方" else "保存当前配方",
        subtitle = if (isRename) target?.subtitle else recipePreviewSummary,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(inputShape)
                    .background(DarkroomColors.Surface1, inputShape)
                    .border(
                        width = if (focused) 1.dp else 0.75.dp,
                        color = if (focused) DarkroomColors.Accent else DarkroomColors.GlassBorder,
                        shape = inputShape,
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                if (nameInput.isEmpty()) {
                    BasicText(
                        text = "输入配方名称，例如：暖调扫街 / 日系清透",
                        style = DarkroomTypography.Subtitle.copy(
                            color = DarkroomColors.TextTertiary,
                        ),
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 28) nameInput = it },
                    singleLine = true,
                    textStyle = DarkroomTypography.Subtitle.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkroomColors.TextPrimary,
                    ),
                    cursorBrush = SolidColor(DarkroomColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassPillButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    text = if (isRename) "保存名称" else "保存配方",
                    icon = DarkroomIcons.Check,
                    accent = true,
                    enabled = canConfirm,
                    onClick = ::submit,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * 4b. Long-press management sheet for user-saved custom recipes (Rename / Delete).
 */
@Composable
fun RecipeManageSheet(
    visible: Boolean,
    recipe: StyleFilter?,
    onDismiss: () -> Unit,
    onRenameClick: (StyleFilter) -> Unit,
    onDeleteClick: (StyleFilter) -> Unit,
) {
    var lastRecipe by remember { mutableStateOf<StyleFilter?>(null) }
    if (recipe != null) {
        lastRecipe = recipe
    }
    val target = recipe ?: lastRecipe

    DarkroomBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = target?.name ?: "自定义配方",
        subtitle = target?.let { "${it.subtitle} · 长按管理自定义配方" },
    ) {
        if (target != null) {
            SheetActionRow(
                title = "重命名配方",
                icon = DarkroomIcons.EditPencil,
                showChevron = true,
                onClick = { onRenameClick(target) },
            )
            Spacer(Modifier.height(8.dp))
            SheetActionRow(
                title = "删除配方",
                subtitle = "从「我的配方」列表中永久移除",
                icon = DarkroomIcons.Trash,
                destructive = true,
                onClick = {
                    onDeleteClick(target)
                    onDismiss()
                },
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * 5. Inspector & settings sheet: EXIF readout, spectral engine telemetry, GPU switch,
 * Reset All Parameters, and About Spektrafilm.
 */
@Composable
fun InspectorSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    hasImage: Boolean,
    sourceDisplayName: String?,
    sourceIsRaw: Boolean,
    exif: ExifSnapshot?,
    backendName: String,
    telemetry: RenderTelemetry?,
    useGpu: Boolean,
    sessionGpuDisabled: Boolean,
    onUseGpuChange: (Boolean) -> Unit,
    onResetAll: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val effectiveGpu = useGpu && !sessionGpuDisabled

    DarkroomBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "暗房信息与设置",
        subtitle = if (hasImage) sourceDisplayName ?: "当前照片" else "Spektrafilm 光谱暗房",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 490.dp)
                .verticalScroll(scrollState),
        ) {
            // ---- EXIF & Source Metadata ----
            if (hasImage) {
                SheetSectionHeader(
                    title = "照片与 EXIF",
                    trailingText = if (sourceIsRaw) "RAW" else "sRGB",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(DarkroomColors.Surface1)
                        .border(0.5.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    SheetMetaRow(
                        label = "输入格式",
                        value = if (sourceIsRaw) "线性 RAW 底片" else "标准 sRGB 图像",
                    )
                    if (exif != null && exif.hasAnyData) {
                        if (exif.cameraTitle.isNotBlank()) {
                            SheetDivider()
                            SheetMetaRow(label = "相机", value = exif.cameraTitle)
                        }
                        if (!exif.lensModel.isNullOrBlank()) {
                            SheetDivider()
                            SheetMetaRow(label = "镜头", value = exif.lensModel)
                        }
                        if (exif.summary.isNotBlank()) {
                            SheetDivider()
                            SheetMetaRow(label = "曝光参数", value = exif.summary)
                        }
                        if (!exif.dateTimeOriginal.isNullOrBlank()) {
                            SheetDivider()
                            SheetMetaRow(label = "拍摄时间", value = exif.dateTimeOriginal)
                        }
                    } else {
                        SheetDivider()
                        SheetMetaRow(label = "EXIF", value = "无拍摄元数据")
                    }
                }
            }

            // ---- Spectral Engine & Telemetry ----
            SheetSectionHeader(title = "光谱渲染引擎")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DarkroomColors.Surface1)
                    .border(0.5.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                SheetMetaRow(
                    label = "当前后端",
                    value = telemetry?.backend ?: backendName,
                )
                if (telemetry != null) {
                    SheetDivider()
                    SheetMetaRow(
                        label = "预览分辨率",
                        value = "${telemetry.width} × ${telemetry.height}",
                    )
                    SheetDivider()
                    SheetMetaRow(
                        label = "上次渲染耗时",
                        value = "${telemetry.millis} ms",
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            SheetActionRow(
                title = "使用 GPU 加速",
                subtitle = if (sessionGpuDisabled) {
                    "本次会话 GPU 出现回退，重新开启可再次尝试"
                } else {
                    "利用硬件 GPU 加速物理光谱模拟"
                },
                trailingContent = {
                    DarkroomSwitch(
                        checked = effectiveGpu,
                        onCheckedChange = onUseGpuChange,
                    )
                },
                onClick = { onUseGpuChange(!effectiveGpu) },
            )

            // ---- Reset All ----
            if (hasImage) {
                Spacer(Modifier.height(8.dp))
                SheetActionRow(
                    title = "重置全部参数",
                    subtitle = "恢复当前胶片的默认相纸、调色、质感与相框",
                    icon = DarkroomIcons.Reset,
                    destructive = true,
                    onClick = {
                        onResetAll()
                        onDismiss()
                    },
                )
            }

            // ---- About Spektrafilm ----
            SheetSectionHeader(title = "关于 Spektrafilm")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DarkroomColors.Surface1)
                    .border(0.5.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BasicText(
                    text = "物理光谱胶片模拟：底片曝光 → 显影（DIR 耦合剂、卤化银颗粒、片基光晕）→ 放大机印放 → 光学扫描。",
                    style = DarkroomTypography.Caption.copy(
                        color = DarkroomColors.TextPrimary.copy(alpha = 0.88f),
                        lineHeight = 18.sp,
                    ),
                )
                BasicText(
                    text = "引擎基于 spektrafilm（Andrea Volpato，GPLv3）的 Rust 移植 spektrafilm-rs（GPLv3）；胶片与相纸光谱数据采用 CC BY-SA 4.0。",
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 11.5.sp,
                        color = DarkroomColors.TextSecondary,
                        lineHeight = 17.sp,
                    ),
                )
                BasicText(
                    text = "手势提示：双指缩放查看颗粒 · 双击 1×/3× 放大 · 单击画面隐藏工具栏 · 长按画面或顶部对比键预览原图。",
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 11.5.sp,
                        color = DarkroomColors.TextTertiary,
                        lineHeight = 17.sp,
                    ),
                )
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}
