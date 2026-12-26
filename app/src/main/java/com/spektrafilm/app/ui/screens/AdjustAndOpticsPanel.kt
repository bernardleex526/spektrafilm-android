package com.spektrafilm.app.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.ChoiceDef
import com.spektrafilm.app.EditState
import com.spektrafilm.app.EditorTab
import com.spektrafilm.app.ParamDef
import com.spektrafilm.app.Params
import com.spektrafilm.app.ProfileInfo
import com.spektrafilm.app.SliderDef
import com.spektrafilm.app.ToggleDef
import com.spektrafilm.app.ui.components.CircularDial
import com.spektrafilm.app.ui.components.RulerScrubber
import com.spektrafilm.app.ui.components.SegmentedPillBar
import com.spektrafilm.app.ui.components.darkroomGlassChrome
import com.spektrafilm.app.ui.icons.DarkroomIcons
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomSwitch
import com.spektrafilm.app.ui.theme.DarkroomTypography
import com.spektrafilm.app.ui.theme.GlassPillButton

/**
 * Shared Apple Photos-style darkroom parameter panel for [EditorTab.ADJUST] and [EditorTab.OPTICS].
 *
 * Structure:
 * - Top slim bar: Basic / Advanced toggle + bypassed indicator tag / tab Reset pill
 * - Middle fixed-height (~96dp) control stage: [RulerScrubber], [SegmentedPillBar], or [DarkroomSwitch]
 * - Bottom horizontal dial carousel: [CircularDial] strip supporting tap-to-select,
 *   re-tap-to-bypass (A/B mute/unmute), toggle taps, and disabled-reason toast feedback.
 */
@Composable
fun AdjustAndOpticsPanel(
    tab: EditorTab,
    state: EditState,
    currentFilm: ProfileInfo?,
    isScanFilm: Boolean,
    showAdvanced: Boolean,
    onShowAdvancedChange: (Boolean) -> Unit,
    selectedKey: String?,
    onSelectKey: (String) -> Unit,
    onSetParam: (ParamDef, Any, Boolean) -> Unit,
    onCommitSnapshot: (EditState) -> Unit,
    onToggleBypass: (String) -> Unit,
    onResetParam: (ParamDef) -> Unit,
    onResetTab: () -> Unit,
    onDisabledTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val defs = remember(tab, showAdvanced) {
        Params.forTab(tab, includeAdvanced = showAdvanced)
    }

    val activeDef = defs.firstOrNull { it.key == selectedKey }
        ?: defs.firstOrNull { def ->
            val reason = Params.disabledReason(def, state, currentFilm, isScanFilm)
            reason == null || Params.autoActivateParentKey(def) != null
        }
        ?: defs.firstOrNull()

    val latestState by rememberUpdatedState(state)
    var beforeDrag by remember(tab) { mutableStateOf<EditState?>(null) }

    val hasTabMods = state.hasModifiedInTab(tab) ||
        Params.forTab(tab).any { state.isModified(it) }
    val activeIsBypassed = activeDef != null && state.isBypassed(activeDef)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
    ) {
        // ---- Top slim strip: Basic / Advanced pill + Bypass tag / Reset ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SegmentedPillBar(
                items = listOf(false, true),
                selected = showAdvanced,
                label = { if (it) "暗房进阶" else "基础调节" },
                onSelect = onShowAdvancedChange,
                compact = true,
            )

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (activeIsBypassed && activeDef != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DarkroomColors.AccentDim)
                            .border(0.6.dp, Color(0x66F5A623), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onToggleBypass(activeDef.key)
                                },
                            )
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        BasicText(
                            text = "已旁路 · 点圆环恢复",
                            style = DarkroomTypography.Micro.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkroomColors.AccentYellow,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else if (hasTabMods) {
                    GlassPillButton(
                        text = "重置",
                        icon = DarkroomIcons.Reset,
                        onClick = onResetTab,
                        compact = true,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // ---- Middle fixed-height control area (~96dp so layout never jumps) ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (activeDef != null) {
                val activeReason = Params.disabledReason(activeDef, state, currentFilm, isScanFilm)
                val isAutoActivatable = Params.autoActivateParentKey(activeDef) != null
                val controlEnabled = activeReason == null || isAutoActivatable
                val displayHint = activeReason ?: activeDef.hint

                when (activeDef) {
                    is SliderDef -> {
                        val rawVal = (state.rawValue(activeDef) as Number).toDouble()
                        RulerScrubber(
                            label = activeDef.label,
                            hint = displayHint,
                            value = rawVal,
                            min = activeDef.min,
                            max = activeDef.max,
                            step = activeDef.step,
                            defaultValue = activeDef.default,
                            formattedValue = activeDef.formatValue(rawVal),
                            isModified = state.isActiveModified(activeDef),
                            enabled = controlEnabled,
                            onValueChange = { v -> onSetParam(activeDef, v, false) },
                            onDragStart = { beforeDrag = latestState },
                            onDragEnd = {
                                beforeDrag?.let(onCommitSnapshot)
                                beforeDrag = null
                            },
                            onReset = { onResetParam(activeDef) },
                        )
                    }

                    is ChoiceDef -> {
                        val rawVal = state.rawValue(activeDef)
                        val parentInactive = isAutoActivatable && activeReason != null
                        val nullableOptions: List<Pair<String, Any>?> = remember(activeDef.key) {
                            activeDef.options.map { it }
                        }
                        val selectedOption: Pair<String, Any>? = if (parentInactive) {
                            null
                        } else {
                            activeDef.options.firstOrNull { Params.sameValue(it.second, rawVal) }
                                ?: activeDef.options.firstOrNull()
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (controlEnabled) 1f else 0.38f)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                ) {
                                    BasicText(
                                        text = activeDef.label,
                                        style = DarkroomTypography.Label.copy(
                                            color = DarkroomColors.TextPrimary,
                                        ),
                                        maxLines = 1,
                                    )
                                    if (displayHint.isNotEmpty()) {
                                        BasicText(
                                            text = displayHint,
                                            style = DarkroomTypography.Caption.copy(
                                                fontSize = 10.5.sp,
                                                color = if (parentInactive) DarkroomColors.Accent else DarkroomColors.TextSecondary,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (state.isModified(activeDef) && controlEnabled) {
                                    GlassPillButton(
                                        text = "默认",
                                        onClick = { onResetParam(activeDef) },
                                        compact = true,
                                    )
                                }
                            }

                            SegmentedPillBar(
                                items = nullableOptions,
                                selected = selectedOption,
                                label = { it?.first.orEmpty() },
                                onSelect = { picked ->
                                    if (!controlEnabled) {
                                        if (activeReason != null) onDisabledTap(activeReason)
                                    } else if (picked != null) {
                                        onSetParam(activeDef, picked.second, true)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    is ToggleDef -> {
                        val checked = state.get(activeDef) as Boolean
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .alpha(if (controlEnabled) 1f else 0.38f)
                                .darkroomGlassChrome(
                                    shape = RoundedCornerShape(16.dp),
                                    fillColor = DarkroomColors.Surface1,
                                    borderColor = DarkroomColors.GlassBorder,
                                )
                                .clickable(
                                    interactionSource = remember(activeDef.key) { MutableInteractionSource() },
                                    indication = null,
                                    enabled = true,
                                    onClick = {
                                        if (!controlEnabled) {
                                            if (activeReason != null) onDisabledTap(activeReason)
                                        } else {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            onSetParam(activeDef, !checked, true)
                                        }
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                BasicText(
                                    text = activeDef.label,
                                    style = DarkroomTypography.Label.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DarkroomColors.TextPrimary,
                                    ),
                                    maxLines = 1,
                                )
                                if (displayHint.isNotEmpty()) {
                                    BasicText(
                                        text = displayHint,
                                        style = DarkroomTypography.Caption.copy(
                                            fontSize = 11.5.sp,
                                            color = DarkroomColors.TextSecondary,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            DarkroomSwitch(
                                checked = checked,
                                onCheckedChange = { next ->
                                    if (controlEnabled) {
                                        onSetParam(activeDef, next, true)
                                    } else if (activeReason != null) {
                                        onDisabledTap(activeReason)
                                    }
                                },
                                enabled = controlEnabled,
                                activeTrackColor = DarkroomColors.Accent,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // ---- Bottom horizontal CircularDial strip ----
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(
                items = defs,
                key = { it.key },
            ) { def ->
                val disabledReason = Params.disabledReason(def, state, currentFilm, isScanFilm)
                val isAutoActivatable = Params.autoActivateParentKey(def) != null
                val isHardDisabled = disabledReason != null && !isAutoActivatable
                val isSelected = activeDef?.key == def.key && !isHardDisabled
                val isModified = state.isModified(def)
                val isBypassed = state.isBypassed(def)
                val rawVal = state.rawValue(def)
                val shortVal = if (isModified) def.formatShort(rawVal) else null
                val progress = def.normalizedProgress(rawVal)

                Box(
                    modifier = if (isHardDisabled && disabledReason != null) {
                        Modifier.clickable(
                            interactionSource = remember(def.key) { MutableInteractionSource() },
                            indication = null,
                            onClick = { onDisabledTap(disabledReason) },
                        )
                    } else {
                        Modifier
                    },
                ) {
                    CircularDial(
                        label = def.label,
                        icon = DarkroomIcons.forKey(def.iconKey),
                        shortValue = shortVal,
                        normalizedProgress = progress,
                        selected = isSelected,
                        modified = isModified,
                        bypassed = isBypassed,
                        enabled = !isHardDisabled,
                        onClick = {
                            if (def is ToggleDef) {
                                onSelectKey(def.key)
                                onSetParam(def, !(state.get(def) as Boolean), true)
                            } else if (isSelected) {
                                if (isModified) {
                                    onToggleBypass(def.key)
                                }
                            } else {
                                onSelectKey(def.key)
                            }
                        },
                    )
                }
            }
        }
    }
}
