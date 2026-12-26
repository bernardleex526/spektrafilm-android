package com.spektrafilm.app

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/** Lightweight on-device photometric & color-distribution summary of a photo. */
@Immutable
data class PhotoMetrics(
    val meanLuma: Float,
    val darkRatio: Float,
    val brightRatio: Float,
    val neonHighlightRatio: Float,
    val contrast: Float,
    val meanSaturation: Float,
    val warmth: Float,          // positive = warm (R>B), negative = cool (B>R)
    val skinToneRatio: Float,
    val skyGreenRatio: Float,
    val isNearMonochrome: Boolean,
)

/** A single ranked spectral style recommendation paired with its calibrated fit score and reason. */
@Immutable
data class StyleMatch(
    val filter: StyleFilter,
    val score: Int,             // 0..100
    val reason: String,         // concise 4-6 char Chinese reason, e.g. "霓虹高光"
)

/** Full on-device scene classification and diverse style recommendations for a loaded photo. */
@Immutable
data class SceneAnalysis(
    val sceneTitle: String,     // concise Chinese scene title, e.g. "夜景霓虹"
    val sceneDetail: String,    // short mood detail, e.g. "暗部高对比 · 彩色光源"
    val metrics: PhotoMetrics,
    val matches: List<StyleMatch>, // Top `limit` (default 6) diverse matched StyleFilters
)

/**
 * Fast, pure-on-device scene analyzer and brand-diverse film-style recommender.
 *
 * Samples a strided ~64×64 grid (≤4,096 pixels) using single-row `Bitmap.getPixels` slices
 * so analysis completes in a few milliseconds on mobile with minimal allocation overhead.
 */
object SceneMatcher {

    private const val SAMPLE_GRID = 64
    private const val INV_255 = 1f / 255f
    private const val BRAND_DIVERSITY_PENALTY = 8f
    private const val MIN_MATCH_SCORE = 68
    private const val MAX_MATCH_SCORE = 99

    private val NEUTRAL_METRICS = PhotoMetrics(
        meanLuma = 0.45f,
        darkRatio = 0.12f,
        brightRatio = 0.06f,
        neonHighlightRatio = 0f,
        contrast = 0.46f,
        meanSaturation = 0.24f,
        warmth = 0f,
        skinToneRatio = 0f,
        skyGreenRatio = 0.10f,
        isNearMonochrome = false,
    )

    private enum class SceneProfile {
        NIGHT_NEON,
        LOW_KEY_MONO,
        WARM_PORTRAIT_GOLDEN,
        AIRY_PORTRAIT_SOFT,
        VIVID_LANDSCAPE,
        HIGH_CONTRAST_STREET,
        BALANCED_DOCUMENTARY,
    }

    /**
     * Extracts [PhotoMetrics] from [bitmap] via strided row-slice sampling (at most 64×64 samples).
     * Safe against recycled, empty, or hardware-backed bitmaps.
     */
    fun analyzeBitmap(bitmap: Bitmap): PhotoMetrics {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return NEUTRAL_METRICS
        }
        val readable = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return NEUTRAL_METRICS
        } else {
            bitmap
        }
        return try {
            val w = readable.width
            val h = readable.height
            analyzeSampledGrid(w, h) { y, rowBuf ->
                readable.getPixels(rowBuf, 0, w, 0, y, w, 1)
            }
        } finally {
            if (readable !== bitmap) {
                readable.recycle()
            }
        }
    }

    /**
     * Classifies [metrics] into a photographic scene and selects up to [limit] diverse [StyleMatch]
     * entries from [candidates] with a greedy brand-diversity penalty so top picks span multiple brands.
     */
    fun match(
        metrics: PhotoMetrics,
        candidates: List<StyleFilter> = StyleFilters.builtIn,
        limit: Int = 6,
    ): SceneAnalysis {
        val profile = classifyScene(metrics)
        val (sceneTitle, sceneDetail) = describeScene(profile, metrics)

        if (candidates.isEmpty() || limit <= 0) {
            return SceneAnalysis(
                sceneTitle = sceneTitle,
                sceneDetail = sceneDetail,
                metrics = metrics,
                matches = emptyList(),
            )
        }

        val uniqueCandidates = candidates.distinctBy { it.id }
        val scored = uniqueCandidates.map { filter ->
            val (rawScore, reason) = scoreCandidate(filter, profile, metrics)
            ScoredCandidate(
                filter = filter,
                rawScore = rawScore,
                reason = reason,
            )
        }

        val targetCount = minOf(limit, scored.size)
        val picked = BooleanArray(scored.size)
        val brandCounts = mutableMapOf<FilterBrand, Int>()
        val results = ArrayList<StyleMatch>(targetCount)

        repeat(targetCount) {
            var bestIdx = -1
            var bestEffective = Float.NEGATIVE_INFINITY
            var bestRaw = Float.NEGATIVE_INFINITY

            for (i in scored.indices) {
                if (picked[i]) continue
                val c = scored[i]
                val sameBrandCount = brandCounts[c.filter.brand] ?: 0
                val effective = c.rawScore - sameBrandCount * BRAND_DIVERSITY_PENALTY
                if (effective > bestEffective ||
                    (effective == bestEffective && c.rawScore > bestRaw)
                ) {
                    bestIdx = i
                    bestEffective = effective
                    bestRaw = c.rawScore
                }
            }

            if (bestIdx < 0) return@repeat
            picked[bestIdx] = true
            val winner = scored[bestIdx]
            brandCounts[winner.filter.brand] = (brandCounts[winner.filter.brand] ?: 0) + 1
            results += StyleMatch(
                filter = winner.filter,
                score = bestEffective.roundToInt().coerceIn(MIN_MATCH_SCORE, MAX_MATCH_SCORE),
                reason = winner.reason,
            )
        }

        return SceneAnalysis(
            sceneTitle = sceneTitle,
            sceneDetail = sceneDetail,
            metrics = metrics,
            matches = results,
        )
    }

    /** Convenience one-shot pipeline: analyzes [bitmap] and returns matched style recommendations. */
    fun analyzeAndMatch(
        bitmap: Bitmap,
        candidates: List<StyleFilter> = StyleFilters.builtIn,
        limit: Int = 6,
    ): SceneAnalysis = match(analyzeBitmap(bitmap), candidates, limit)

    /** Pure-JVM pixel buffer entry point used by unit tests and [analyzeBitmap]. */
    internal fun analyzePixels(argbPixels: IntArray, width: Int, height: Int): PhotoMetrics {
        if (width <= 0 || height <= 0 || argbPixels.size.toLong() < width.toLong() * height.toLong()) {
            return NEUTRAL_METRICS
        }
        return analyzeSampledGrid(width, height) { y, rowBuf ->
            System.arraycopy(argbPixels, y * width, rowBuf, 0, width)
        }
    }

    private fun analyzeSampledGrid(
        width: Int,
        height: Int,
        readRow: (y: Int, rowBuf: IntArray) -> Unit,
    ): PhotoMetrics {
        val sampleCols = minOf(width, SAMPLE_GRID)
        val sampleRows = minOf(height, SAMPLE_GRID)
        val xCoords = IntArray(sampleCols) { col ->
            if (sampleCols == 1) 0 else ((col + 0.5f) * width / sampleCols).toInt().coerceIn(0, width - 1)
        }
        val xInCenter = BooleanArray(sampleCols) { col ->
            val nx = (col + 0.5f) / sampleCols
            nx in 0.15f..0.85f
        }

        val rowBuf = IntArray(width)
        val hist = IntArray(256)

        var total = 0
        var lumaSum = 0.0
        var satSum = 0.0
        var warmthSum = 0.0
        var nonClippedCount = 0
        var darkCount = 0
        var brightCount = 0
        var brightVividCount = 0
        var intenseLightCount = 0
        var centerTotal = 0
        var centerSkinCount = 0
        var skyGreenCount = 0

        for (row in 0 until sampleRows) {
            val y = if (sampleRows == 1) 0 else ((row + 0.5f) * height / sampleRows).toInt().coerceIn(0, height - 1)
            val ny = (row + 0.5f) / sampleRows
            val yInCenter = ny in 0.10f..0.85f

            readRow(y, rowBuf)

            for (col in 0 until sampleCols) {
                val argb = rowBuf[xCoords[col]]
                val r = ((argb ushr 16) and 0xFF) * INV_255
                val g = ((argb ushr 8) and 0xFF) * INV_255
                val b = (argb and 0xFF) * INV_255

                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                lumaSum += luma
                total++

                val bin = (luma * 255f + 0.5f).toInt().coerceIn(0, 255)
                hist[bin]++
                if (luma < 0.16f) darkCount++
                if (luma > 0.85f) brightCount++

                if (luma in 0.05f..0.95f) {
                    warmthSum += (r - b)
                    nonClippedCount++
                }

                val maxC = maxOf(r, maxOf(g, b))
                val minC = minOf(r, minOf(g, b))
                val delta = maxC - minC
                val v = maxC
                val s = if (maxC > 1e-6f) delta / maxC else 0f
                val h = if (delta < 1e-6f) {
                    0f
                } else {
                    val raw = when (maxC) {
                        r -> ((g - b) / delta) % 6f
                        g -> ((b - r) / delta) + 2f
                        else -> ((r - g) / delta) + 4f
                    } * 60f
                    if (raw < 0f) raw + 360f else raw
                }

                satSum += s

                if (v > 0.62f && s > 0.42f) {
                    brightVividCount++
                    if (v > 0.80f && s > 0.62f && h !in 85f..160f) {
                        intenseLightCount++
                    }
                }

                if (yInCenter && xInCenter[col]) {
                    centerTotal++
                    if (h in 8f..42f && s in 0.15f..0.65f && v in 0.28f..0.90f) {
                        centerSkinCount++
                    }
                }

                if (((h in 75f..165f) || (h in 190f..245f)) && s > 0.22f && v > 0.20f) {
                    skyGreenCount++
                }
            }
        }

        if (total == 0) return NEUTRAL_METRICS

        val invTotal = 1f / total
        val meanLuma = (lumaSum * invTotal).toFloat().coerceIn(0f, 1f)
        val darkRatio = (darkCount * invTotal).coerceIn(0f, 1f)
        val brightRatio = (brightCount * invTotal).coerceIn(0f, 1f)
        val meanSaturation = (satSum * invTotal).toFloat().coerceIn(0f, 1f)
        val warmth = if (nonClippedCount > 0) {
            (warmthSum / nonClippedCount).toFloat().coerceIn(-1f, 1f)
        } else {
            0f
        }
        val skinToneRatio = if (centerTotal > 0) {
            (centerSkinCount.toFloat() / centerTotal).coerceIn(0f, 1f)
        } else {
            0f
        }
        val skyGreenRatio = (skyGreenCount * invTotal).coerceIn(0f, 1f)
        val neonHighlightRatio = if (darkRatio >= 0.20f || meanLuma < 0.48f) {
            (brightVividCount * invTotal).coerceIn(0f, 1f)
        } else {
            ((intenseLightCount * invTotal) * (darkRatio / 0.20f)).coerceIn(0f, 1f)
        }

        val p10 = percentileFromHist(hist, total, 0.10f)
        val p90 = percentileFromHist(hist, total, 0.90f)
        val contrast = (p90 - p10).coerceIn(0f, 1f)

        return PhotoMetrics(
            meanLuma = meanLuma,
            darkRatio = darkRatio,
            brightRatio = brightRatio,
            neonHighlightRatio = neonHighlightRatio,
            contrast = contrast,
            meanSaturation = meanSaturation,
            warmth = warmth,
            skinToneRatio = skinToneRatio,
            skyGreenRatio = skyGreenRatio,
            isNearMonochrome = meanSaturation < 0.12f,
        )
    }

    private fun percentileFromHist(hist: IntArray, total: Int, fraction: Float): Float {
        val target = (total * fraction).coerceAtLeast(1f)
        var cumulative = 0
        for (bin in hist.indices) {
            cumulative += hist[bin]
            if (cumulative >= target) {
                return bin * INV_255
            }
        }
        return 1f
    }

    private fun classifyScene(m: PhotoMetrics): SceneProfile = when {
        (m.darkRatio > 0.42f && m.neonHighlightRatio > 0.015f) ||
            (m.meanLuma < 0.26f && m.meanSaturation > 0.22f) -> SceneProfile.NIGHT_NEON

        (m.meanLuma < 0.30f && m.isNearMonochrome) ||
            (m.darkRatio > 0.50f && m.contrast > 0.48f) -> SceneProfile.LOW_KEY_MONO

        (m.skinToneRatio > 0.14f && m.warmth > 0.03f) ||
            (m.warmth > 0.10f && m.meanLuma > 0.35f) -> SceneProfile.WARM_PORTRAIT_GOLDEN

        m.skinToneRatio > 0.14f && m.warmth <= 0.03f -> SceneProfile.AIRY_PORTRAIT_SOFT

        m.skyGreenRatio > 0.24f && m.meanSaturation > 0.28f -> SceneProfile.VIVID_LANDSCAPE

        m.meanLuma > 0.54f && m.contrast < 0.55f -> SceneProfile.AIRY_PORTRAIT_SOFT

        m.contrast > 0.60f -> SceneProfile.HIGH_CONTRAST_STREET

        else -> SceneProfile.BALANCED_DOCUMENTARY
    }

    private fun describeScene(profile: SceneProfile, m: PhotoMetrics): Pair<String, String> = when (profile) {
        SceneProfile.NIGHT_NEON -> {
            val detail = if (m.neonHighlightRatio > 0.03f) "暗部高对比 · 彩色光源" else "夜色低光 · 霓虹微光"
            "夜景霓虹" to detail
        }
        SceneProfile.LOW_KEY_MONO -> {
            if (m.isNearMonochrome) {
                "暗调黑白" to "低饱和明暗 · 银盐质感"
            } else {
                "微光暗调" to "暗部深邃 · 高对比光影"
            }
        }
        SceneProfile.WARM_PORTRAIT_GOLDEN -> {
            if (m.skinToneRatio > 0.14f) {
                "暖调人像" to "柔和肤色 · 暖阳氛围"
            } else {
                "黄金时刻" to "暖金光线 · 日落质感"
            }
        }
        SceneProfile.AIRY_PORTRAIT_SOFT -> {
            if (m.skinToneRatio > 0.14f) {
                "清透人像" to "明亮清透 · 柔和肤色"
            } else {
                "日系柔和" to "高调明快 · 低反差柔光"
            }
        }
        SceneProfile.VIVID_LANDSCAPE -> "浓彩风光" to "蓝绿通透 · 高饱和色彩"
        SceneProfile.HIGH_CONTRAST_STREET -> "高反差街头" to "强烈明暗 · 硬朗光影"
        SceneProfile.BALANCED_DOCUMENTARY -> {
            if (m.contrast < 0.42f && m.meanSaturation < 0.26f) {
                "柔和阴天" to "柔和平光 · 低饱和纪实"
            } else {
                "纪实胶片" to "均衡光比 · 日常胶片感"
            }
        }
    }

    private data class ScoredCandidate(
        val filter: StyleFilter,
        val rawScore: Float,
        val reason: String,
    )

    private fun scoreCandidate(
        filter: StyleFilter,
        profile: SceneProfile,
        m: PhotoMetrics,
    ): Pair<Float, String> {
        val (base, reason) = when (profile) {
            SceneProfile.NIGHT_NEON -> when (filter.id) {
                "cinestill_800t" -> 96f to "霓虹红晕"
                "hk_neon_90s" -> 94f to "港风电影"
                "portra_800_push2" -> 90f to "暗夜增感"
                "leica_eternal" -> 85f to "夜色柔晕"
                "fuji_classic_neg" -> 83f to "暗夜负片"
                "ricoh_hi_bw" -> 80f to "夜街高反差"
                "leica_monochrom" -> 74f to "暗夜银盐"
                "hasselblad_xpan" -> 72f to "宽幅夜景"
                else -> fallbackScoreAndReason(filter, profile, m)
            }

            SceneProfile.LOW_KEY_MONO -> when (filter.id) {
                "leica_monochrom" -> 96f to "银盐明暗"
                "ricoh_hi_bw" -> 92f to "森山黑白"
                "portra_800_push2" -> 87f to "微光增感"
                "leica_eternal" -> 89f to "暗调德味"
                "fuji_classic_chrome" -> 82f to "克制暗部"
                "hasselblad_xpan" -> 79f to "低光宽幅"
                "cinestill_800t" -> 73f to "微光红晕"
                else -> fallbackScoreAndReason(filter, profile, m)
            }

            SceneProfile.WARM_PORTRAIT_GOLDEN -> when (filter.id) {
                "portra_golden" -> 96f to (if (m.skinToneRatio > 0.14f) "暖金肤色" else "黄金柔光")
                "hasselblad_hncs" -> 91f to (if (m.skinToneRatio > 0.14f) "柔和肤色" else "中画幅质感")
                "kodak_gold_retro" -> 94f to "复古暖调"
                "fuji_airy_400h" -> 85f to "日系空气感"
                "leica_classic" -> 82f to "暖调德味"
                "fuji_classic_chrome" -> 86f to "温润纪实"
                "leica_eternal" -> 77f to "暖光电影"
                else -> fallbackScoreAndReason(filter, profile, m)
            }

            SceneProfile.AIRY_PORTRAIT_SOFT -> when (filter.id) {
                "fuji_airy_400h" -> 96f to "日系空气感"
                "hasselblad_hncs" -> 91f to (if (m.skinToneRatio > 0.14f) "柔和肤色" else "清透自然色")
                "portra_golden" -> 87f to "柔光暖肤"
                "fuji_classic_chrome" -> 90f to "淡雅正片"
                "leica_eternal" -> 83f to "德味微反差"
                "kodak_gold_retro" -> 86f to "轻复古色调"
                "hasselblad_xpan" -> 74f to "清透纪实"
                else -> fallbackScoreAndReason(filter, profile, m)
            }

            SceneProfile.VIVID_LANDSCAPE -> when (filter.id) {
                "fuji_velvia_vivid" -> 96f to "浓彩风光"
                "hasselblad_xpan" -> 90f to "中画幅质感"
                "fuji_classic_neg" -> 92f to "浓郁青绿"
                "ricoh_positive" -> 86f to "正片高彩"
                "kodak_gold_retro" -> 82f to "暖阳风光"
                "leica_classic" -> 80f to "饱满德味"
                "fuji_classic_chrome" -> 74f to "清雅风光"
                else -> fallbackScoreAndReason(filter, profile, m)
            }

            SceneProfile.HIGH_CONTRAST_STREET -> when (filter.id) {
                "ricoh_hi_bw" -> 96f to "森山黑白"
                "leica_monochrom" -> 91f to "银盐高反差"
                "ricoh_positive" -> 93f to "街头正片"
                "fuji_classic_neg" -> 86f to "胶片街拍"
                "leica_classic" -> 88f to "德味微反差"
                "hasselblad_xpan" -> 82f to "宽幅纪实"
                "fuji_classic_chrome" -> 75f to "纪实反差"
                else -> fallbackScoreAndReason(filter, profile, m)
            }

            SceneProfile.BALANCED_DOCUMENTARY -> when (filter.id) {
                "fuji_classic_chrome" -> 94f to "纪实经典"
                "leica_eternal" -> 90f to "德味微反差"
                "hasselblad_hncs" -> 87f to "中画幅质感"
                "fuji_classic_neg" -> 90f to "复古负片"
                "portra_golden" -> 84f to "温润胶片"
                "leica_classic" -> 86f to "经典德味"
                "hasselblad_xpan" -> 76f to "宽幅纪实"
                else -> fallbackScoreAndReason(filter, profile, m)
            }
        }

        val nuance = continuousNuance(filter.id, m).coerceIn(-2.0f, 2.0f)
        return (base + nuance) to reason
    }

    /** Small continuous metric-driven refinement (±2.0) so scores respond smoothly to image nuance. */
    private fun continuousNuance(filterId: String, m: PhotoMetrics): Float = when (filterId) {
        "cinestill_800t" -> (m.neonHighlightRatio * 18f) + (m.darkRatio * 1.5f) - 0.5f
        "hk_neon_90s" -> (m.neonHighlightRatio * 12f) + ((-m.warmth).coerceAtLeast(0f) * 3f)
        "portra_800_push2" -> (m.darkRatio * 2.5f) - 0.5f
        "leica_monochrom" -> (if (m.isNearMonochrome) 1.8f else 0f) + (m.contrast * 1.2f) - 0.6f
        "ricoh_hi_bw" -> (m.contrast * 2.4f) - 0.8f
        "portra_golden" -> (m.warmth * 6f) + (m.skinToneRatio * 2f)
        "hasselblad_hncs" -> (m.skinToneRatio * 3.5f) + (0.6f - m.contrast)
        "kodak_gold_retro" -> (m.warmth * 5f)
        "fuji_airy_400h" -> (m.meanLuma * 2.5f) - (m.contrast * 1.5f)
        "fuji_velvia_vivid" -> (m.skyGreenRatio * 2.5f) + (m.meanSaturation * 2f) - 0.8f
        "ricoh_positive" -> (m.contrast * 1.5f) + (m.meanSaturation * 1.5f) - 0.6f
        "fuji_classic_chrome" -> (0.5f - m.meanSaturation) * 2f
        "fuji_classic_neg" -> (m.contrast * 1.2f) + (m.skyGreenRatio * 1.0f) - 0.4f
        "leica_eternal" -> (0.55f - m.meanLuma) * 1.2f
        "leica_classic" -> (m.contrast * 1.4f) - 0.3f
        "hasselblad_xpan" -> (m.skyGreenRatio * 1.5f) + (m.contrast * 0.8f) - 0.4f
        else -> 0f
    }

    private fun fallbackScoreAndReason(
        filter: StyleFilter,
        profile: SceneProfile,
        m: PhotoMetrics,
    ): Pair<Float, String> {
        if (filter.isUserRecipe || filter.brand == FilterBrand.CUSTOM) {
            val film = filter.filmId.lowercase()
            var bonus = 0f
            if (profile == SceneProfile.NIGHT_NEON && (film.contains("500t") || film.contains("200t") || film.contains("800"))) {
                bonus += 6f
            }
            if ((profile == SceneProfile.LOW_KEY_MONO || profile == SceneProfile.HIGH_CONTRAST_STREET) &&
                (film.contains("doublex") || film.contains("trix") || film.contains("hp5") || film.contains("tmax"))
            ) {
                bonus += 6f
            }
            if ((profile == SceneProfile.WARM_PORTRAIT_GOLDEN || profile == SceneProfile.AIRY_PORTRAIT_SOFT) &&
                (film.contains("portra") || film.contains("gold") || film.contains("400h"))
            ) {
                bonus += 5f
            }
            if (profile == SceneProfile.VIVID_LANDSCAPE && (film.contains("velvia") || film.contains("ektachrome"))) {
                bonus += 6f
            }
            val score = 68f + bonus + (if (m.contrast > 0.4f) 1f else 0f)
            return score to (if (bonus >= 5f) "契合配方" else "自定义配方")
        }

        val defaultReason = DEFAULT_REASONS[filter.id] ?: "经典胶片"
        return 69f to defaultReason
    }

    private val DEFAULT_REASONS: Map<String, String> = mapOf(
        "fuji_classic_chrome" to "纪实胶片",
        "fuji_classic_neg" to "复古负片",
        "fuji_airy_400h" to "日系空气感",
        "fuji_velvia_vivid" to "浓彩风光",
        "leica_classic" to "德味经典",
        "leica_eternal" to "德味微反差",
        "leica_monochrom" to "银盐黑白",
        "hasselblad_hncs" to "中画幅质感",
        "hasselblad_xpan" to "宽幅纪实",
        "ricoh_positive" to "街头正片",
        "ricoh_hi_bw" to "森山黑白",
        "cinestill_800t" to "霓虹红晕",
        "hk_neon_90s" to "港风电影",
        "portra_golden" to "黄金暖调",
        "kodak_gold_retro" to "复古暖金",
        "portra_800_push2" to "暗夜增感",
    )
}
