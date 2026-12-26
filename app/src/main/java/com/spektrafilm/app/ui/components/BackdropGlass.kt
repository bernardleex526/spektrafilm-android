package com.spektrafilm.app.ui.components

import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.spektrafilm.app.ui.theme.DarkroomColors

/**
 * AGSL procedural frosted micro-grain + Apple glass top-edge specular sheen (API 33+).
 * Uses trig-free hash12 to avoid GPU mediump banding and returns valid premultiplied alpha.
 */
private const val GLASS_AGSL_SHADER = """
    uniform float2 resolution;
    uniform float grainAlpha;
    uniform float sheenAlpha;

    float hash12(float2 p) {
        float3 p3 = fract(float3(p.x, p.y, p.x) * 0.1031);
        p3 += float3(dot(p3, p3.yzx + float3(33.33)));
        return fract((p3.x + p3.y) * p3.z);
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float grain = hash12(floor(fragCoord)) * grainAlpha;
        float topFalloff = exp(-uv.y * 7.0);
        float dx = (uv.x - 0.5) * 2.0;
        float centerArch = 1.0 - 0.35 * (dx * dx);
        float sheen = clamp(topFalloff * centerArch, 0.0, 1.0) * sheenAlpha;
        float a = clamp(sheen + grain, 0.0, 0.22);
        return half4(half(a), half(a), half(a), half(a));
    }
"""

private fun DrawScope.drawFallbackGlassSheen(sheenAlpha: Float) {
    val sheenHeight = (size.height * 0.42f).coerceAtLeast(1f)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = sheenAlpha),
                Color.Transparent,
            ),
            startY = 0f,
            endY = sheenHeight,
        ),
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun agslGlassSheenModifier(grainAlpha: Float, sheenAlpha: Float): Modifier =
    Modifier.drawWithCache {
        val shaderBrush = runCatching {
            val shader = RuntimeShader(GLASS_AGSL_SHADER).apply {
                setFloatUniform(
                    "resolution",
                    size.width.coerceAtLeast(1f),
                    size.height.coerceAtLeast(1f),
                )
                setFloatUniform("grainAlpha", grainAlpha)
                setFloatUniform("sheenAlpha", sheenAlpha)
            }
            ShaderBrush(shader)
        }.getOrNull()

        onDrawBehind {
            if (shaderBrush != null) {
                drawRect(brush = shaderBrush)
            } else {
                drawFallbackGlassSheen(sheenAlpha)
            }
        }
    }

private fun fallbackGlassSheenModifier(sheenAlpha: Float): Modifier =
    Modifier.drawWithCache {
        val sheenHeight = (size.height * 0.42f).coerceAtLeast(1f)
        val sheenBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = sheenAlpha),
                Color.Transparent,
            ),
            startY = 0f,
            endY = sheenHeight,
        )
        onDrawBehind {
            drawRect(brush = sheenBrush)
        }
    }

/**
 * Lightweight 120fps-safe modifier adding translucent dark glass fill, API 33+ AGSL
 * micro-grain + specular sheen (with graceful API 29-32 fallback), and a crisp
 * 0.5dp top-to-bottom specular hairline border.
 */
fun Modifier.darkroomGlassChrome(
    shape: Shape = RoundedCornerShape(20.dp),
    fillColor: Color = DarkroomColors.GlassFill,
    borderColor: Color = DarkroomColors.GlassBorder,
    grainAlpha: Float = 0.026f,
    sheenAlpha: Float = 0.085f,
): Modifier {
    val sheenMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        agslGlassSheenModifier(grainAlpha = grainAlpha, sheenAlpha = sheenAlpha)
    } else {
        fallbackGlassSheenModifier(sheenAlpha = sheenAlpha)
    }
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            borderColor,
            borderColor.copy(alpha = borderColor.alpha * 0.24f),
        ),
    )
    return this
        .clip(shape)
        .background(fillColor, shape)
        .then(sheenMod)
        .border(width = 0.5.dp, brush = borderBrush, shape = shape)
}

@RequiresApi(Build.VERSION_CODES.S)
private fun createBlurRenderEffect(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect =
    RenderEffect
        .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()

/**
 * Translucent Apple-style frosted darkroom glass surface.
 *
 * - On API 31+ with [backdropBitmap] supplied: renders a hardware-blurred clipped backdrop
 *   via `RenderEffect.createBlurEffect` with zero per-frame Bitmap allocations.
 * - On API 33+: adds a subtle AGSL `RuntimeShader` micro-grain and top-edge specular sheen
 *   (safely guarded with a graceful gradient fallback).
 * - On API 29-30: blends a subtle ambient color pass with high-contrast frosted dark tint
 *   and a 0.5dp top-to-bottom specular hairline border.
 */
@Composable
fun DarkroomGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    fillColor: Color = DarkroomColors.GlassFill,
    borderColor: Color = DarkroomColors.GlassBorder,
    blurRadiusDp: Dp = 20.dp,
    backdropBitmap: Bitmap? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val safeBitmap = if (backdropBitmap != null && !backdropBitmap.isRecycled) backdropBitmap else null
    val imageBitmap = remember(safeBitmap) { safeBitmap?.asImageBitmap() }

    val blurRadiusPx = with(LocalDensity.current) { blurRadiusDp.toPx() }
    val blurEffect = remember(blurRadiusPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadiusPx >= 0.5f) {
            runCatching { createBlurRenderEffect(blurRadiusPx) }.getOrNull()
        } else {
            null
        }
    }

    val borderBrush = remember(borderColor) {
        Brush.verticalGradient(
            colors = listOf(
                borderColor,
                borderColor.copy(alpha = borderColor.alpha * 0.24f),
            ),
        )
    }

    val sheenModifier = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            agslGlassSheenModifier(grainAlpha = 0.026f, sheenAlpha = 0.085f)
        } else {
            fallbackGlassSheenModifier(sheenAlpha = 0.085f)
        }
    }

    // Slightly denser tint when no hardware blur backdrop is available so chrome stays crisp.
    val effectiveFill = if (imageBitmap != null && blurEffect != null) {
        fillColor.copy(alpha = (fillColor.alpha * 0.86f).coerceIn(0.45f, 0.92f))
    } else {
        fillColor
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(DarkroomColors.SurfaceElevated, shape),
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (blurEffect != null) {
                            renderEffect = blurEffect
                            alpha = 0.52f
                        } else {
                            // API 29-30 graceful ambient color bleed without per-frame allocations
                            alpha = 0.14f
                        }
                    },
            )
        }

        // Translucent frosted dark glass tint + AGSL micro-grain & specular sheen overlay
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(effectiveFill)
                .then(sheenModifier),
        )

        content()

        // Top-to-bottom 0.5dp specular glass rim
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(width = 0.5.dp, brush = borderBrush, shape = shape),
        )
    }
}
