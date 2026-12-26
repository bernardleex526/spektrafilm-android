package com.spektrafilm.app

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Brand & style categories for curated spectral looks and user recipes. */
enum class FilterBrand(val title: String) {
    RECOMMENDED("推荐"),
    ALL("全部"),
    FUJI("富士"),
    LEICA("徕卡"),
    HASSELBLAD("哈苏"),
    RICOH("理光 GR"),
    CINEMA("电影胶片"),
    CUSTOM("我的配方"),
}

/**
 * A full spectral recipe combining a real film profile, optical print paper (or direct scan),
 * and physically-grounded darkroom parameters.
 */
@Immutable
data class StyleFilter(
    val id: String,
    val name: String,
    val subtitle: String,
    val brand: FilterBrand,
    val filmId: String,
    val paperId: String,
    val values: Map<String, Any>,
    val accentHex: Long,
    val isUserRecipe: Boolean = false,
)

/** 16 curated authentic brand & film-stock spectral looks built on real spektrafilm-rs profiles. */
object StyleFilters {

    val builtIn: List<StyleFilter> = listOf(
        // ============================================================ Fujifilm (4)
        StyleFilter(
            id = "fuji_classic_chrome",
            name = "经典正片",
            subtitle = "Classic Chrome",
            brand = FilterBrand.FUJI,
            filmId = "fujifilm_c200",
            paperId = "kodak_2383",
            values = mapOf(
                "film_render.dir_couplers.amount" to 0.65,
                "film_render.dir_couplers.inhibition_interlayer" to 0.60,
                "print_render.density_curves_morph.gamma_factor" to 1.15,
                "enlarger.y_filter_shift" to -4.0,
                "enlarger.m_filter_shift" to 5.0,
                "camera.exposure_compensation_ev" to -0.2,
            ),
            accentHex = 0xFF6B8E9BL,
        ),
        StyleFilter(
            id = "fuji_classic_neg",
            name = "经典负片",
            subtitle = "Classic Neg",
            brand = FilterBrand.FUJI,
            filmId = "fujifilm_xtra_400",
            paperId = "fujifilm_crystal_archive_typeii",
            values = mapOf(
                "print_render.density_curves_morph.gamma_factor" to 1.25,
                "film_render.dir_couplers.amount" to 1.25,
                "enlarger.y_filter_shift" to 5.0,
                "enlarger.m_filter_shift" to 6.0,
                "camera.exposure_compensation_ev" to -0.3,
                "film_render.grain.agx_particle_area_um2" to 0.24,
            ),
            accentHex = 0xFF3E9C73L,
        ),
        StyleFilter(
            id = "fuji_airy_400h",
            name = "日系清透",
            subtitle = "Pro 400H",
            brand = FilterBrand.FUJI,
            filmId = "fujifilm_pro_400h",
            paperId = "fujifilm_crystal_archive_typeii",
            values = mapOf(
                "camera.exposure_compensation_ev" to 1.0,
                "enlarger.print_exposure" to 0.88,
                "enlarger.preflash_exposure" to 0.014,
                "enlarger.y_filter_shift" to 4.0,
                "enlarger.m_filter_shift" to 7.0,
                "film_render.dir_couplers.amount" to 0.85,
                "camera.film_format_mm" to 70.0,
            ),
            accentHex = 0xFF8CC4C9L,
        ),
        StyleFilter(
            id = "fuji_velvia_vivid",
            name = "浓彩反转",
            subtitle = "Velvia 100",
            brand = FilterBrand.FUJI,
            filmId = "fujifilm_velvia_100",
            paperId = EditState.SCAN_FILM,
            values = mapOf(
                "film_render.density_curve_gamma" to 1.08,
                "film_render.dir_couplers.amount" to 1.25,
                "camera.film_format_mm" to 70.0,
                "scanner.unsharp_mask#1" to 0.95,
            ),
            accentHex = 0xFF4CAF50L,
        ),

        // ============================================================ Leica (3)
        StyleFilter(
            id = "leica_classic",
            name = "徕卡经典",
            subtitle = "Leica Classic",
            brand = FilterBrand.LEICA,
            filmId = "kodak_kodachrome_64",
            paperId = EditState.SCAN_FILM,
            values = mapOf(
                "camera.exposure_compensation_ev" to -0.2,
                "film_render.density_curve_gamma" to 1.12,
                "film_render.dir_couplers.amount" to 1.10,
                "film_render.halation.halation_amount" to 0.60,
                "scanner.unsharp_mask#1" to 0.85,
            ),
            accentHex = 0xFFD93025L,
        ),
        StyleFilter(
            id = "leica_eternal",
            name = "徕卡永恒",
            subtitle = "Leica Eternal",
            brand = FilterBrand.LEICA,
            filmId = "kodak_vision3_250d",
            paperId = "kodak_2383",
            values = mapOf(
                "film_render.dir_couplers.amount" to 0.75,
                "print_render.density_curves_morph.developer_exhaustion" to 0.16,
                "enlarger.y_filter_shift" to -5.0,
                "enlarger.m_filter_shift" to 3.0,
                "camera.diffusion_filter.active" to true,
                "camera.diffusion_filter.filter_family" to "black_pro_mist",
                "camera.diffusion_filter.strength" to 0.25,
            ),
            accentHex = 0xFFA67C52L,
        ),
        StyleFilter(
            id = "leica_monochrom",
            name = "徕卡黑白",
            subtitle = "Monochrom",
            brand = FilterBrand.LEICA,
            filmId = "kodak_doublex",
            paperId = "kodak_2302",
            values = mapOf(
                "camera.exposure_compensation_ev" to -0.2,
                "film_render.density_curve_gamma" to 1.08,
                "print_render.density_curves_morph.gamma_factor" to 1.30,
                "film_render.grain.agx_particle_area_um2" to 0.22,
                "scanner.unsharp_mask#1" to 1.0,
            ),
            accentHex = 0xFFD0D0D5L,
        ),

        // ============================================================ Hasselblad (2)
        StyleFilter(
            id = "hasselblad_hncs",
            name = "哈苏自然色",
            subtitle = "HNCS Natural",
            brand = FilterBrand.HASSELBLAD,
            filmId = "kodak_portra_160",
            paperId = "kodak_endura_premier",
            values = mapOf(
                "camera.exposure_compensation_ev" to 0.3,
                "print_render.density_curves_morph.gamma_factor" to 0.95,
                "camera.film_format_mm" to 70.0,
                "film_render.grain.agx_particle_area_um2" to 0.12,
                "film_render.halation.halation_amount" to 0.40,
                "scanner.unsharp_mask#1" to 0.85,
            ),
            accentHex = 0xFFFF8C24L,
        ),
        StyleFilter(
            id = "hasselblad_xpan",
            name = "哈苏 XPan",
            subtitle = "XPan 纪实",
            brand = FilterBrand.HASSELBLAD,
            filmId = "kodak_vision3_50d",
            paperId = "kodak_2393",
            values = mapOf(
                "camera.exposure_compensation_ev" to -0.1,
                "print_render.density_curves_morph.gamma_factor" to 1.12,
                "enlarger.y_filter_shift" to -3.0,
                "film_render.dir_couplers.amount" to 1.05,
                "camera.film_format_mm" to 56.0,
            ),
            accentHex = 0xFF7B90A6L,
        ),

        // ============================================================ Ricoh GR (2)
        StyleFilter(
            id = "ricoh_positive",
            name = "理光正片",
            subtitle = "GR Positive",
            brand = FilterBrand.RICOH,
            filmId = "kodak_ektachrome_100",
            paperId = EditState.SCAN_FILM,
            values = mapOf(
                "camera.exposure_compensation_ev" to -0.3,
                "film_render.density_curve_gamma" to 1.18,
                "film_render.dir_couplers.amount" to 1.35,
                "film_render.halation.halation_amount" to 0.70,
                "scanner.unsharp_mask#1" to 1.10,
            ),
            accentHex = 0xFF2E86DEL,
        ),
        StyleFilter(
            id = "ricoh_hi_bw",
            name = "森山高反差",
            subtitle = "GR Hi-B&W",
            brand = FilterBrand.RICOH,
            filmId = "kodak_trix",
            paperId = EditState.SCAN_FILM,
            values = mapOf(
                "camera.exposure_compensation_ev" to -0.4,
                "film_render.density_curve_gamma" to 1.35,
                "film_render.grain.agx_particle_area_um2" to 0.42,
                "film_render.grain.blur" to 0.45,
                "scanner.unsharp_mask#1" to 1.25,
            ),
            accentHex = 0xFF9E9EA6L,
        ),

        // ============================================================ Cinema & Classic Film (5)
        StyleFilter(
            id = "cinestill_800t",
            name = "霓虹 800T",
            subtitle = "CineStill 800T",
            brand = FilterBrand.CINEMA,
            filmId = "kodak_vision3_500t",
            paperId = "kodak_2383",
            values = mapOf(
                "film_render.halation.halation_amount" to 2.4,
                "film_render.halation.halation_spatial_scale" to 1.5,
                "film_render.halation.boost_ev" to 1.6,
                "enlarger.y_filter_shift" to 12.0,
                "enlarger.m_filter_shift" to 4.0,
                "camera.diffusion_filter.active" to true,
                "camera.diffusion_filter.filter_family" to "black_pro_mist",
                "camera.diffusion_filter.strength" to 0.375,
                "camera.diffusion_filter.halo_warmth" to 0.35,
            ),
            accentHex = 0xFFFF4D4FL,
        ),
        StyleFilter(
            id = "hk_neon_90s",
            name = "港风霓虹",
            subtitle = "HK 90s Neon",
            brand = FilterBrand.CINEMA,
            filmId = "kodak_vision3_200t",
            paperId = "kodak_2393",
            values = mapOf(
                "enlarger.y_filter_shift" to -8.0,
                "enlarger.m_filter_shift" to 14.0,
                "film_render.halation.halation_amount" to 1.8,
                "film_render.halation.boost_ev" to 1.2,
                "print_render.density_curves_morph.developer_exhaustion" to 0.22,
                "camera.diffusion_filter.active" to true,
                "camera.diffusion_filter.filter_family" to "cinebloom",
                "camera.diffusion_filter.strength" to 0.5,
                "camera.diffusion_filter.halo_warmth" to 0.4,
            ),
            accentHex = 0xFF00C2A8L,
        ),
        StyleFilter(
            id = "portra_golden",
            name = "黄金时刻",
            subtitle = "Portra Golden",
            brand = FilterBrand.CINEMA,
            filmId = "kodak_portra_400",
            paperId = "kodak_portra_endura",
            values = mapOf(
                "camera.exposure_compensation_ev" to 0.7,
                "enlarger.print_exposure" to 0.94,
                "enlarger.y_filter_shift" to -10.0,
                "enlarger.m_filter_shift" to -3.0,
                "enlarger.preflash_exposure" to 0.01,
                "camera.film_format_mm" to 56.0,
                "camera.diffusion_filter.active" to true,
                "camera.diffusion_filter.filter_family" to "glimmerglass",
                "camera.diffusion_filter.strength" to 0.25,
                "camera.diffusion_filter.halo_warmth" to 0.3,
            ),
            accentHex = 0xFFF5A623L,
        ),
        StyleFilter(
            id = "kodak_gold_retro",
            name = "柯达复古",
            subtitle = "Gold 200 Retro",
            brand = FilterBrand.CINEMA,
            filmId = "kodak_gold_200",
            paperId = "kodak_ektacolor_edge",
            values = mapOf(
                "camera.exposure_compensation_ev" to 0.3,
                "enlarger.y_filter_shift" to -12.0,
                "enlarger.m_filter_shift" to -2.0,
                "print_render.density_curves_morph.developer_exhaustion" to 0.14,
                "film_render.grain.agx_particle_area_um2" to 0.28,
                "film_render.halation.halation_amount" to 1.2,
            ),
            accentHex = 0xFFE8B931L,
        ),
        StyleFilter(
            id = "portra_800_push2",
            name = "暗夜增感",
            subtitle = "Portra 800 +2",
            brand = FilterBrand.CINEMA,
            filmId = "kodak_portra_800_push2",
            paperId = "kodak_ultra_endura",
            values = mapOf(
                "camera.exposure_compensation_ev" to -0.2,
                "print_render.density_curves_morph.gamma_factor" to 1.15,
                "film_render.grain.agx_particle_area_um2" to 0.36,
                "film_render.halation.halation_amount" to 1.6,
                "film_render.halation.boost_ev" to 1.0,
            ),
            accentHex = 0xFF9B6BFFL,
        ),
    )

    val byId: Map<String, StyleFilter> = builtIn.associateBy { it.id }

    fun find(id: String?, userRecipes: List<StyleFilter> = emptyList()): StyleFilter? {
        if (id == null) return null
        return byId[id] ?: userRecipes.firstOrNull { it.id == id }
    }

    fun forBrand(brand: FilterBrand, userRecipes: List<StyleFilter> = emptyList()): List<StyleFilter> = when (brand) {
        FilterBrand.RECOMMENDED -> builtIn.take(6)
        FilterBrand.ALL -> builtIn + userRecipes
        FilterBrand.CUSTOM -> userRecipes
        else -> builtIn.filter { it.brand == brand }
    }
}

/** Persistence for user-saved custom film recipes as [StyleFilter] entries. */
object RecipeRepository {
    private const val PREFS = "spektrafilm_recipes"
    private const val KEY_RECIPES = "user_recipes"
    private const val DEFAULT_ACCENT = 0xFFF5A623L

    fun load(context: Context): List<StyleFilter> = try {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_RECIPES, null)
            ?: return emptyList()
        fromJsonArray(JSONArray(raw))
    } catch (_: Exception) {
        emptyList()
    }

    fun saveAll(context: Context, recipes: List<StyleFilter>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECIPES, toJsonArray(recipes).toString())
            .apply()
    }

    /**
     * Captures the active look from [state] (film, paper, and non-frame effective parameters)
     * as a new user recipe, persists it, and returns the created [StyleFilter].
     */
    fun createFromState(
        context: Context,
        name: String,
        state: EditState,
        subtitle: String = "自定义配方",
        accentHex: Long = DEFAULT_ACCENT,
    ): StyleFilter {
        val trimmed = name.trim().ifEmpty { "未命名配方" }
        val recipeValues = state.effectiveValues().filterKeys { !it.startsWith("ui.frame_") }
        val recipe = StyleFilter(
            id = "user_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            name = trimmed,
            subtitle = subtitle.trim().ifEmpty { "自定义配方" },
            brand = FilterBrand.CUSTOM,
            filmId = state.film,
            paperId = state.paper,
            values = recipeValues,
            accentHex = accentHex,
            isUserRecipe = true,
        )
        val updated = listOf(recipe) + load(context)
        saveAll(context, updated)
        return recipe
    }

    fun rename(context: Context, id: String, newName: String): List<StyleFilter> {
        val trimmed = newName.trim().ifEmpty { return load(context) }
        val updated = load(context).map { if (it.id == id) it.copy(name = trimmed) else it }
        saveAll(context, updated)
        return updated
    }

    fun delete(context: Context, id: String): List<StyleFilter> {
        val updated = load(context).filterNot { it.id == id }
        saveAll(context, updated)
        return updated
    }

    fun toJsonArray(recipes: List<StyleFilter>): JSONArray {
        val arr = JSONArray()
        for (r in recipes) {
            val vals = JSONObject()
            for ((k, v) in r.values) vals.put(k, v)
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("subtitle", r.subtitle)
                    .put("filmId", r.filmId)
                    .put("paperId", r.paperId)
                    .put("values", vals)
                    .put("accentHex", r.accentHex),
            )
        }
        return arr
    }

    fun fromJsonArray(arr: JSONArray): List<StyleFilter> {
        val out = mutableListOf<StyleFilter>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").ifEmpty { continue }
            val name = o.optString("name", "").ifEmpty { continue }
            val subtitle = o.optString("subtitle", "自定义配方")
            val filmId = o.optString("filmId", "kodak_portra_400").ifEmpty { "kodak_portra_400" }
            val paperId = o.optString("paperId", "")
            val accentHex = o.optLong("accentHex", DEFAULT_ACCENT)
            val parsedValues = mutableMapOf<String, Any>()
            val vals = o.optJSONObject("values")
            if (vals != null) {
                for (k in vals.keys()) {
                    val def = Params.byKey[k] ?: continue
                    val raw = vals.get(k)
                    val v: Any = when (def) {
                        is SliderDef -> (raw as? Number)?.toDouble()?.coerceIn(def.min, def.max) ?: continue
                        is ToggleDef -> raw as? Boolean ?: continue
                        is ChoiceDef -> def.matchOptionValue(raw) ?: continue
                    }
                    if (!Params.sameValue(v, def.default)) {
                        parsedValues[def.key] = v
                    }
                }
            }
            out += StyleFilter(
                id = id,
                name = name,
                subtitle = subtitle,
                brand = FilterBrand.CUSTOM,
                filmId = filmId,
                paperId = paperId,
                values = parsedValues,
                accentHex = accentHex,
                isUserRecipe = true,
            )
        }
        return out
    }
}
