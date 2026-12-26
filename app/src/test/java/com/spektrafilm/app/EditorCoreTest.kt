package com.spektrafilm.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EditorCoreTest {

    private fun profilesDir(): File {
        val candidates = listOf(
            File("third_party/spektrafilm-rs/data/profiles"),
            File("../third_party/spektrafilm-rs/data/profiles"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate third_party/spektrafilm-rs/data/profiles from ${File(".").absolutePath}")
    }

    private fun loadDiskProfiles(): Map<String, ProfileInfo> {
        val dir = profilesDir()
        val files = dir.listFiles { f -> f.extension == "json" }?.sortedBy { it.name }.orEmpty()
        assertTrue("Expected upstream profile JSON files", files.size >= 25)
        return files.associate { f ->
            val id = f.nameWithoutExtension
            val root = JSONObject(f.readText())
            val info = root.optJSONObject("info") ?: root
            id to ProfileInfo(
                id = id,
                name = info.optString("name", id),
                stage = info.optString("stage", ""),
                filmType = info.optString("film_type", info.optString("type", "")),
                channelModel = info.optString("channel_model", "color"),
                targetPrint = if (info.isNull("target_print")) null else info.optString("target_print", ""),
            )
        }
    }

    // =========================================================================
    // 1. StyleFilters integrity against real upstream profiles & Params bounds
    // =========================================================================

    @Test
    fun builtInStyleFilters_allReferenceValidProfilesAndValidParamRanges() {
        val diskProfiles = loadDiskProfiles()
        assertEquals(16, StyleFilters.builtIn.size)
        assertEquals(16, StyleFilters.builtIn.map { it.id }.toSet().size)

        for (filter in StyleFilters.builtIn) {
            assertTrue("${filter.id} name blank", filter.name.isNotBlank())
            assertTrue("${filter.id} subtitle blank", filter.subtitle.isNotBlank())
            assertFalse("${filter.id} should not be user recipe", filter.isUserRecipe)
            assertTrue(
                "${filter.id} invalid brand",
                filter.brand != FilterBrand.RECOMMENDED && filter.brand != FilterBrand.ALL && filter.brand != FilterBrand.CUSTOM,
            )

            val film = diskProfiles[filter.filmId]
            assertNotNull("${filter.id}: missing film profile '${filter.filmId}'", film)
            assertEquals("${filter.id}: '${filter.filmId}' must be filming stage", "filming", film!!.stage)

            when (filter.paperId) {
                "", EditState.SCAN_FILM -> Unit
                else -> {
                    assertFalse(
                        "${filter.id}: positive film '${filter.filmId}' must not specify print paper '${filter.paperId}'",
                        film.isPositive,
                    )
                    val paper = diskProfiles[filter.paperId]
                    assertNotNull("${filter.id}: missing paper profile '${filter.paperId}'", paper)
                    assertEquals("${filter.id}: '${filter.paperId}' must be printing stage", "printing", paper!!.stage)
                    assertEquals(
                        "${filter.id}: film '${filter.filmId}' and paper '${filter.paperId}' B&W mismatch",
                        film.isBw,
                        paper.isBw,
                    )
                }
            }

            assertTrue("${filter.id} should specify tuning parameters", filter.values.isNotEmpty())
            for ((key, value) in filter.values) {
                val def = Params.byKey[key]
                assertNotNull("${filter.id}: unknown param key '$key'", def)
                assertTrue("${filter.id}: filter should not touch UI-only param '$key'", def!!.engineParam)
                when (def) {
                    is SliderDef -> {
                        assertTrue("${filter.id}:$key must be numeric", value is Number)
                        val dv = (value as Number).toDouble()
                        assertTrue(
                            "${filter.id}:$key=$dv out of [${def.min}, ${def.max}]",
                            dv in def.min..def.max,
                        )
                    }
                    is ToggleDef -> {
                        assertTrue("${filter.id}:$key must be Boolean", value is Boolean)
                    }
                    is ChoiceDef -> {
                        assertNotNull(
                            "${filter.id}:$key=$value not in allowed options ${def.options}",
                            def.matchOptionValue(value),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun styleFilters_brandFilteringAndRecipeJsonRoundTrip() {
        assertEquals(FilterBrand.RECOMMENDED, FilterBrand.entries.first())
        assertEquals(6, StyleFilters.forBrand(FilterBrand.RECOMMENDED).size)
        assertEquals(StyleFilters.builtIn.take(6), StyleFilters.forBrand(FilterBrand.RECOMMENDED))
        assertEquals(4, StyleFilters.forBrand(FilterBrand.FUJI).size)
        assertEquals(3, StyleFilters.forBrand(FilterBrand.LEICA).size)
        assertEquals(2, StyleFilters.forBrand(FilterBrand.HASSELBLAD).size)
        assertEquals(2, StyleFilters.forBrand(FilterBrand.RICOH).size)
        assertEquals(5, StyleFilters.forBrand(FilterBrand.CINEMA).size)
        assertEquals(0, StyleFilters.forBrand(FilterBrand.CUSTOM).size)

        val custom = StyleFilter(
            id = "user_test_1",
            name = "深夜霓虹",
            subtitle = "自定义配方",
            brand = FilterBrand.CUSTOM,
            filmId = "kodak_vision3_500t",
            paperId = "kodak_2383",
            values = mapOf(
                "camera.exposure_compensation_ev" to 0.5,
                "camera.film_format_mm" to 70.0,
                "camera.diffusion_filter.active" to true,
            ),
            accentHex = 0xFFF5A623L,
            isUserRecipe = true,
        )
        assertEquals(17, StyleFilters.forBrand(FilterBrand.ALL, listOf(custom)).size)
        assertEquals(1, StyleFilters.forBrand(FilterBrand.CUSTOM, listOf(custom)).size)

        val serialized = RecipeRepository.toJsonArray(listOf(custom))
        val restored = RecipeRepository.fromJsonArray(serialized)
        assertEquals(1, restored.size)
        assertEquals(custom, restored.first())
    }

    // =========================================================================
    // 2. Params catalogue completeness, tiering, formatting & icons
    // =========================================================================

    @Test
    fun paramsCatalogue_preservesAll35ParamsWithValidTiersAndIcons() {
        assertEquals(35, Params.all.size)
        assertEquals(35, Params.byKey.size)
        assertEquals(8, Params.coreForTab(EditorTab.ADJUST).size)
        assertEquals(5, Params.advancedForTab(EditorTab.ADJUST).size)
        assertEquals(8, Params.coreForTab(EditorTab.OPTICS).size)
        assertEquals(11, Params.advancedForTab(EditorTab.OPTICS).size)
        assertEquals(3, Params.coreForTab(EditorTab.FRAME).size)
        assertEquals(0, Params.advancedForTab(EditorTab.FRAME).size)

        val expectedIcons = setOf(
            "exposure", "print_exposure", "preflash", "auto_exposure", "metering",
            "filter_y", "filter_m", "film_contrast", "paper_contrast", "exhaustion",
            "dir_amount", "dir_interlayer", "dir_diffusion", "grain", "grain_size",
            "grain_blur", "format", "halation", "halation_scale", "scatter",
            "highlight_boost", "diffusion", "diffusion_type", "diffusion_warmth",
            "glare", "lens_blur", "sharpen", "sharpen_radius", "scan_blur",
            "frame_style", "frame_size", "frame_text",
        )
        val usedIcons = Params.all.map { it.iconKey }.toSet()
        assertEquals(expectedIcons, usedIcons)

        val ev = Params.byKey.getValue("camera.exposure_compensation_ev") as SliderDef
        assertEquals("+0.6 EV", ev.formatValue(0.6))
        assertEquals("+0.6", ev.formatShort(0.6))
        assertEquals("0.0 EV", ev.formatValue(-0.0))
        assertEquals(0f, ev.normalizedProgress(0.0), 1e-6f)
        assertEquals(0.5f, ev.normalizedProgress(1.5), 1e-6f)
        assertEquals(-0.5f, ev.normalizedProgress(-1.5), 1e-6f)

        val diffStrength = Params.byKey.getValue("camera.diffusion_filter.strength") as SliderDef
        assertEquals("1/4", diffStrength.formatShort(0.25))
        assertEquals("1/2", diffStrength.formatValue(0.5))
        assertEquals("3/8", diffStrength.formatShort(0.375))
    }

    // =========================================================================
    // 3. EditState sparse JSON, bypass, morph auto-active, unsharp array, auto-activate
    // =========================================================================

    @Test
    fun editState_toParamsJson_handlesSparseBypassMorphAndUnsharpArray() {
        val empty = EditState()
        assertEquals("{}", empty.toParamsJson(scanFilm = false))
        assertTrue(JSONObject(empty.toParamsJson(scanFilm = true)).getJSONObject("io").getBoolean("scan_film"))

        val evDef = Params.byKey.getValue("camera.exposure_compensation_ev")
        val gammaDef = Params.byKey.getValue("print_render.density_curves_morph.gamma_factor")
        val sharpAmountDef = Params.byKey.getValue("scanner.unsharp_mask#1")
        val frameStyleDef = Params.byKey.getValue("ui.frame_style")

        val edited = empty
            .withParam(evDef, 0.8)
            .withParam(gammaDef, 1.25)
            .withParam(sharpAmountDef, 1.15)
            .withParam(frameStyleDef, "film35")

        val json = JSONObject(edited.toParamsJson(scanFilm = false))
        assertEquals(0.8, json.getJSONObject("camera").getDouble("exposure_compensation_ev"), 1e-6)
        val morph = json.getJSONObject("print_render").getJSONObject("density_curves_morph")
        assertTrue(morph.getBoolean("active"))
        assertEquals(1.25, morph.getDouble("gamma_factor"), 1e-6)

        val unsharp = json.getJSONObject("scanner").getJSONArray("unsharp_mask")
        assertEquals(2, unsharp.length())
        assertEquals(0.7, unsharp.getDouble(0), 1e-6)
        assertEquals(1.15, unsharp.getDouble(1), 1e-6)
        assertFalse("UI-only frame keys must never reach engine JSON", json.has("ui"))

        // Bypass gamma + ev + unsharp -> excluded from engine JSON, morph.active omitted, values preserved!
        val muted = edited
            .withBypassToggled(evDef.key)
            .withBypassToggled(gammaDef.key)
            .withBypassToggled(sharpAmountDef.key)

        assertTrue(muted.isModified(evDef))
        assertTrue(muted.isBypassed(evDef))
        assertEquals(0.0, muted.double(evDef.key), 1e-6)
        assertEquals(0.8, (muted.rawValue(evDef) as Number).toDouble(), 1e-6)
        assertEquals("{}", muted.toParamsJson(scanFilm = false))
    }

    @Test
    fun editState_withParam_autoActivatesDiffusionFilterAndClearsBypass() {
        val familyDef = Params.byKey.getValue("camera.diffusion_filter.filter_family")
        val strengthDef = Params.byKey.getValue("camera.diffusion_filter.strength")
        val activeDef = Params.byKey.getValue("camera.diffusion_filter.active")

        val initial = EditState()
        assertFalse(initial.bool(activeDef.key))

        val afterStrength = initial.withParam(strengthDef, 0.25)
        assertTrue("Adjusting diffusion strength must auto-enable diffusion_filter.active", afterStrength.bool(activeDef.key))
        assertEquals(0.25, afterStrength.double(strengthDef.key), 1e-6)

        // Selecting even default filter_family ("black_pro_mist") while off should turn on diffusion
        val afterFamily = initial.withParam(familyDef, "black_pro_mist")
        assertTrue(afterFamily.bool(activeDef.key))

        // Dragging a bypassed parameter un-bypasses it
        val evDef = Params.byKey.getValue("camera.exposure_compensation_ev")
        val bypassed = initial.withParam(evDef, 1.0).withBypassToggled(evDef.key)
        assertTrue(bypassed.isBypassed(evDef))
        val resumed = bypassed.withParam(evDef, 1.2)
        assertFalse(resumed.isBypassed(evDef))
        assertEquals(1.2, resumed.double(evDef.key), 1e-6)
    }

    @Test
    fun editState_jsonPersistence_roundTripAndBackwardCompatibility() {
        val state = EditState(
            film = "fujifilm_pro_400h",
            paper = "fujifilm_crystal_archive_typeii",
            values = mapOf(
                "camera.exposure_compensation_ev" to 0.7,
                "camera.film_format_mm" to 70.0,
                "camera.diffusion_filter.active" to true,
            ),
            bypassed = setOf("camera.exposure_compensation_ev"),
            activeFilterId = "fuji_airy_400h",
        )
        val restored = EditState.fromJson(JSONObject(state.toJson().toString()))
        assertEquals(state, restored)

        // Legacy saved state without `bypassed` or `activeFilterId`
        val legacyJson = JSONObject(
            """{"film":"kodak_gold_200","paper":"","values":{"camera.exposure_compensation_ev":0.5,"camera.film_format_mm":70}}""",
        )
        val legacy = EditState.fromJson(legacyJson)
        assertEquals("kodak_gold_200", legacy.film)
        assertEquals(0.5, legacy.double("camera.exposure_compensation_ev"), 1e-6)
        assertEquals(70.0, legacy.double("camera.film_format_mm"), 1e-6)
        assertTrue(legacy.bypassed.isEmpty())
        assertNull(legacy.activeFilterId)
    }

    // =========================================================================
    // 4. Params.disabledReason across all 8 dependency groups
    // =========================================================================

    @Test
    fun paramsDisabledReason_coversAll8DependencyGroups() {
        val colorNeg = ProfileInfo("kodak_portra_400", "Kodak Portra 400", "filming", "negative", "color", "kodak_portra_endura")
        val bwNeg = ProfileInfo("kodak_doublex", "Kodak Double-X 5222", "filming", "negative", "bw", null)
        val base = EditState()

        // Group 1: Direct scan disables enlarger & print_render params
        assertNotNull(Params.disabledReason(Params.byKey.getValue("enlarger.print_exposure"), base, colorNeg, isScanFilm = true))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("enlarger.y_filter_shift"), base, colorNeg, isScanFilm = true))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("print_render.density_curves_morph.gamma_factor"), base, colorNeg, isScanFilm = true))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("print_render.glare.active"), base, colorNeg, isScanFilm = true))
        assertNull(Params.disabledReason(Params.byKey.getValue("enlarger.print_exposure"), base, colorNeg, isScanFilm = false))

        // Group 2: B&W film disables Y/M color filters & interlayer DIR inhibition
        assertNotNull(Params.disabledReason(Params.byKey.getValue("enlarger.y_filter_shift"), base, bwNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("enlarger.m_filter_shift"), base, bwNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("film_render.dir_couplers.inhibition_interlayer"), base, bwNeg, isScanFilm = false))
        assertNull(Params.disabledReason(Params.byKey.getValue("enlarger.y_filter_shift"), base, colorNeg, isScanFilm = false))
        assertNull(Params.disabledReason(Params.byKey.getValue("film_render.dir_couplers.amount"), base, bwNeg, isScanFilm = false))

        // Group 3: auto_exposure off disables auto_exposure_method
        val aeOff = base.withParam(Params.byKey.getValue("camera.auto_exposure"), false)
        assertNotNull(Params.disabledReason(Params.byKey.getValue("camera.auto_exposure_method"), aeOff, colorNeg, isScanFilm = false))
        assertNull(Params.disabledReason(Params.byKey.getValue("camera.auto_exposure_method"), base, colorNeg, isScanFilm = false))
        // Bypassing auto_exposure=false restores effective auto_exposure=true -> re-enables metering
        val aeBypassed = aeOff.withBypassToggled("camera.auto_exposure")
        assertNull(Params.disabledReason(Params.byKey.getValue("camera.auto_exposure_method"), aeBypassed, colorNeg, isScanFilm = false))

        // Group 4: grain.active off disables grain size & blur
        val grainOff = base.withParam(Params.byKey.getValue("film_render.grain.active"), false)
        assertNotNull(Params.disabledReason(Params.byKey.getValue("film_render.grain.agx_particle_area_um2"), grainOff, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("film_render.grain.blur"), grainOff, colorNeg, isScanFilm = false))
        assertNull(Params.disabledReason(Params.byKey.getValue("camera.film_format_mm"), grainOff, colorNeg, isScanFilm = false))

        // Group 5: halation.active off disables halation children
        val halationOff = base.withParam(Params.byKey.getValue("film_render.halation.active"), false)
        assertNotNull(Params.disabledReason(Params.byKey.getValue("film_render.halation.halation_amount"), halationOff, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("film_render.halation.halation_spatial_scale"), halationOff, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("film_render.halation.scatter_amount"), halationOff, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("film_render.halation.boost_ev"), halationOff, colorNeg, isScanFilm = false))

        // Group 6: diffusion_filter.active off disables diffusion children; active=true enables them
        assertNotNull(Params.disabledReason(Params.byKey.getValue("camera.diffusion_filter.filter_family"), base, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("camera.diffusion_filter.strength"), base, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("camera.diffusion_filter.halo_warmth"), base, colorNeg, isScanFilm = false))
        val diffOn = base.withParam(Params.byKey.getValue("camera.diffusion_filter.active"), true)
        assertNull(Params.disabledReason(Params.byKey.getValue("camera.diffusion_filter.strength"), diffOn, colorNeg, isScanFilm = false))

        // Group 7: print_render.glare.active off disables glare.percent
        val glareOff = base.withParam(Params.byKey.getValue("print_render.glare.active"), false)
        assertNotNull(Params.disabledReason(Params.byKey.getValue("print_render.glare.percent"), glareOff, colorNeg, isScanFilm = false))
        assertNull(Params.disabledReason(Params.byKey.getValue("print_render.glare.percent"), base, colorNeg, isScanFilm = false))

        // Group 8: ui.frame_style dependencies
        assertNotNull(Params.disabledReason(Params.byKey.getValue("ui.frame_size"), base, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("ui.frame_text"), base, colorNeg, isScanFilm = false))
        val whiteFrame = base.withParam(Params.byKey.getValue("ui.frame_style"), "white")
        assertNull(Params.disabledReason(Params.byKey.getValue("ui.frame_size"), whiteFrame, colorNeg, isScanFilm = false))
        assertNotNull(Params.disabledReason(Params.byKey.getValue("ui.frame_text"), whiteFrame, colorNeg, isScanFilm = false))
        val film35Frame = base.withParam(Params.byKey.getValue("ui.frame_style"), "film35")
        assertNull(Params.disabledReason(Params.byKey.getValue("ui.frame_size"), film35Frame, colorNeg, isScanFilm = false))
        assertNull(Params.disabledReason(Params.byKey.getValue("ui.frame_text"), film35Frame, colorNeg, isScanFilm = false))
    }

    // =========================================================================
    // 5. EditorStore Undo/Redo, drag snapshot, bypass, applyFilter, reset, papers
    // =========================================================================

    @Test
    fun editorStore_undoRedoDragCoalesceBypassFilterAndReset() {
        val store = EditorStore()
        val evDef = Params.byKey.getValue("camera.exposure_compensation_ev")
        val frameDef = Params.byKey.getValue("ui.frame_style")

        // Discrete edit + Undo/Redo
        store.setParam(frameDef, "film35")
        assertEquals("film35", store.state.string(frameDef.key))
        assertTrue(store.canUndo)
        assertFalse(store.canRedo)

        // Apply filter preserves frame by default
        val chrome = StyleFilters.byId.getValue("fuji_classic_chrome")
        store.applyFilter(chrome)
        assertEquals("fujifilm_c200", store.state.film)
        assertEquals("kodak_2383", store.state.paper)
        assertEquals("fuji_classic_chrome", store.state.activeFilterId)
        assertEquals("film35", store.state.string(frameDef.key))
        assertEquals(-0.2, store.state.double(evDef.key), 1e-6)

        // Drag coalescing: 5 intermediate updates become 1 undo snapshot
        val beforeDrag = store.state
        val undoBefore = store.undoCount
        store.setParam(evDef, 0.1, commitUndo = false)
        store.setParam(evDef, 0.3, commitUndo = false)
        store.setParam(evDef, 0.6, commitUndo = false)
        assertEquals(undoBefore, store.undoCount)
        store.commitSnapshot(beforeDrag)
        assertEquals(undoBefore + 1, store.undoCount)
        assertEquals(0.6, store.state.double(evDef.key), 1e-6)

        // Toggle bypass mutes ev and is undoable
        store.toggleBypass(evDef.key)
        assertTrue(store.state.isBypassed(evDef))
        assertEquals(0.0, store.state.double(evDef.key), 1e-6)
        store.undo()
        assertFalse(store.state.isBypassed(evDef))
        assertEquals(0.6, store.state.double(evDef.key), 1e-6)
        store.redo()
        assertTrue(store.state.isBypassed(evDef))

        // Reset tab clears ADJUST params only, keeps frame
        store.resetTab(EditorTab.ADJUST)
        assertFalse(store.state.isModified(evDef))
        assertEquals("film35", store.state.string(frameDef.key))

        // Undo brings ADJUST back, new edit clears redo stack
        store.undo()
        assertTrue(store.canRedo)
        store.selectFilm("kodak_gold_200")
        assertFalse(store.canRedo)
        assertEquals("kodak_gold_200", store.state.film)
        assertEquals("", store.state.paper)
        assertNull(store.state.activeFilterId)

        // Reset all
        store.resetAll()
        assertTrue(store.state.values.isEmpty())
        assertTrue(store.state.bypassed.isEmpty())
        assertEquals("kodak_gold_200", store.state.film)
    }

    @Test
    fun editorStore_undoCapAt50AndPaperResolution() {
        val store = EditorStore()
        val yDef = Params.byKey.getValue("enlarger.y_filter_shift")
        for (i in 1..65) {
            store.setParam(yDef, (i % 39 + 1).toDouble())
        }
        assertEquals(EditorStore.MAX_UNDO, store.undoCount)

        val profiles = loadDiskProfiles().values.toList()
        // Color negative auto -> targetPrint
        assertEquals("kodak_portra_endura" to false, EditorStore.resolvePaper(EditState("kodak_portra_400", ""), profiles))
        // B&W negative auto -> kodak_2302
        assertEquals("kodak_2302" to false, EditorStore.resolvePaper(EditState("kodak_doublex", ""), profiles))
        // Positive reversal auto -> direct scan
        assertEquals("" to true, EditorStore.resolvePaper(EditState("fujifilm_velvia_100", ""), profiles))
        // Explicit SCAN_FILM override
        assertEquals("" to true, EditorStore.resolvePaper(EditState("kodak_portra_400", EditState.SCAN_FILM), profiles))
        // Compatible papers list
        val bwPapers = EditorStore.papersFor(profiles.first { it.id == "kodak_doublex" }, profiles)
        assertEquals(listOf("kodak_2302"), bwPapers.map { it.id })
        val slidePapers = EditorStore.papersFor(profiles.first { it.id == "fujifilm_velvia_100" }, profiles)
        assertTrue(slidePapers.isEmpty())
        val colorPapers = EditorStore.papersFor(profiles.first { it.id == "kodak_portra_400" }, profiles)
        assertTrue(colorPapers.isNotEmpty() && colorPapers.none { it.isBw })
    }

    // =========================================================================
    // 6. ExifSnapshot formatting
    // =========================================================================

    @Test
    fun exifSnapshot_formatsConciseSummaryAndCameraTitle() {
        val snap = ExifSnapshot(
            make = "OPPO",
            model = "OPPO Find X9",
            focalLength = "680/100",
            focalLengthIn35mmFilm = "24",
            fNumber = "18/10",
            exposureTime = "0.004",
            iso = "100",
        )
        assertEquals("OPPO Find X9", snap.cameraTitle)
        assertEquals("24mm · f/1.8 · 1/250s · ISO 100", snap.summary)

        val leica = ExifSnapshot(
            make = "LEICA",
            model = "Q3",
            focalLength = "280/10",
            fNumber = "2.0",
            exposureTime = "2.0",
            iso = "400",
        )
        assertEquals("LEICA Q3", leica.cameraTitle)
        assertEquals("28mm · f/2 · 2s · ISO 400", leica.summary)
    }
}
