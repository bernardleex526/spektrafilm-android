package com.spektrafilm.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneMatcherTest {

    private fun hasChinese(text: String): Boolean =
        text.any { ch -> ch.code in 0x4E00..0x9FFF }

    private fun assertValidAnalysis(
        analysis: SceneAnalysis,
        expectedLimit: Int = 6,
        minDistinctBrands: Int = 4,
    ) {
        assertTrue("sceneTitle blank", analysis.sceneTitle.isNotBlank())
        assertTrue("sceneTitle should contain Chinese: '${analysis.sceneTitle}'", hasChinese(analysis.sceneTitle))
        assertTrue("sceneDetail blank", analysis.sceneDetail.isNotBlank())
        assertTrue("sceneDetail should contain Chinese: '${analysis.sceneDetail}'", hasChinese(analysis.sceneDetail))

        assertEquals("Expected $expectedLimit matches", expectedLimit, analysis.matches.size)
        val ids = analysis.matches.map { it.filter.id }.toSet()
        assertEquals("Matched filters must be distinct", expectedLimit, ids.size)

        val brands = analysis.matches.map { it.filter.brand }.toSet()
        assertTrue(
            "Expected at least $minDistinctBrands distinct brands in '${analysis.sceneTitle}', got $brands",
            brands.size >= minDistinctBrands,
        )

        var prevScore = 100
        for (match in analysis.matches) {
            assertTrue("Score out of 0..100: ${match.score}", match.score in 0..100)
            assertTrue("Score should be calibrated in 68..99: ${match.score}", match.score in 68..99)
            assertTrue("Scores must be non-increasing: ${match.score} > $prevScore", match.score <= prevScore)
            prevScore = match.score
            assertTrue("Reason blank for ${match.filter.id}", match.reason.isNotBlank())
            assertTrue("Reason should contain Chinese: '${match.reason}'", hasChinese(match.reason))
            assertTrue("Reason too long (${match.reason.length}): '${match.reason}'", match.reason.length in 2..8)
        }
    }

    // =========================================================================
    // 1. Scene classification & top-1 accuracy across all photographic scenarios
    // =========================================================================

    @Test
    fun nightNeon_matchesCineStillTop1AndSpansMultipleBrands() {
        val metrics = PhotoMetrics(
            meanLuma = 0.19f,
            darkRatio = 0.62f,
            brightRatio = 0.04f,
            neonHighlightRatio = 0.065f,
            contrast = 0.68f,
            meanSaturation = 0.36f,
            warmth = -0.05f,
            skinToneRatio = 0.02f,
            skyGreenRatio = 0.04f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("夜景霓虹", analysis.sceneTitle)
        assertEquals("cinestill_800t", analysis.matches.first().filter.id)
        val ids = analysis.matches.map { it.filter.id }
        assertTrue("Expected hk_neon_90s in night neon matches: $ids", "hk_neon_90s" in ids)
        assertTrue("Expected leica_eternal in night neon matches: $ids", "leica_eternal" in ids)
    }

    @Test
    fun nightLowLumaSaturated_classifiesAsNightNeon() {
        val metrics = PhotoMetrics(
            meanLuma = 0.21f,
            darkRatio = 0.38f,
            brightRatio = 0.01f,
            neonHighlightRatio = 0.01f,
            contrast = 0.44f,
            meanSaturation = 0.31f,
            warmth = -0.08f,
            skinToneRatio = 0.0f,
            skyGreenRatio = 0.05f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("夜景霓虹", analysis.sceneTitle)
        assertEquals("cinestill_800t", analysis.matches.first().filter.id)
    }

    @Test
    fun lowKeyMonochrome_matchesLeicaMonochromTop1() {
        val metrics = PhotoMetrics(
            meanLuma = 0.22f,
            darkRatio = 0.64f,
            brightRatio = 0.02f,
            neonHighlightRatio = 0.0f,
            contrast = 0.56f,
            meanSaturation = 0.04f,
            warmth = 0.0f,
            skinToneRatio = 0.01f,
            skyGreenRatio = 0.0f,
            isNearMonochrome = true,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("暗调黑白", analysis.sceneTitle)
        assertEquals("leica_monochrom", analysis.matches.first().filter.id)
        val ids = analysis.matches.map { it.filter.id }
        assertTrue("Expected ricoh_hi_bw in low-key mono matches: $ids", "ricoh_hi_bw" in ids)
        assertTrue("Expected portra_800_push2 in low-key mono matches: $ids", "portra_800_push2" in ids)
    }

    @Test
    fun darkHighContrastLowLight_matchesLowKeyProfile() {
        val metrics = PhotoMetrics(
            meanLuma = 0.27f,
            darkRatio = 0.58f,
            brightRatio = 0.05f,
            neonHighlightRatio = 0.005f,
            contrast = 0.62f,
            meanSaturation = 0.16f,
            warmth = 0.01f,
            skinToneRatio = 0.02f,
            skyGreenRatio = 0.02f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("微光暗调", analysis.sceneTitle)
        assertEquals("leica_monochrom", analysis.matches.first().filter.id)
    }

    @Test
    fun warmPortrait_matchesPortraGoldenTop1AndHasselblad() {
        val metrics = PhotoMetrics(
            meanLuma = 0.52f,
            darkRatio = 0.08f,
            brightRatio = 0.06f,
            neonHighlightRatio = 0.0f,
            contrast = 0.42f,
            meanSaturation = 0.29f,
            warmth = 0.09f,
            skinToneRatio = 0.26f,
            skyGreenRatio = 0.06f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("暖调人像", analysis.sceneTitle)
        assertEquals("portra_golden", analysis.matches.first().filter.id)
        val ids = analysis.matches.map { it.filter.id }
        assertTrue("Expected hasselblad_hncs in warm portrait matches: $ids", "hasselblad_hncs" in ids)
        assertTrue("Expected kodak_gold_retro in warm portrait matches: $ids", "kodak_gold_retro" in ids)
    }

    @Test
    fun goldenHourSunset_matchesPortraGoldenTop1() {
        val metrics = PhotoMetrics(
            meanLuma = 0.48f,
            darkRatio = 0.14f,
            brightRatio = 0.12f,
            neonHighlightRatio = 0.0f,
            contrast = 0.50f,
            meanSaturation = 0.35f,
            warmth = 0.19f,
            skinToneRatio = 0.03f,
            skyGreenRatio = 0.05f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("黄金时刻", analysis.sceneTitle)
        assertEquals("portra_golden", analysis.matches.first().filter.id)
    }

    @Test
    fun coolPortrait_matchesFujiAiry400HTop1() {
        val metrics = PhotoMetrics(
            meanLuma = 0.58f,
            darkRatio = 0.05f,
            brightRatio = 0.11f,
            neonHighlightRatio = 0.0f,
            contrast = 0.39f,
            meanSaturation = 0.22f,
            warmth = -0.02f,
            skinToneRatio = 0.22f,
            skyGreenRatio = 0.18f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("清透人像", analysis.sceneTitle)
        assertEquals("fuji_airy_400h", analysis.matches.first().filter.id)
        val ids = analysis.matches.map { it.filter.id }
        assertTrue("Expected hasselblad_hncs in cool portrait matches: $ids", "hasselblad_hncs" in ids)
    }

    @Test
    fun brightSoftJapaneseAiry_matchesFujiAiry400HTop1() {
        val metrics = PhotoMetrics(
            meanLuma = 0.67f,
            darkRatio = 0.02f,
            brightRatio = 0.20f,
            neonHighlightRatio = 0.0f,
            contrast = 0.36f,
            meanSaturation = 0.18f,
            warmth = -0.01f,
            skinToneRatio = 0.04f,
            skyGreenRatio = 0.12f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("日系柔和", analysis.sceneTitle)
        assertEquals("fuji_airy_400h", analysis.matches.first().filter.id)
    }

    @Test
    fun vividLandscape_evenWhenBright_matchesVelviaTop1() {
        val metrics = PhotoMetrics(
            meanLuma = 0.58f,
            darkRatio = 0.04f,
            brightRatio = 0.10f,
            neonHighlightRatio = 0.0f,
            contrast = 0.48f,
            meanSaturation = 0.44f,
            warmth = -0.06f,
            skinToneRatio = 0.01f,
            skyGreenRatio = 0.52f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("浓彩风光", analysis.sceneTitle)
        assertEquals("fuji_velvia_vivid", analysis.matches.first().filter.id)
        val ids = analysis.matches.map { it.filter.id }
        assertTrue("Expected hasselblad_xpan in vivid landscape matches: $ids", "hasselblad_xpan" in ids)
        assertTrue("Expected ricoh_positive in vivid landscape matches: $ids", "ricoh_positive" in ids)
    }

    @Test
    fun highContrastStreet_matchesRicohHiBwTop1() {
        val metrics = PhotoMetrics(
            meanLuma = 0.42f,
            darkRatio = 0.30f,
            brightRatio = 0.16f,
            neonHighlightRatio = 0.0f,
            contrast = 0.72f,
            meanSaturation = 0.21f,
            warmth = 0.01f,
            skinToneRatio = 0.03f,
            skyGreenRatio = 0.08f,
            isNearMonochrome = false,
        )
        val analysis = SceneMatcher.match(metrics)

        assertValidAnalysis(analysis)
        assertEquals("高反差街头", analysis.sceneTitle)
        assertEquals("ricoh_hi_bw", analysis.matches.first().filter.id)
        val ids = analysis.matches.map { it.filter.id }
        assertTrue("Expected leica_monochrom in high-contrast street matches: $ids", "leica_monochrom" in ids)
        assertTrue("Expected ricoh_positive in high-contrast street matches: $ids", "ricoh_positive" in ids)
    }

    @Test
    fun overcastAndBalancedDocumentary_matchesClassicChromeTop1() {
        val overcast = PhotoMetrics(
            meanLuma = 0.44f,
            darkRatio = 0.12f,
            brightRatio = 0.04f,
            neonHighlightRatio = 0.0f,
            contrast = 0.35f,
            meanSaturation = 0.19f,
            warmth = -0.01f,
            skinToneRatio = 0.03f,
            skyGreenRatio = 0.12f,
            isNearMonochrome = false,
        )
        val overcastAnalysis = SceneMatcher.match(overcast)
        assertValidAnalysis(overcastAnalysis)
        assertEquals("柔和阴天", overcastAnalysis.sceneTitle)
        assertEquals("fuji_classic_chrome", overcastAnalysis.matches.first().filter.id)

        val balanced = overcast.copy(contrast = 0.49f, meanSaturation = 0.27f, warmth = 0.02f)
        val balancedAnalysis = SceneMatcher.match(balanced)
        assertValidAnalysis(balancedAnalysis)
        assertEquals("纪实胶片", balancedAnalysis.sceneTitle)
        assertEquals("fuji_classic_chrome", balancedAnalysis.matches.first().filter.id)
    }

    // =========================================================================
    // 2. Pixel analysis pipeline (pure JVM synthetic ARGB images)
    // =========================================================================

    private fun rgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    @Test
    fun analyzePixels_syntheticNightNeonImage_detectsDarkAndNeonHighlights() {
        val w = 128
        val h = 128
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            // 10% vivid magenta/cyan neon sign block on dark night background
            if (x in 40..80 && y in 24..56) rgb(255, 30, 175) else rgb(12, 14, 24)
        }
        val metrics = SceneMatcher.analyzePixels(pixels, w, h)
        assertTrue("Expected high darkRatio, got ${metrics.darkRatio}", metrics.darkRatio > 0.70f)
        assertTrue("Expected positive neonHighlightRatio, got ${metrics.neonHighlightRatio}", metrics.neonHighlightRatio > 0.05f)
        assertFalse(metrics.isNearMonochrome)

        val analysis = SceneMatcher.match(metrics)
        assertValidAnalysis(analysis)
        assertEquals("夜景霓虹", analysis.sceneTitle)
        assertEquals("cinestill_800t", analysis.matches.first().filter.id)
    }

    @Test
    fun analyzePixels_syntheticVividLandscape_detectsSkyAndGreenWithoutNeonFalsePositive() {
        val w = 128
        val h = 128
        val pixels = IntArray(w * h) { idx ->
            val y = idx / w
            if (y < h / 2) rgb(55, 140, 235) else rgb(48, 175, 65)
        }
        val metrics = SceneMatcher.analyzePixels(pixels, w, h)
        assertTrue("Expected high skyGreenRatio, got ${metrics.skyGreenRatio}", metrics.skyGreenRatio > 0.90f)
        assertTrue("Expected high saturation, got ${metrics.meanSaturation}", metrics.meanSaturation > 0.60f)
        assertTrue("Bright landscape should have ~0 neonHighlightRatio, got ${metrics.neonHighlightRatio}", metrics.neonHighlightRatio < 0.01f)

        val analysis = SceneMatcher.match(metrics)
        assertValidAnalysis(analysis)
        assertEquals("浓彩风光", analysis.sceneTitle)
        assertEquals("fuji_velvia_vivid", analysis.matches.first().filter.id)
    }

    @Test
    fun analyzePixels_syntheticWarmCenterPortrait_detectsSkinToneAndWarmth() {
        val w = 128
        val h = 128
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val inFace = x in 36..92 && y in 24..96
            if (inFace) rgb(214, 158, 122) else rgb(235, 222, 204)
        }
        val metrics = SceneMatcher.analyzePixels(pixels, w, h)
        assertTrue("Expected skinToneRatio in 0.30..0.75, got ${metrics.skinToneRatio}", metrics.skinToneRatio in 0.30f..0.75f)
        assertTrue("Expected positive warmth, got ${metrics.warmth}", metrics.warmth > 0.12f)

        val analysis = SceneMatcher.match(metrics)
        assertValidAnalysis(analysis)
        assertEquals("暖调人像", analysis.sceneTitle)
        assertEquals("portra_golden", analysis.matches.first().filter.id)
    }

    @Test
    fun analyzePixels_syntheticDarkMonochrome_setsIsNearMonochrome() {
        val w = 64
        val h = 64
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < 44) rgb(24, 24, 24) else rgb(150, 150, 150)
        }
        val metrics = SceneMatcher.analyzePixels(pixels, w, h)
        assertTrue("Expected near monochrome", metrics.isNearMonochrome)
        assertTrue("Expected low meanLuma, got ${metrics.meanLuma}", metrics.meanLuma < 0.30f)
        assertTrue("Expected contrast > 0.40, got ${metrics.contrast}", metrics.contrast > 0.40f)

        val analysis = SceneMatcher.match(metrics)
        assertValidAnalysis(analysis)
        assertEquals("暗调黑白", analysis.sceneTitle)
        assertEquals("leica_monochrom", analysis.matches.first().filter.id)
    }

    @Test
    fun analyzePixels_handlesTinyAndInvalidDimensionsSafely() {
        val onePx = SceneMatcher.analyzePixels(intArrayOf(rgb(120, 120, 120)), 1, 1)
        assertTrue(onePx.meanLuma in 0.40f..0.55f)
        assertTrue(onePx.isNearMonochrome)

        val invalid = SceneMatcher.analyzePixels(IntArray(0), 0, 0)
        assertTrue(invalid.meanLuma in 0f..1f)
    }

    // =========================================================================
    // 3. Edge cases: empty candidates, custom limits, duplicates, user recipes
    // =========================================================================

    @Test
    fun edgeCases_emptyCandidatesCustomLimitsAndDuplicates() {
        val sampleMetrics = PhotoMetrics(
            meanLuma = 0.45f,
            darkRatio = 0.15f,
            brightRatio = 0.05f,
            neonHighlightRatio = 0.0f,
            contrast = 0.45f,
            meanSaturation = 0.25f,
            warmth = 0.02f,
            skinToneRatio = 0.05f,
            skyGreenRatio = 0.10f,
            isNearMonochrome = false,
        )

        val empty = SceneMatcher.match(sampleMetrics, candidates = emptyList())
        assertTrue(empty.matches.isEmpty())
        assertTrue(empty.sceneTitle.isNotBlank())
        assertTrue(empty.sceneDetail.isNotBlank())

        val zeroLimit = SceneMatcher.match(sampleMetrics, limit = 0)
        assertTrue(zeroLimit.matches.isEmpty())

        val limit4 = SceneMatcher.match(sampleMetrics, limit = 4)
        assertValidAnalysis(limit4, expectedLimit = 4, minDistinctBrands = 4)

        val smallPool = StyleFilters.builtIn.take(3)
        val smaller = SceneMatcher.match(sampleMetrics, candidates = smallPool, limit = 6)
        assertValidAnalysis(smaller, expectedLimit = 3, minDistinctBrands = 1)

        val duplicated = StyleFilters.builtIn + StyleFilters.builtIn
        val deduped = SceneMatcher.match(sampleMetrics, candidates = duplicated, limit = 6)
        assertValidAnalysis(deduped, expectedLimit = 6, minDistinctBrands = 4)
    }

    @Test
    fun userRecipesInCandidates_scoredSafelyWithoutCrashing() {
        val custom = StyleFilter(
            id = "user_night_500t",
            name = "深夜蓝调",
            subtitle = "自定义配方",
            brand = FilterBrand.CUSTOM,
            filmId = "kodak_vision3_500t",
            paperId = "kodak_2383",
            values = mapOf("camera.exposure_compensation_ev" to -0.3),
            accentHex = 0xFF4D94FFL,
            isUserRecipe = true,
        )
        val nightMetrics = PhotoMetrics(
            meanLuma = 0.18f,
            darkRatio = 0.65f,
            brightRatio = 0.03f,
            neonHighlightRatio = 0.08f,
            contrast = 0.70f,
            meanSaturation = 0.35f,
            warmth = -0.06f,
            skinToneRatio = 0.0f,
            skyGreenRatio = 0.02f,
            isNearMonochrome = false,
        )
        val onlyCustom = SceneMatcher.match(nightMetrics, candidates = listOf(custom), limit = 6)
        assertValidAnalysis(onlyCustom, expectedLimit = 1, minDistinctBrands = 1)
        assertEquals("user_night_500t", onlyCustom.matches.first().filter.id)
    }
}
