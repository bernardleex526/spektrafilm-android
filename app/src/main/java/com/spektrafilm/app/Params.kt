package com.spektrafilm.app

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt

/** Bottom navigation tabs in the darkroom editor. */
enum class EditorTab(val title: String) {
    LOOKS("风格"),
    FILM("胶片"),
    ADJUST("调色"),
    OPTICS("质感"),
    FRAME("相框"),
}

/**
 * One user-adjustable parameter. [key] is either a dotted path into
 * spektrafilm's RuntimeParams JSON (optionally with `#i` for an array
 * element) or a `ui.` key that never reaches the engine.
 */
@Immutable
sealed class ParamDef(
    val key: String,
    val label: String,
    val tab: EditorTab,
    val iconKey: String,
    val hint: String = "",
    val advanced: Boolean = false,
) {
    abstract val default: Any
    val engineParam: Boolean get() = !key.startsWith("ui.")

    abstract fun formatValue(value: Any): String
    abstract fun formatShort(value: Any): String
    abstract fun normalizedProgress(value: Any): Float
}

@Immutable
class SliderDef(
    key: String,
    label: String,
    tab: EditorTab,
    iconKey: String,
    val min: Double,
    val max: Double,
    val step: Double,
    override val default: Double,
    val decimals: Int = 2,
    val unit: String = "",
    hint: String = "",
    advanced: Boolean = false,
) : ParamDef(key, label, tab, iconKey, hint, advanced) {

    /** Coerce [v] to [min]..[max], snap to [step], and eliminate IEEE-754 rounding drift. */
    fun snap(v: Double): Double {
        val clamped = v.coerceIn(min, max)
        val steps = ((clamped - min) / step).roundToInt()
        val snapped = (min + steps * step).coerceIn(min, max)
        val scale = 10.0.pow(maxOf(decimals + 2, 4))
        val clean = round(snapped * scale) / scale
        return if (abs(clean) < 1e-9) 0.0 else clean
    }

    override fun formatValue(value: Any): String {
        val raw = (value as Number).toDouble()
        val v = if (abs(raw) < 1e-9) 0.0 else raw
        if (key == DIFFUSION_STRENGTH_KEY) {
            fractionLabel(v)?.let { return it }
        }
        val formatted = String.format(Locale.US, "%.${decimals}f", v)
        val signed = if (min < 0.0 && v > 0.0) "+$formatted" else formatted
        return signed + unit
    }

    override fun formatShort(value: Any): String {
        val raw = (value as Number).toDouble()
        val v = if (abs(raw) < 1e-9) 0.0 else raw
        if (key == DIFFUSION_STRENGTH_KEY) {
            fractionLabel(v)?.let { return it }
        }
        val formatted = String.format(Locale.US, "%.${decimals}f", v)
        val compact = if (decimals >= 3 && formatted.startsWith("0.")) {
            formatted.removePrefix("0")
        } else if (decimals >= 3 && formatted.startsWith("-0.")) {
            "-" + formatted.removePrefix("-0")
        } else {
            formatted
        }
        return if (min < 0.0 && v > 0.0) "+$compact" else compact
    }

    override fun normalizedProgress(value: Any): Float {
        val v = (value as Number).toDouble()
        if (Params.sameValue(v, default)) return 0f
        return if (v > default) {
            val span = (max - default).coerceAtLeast(1e-9)
            ((v - default) / span).toFloat().coerceIn(0f, 1f)
        } else {
            val span = (default - min).coerceAtLeast(1e-9)
            -((default - v) / span).toFloat().coerceIn(0f, 1f)
        }
    }

    companion object {
        private const val DIFFUSION_STRENGTH_KEY = "camera.diffusion_filter.strength"

        private fun fractionLabel(v: Double): String? = when {
            abs(v - 0.0) < 1e-4 -> "0"
            abs(v - 0.125) < 1e-4 -> "1/8"
            abs(v - 0.25) < 1e-4 -> "1/4"
            abs(v - 0.375) < 1e-4 -> "3/8"
            abs(v - 0.5) < 1e-4 -> "1/2"
            abs(v - 0.625) < 1e-4 -> "5/8"
            abs(v - 0.75) < 1e-4 -> "3/4"
            abs(v - 0.875) < 1e-4 -> "7/8"
            abs(v - 1.0) < 1e-4 -> "1"
            abs(v - 1.5) < 1e-4 -> "1.5"
            abs(v - 2.0) < 1e-4 -> "2"
            else -> null
        }
    }
}

@Immutable
class ToggleDef(
    key: String,
    label: String,
    tab: EditorTab,
    iconKey: String,
    override val default: Boolean,
    hint: String = "",
    advanced: Boolean = false,
) : ParamDef(key, label, tab, iconKey, hint, advanced) {

    override fun formatValue(value: Any): String = if (value as Boolean) "开" else "关"
    override fun formatShort(value: Any): String = if (value as Boolean) "开" else "关"
    override fun normalizedProgress(value: Any): Float {
        val on = value as Boolean
        return if (on == default) 0f else if (on) 1f else -1f
    }
}

@Immutable
class ChoiceDef(
    key: String,
    label: String,
    tab: EditorTab,
    iconKey: String,
    val options: List<Pair<String, Any>>,
    override val default: Any,
    hint: String = "",
    advanced: Boolean = false,
) : ParamDef(key, label, tab, iconKey, hint, advanced) {

    fun matchOptionValue(raw: Any?): Any? =
        options.firstOrNull { Params.sameValue(it.second, raw) || it.second.toString() == raw?.toString() }?.second

    override fun formatValue(value: Any): String =
        options.firstOrNull { Params.sameValue(it.second, value) || it.second.toString() == value.toString() }?.first
            ?: value.toString()

    override fun formatShort(value: Any): String {
        val full = formatValue(value)
        return when {
            full == "中央重点" -> "中央"
            full.endsWith(" 片边") -> full.removeSuffix(" 片边")
            full == "相纸白边" -> "白边"
            full.length > 4 -> full.take(4)
            else -> full
        }
    }

    override fun normalizedProgress(value: Any): Float =
        if (Params.sameValue(value, default)) 0f else 1f
}

/**
 * The complete 35-parameter catalogue. Defaults mirror spektrafilm-rs'
 * RuntimeParams defaults; only active non-default values reach the engine.
 */
object Params {
    private val DIFFUSION_CHILD_KEYS = setOf(
        "camera.diffusion_filter.filter_family",
        "camera.diffusion_filter.strength",
        "camera.diffusion_filter.halo_warmth",
    )

    val all: List<ParamDef> = listOf(
        // ============================================================ ADJUST (core)
        SliderDef(
            key = "camera.exposure_compensation_ev",
            label = "曝光",
            tab = EditorTab.ADJUST,
            iconKey = "exposure",
            min = -3.0, max = 3.0, step = 0.1, default = 0.0,
            decimals = 1, unit = " EV",
            hint = "底片过曝/欠曝，影响颗粒与色彩",
            advanced = false,
        ),
        SliderDef(
            key = "enlarger.print_exposure",
            label = "印放",
            tab = EditorTab.ADJUST,
            iconKey = "print_exposure",
            min = 0.25, max = 2.5, step = 0.01, default = 1.0,
            decimals = 2, unit = "",
            hint = "放大机曝光：越大照片越暗",
            advanced = false,
        ),
        SliderDef(
            key = "enlarger.y_filter_shift",
            label = "黄/蓝 Y",
            tab = EditorTab.ADJUST,
            iconKey = "filter_y",
            min = -40.0, max = 40.0, step = 1.0, default = 0.0,
            decimals = 0, unit = "",
            hint = "减小偏黄，增大偏蓝（放大机 CC 值）",
            advanced = false,
        ),
        SliderDef(
            key = "enlarger.m_filter_shift",
            label = "品/绿 M",
            tab = EditorTab.ADJUST,
            iconKey = "filter_m",
            min = -40.0, max = 40.0, step = 1.0, default = 0.0,
            decimals = 0, unit = "",
            hint = "减小偏品红，增大偏绿（放大机 CC 值）",
            advanced = false,
        ),
        SliderDef(
            key = "film_render.density_curve_gamma",
            label = "底片反差",
            tab = EditorTab.ADJUST,
            iconKey = "film_contrast",
            min = 0.5, max = 1.5, step = 0.02, default = 1.0,
            decimals = 2, unit = "",
            hint = "底片特性曲线反差斜率",
            advanced = false,
        ),
        SliderDef(
            key = "print_render.density_curves_morph.gamma_factor",
            label = "相纸反差",
            tab = EditorTab.ADJUST,
            iconKey = "paper_contrast",
            min = 0.5, max = 2.0, step = 0.05, default = 1.0,
            decimals = 2, unit = "",
            hint = "相纸特性曲线耦合反差",
            advanced = false,
        ),
        ToggleDef(
            key = "camera.auto_exposure",
            label = "自动曝光",
            tab = EditorTab.ADJUST,
            iconKey = "auto_exposure",
            default = true,
            hint = "虚拟相机按测光结果给底片曝光",
            advanced = false,
        ),
        ChoiceDef(
            key = "camera.auto_exposure_method",
            label = "测光",
            tab = EditorTab.ADJUST,
            iconKey = "metering",
            options = listOf(
                "中央重点" to "center_weighted",
                "平均" to "average",
                "中位数" to "median",
                "矩阵" to "matrix",
            ),
            default = "center_weighted",
            hint = "自动测光的画面权重方式",
            advanced = false,
        ),

        // ============================================================ ADJUST (advanced)
        SliderDef(
            key = "enlarger.preflash_exposure",
            label = "预闪光",
            tab = EditorTab.ADJUST,
            iconKey = "preflash",
            min = 0.0, max = 0.1, step = 0.002, default = 0.0,
            decimals = 3, unit = "",
            hint = "相纸预曝光，压低高光反差、保留亮部细节",
            advanced = true,
        ),
        SliderDef(
            key = "print_render.density_curves_morph.developer_exhaustion",
            label = "显影疲劳",
            tab = EditorTab.ADJUST,
            iconKey = "exhaustion",
            min = 0.0, max = 1.0, step = 0.02, default = 0.0,
            decimals = 2, unit = "",
            hint = "相纸肩部变软，暗部发灰",
            advanced = true,
        ),
        SliderDef(
            key = "film_render.dir_couplers.amount",
            label = "DIR 耦合",
            tab = EditorTab.ADJUST,
            iconKey = "dir_amount",
            min = 0.0, max = 2.0, step = 0.05, default = 1.0,
            decimals = 2, unit = "",
            hint = "饱和度与局部对比的来源",
            advanced = true,
        ),
        SliderDef(
            key = "film_render.dir_couplers.inhibition_interlayer",
            label = "层间抑制",
            tab = EditorTab.ADJUST,
            iconKey = "dir_interlayer",
            min = 0.0, max = 2.0, step = 0.05, default = 1.0,
            decimals = 2, unit = "",
            hint = "层与层之间的抑制，主要影响饱和度",
            advanced = true,
        ),
        SliderDef(
            key = "film_render.dir_couplers.diffusion_size_um",
            label = "耦合扩散",
            tab = EditorTab.ADJUST,
            iconKey = "dir_diffusion",
            min = 0.0, max = 60.0, step = 1.0, default = 20.0,
            decimals = 0, unit = " µm",
            hint = "扩散范围，影响边缘锐感",
            advanced = true,
        ),

        // ============================================================ OPTICS (core)
        SliderDef(
            key = "film_render.grain.agx_particle_area_um2",
            label = "颗粒尺寸",
            tab = EditorTab.OPTICS,
            iconKey = "grain_size",
            min = 0.05, max = 1.0, step = 0.01, default = 0.2,
            decimals = 2, unit = " µm²",
            hint = "卤化银晶粒面积，越大颗粒越粗",
            advanced = false,
        ),
        ChoiceDef(
            key = "camera.film_format_mm",
            label = "画幅",
            tab = EditorTab.OPTICS,
            iconKey = "format",
            options = listOf(
                "35mm" to 35.0,
                "6×4.5" to 56.0,
                "6×7" to 70.0,
                "6×9" to 84.0,
                "4×5" to 127.0,
            ),
            default = 35.0,
            hint = "画幅越大，同一张照片上的颗粒越细",
            advanced = false,
        ),
        SliderDef(
            key = "film_render.halation.halation_amount",
            label = "光晕强度",
            tab = EditorTab.OPTICS,
            iconKey = "halation",
            min = 0.0, max = 3.0, step = 0.05, default = 1.0,
            decimals = 2, unit = "",
            hint = "片基反射造成的高光红晕",
            advanced = false,
        ),
        SliderDef(
            key = "film_render.halation.boost_ev",
            label = "高光重建",
            tab = EditorTab.OPTICS,
            iconKey = "highlight_boost",
            min = 0.0, max = 4.0, step = 0.1, default = 0.0,
            decimals = 1, unit = " EV",
            hint = "把手机已剪切的高光提亮，光晕更明显",
            advanced = false,
        ),
        ChoiceDef(
            key = "camera.diffusion_filter.filter_family",
            label = "柔光镜",
            tab = EditorTab.OPTICS,
            iconKey = "diffusion_type",
            options = listOf(
                "黑柔" to "black_pro_mist",
                "白柔" to "pro_mist",
                "微光" to "glimmerglass",
                "泛光" to "cinebloom",
            ),
            default = "black_pro_mist",
            hint = "镜前光学柔光滤镜类型",
            advanced = false,
        ),
        SliderDef(
            key = "camera.diffusion_filter.strength",
            label = "柔光强度",
            tab = EditorTab.OPTICS,
            iconKey = "diffusion",
            min = 0.0, max = 2.0, step = 0.125, default = 0.5,
            decimals = 3, unit = "",
            hint = "滤镜档位：1/8=0.125，1/4=0.25，1/2=0.5",
            advanced = false,
        ),
        SliderDef(
            key = "scanner.unsharp_mask#1",
            label = "扫描锐化",
            tab = EditorTab.OPTICS,
            iconKey = "sharpen",
            min = 0.0, max = 2.0, step = 0.05, default = 0.7,
            decimals = 2, unit = "",
            hint = "扫描仪数字锐化强度",
            advanced = false,
        ),
        SliderDef(
            key = "camera.lens_blur_um",
            label = "镜头柔化",
            tab = EditorTab.OPTICS,
            iconKey = "lens_blur",
            min = 0.0, max = 10.0, step = 0.1, default = 0.0,
            decimals = 1, unit = " µm",
            hint = "约 5µm 为普通镜头",
            advanced = false,
        ),

        // ============================================================ OPTICS (advanced)
        ToggleDef(
            key = "film_render.grain.active",
            label = "颗粒开关",
            tab = EditorTab.OPTICS,
            iconKey = "grain",
            default = true,
            hint = "开关卤化银颗粒模拟",
            advanced = true,
        ),
        SliderDef(
            key = "film_render.grain.blur",
            label = "颗粒柔化",
            tab = EditorTab.OPTICS,
            iconKey = "grain_blur",
            min = 0.0, max = 2.0, step = 0.05, default = 0.65,
            decimals = 2, unit = "",
            hint = "染料云与颗粒微结构柔和度",
            advanced = true,
        ),
        ToggleDef(
            key = "film_render.halation.active",
            label = "光晕开关",
            tab = EditorTab.OPTICS,
            iconKey = "halation",
            default = true,
            hint = "开关片基光晕与乳剂散射",
            advanced = true,
        ),
        SliderDef(
            key = "film_render.halation.halation_spatial_scale",
            label = "光晕范围",
            tab = EditorTab.OPTICS,
            iconKey = "halation_scale",
            min = 0.25, max = 4.0, step = 0.05, default = 1.0,
            decimals = 2, unit = "",
            hint = "光晕扩散的空间范围倍率",
            advanced = true,
        ),
        SliderDef(
            key = "film_render.halation.scatter_amount",
            label = "乳剂散射",
            tab = EditorTab.OPTICS,
            iconKey = "scatter",
            min = 0.0, max = 2.0, step = 0.05, default = 1.0,
            decimals = 2, unit = "",
            hint = "乳剂层内部微散射强度",
            advanced = true,
        ),
        ToggleDef(
            key = "camera.diffusion_filter.active",
            label = "柔光开关",
            tab = EditorTab.OPTICS,
            iconKey = "diffusion",
            default = false,
            hint = "启用或关闭光学柔光镜",
            advanced = true,
        ),
        SliderDef(
            key = "camera.diffusion_filter.halo_warmth",
            label = "柔光冷暖",
            tab = EditorTab.OPTICS,
            iconKey = "diffusion_warmth",
            min = -1.5, max = 1.5, step = 0.05, default = 0.0,
            decimals = 2, unit = "",
            hint = "柔光光晕的暖冷色偏",
            advanced = true,
        ),
        ToggleDef(
            key = "print_render.glare.active",
            label = "相纸眩光",
            tab = EditorTab.OPTICS,
            iconKey = "glare",
            default = true,
            hint = "相纸表面反射环境光眩光",
            advanced = true,
        ),
        SliderDef(
            key = "print_render.glare.percent",
            label = "眩光量",
            tab = EditorTab.OPTICS,
            iconKey = "glare",
            min = 0.0, max = 0.25, step = 0.005, default = 0.03,
            decimals = 3, unit = "",
            hint = "相纸表面环境光反射比例",
            advanced = true,
        ),
        SliderDef(
            key = "scanner.unsharp_mask#0",
            label = "锐化半径",
            tab = EditorTab.OPTICS,
            iconKey = "sharpen_radius",
            min = 0.0, max = 3.0, step = 0.05, default = 0.7,
            decimals = 2, unit = " px",
            hint = "扫描锐化卷积半径",
            advanced = true,
        ),
        SliderDef(
            key = "scanner.lens_blur",
            label = "扫描柔化",
            tab = EditorTab.OPTICS,
            iconKey = "scan_blur",
            min = 0.0, max = 3.0, step = 0.05, default = 0.0,
            decimals = 2, unit = " px",
            hint = "扫描光学系统柔化半径",
            advanced = true,
        ),

        // ============================================================ FRAME (UI only)
        ChoiceDef(
            key = "ui.frame_style",
            label = "样式",
            tab = EditorTab.FRAME,
            iconKey = "frame_style",
            options = listOf(
                "无" to "none",
                "相纸白边" to "white",
                "35mm 片边" to "film35",
                "120 片边" to "film120",
                "拍立得" to "instant",
            ),
            default = "none",
            hint = "为照片添加暗房相纸或胶片片边",
            advanced = false,
        ),
        SliderDef(
            key = "ui.frame_size",
            label = "边框宽度",
            tab = EditorTab.FRAME,
            iconKey = "frame_size",
            min = 0.0, max = 1.0, step = 0.05, default = 0.5,
            decimals = 2, unit = "",
            hint = "边框留白宽度比例",
            advanced = false,
        ),
        ToggleDef(
            key = "ui.frame_text",
            label = "片边文字",
            tab = EditorTab.FRAME,
            iconKey = "frame_text",
            default = true,
            hint = "在 35mm / 120 片边显示片号与规格",
            advanced = false,
        ),
    )

    val byKey: Map<String, ParamDef> = all.associateBy { it.key }

    fun forTab(tab: EditorTab, includeAdvanced: Boolean = true): List<ParamDef> =
        if (includeAdvanced) all.filter { it.tab == tab }
        else all.filter { it.tab == tab && !it.advanced }

    fun coreForTab(tab: EditorTab): List<ParamDef> = all.filter { it.tab == tab && !it.advanced }

    fun advancedForTab(tab: EditorTab): List<ParamDef> = all.filter { it.tab == tab && it.advanced }

    fun hasAdvanced(tab: EditorTab): Boolean = all.any { it.tab == tab && it.advanced }

    /**
     * If [def] is a child control whose parent toggle is auto-enabled when the user adjusts [def],
     * returns that parent toggle's key; otherwise `null`.
     */
    fun autoActivateParentKey(def: ParamDef): String? =
        if (def.key in DIFFUSION_CHILD_KEYS) "camera.diffusion_filter.active" else null

    /**
     * Returns a human-readable Chinese reason if [def] is currently inactive due to another
     * setting or film/output mode, or `null` if [def] is active.
     *
     * Covers all 8 parameter dependency groups:
     * 1. Direct scan disables enlarger & print_render parameters.
     * 2. B&W film disables enlarger color filters (Y/M) and interlayer DIR inhibition.
     * 3. `camera.auto_exposure` off disables `camera.auto_exposure_method`.
     * 4. `film_render.grain.active` off disables grain size & blur.
     * 5. `film_render.halation.active` off disables halation amount, scale, scatter & highlight boost.
     * 6. `camera.diffusion_filter.active` off disables filter family, strength & halo warmth.
     * 7. `print_render.glare.active` off disables print glare percent.
     * 8. `ui.frame_style` == "none" disables frame size & text; non-film frames disable frame text.
     */
    fun disabledReason(
        def: ParamDef,
        state: EditState,
        film: ProfileInfo?,
        isScanFilm: Boolean,
    ): String? {
        val key = def.key

        // 1. Direct scan disables enlarger & print paper rendering controls
        if (isScanFilm) {
            if (key.startsWith("enlarger.")) return "直接扫描模式不使用放大机印放"
            if (key.startsWith("print_render.")) return "直接扫描模式不使用相纸渲染"
        }

        // 2. Monochrome film disables color-only controls
        if (film?.isBw == true) {
            if (key == "enlarger.y_filter_shift" || key == "enlarger.m_filter_shift") {
                return "黑白胶片不使用彩色滤色片"
            }
            if (key == "film_render.dir_couplers.inhibition_interlayer") {
                return "黑白单层乳剂无层间色彩抑制"
            }
        }

        // 3. Auto exposure off -> metering disabled
        if (key == "camera.auto_exposure_method" && !state.bool("camera.auto_exposure")) {
            return "已关闭自动曝光"
        }

        // 4. Grain toggle off -> grain child controls disabled
        if ((key == "film_render.grain.agx_particle_area_um2" || key == "film_render.grain.blur") &&
            !state.bool("film_render.grain.active")
        ) {
            return "已关闭颗粒模拟"
        }

        // 5. Halation toggle off -> halation child controls disabled
        if ((key == "film_render.halation.halation_amount" ||
                key == "film_render.halation.halation_spatial_scale" ||
                key == "film_render.halation.scatter_amount" ||
                key == "film_render.halation.boost_ev") &&
            !state.bool("film_render.halation.active")
        ) {
            return "已关闭光晕与散射"
        }

        // 6. Diffusion filter toggle off -> diffusion child controls inactive (auto-activates on edit)
        if (key in DIFFUSION_CHILD_KEYS && !state.bool("camera.diffusion_filter.active")) {
            return "柔光镜未开启（调节时自动启用）"
        }

        // 7. Print glare toggle off -> glare percent disabled
        if (key == "print_render.glare.percent" && !state.bool("print_render.glare.active")) {
            return "已关闭相纸眩光"
        }

        // 8. Frame style dependencies
        if (key == "ui.frame_size" || key == "ui.frame_text") {
            val frameStyle = state.string("ui.frame_style")
            if (frameStyle == "none") return "未启用相框"
            if (key == "ui.frame_text" && frameStyle != "film35" && frameStyle != "film120") {
                return "仅 35mm / 120 片边支持片边文字"
            }
        }

        return null
    }

    fun sameValue(a: Any?, b: Any?): Boolean = when {
        a === b -> true
        a is Number && b is Number -> abs(a.toDouble() - b.toDouble()) < 1e-9
        else -> a == b
    }
}

/**
 * Immutable editing state: film/paper selection, sparse non-default parameter values,
 * per-parameter bypass set (tap-selected-dial-to-mute), and active style filter id.
 */
@Immutable
data class EditState(
    val film: String = "kodak_portra_400",
    /** "" = automatic paper for the film; [SCAN_FILM] = scan the film directly. */
    val paper: String = "",
    val values: Map<String, Any> = emptyMap(),
    /** Modified parameter keys temporarily muted back to default while preserving dialed value. */
    val bypassed: Set<String> = emptySet(),
    val activeFilterId: String? = null,
) {
    /** Active non-default values (excludes bypassed keys), suitable for engine serialization. */
    fun effectiveValues(): Map<String, Any> =
        if (bypassed.isEmpty()) values else values.filterKeys { it !in bypassed }

    /** Effective value of [def] (falls back to default if bypassed). */
    fun get(def: ParamDef): Any =
        if (def.key in bypassed) def.default else (values[def.key] ?: def.default)

    /** Stored dialed value of [def], ignoring bypass (so muted dials can still display preserved value). */
    fun rawValue(def: ParamDef): Any = values[def.key] ?: def.default

    fun double(key: String): Double = (get(Params.byKey.getValue(key)) as Number).toDouble()
    fun bool(key: String): Boolean = get(Params.byKey.getValue(key)) as Boolean
    fun string(key: String): String = get(Params.byKey.getValue(key)).toString()

    fun isDefault(def: ParamDef): Boolean = !values.containsKey(def.key)
    fun isModified(def: ParamDef): Boolean = values.containsKey(def.key)
    fun isBypassed(key: String): Boolean = key in bypassed && values.containsKey(key)
    fun isBypassed(def: ParamDef): Boolean = isBypassed(def.key)
    fun isActiveModified(def: ParamDef): Boolean = values.containsKey(def.key) && def.key !in bypassed

    fun hasModifiedInTab(tab: EditorTab): Boolean =
        Params.forTab(tab).any { isActiveModified(it) }

    val scanFilm: Boolean get() = paper == SCAN_FILM

    /**
     * Returns a new [EditState] with [def] set to [value] (snapped for sliders), clearing any
     * bypass on [def.key]. When adjusting a child parameter of `camera.diffusion_filter` while
     * `camera.diffusion_filter.active` is false, automatically enables `camera.diffusion_filter.active`.
     */
    fun withParam(def: ParamDef, value: Any): EditState {
        val normalized: Any = when (def) {
            is SliderDef -> def.snap((value as Number).toDouble())
            is ToggleDef -> value as Boolean
            is ChoiceDef -> def.matchOptionValue(value) ?: value
        }
        val nextValues = values.toMutableMap()
        val nextBypassed = bypassed.toMutableSet()
        nextBypassed.remove(def.key)

        if (Params.sameValue(normalized, def.default)) {
            nextValues.remove(def.key)
        } else {
            nextValues[def.key] = normalized
        }

        val parentKey = Params.autoActivateParentKey(def)
        if (parentKey != null) {
            val isZeroStrength =
                def.key == "camera.diffusion_filter.strength" && Params.sameValue(normalized, 0.0)
            if (!isZeroStrength) {
                val parentDef = Params.byKey[parentKey] as? ToggleDef
                if (parentDef != null) {
                    val parentActive = if (parentKey in nextBypassed) {
                        parentDef.default
                    } else {
                        (nextValues[parentKey] as? Boolean) ?: parentDef.default
                    }
                    if (!parentActive) {
                        nextBypassed.remove(parentKey)
                        if (Params.sameValue(true, parentDef.default)) {
                            nextValues.remove(parentKey)
                        } else {
                            nextValues[parentKey] = true
                        }
                    }
                }
            }
        }

        return copy(values = nextValues, bypassed = nextBypassed)
    }

    /** Returns a new [EditState] with [def] reset to its default and un-bypassed. */
    fun withoutParam(def: ParamDef): EditState {
        if (!values.containsKey(def.key) && def.key !in bypassed) return this
        val nextValues = values.toMutableMap().apply { remove(def.key) }
        val nextBypassed = bypassed.toMutableSet().apply { remove(def.key) }
        return copy(values = nextValues, bypassed = nextBypassed)
    }

    /** Toggles temporary bypass on [key] if [key] currently holds a non-default value. */
    fun withBypassToggled(key: String): EditState {
        if (!values.containsKey(key)) return this
        val nextBypassed = bypassed.toMutableSet()
        if (!nextBypassed.add(key)) nextBypassed.remove(key)
        return copy(bypassed = nextBypassed)
    }

    /** Sparse RuntimeParams JSON: only active (non-bypassed) non-default engine parameters. */
    fun toParamsJson(scanFilm: Boolean = this.scanFilm): String {
        val active = effectiveValues()
        val root = JSONObject()
        val arrays = mutableMapOf<String, MutableList<Double>>()
        for ((key, v) in active) {
            val def = Params.byKey[key] ?: continue
            if (!def.engineParam) continue
            val hash = key.indexOf('#')
            if (hash >= 0) {
                val base = key.substring(0, hash)
                val list = arrays.getOrPut(base) { ARRAY_DEFAULTS.getValue(base).toMutableList() }
                list[key.substring(hash + 1).toInt()] = (v as Number).toDouble()
            } else {
                putPath(root, key, v)
            }
        }
        for ((base, list) in arrays) putPath(root, base, JSONArray(list))
        // Print-curve morphing only applies when its group is switched on.
        if (active.keys.any { it.startsWith("print_render.density_curves_morph.") }) {
            putPath(root, "print_render.density_curves_morph.active", true)
        }
        if (scanFilm) putPath(root, "io.scan_film", true)
        return root.toString()
    }

    fun toJson(): JSONObject {
        val valsObj = JSONObject()
        for ((k, v) in values) valsObj.put(k, v)
        return JSONObject().apply {
            put("film", film)
            put("paper", paper)
            put("values", valsObj)
            if (bypassed.isNotEmpty()) {
                put("bypassed", JSONArray(bypassed.toList()))
            }
            if (activeFilterId != null) {
                put("activeFilterId", activeFilterId)
            }
        }
    }

    companion object {
        const val SCAN_FILM = "__scan_film__"
        private val ARRAY_DEFAULTS = mapOf("scanner.unsharp_mask" to listOf(0.7, 0.7))

        private fun putPath(root: JSONObject, path: String, v: Any) {
            val parts = path.split('.')
            var node = root
            for (p in parts.dropLast(1)) {
                node = node.optJSONObject(p) ?: JSONObject().also { node.put(p, it) }
            }
            node.put(parts.last(), v)
        }

        fun fromJson(o: JSONObject): EditState {
            val film = o.optString("film", "kodak_portra_400").ifEmpty { "kodak_portra_400" }
            val paper = o.optString("paper", "")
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
            val parsedBypassed = mutableSetOf<String>()
            val bypassedArr = o.optJSONArray("bypassed")
            if (bypassedArr != null) {
                for (i in 0 until bypassedArr.length()) {
                    val key = bypassedArr.optString(i, "")
                    if (key.isNotEmpty() && parsedValues.containsKey(key)) {
                        parsedBypassed.add(key)
                    }
                }
            }
            val activeFilterId = if (o.isNull("activeFilterId")) {
                null
            } else {
                o.optString("activeFilterId", "").ifEmpty { null }
            }
            return EditState(
                film = film,
                paper = paper,
                values = parsedValues,
                bypassed = parsedBypassed,
                activeFilterId = activeFilterId,
            )
        }

        private const val PREFS = "spektrafilm"

        fun load(ctx: Context): EditState = try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("state", null)
                ?.let { fromJson(JSONObject(it)) } ?: EditState()
        } catch (_: Exception) {
            EditState()
        }

        fun save(ctx: Context, s: EditState) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("state", s.toJson().toString())
                .apply()
        }
    }
}

@Immutable
data class ProfileInfo(
    val id: String,
    val name: String,
    val stage: String,
    val filmType: String,
    val channelModel: String,
    val targetPrint: String?,
) {
    val isBw: Boolean get() = channelModel == "bw"
    val isPositive: Boolean get() = filmType == "positive"
    val brand: String get() = name.substringBefore(' ')

    /** Name without brand/marketing words, for compact cards. */
    val shortName: String
        get() = name.removePrefix(brand).trim()
            .removePrefix("Professional ").removePrefix("Vision ")
            .replace(" Negative Film", "").replace(" Reversal Film", "").ifEmpty { name }

    val kindLabel: String
        get() = when {
            isBw && isPositive -> "黑白反转"
            isBw -> "黑白负片"
            isPositive -> "反转片"
            else -> "彩色负片"
        }

    /** Short ISO badge parsed from the stock name (e.g. "400"), or empty if none. */
    val isoBadge: String
        get() = ISO_REGEX.findAll(name)
            .map { it.groupValues[1] }
            .lastOrNull { it.toIntOrNull()?.let { n -> n in 6..3200 } == true } ?: ""

    companion object {
        private val ISO_REGEX = Regex("""\b(\d{2,4})(?:[DT]\b)?""")
    }
}

fun parseProfiles(json: String): List<ProfileInfo> {
    val arr = JSONArray(json)
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        ProfileInfo(
            id = o.getString("id"),
            name = o.optString("name", o.getString("id")),
            stage = o.optString("stage"),
            filmType = o.optString("film_type"),
            channelModel = o.optString("channel_model", "color"),
            targetPrint = if (o.isNull("target_print")) null else o.optString("target_print"),
        )
    }
}
