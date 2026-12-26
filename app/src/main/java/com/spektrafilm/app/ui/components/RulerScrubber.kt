package com.spektrafilm.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign

private val RulerSurface = Color(0xFF1C1C1E)
private val RulerBorderSubtle = Color(0x2AFFFFFF)
private val RulerTextPrimary = Color(0xFFF5F5F7)
private val RulerTextSecondary = Color(0xFF98989F)
private val RulerAccent = Color(0xFFF5A623)
private val RulerAccentBright = Color(0xFFFFD60A)
private val RulerAccentPillBg = Color(0x33F5A623)
private val RulerAccentPillBorder = Color(0x66F5A623)
private val RulerPillShape = RoundedCornerShape(12.dp)

private class RulerSessionState(
    var inSession: Boolean = false,
    var isDraggingOrFlinging: Boolean = false,
    var animJob: Job? = null,
    var animGen: Int = 0,
    var lastTapUpTime: Long = 0L,
    var lastTapPos: Offset = Offset.Zero,
    var lastEmittedStep: Int = Int.MIN_VALUE,
    var lastEmittedValue: Double = Double.NaN,
    var lastTickHapticMs: Long = 0L,
    var hitBoundary: Boolean = false,
)

private data class RulerParamKey(
    val label: String,
    val min: Double,
    val max: Double,
    val step: Double,
    val defaultValue: Double,
)

/**
 * Apple Photos-inspired 120Hz precision tick-mark ruler scrubber.
 *
 * Dragging left slides higher ticks under the fixed amber center needle (increasing the value);
 * dragging right moves lower ticks under center (decreasing the value). Supports inertial fling,
 * subtle magnetic detent at [defaultValue], double-tap-to-reset on the ruler track, and tap-to-reset
 * on the tabular numeric value pill.
 */
@Composable
fun RulerScrubber(
    label: String,
    hint: String,
    value: Double,
    min: Double,
    max: Double,
    step: Double,
    defaultValue: Double,
    formattedValue: String,
    isModified: Boolean,
    enabled: Boolean = true,
    onValueChange: (Double) -> Unit,
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {},
    onReset: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val safeStep = if (step > 0.0 && step.isFinite()) step else 1.0
    val safeSpan = (max - min).takeIf { it.isFinite() && it > 0.0 } ?: safeStep
    val totalSteps = (safeSpan / safeStep).roundToInt().coerceAtLeast(1)
    val defaultStepFloat = ((defaultValue - min) / safeStep).toFloat().coerceIn(0f, totalSteps.toFloat())
    val defaultStepIndex = defaultStepFloat.roundToInt().coerceIn(0, totalSteps)
    val hasInteriorDefault = defaultStepFloat > 0.5f && defaultStepFloat < totalSteps - 0.5f

    // Normalize visual tick density so both 16-step and 225-step sliders feel crisp and balanced.
    val stepsPerVisualTick = remember(totalSteps) {
        if (totalSteps > 120) (totalSteps / 90).coerceAtLeast(2) else 1
    }
    val visualTickCount = (totalSteps / stepsPerVisualTick).coerceAtLeast(1)
    val tickSpacingDp = remember(visualTickCount) {
        when {
            visualTickCount <= 20 -> 13f
            visualTickCount <= 35 -> 10f
            visualTickCount <= 55 -> 8.5f
            visualTickCount <= 80 -> 7.5f
            else -> 6.5f
        }
    }
    val majorEveryVisualTicks = remember(visualTickCount) {
        when {
            visualTickCount <= 20 && visualTickCount % 4 == 0 -> 4
            visualTickCount <= 50 -> 5
            else -> 10
        }
    }
    val midEveryVisualTicks = remember(majorEveryVisualTicks) {
        when (majorEveryVisualTicks) {
            10 -> 5
            4 -> 2
            else -> 0
        }
    }

    val density = LocalDensity.current
    val tickSpacingPx = with(density) { tickSpacingDp.dp.toPx() }
    val pxPerStep = tickSpacingPx / stepsPerVisualTick.toFloat()
    val detentBreakoutPx = with(density) { 8.dp.toPx() }
    val doubleTapSlopPx = with(density) { 36.dp.toPx() }

    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    val paramKey = remember(label, min, max, step, defaultValue) {
        RulerParamKey(label, min, max, step, defaultValue)
    }

    val initialStepPos = ((value - min) / safeStep).toFloat().coerceIn(0f, totalSteps.toFloat())
    // Read exclusively in the Canvas draw phase so 120Hz drags & flings never recompose layout.
    val stepPosState = remember(paramKey) { mutableFloatStateOf(initialStepPos) }
    val session = remember(paramKey) {
        RulerSessionState(
            lastEmittedStep = initialStepPos.roundToInt().coerceIn(0, totalSteps),
            lastEmittedValue = value,
        )
    }

    val currentValue by rememberUpdatedState(value)
    val currentIsModified by rememberUpdatedState(isModified)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnReset by rememberUpdatedState(onReset)

    // Ensure an active drag/fling session is always cleanly closed if parameter switches or view disposes.
    DisposableEffect(paramKey) {
        onDispose {
            session.animGen++
            session.animJob?.cancel()
            session.animJob = null
            session.isDraggingOrFlinging = false
            if (session.inSession) {
                session.inSession = false
                currentOnDragEnd()
            }
        }
    }

    // Smoothly sync ruler position when value changes externally (Undo/Redo, Reset, Recipe switch).
    LaunchedEffect(paramKey, value) {
        val targetStep = ((value - min) / safeStep).toFloat().coerceIn(0f, totalSteps.toFloat())
        val targetIndex = targetStep.roundToInt().coerceIn(0, totalSteps)
        if (!session.isDraggingOrFlinging) {
            session.lastEmittedStep = targetIndex
            session.lastEmittedValue = value
            val delta = abs(stepPosState.floatValue - targetStep)
            if (delta > 0.01f) {
                session.animGen++
                session.animJob?.cancel()
                val start = stepPosState.floatValue
                session.animJob = launch {
                    val anim = Animatable(start)
                    anim.animateTo(
                        targetValue = targetStep,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) {
                        stepPosState.floatValue = this.value
                    }
                }
            }
        }
    }

    val containerAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.35f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "rulerEnabledAlpha",
    )

    val pillInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillInteraction.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (pillPressed && enabled && isModified) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pillScale",
    )
    val pillBg by animateColorAsState(
        targetValue = if (isModified) RulerAccentPillBg else RulerSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pillBg",
    )
    val pillBorder by animateColorAsState(
        targetValue = if (isModified) RulerAccentPillBorder else RulerBorderSubtle,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pillBorder",
    )
    val pillTextColor by animateColorAsState(
        targetValue = if (isModified) RulerAccentBright else RulerTextSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pillTextColor",
    )

    val emitStep: (Float) -> Unit = { stepFloat ->
        emitRulerStepIfChanged(
            stepFloat = stepFloat,
            totalSteps = totalSteps,
            min = min,
            max = max,
            safeStep = safeStep,
            defaultValue = defaultValue,
            defaultStepIndex = defaultStepIndex,
            session = session,
            view = view,
            onValueChange = { currentOnValueChange(it) },
        )
    }

    val launchSettleAndClose: () -> Unit = {
        val myGen = ++session.animGen
        session.animJob?.cancel()
        session.animJob = coroutineScope.launch {
            settleRulerToNearestStep(
                myGen = myGen,
                stepPosState = stepPosState,
                totalSteps = totalSteps,
                hasInteriorDefault = hasInteriorDefault,
                defaultStepFloat = defaultStepFloat,
                defaultStepIndex = defaultStepIndex,
                session = session,
                emitStep = emitStep,
                onDragEnd = { currentOnDragEnd() },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(containerAlpha),
    ) {
        // Top header: parameter name + optional hint on left, tappable tabular numeric pill on right.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                BasicText(
                    text = label,
                    style = TextStyle(
                        color = RulerTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hint.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    BasicText(
                        text = hint,
                        style = TextStyle(
                            color = RulerTextSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Tappable tabular value pill: resets parameter to default when modified.
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = pillScale
                        scaleY = pillScale
                    }
                    .clip(RulerPillShape)
                    .background(pillBg)
                    .border(
                        width = if (isModified) 0.75.dp else 0.5.dp,
                        color = pillBorder,
                        shape = RulerPillShape,
                    )
                    .clickable(
                        interactionSource = pillInteraction,
                        indication = null,
                        enabled = enabled && isModified,
                        onClick = {
                            performConfirmHaptic(view)
                            currentOnReset()
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    BasicText(
                        text = formattedValue,
                        style = TextStyle(
                            color = pillTextColor,
                            fontSize = 12.5.sp,
                            fontWeight = if (isModified) FontWeight.SemiBold else FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (isModified) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .height(4.dp)
                                .width(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(RulerAccent),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Main 56dp 120Hz scrolling tick ruler track with center amber needle and edge alpha mask.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .pointerInput(paramKey, enabled, pxPerStep) {
                    if (!enabled) return@pointerInput
                    val touchSlop = viewConfiguration.touchSlop
                    val dragSlop = touchSlop * 0.55f
                    val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
                    val tapTimeout = viewConfiguration.longPressTimeoutMillis

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val wasFlinging = session.isDraggingOrFlinging && session.animJob?.isActive == true
                        session.animGen++
                        session.animJob?.cancel()
                        session.animJob = null

                        val downPos = down.position
                        val downTime = down.uptimeMillis
                        var dragStarted = false
                        var movedBeyondSlop = down.isConsumed
                        var inDetent = false
                        var detentAccumPx = 0f
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(downTime, downPos)

                        var pointerId = down.id
                        var upTime = downTime
                        var cancelled = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId }
                                ?: event.changes.firstOrNull()
                            if (change == null) {
                                cancelled = true
                                break
                            }
                            pointerId = change.id
                            upTime = change.uptimeMillis

                            val totalDx = change.position.x - downPos.x
                            val totalDy = change.position.y - downPos.y

                            if (!dragStarted &&
                                (change.isConsumed ||
                                    event.changes.size > 1 ||
                                    abs(totalDx) > touchSlop ||
                                    abs(totalDy) > touchSlop)
                            ) {
                                movedBeyondSlop = true
                            }

                            if (!change.pressed) {
                                if (dragStarted) change.consume()
                                break
                            }

                            if (!dragStarted) {
                                if (!change.isConsumed &&
                                    abs(totalDx) > dragSlop &&
                                    abs(totalDx) >= abs(totalDy) * 0.7f
                                ) {
                                    dragStarted = true
                                    session.isDraggingOrFlinging = true
                                    session.lastTapUpTime = 0L
                                    if (!session.inSession) {
                                        session.inSession = true
                                        currentOnDragStart()
                                    }
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val deltaX = change.positionChange().x
                                    val prev = stepPosState.floatValue
                                    val next = (prev - deltaX / pxPerStep).coerceIn(0f, totalSteps.toFloat())
                                    stepPosState.floatValue = next
                                    emitStep(next)
                                }
                            } else {
                                change.consume()
                                val deltaX = change.positionChange().x
                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                if (deltaX != 0f) {
                                    val prev = stepPosState.floatValue
                                    val nextStep: Float
                                    if (inDetent) {
                                        detentAccumPx += deltaX
                                        if (abs(detentAccumPx) < detentBreakoutPx) {
                                            nextStep = defaultStepFloat
                                        } else {
                                            val excessPx = detentAccumPx - sign(detentAccumPx) * detentBreakoutPx
                                            inDetent = false
                                            detentAccumPx = 0f
                                            nextStep = (defaultStepFloat - excessPx / pxPerStep)
                                                .coerceIn(0f, totalSteps.toFloat())
                                        }
                                    } else {
                                        val candidate = (prev - deltaX / pxPerStep).coerceIn(0f, totalSteps.toFloat())
                                        val crossedDefault = hasInteriorDefault &&
                                            ((prev < defaultStepFloat && candidate >= defaultStepFloat) ||
                                                (prev > defaultStepFloat && candidate <= defaultStepFloat))
                                        if (crossedDefault) {
                                            inDetent = true
                                            detentAccumPx = 0f
                                            nextStep = defaultStepFloat
                                        } else {
                                            nextStep = candidate
                                        }
                                    }
                                    stepPosState.floatValue = nextStep
                                    emitStep(nextStep)
                                }
                            }
                        }

                        if (dragStarted && !cancelled) {
                            val vx = velocityTracker.calculateVelocity().x
                            val stepVelocity = (-vx / pxPerStep).coerceIn(-180f, 180f)
                            val currentStep = stepPosState.floatValue
                            val atLowerEdge = currentStep <= 0.001f && stepVelocity < 0f
                            val atUpperEdge = currentStep >= totalSteps - 0.001f && stepVelocity > 0f

                            if (abs(stepVelocity) > 4f && !inDetent && !atLowerEdge && !atUpperEdge) {
                                val startStep = currentStep
                                val myGen = ++session.animGen
                                session.animJob = coroutineScope.launch {
                                    val anim = Animatable(startStep)
                                    anim.updateBounds(0f, totalSteps.toFloat())
                                    val result = anim.animateDecay(
                                        initialVelocity = stepVelocity,
                                        animationSpec = exponentialDecay(
                                            frictionMultiplier = 2.6f,
                                            absVelocityThreshold = 0.35f,
                                        ),
                                    ) {
                                        stepPosState.floatValue = this.value
                                        emitStep(this.value)
                                    }
                                    if (result.endReason == AnimationEndReason.BoundReached) {
                                        performDetentHaptic(view)
                                    }
                                    settleRulerToNearestStep(
                                        myGen = myGen,
                                        stepPosState = stepPosState,
                                        totalSteps = totalSteps,
                                        hasInteriorDefault = hasInteriorDefault,
                                        defaultStepFloat = defaultStepFloat,
                                        defaultStepIndex = defaultStepIndex,
                                        session = session,
                                        emitStep = emitStep,
                                        onDragEnd = { currentOnDragEnd() },
                                    )
                                }
                            } else {
                                launchSettleAndClose()
                            }
                        } else if (dragStarted && cancelled) {
                            launchSettleAndClose()
                        } else if (wasFlinging) {
                            // User tapped to catch/brake a spinning ruler.
                            launchSettleAndClose()
                        } else if (movedBeyondSlop) {
                            // Vertical scroll or parent-consumed swipe: clear pending tap state.
                            session.lastTapUpTime = 0L
                        } else if (!cancelled && (upTime - downTime) < tapTimeout) {
                            // Clean double-tap-to-reset without conflicting with single drag or vertical scroll.
                            val isDoubleTap = (upTime - session.lastTapUpTime) <= doubleTapTimeout &&
                                (downPos - session.lastTapPos).getDistance() <= doubleTapSlopPx
                            if (isDoubleTap) {
                                session.lastTapUpTime = 0L
                                if (currentIsModified || abs(currentValue - defaultValue) > safeStep * 0.25) {
                                    performConfirmHaptic(view)
                                    currentOnReset()
                                }
                            } else {
                                session.lastTapUpTime = upTime
                                session.lastTapPos = downPos
                            }
                        }
                    }
                }
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithCache {
                    val width = size.width
                    val height = size.height
                    val centerX = width * 0.5f

                    val edgeMaskBrush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.13f to Color.Black,
                        0.87f to Color.Black,
                        1.0f to Color.Transparent,
                        startX = 0f,
                        endX = width,
                    )

                    val tickAreaTop = 16.dp.toPx()
                    val tickAreaBottom = height - 8.dp.toPx()
                    val tickCenterY = (tickAreaTop + tickAreaBottom) * 0.5f
                    val majorHalfH = 11.dp.toPx()
                    val midHalfH = 7.5.dp.toPx()
                    val minorHalfH = 4.75.dp.toPx()
                    val majorStroke = 1.6.dp.toPx()
                    val midStroke = 1.25.dp.toPx()
                    val minorStroke = 1.0.dp.toPx()

                    val dotY = 8.dp.toPx()
                    val dotRadius = 2.6.dp.toPx()
                    val dotGlowRadius = 5.5.dp.toPx()

                    val spanLineY = tickAreaBottom + 3.5.dp.toPx()
                    val spanStroke = 2.dp.toPx()

                    val needleTop = 12.dp.toPx()
                    val needleBottom = height - 4.dp.toPx()
                    val needleStroke = 2.dp.toPx()
                    val needleGlowStroke = 6.dp.toPx()

                    onDrawBehind {
                        // Draw-phase-only read: 120Hz smooth without recomposition.
                        val currentStepPos = stepPosState.floatValue
                        val defaultX = centerX + (defaultStepFloat - currentStepPos) * pxPerStep
                        val distanceFromDefault = abs(currentStepPos - defaultStepFloat)
                        val activeSpan = distanceFromDefault > 0.08f

                        // 1. Subtle amber baseline span between defaultValue and current needle.
                        if (activeSpan) {
                            val spanStart = defaultX.coerceIn(0f, width)
                            val spanEnd = centerX
                            if (abs(spanEnd - spanStart) > 0.5f) {
                                drawLine(
                                    color = RulerAccent.copy(alpha = 0.65f),
                                    start = Offset(spanStart, spanLineY),
                                    end = Offset(spanEnd, spanLineY),
                                    strokeWidth = spanStroke,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // 2. Visible vertical tick marks (strictly O(visible ticks), zero allocations).
                        val halfVisibleSteps = (width * 0.5f) / pxPerStep + stepsPerVisualTick * 2
                        val minStepVis = floor((currentStepPos - halfVisibleSteps).toDouble()).toInt().coerceAtLeast(0)
                        val maxStepVis = ceil((currentStepPos + halfVisibleSteps).toDouble()).toInt().coerceAtMost(totalSteps)

                        // Anchor tick alignment so defaultStepIndex always lands on a major tick.
                        val firstVisualOffset = floor(
                            (minStepVis - defaultStepIndex).toDouble() / stepsPerVisualTick.toDouble()
                        ).toInt()
                        val lastVisualOffset = ceil(
                            (maxStepVis - defaultStepIndex).toDouble() / stepsPerVisualTick.toDouble()
                        ).toInt()

                        val lowStep = minOf(defaultStepFloat, currentStepPos)
                        val highStep = maxOf(defaultStepFloat, currentStepPos)

                        for (vOffset in firstVisualOffset..lastVisualOffset) {
                            val stepIdx = defaultStepIndex + vOffset * stepsPerVisualTick
                            if (stepIdx < 0 || stepIdx > totalSteps) continue

                            val x = centerX + (stepIdx - currentStepPos) * pxPerStep
                            if (x < -majorStroke || x > width + majorStroke) continue

                            val isDefault = vOffset == 0
                            val isMajor = isDefault || (vOffset % majorEveryVisualTicks == 0)
                            val isMid = !isMajor && midEveryVisualTicks > 0 && (vOffset % midEveryVisualTicks == 0)

                            val inActiveRange = activeSpan && stepIdx.toFloat() >= lowStep - 0.01f &&
                                stepIdx.toFloat() <= highStep + 0.01f
                            val nearCenterBoost = (1f - (abs(x - centerX) / (tickSpacingPx * 2.5f)).coerceIn(0f, 1f)) * 0.22f

                            val halfH = when {
                                isMajor -> majorHalfH
                                isMid -> midHalfH
                                else -> minorHalfH
                            }
                            val strokeW = when {
                                isMajor -> majorStroke
                                isMid -> midStroke
                                else -> minorStroke
                            }
                            val tickColor = when {
                                isDefault -> RulerAccentBright.copy(alpha = (0.90f + nearCenterBoost).coerceAtMost(1f))
                                inActiveRange && isMajor -> RulerAccent.copy(alpha = (0.88f + nearCenterBoost).coerceAtMost(1f))
                                inActiveRange && isMid -> RulerAccent.copy(alpha = (0.68f + nearCenterBoost).coerceAtMost(1f))
                                inActiveRange -> RulerAccent.copy(alpha = (0.50f + nearCenterBoost).coerceAtMost(1f))
                                isMajor -> RulerTextPrimary.copy(alpha = (0.78f + nearCenterBoost).coerceAtMost(1f))
                                isMid -> RulerTextPrimary.copy(alpha = (0.48f + nearCenterBoost).coerceAtMost(1f))
                                else -> RulerTextSecondary.copy(alpha = (0.34f + nearCenterBoost).coerceAtMost(1f))
                            }

                            drawLine(
                                color = tickColor,
                                start = Offset(x, tickCenterY - halfH),
                                end = Offset(x, tickCenterY + halfH),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                        }

                        // Ensure exact min (0) and max (totalSteps) endpoint ticks are drawn if stepsPerVisualTick > 1.
                        if (stepsPerVisualTick > 1) {
                            if ((0 - defaultStepIndex) % stepsPerVisualTick != 0) {
                                val x0 = centerX + (0 - currentStepPos) * pxPerStep
                                if (x0 in 0f..width) {
                                    drawLine(
                                        color = RulerTextPrimary.copy(alpha = 0.65f),
                                        start = Offset(x0, tickCenterY - midHalfH),
                                        end = Offset(x0, tickCenterY + midHalfH),
                                        strokeWidth = midStroke,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                            if ((totalSteps - defaultStepIndex) % stepsPerVisualTick != 0) {
                                val xMax = centerX + (totalSteps - currentStepPos) * pxPerStep
                                if (xMax in 0f..width) {
                                    drawLine(
                                        color = RulerTextPrimary.copy(alpha = 0.65f),
                                        start = Offset(xMax, tickCenterY - midHalfH),
                                        end = Offset(xMax, tickCenterY + midHalfH),
                                        strokeWidth = midStroke,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }

                        // 3. Moving gold dot marking defaultValue on the ruler scale.
                        if (defaultX >= -dotGlowRadius && defaultX <= width + dotGlowRadius) {
                            val atDefault = distanceFromDefault < 0.25f
                            if (atDefault) {
                                drawCircle(
                                    color = RulerAccentBright.copy(alpha = 0.22f),
                                    radius = dotGlowRadius,
                                    center = Offset(defaultX, dotY),
                                )
                            }
                            drawCircle(
                                color = if (atDefault) RulerAccentBright else RulerAccent.copy(alpha = 0.85f),
                                radius = dotRadius,
                                center = Offset(defaultX, dotY),
                            )
                        }

                        // 4. Smooth left & right alpha fade via offscreen DstIn mask.
                        drawRect(
                            brush = edgeMaskBrush,
                            blendMode = BlendMode.DstIn,
                        )

                        // 5. Fixed centered amber-gold precision needle.
                        val needleColor = if (activeSpan) RulerAccentBright else RulerAccent
                        drawLine(
                            color = needleColor.copy(alpha = 0.16f),
                            start = Offset(centerX, needleTop),
                            end = Offset(centerX, needleBottom),
                            strokeWidth = needleGlowStroke,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = needleColor,
                            start = Offset(centerX, needleTop),
                            end = Offset(centerX, needleBottom),
                            strokeWidth = needleStroke,
                            cap = StrokeCap.Round,
                        )
                    }
                },
        )
    }
}

private fun emitRulerStepIfChanged(
    stepFloat: Float,
    totalSteps: Int,
    min: Double,
    max: Double,
    safeStep: Double,
    defaultValue: Double,
    defaultStepIndex: Int,
    session: RulerSessionState,
    view: View,
    onValueChange: (Double) -> Unit,
) {
    val clampedIndex = stepFloat.roundToInt().coerceIn(0, totalSteps)
    if (clampedIndex == session.lastEmittedStep) return
    val prevIndex = session.lastEmittedStep
    session.lastEmittedStep = clampedIndex

    val snappedValue = stepIndexToValue(
        stepIndex = clampedIndex,
        min = min,
        max = max,
        step = safeStep,
        defaultValue = defaultValue,
    )
    session.lastEmittedValue = snappedValue

    val crossedOrHitDefault = clampedIndex == defaultStepIndex ||
        (prevIndex != Int.MIN_VALUE &&
            ((prevIndex < defaultStepIndex && clampedIndex > defaultStepIndex) ||
                (prevIndex > defaultStepIndex && clampedIndex < defaultStepIndex)))
    val atEdge = clampedIndex == 0 || clampedIndex == totalSteps
    when {
        crossedOrHitDefault -> {
            performDetentHaptic(view)
            session.lastTickHapticMs = android.os.SystemClock.uptimeMillis()
        }
        atEdge && !session.hitBoundary -> {
            session.hitBoundary = true
            performDetentHaptic(view)
            session.lastTickHapticMs = android.os.SystemClock.uptimeMillis()
        }
        else -> {
            if (!atEdge) session.hitBoundary = false
            val now = android.os.SystemClock.uptimeMillis()
            val minInterval = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) 18L else 32L
            if (now - session.lastTickHapticMs >= minInterval) {
                session.lastTickHapticMs = now
                performTickHaptic(view)
            }
        }
    }
    onValueChange(snappedValue)
}

private suspend fun settleRulerToNearestStep(
    myGen: Int,
    stepPosState: MutableFloatState,
    totalSteps: Int,
    hasInteriorDefault: Boolean,
    defaultStepFloat: Float,
    defaultStepIndex: Int,
    session: RulerSessionState,
    emitStep: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val current = stepPosState.floatValue
    val snappedIndex = if (hasInteriorDefault && abs(current - defaultStepFloat) <= 0.3f) {
        defaultStepIndex
    } else {
        current.roundToInt().coerceIn(0, totalSteps)
    }
    emitStep(snappedIndex.toFloat())
    val target = snappedIndex.toFloat()
    try {
        if (abs(stepPosState.floatValue - target) > 0.005f) {
            val anim = Animatable(stepPosState.floatValue)
            anim.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessHigh,
                ),
            ) {
                stepPosState.floatValue = this.value
            }
        } else {
            stepPosState.floatValue = target
        }
    } finally {
        if (session.animGen == myGen) {
            session.isDraggingOrFlinging = false
            if (session.inSession) {
                session.inSession = false
                onDragEnd()
            }
        }
    }
}

private fun stepIndexToValue(
    stepIndex: Int,
    min: Double,
    max: Double,
    step: Double,
    defaultValue: Double,
): Double {
    val raw = (min + stepIndex * step).coerceIn(min, max)
    if (abs(raw - defaultValue) < step * 0.25) return defaultValue
    val clean = round(raw * 1e6) / 1e6
    return clean.coerceIn(min, max)
}

private fun performTickHaptic(view: View) {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(code)
}

private fun performDetentHaptic(view: View) {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(code)
}

private fun performConfirmHaptic(view: View) {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(code)
}
