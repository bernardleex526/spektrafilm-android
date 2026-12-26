package com.spektrafilm.app.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spektrafilm.app.ChoiceDef
import com.spektrafilm.app.EditState
import com.spektrafilm.app.ParamDef
import com.spektrafilm.app.Params
import com.spektrafilm.app.SliderDef
import com.spektrafilm.app.ToggleDef
import com.spektrafilm.app.ui.components.FrameStyleCard
import com.spektrafilm.app.ui.components.RulerScrubber
import com.spektrafilm.app.ui.components.darkroomGlassChrome
import com.spektrafilm.app.ui.theme.DarkroomColors
import com.spektrafilm.app.ui.theme.DarkroomSwitch
import com.spektrafilm.app.ui.theme.DarkroomTypography

/**
 * Darkroom frame & film rebate border panel (`none`, `white`, `film35`, `film120`, `instant`).
 */
@Composable
fun FramePanel(
    state: EditState,
    onSetParam: (ParamDef, Any, Boolean) -> Unit,
    onCommitSnapshot: (EditState) -> Unit,
    onResetParam: (ParamDef) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val styleDef = remember { Params.byKey.getValue("ui.frame_style") as ChoiceDef }
    val sizeDef = remember { Params.byKey.getValue("ui.frame_size") as SliderDef }
    val textDef = remember { Params.byKey.getValue("ui.frame_text") as ToggleDef }

    val frameStyle = state.string("ui.frame_style")
    val sizeEnabled = frameStyle != "none"
    val textEnabled = frameStyle == "film35" || frameStyle == "film120"
    val frameSize = state.double("ui.frame_size")
    val frameText = state.bool("ui.frame_text")

    val latestState by rememberUpdatedState(state)
    var beforeDrag by remember { mutableStateOf<EditState?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
    ) {
        // Horizontal FrameStyleCard strip
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = styleDef.options,
                key = { it.second.toString() },
            ) { (label, rawValue) ->
                val styleId = rawValue.toString()
                FrameStyleCard(
                    styleId = styleId,
                    label = label,
                    selected = frameStyle == styleId,
                    onClick = { onSetParam(styleDef, rawValue, true) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Border width ruler scrubber (disabled when frameStyle == "none")
        RulerScrubber(
            label = sizeDef.label,
            hint = if (sizeEnabled) sizeDef.hint else "选择相框样式后可调节宽度",
            value = frameSize,
            min = sizeDef.min,
            max = sizeDef.max,
            step = sizeDef.step,
            defaultValue = sizeDef.default,
            formattedValue = sizeDef.formatValue(frameSize),
            isModified = sizeEnabled && state.isActiveModified(sizeDef),
            enabled = sizeEnabled,
            onValueChange = { v -> onSetParam(sizeDef, v, false) },
            onDragStart = { beforeDrag = latestState },
            onDragEnd = {
                beforeDrag?.let(onCommitSnapshot)
                beforeDrag = null
            },
            onReset = { onResetParam(sizeDef) },
        )

        Spacer(Modifier.height(6.dp))

        // Film rebate edge text toggle (enabled only for 35mm / 120 film frames)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .alpha(if (textEnabled) 1f else 0.42f)
                .darkroomGlassChrome(
                    shape = RoundedCornerShape(14.dp),
                    fillColor = DarkroomColors.Surface1,
                    borderColor = DarkroomColors.GlassBorder,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = textEnabled,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSetParam(textDef, !frameText, true)
                    },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                BasicText(
                    text = textDef.label,
                    style = DarkroomTypography.Label.copy(
                        fontWeight = FontWeight.Medium,
                        color = DarkroomColors.TextPrimary,
                    ),
                    maxLines = 1,
                )
                BasicText(
                    text = if (textEnabled) textDef.hint else "仅 35mm / 120 片边支持片边文字",
                    style = DarkroomTypography.Caption.copy(
                        fontSize = 11.sp,
                        color = DarkroomColors.TextSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DarkroomSwitch(
                checked = frameText,
                onCheckedChange = { onSetParam(textDef, it, true) },
                enabled = textEnabled,
                activeTrackColor = DarkroomColors.Accent,
            )
        }
    }
}
