package com.spektrafilm.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Telemetry from the most recent native preview render. */
@Immutable
data class RenderTelemetry(
    val backend: String,
    val width: Int,
    val height: Int,
    val millis: Long,
    val sourceIsRaw: Boolean,
    val sourceEdge: Int,
    val gpuFallback: Boolean = false,
)

/**
 * Coordinates the single native [RenderWorker] thread, pure-Kotlin [EditorStore],
 * ping-pong double-buffered preview Bitmap pool, off-main-thread [FrameRenderer],
 * live thumbnails for both Film Stocks and Style Filters / User Recipes, EXIF extraction,
 * preferences, and full-resolution export.
 */
class RenderController(context: Context) {

    private val appContext: Context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val worker = RenderWorker()
    private val prefs = appContext.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)

    val store: EditorStore = EditorStore(EditState.load(appContext))

    private val previewEdge: Int = run {
        val m = appContext.resources.displayMetrics
        min(2048, max(m.widthPixels, m.heightPixels)).coerceAtLeast(1080)
    }

    // ---- Compose-observable state (mutated on main thread only) ----

    var editState: EditState by mutableStateOf(store.state)
        private set
    var canUndo: Boolean by mutableStateOf(store.canUndo)
        private set
    var canRedo: Boolean by mutableStateOf(store.canRedo)
        private set

    var engineReady: Boolean by mutableStateOf(false)
        private set
    var initError: String? by mutableStateOf(null)
        private set
    var backendName: String by mutableStateOf("…")
        private set

    var profiles: List<ProfileInfo> by mutableStateOf(emptyList())
        private set
    var films: List<ProfileInfo> by mutableStateOf(emptyList())
        private set
    var papers: List<ProfileInfo> by mutableStateOf(emptyList())
        private set
    var userRecipes: List<StyleFilter> by mutableStateOf(RecipeRepository.load(appContext))
        private set

    var hasImage: Boolean by mutableStateOf(false)
        private set
    var sourceUri: Uri? by mutableStateOf(null)
        private set
    var sourceDisplayName: String? by mutableStateOf(null)
        private set
    var sourceIsRaw: Boolean by mutableStateOf(false)
        private set
    var sourceEdge: Int by mutableStateOf(0)
        private set
    var exifSnapshot: ExifSnapshot? by mutableStateOf(null)
        private set
    var sceneAnalysis: SceneAnalysis? by mutableStateOf(null)
        private set
    var lastTelemetry: RenderTelemetry? by mutableStateOf(null)
        private set

    var shownPreview: Bitmap? by mutableStateOf(null)
        private set
    var shownOriginal: Bitmap? by mutableStateOf(null)
        private set
    var rawOriginal: Bitmap? by mutableStateOf(null)
        private set
    var previewVersion: Int by mutableIntStateOf(0)
        private set

    private var _comparing: Boolean by mutableStateOf(false)
    val comparing: Boolean get() = _comparing
    var exporting: Boolean by mutableStateOf(false)
        private set

    var busyMessage: String? by mutableStateOf(null)
        private set
    var toastMessage: String? by mutableStateOf(null)
        private set

    private var _useGpu: Boolean by mutableStateOf(prefs.getBoolean(KEY_GPU, true))
    val useGpu: Boolean get() = _useGpu
    var sessionGpuDisabled: Boolean by mutableStateOf(false)
        private set
    var exportEdge: Int by mutableStateOf(prefs.getInt(KEY_EXPORT_EDGE, 4096))
        private set
    var exportQuality: Int by mutableStateOf(prefs.getInt(KEY_EXPORT_QUALITY, 95))
        private set
    var preserveExif: Boolean by mutableStateOf(prefs.getBoolean(KEY_PRESERVE_EXIF, true))
        private set

    /** Live 192px preview thumbnails keyed by film stock id. */
    val filmThumbs: SnapshotStateMap<String, Bitmap> = mutableStateMapOf()

    /** Live 192px preview thumbnails keyed by StyleFilter / user recipe id. */
    val filterThumbs: SnapshotStateMap<String, Bitmap> = mutableStateMapOf()

    /** High-res 420px live stylized renders keyed by StyleFilter / user recipe id for the Contact Sheet. */
    val contactThumbs: SnapshotStateMap<String, Bitmap> = mutableStateMapOf()

    // ---- Internal synchronization & worker-owned caches ----

    @Volatile private var imageToken: Int = 0
    @Volatile private var previewGen: Int = 0
    @Volatile private var activeRawPreview: Bitmap? = null
    @Volatile private var uiBoundPreview: Bitmap? = null
    @Volatile private var uiPrevPreview: Bitmap? = null

    private var pendingIncomingUri: Uri? = null
    private var loadingImage: Boolean = false
    private var frameNumber: Int = 1
    private var lastRenderKey: String = ""
    private var lastFilmThumbKey: String = ""
    private var lastFilterThumbToken: Int = -1
    private var contactThumbBatchActive: Boolean = false

    // Worker-thread-only fields (accessed strictly inside RenderWorker jobs)
    private val previewPool = arrayOfNulls<Bitmap>(3)
    private var previewWriteSlot: Int = 0
    private var workerRawPreview: Bitmap? = null
    private var workerRawOriginal: Bitmap? = null
    private var workerSourceIsRaw: Boolean = false
    private var workerSourceEdge: Int = 0
    private var workerSourceUri: Uri? = null
    private var lastOriginalFrameSpec: FrameRenderer.Spec? = null
    private var lastOriginalFrameSource: Bitmap? = null
    private var cachedFramedOriginal: Bitmap? = null

    private val previewDebounceRunnable = Runnable { runPreview() }
    private val previewBusyRunnable = Runnable {
        if (!loadingImage && !exporting) {
            busyMessage = "渲染中…"
        }
    }
    private val dismissToastRunnable = Runnable { toastMessage = null }

    val effectiveUseGpu: Boolean get() = useGpu && !sessionGpuDisabled

    init {
        initEngine()
    }

    // =========================================================================
    // Engine Lifecycle
    // =========================================================================

    private fun initEngine() {
        busyMessage = "正在初始化光谱引擎…"
        worker.urgent {
            try {
                val dataDir = DataInstaller.ensureInstalled(appContext)
                val backend = NativeBridge.init(dataDir.absolutePath, true)
                val list = parseProfiles(NativeBridge.listProfiles())
                main.post { onEngineReady(backend, list) }
            } catch (t: Throwable) {
                Log.e(TAG, "engine init failed", t)
                main.post {
                    initError = t.message ?: "初始化失败"
                    busyMessage = null
                    showToast("引擎初始化失败：${t.message ?: "未知错误"}")
                }
            }
        }
    }

    private fun onEngineReady(backend: String, list: List<ProfileInfo>) {
        backendName = backend
        profiles = list
        val order = compareBy<ProfileInfo>(
            { if (it.isBw) 2 else if (it.isPositive) 1 else 0 },
            { it.name },
        )
        films = list.filter { it.stage == "filming" }.sortedWith(order)
        papers = list.filter { it.stage == "printing" }.sortedBy { it.name }

        if (films.isNotEmpty() && films.none { it.id == store.state.film }) {
            store.replaceState(store.state.copy(film = films.first().id), clearHistory = false)
            syncStoreState()
        }
        engineReady = true
        initError = null
        if (!loadingImage && !exporting) {
            busyMessage = null
        }

        val queued = pendingIncomingUri
        if (queued != null && !hasImage) {
            pendingIncomingUri = null
            loadImage(queued)
        }
    }

    fun saveState() {
        EditState.save(appContext, store.state)
    }

    fun shutdown() {
        main.removeCallbacksAndMessages(null)
        worker.shutdown()
    }

    // =========================================================================
    // Profile & Display Helpers
    // =========================================================================

    fun profile(id: String): ProfileInfo? = profiles.firstOrNull { it.id == id }

    fun currentFilmProfile(): ProfileInfo? = profile(editState.film)

    fun resolvedPaper(): Pair<String, Boolean> = EditorStore.resolvePaper(editState, profiles)

    fun papersForCurrentFilm(): List<ProfileInfo> =
        EditorStore.papersFor(currentFilmProfile(), profiles)

    fun currentLookTitle(): String {
        val activeFilter = StyleFilters.find(editState.activeFilterId, userRecipes)
        if (activeFilter != null) return activeFilter.name
        return currentFilmProfile()?.shortName ?: "Spektrafilm"
    }

    fun currentPaperLabel(): String {
        val (paper, scan) = resolvedPaper()
        return if (scan) {
            "直接扫描"
        } else {
            val paperName = profile(paper)?.shortName ?: paper.ifEmpty { "自动" }
            "印放 · $paperName"
        }
    }

    // =========================================================================
    // Image Loading
    // =========================================================================

    fun handleIncomingUri(uri: Uri) {
        if (engineReady) {
            loadImage(uri)
        } else {
            pendingIncomingUri = uri
        }
    }

    fun loadImage(uri: Uri) {
        if (!engineReady) {
            pendingIncomingUri = uri
            return
        }
        val token = ++imageToken
        val targetEdge = exportEdge
        val isRaw = ImageIo.isRaw(appContext, uri)
        val displayName = ImageIo.displayName(appContext, uri)
        val spec = buildFrameSpec(store.state, profiles, frameNumberFor(uri))

        sourceUri = uri
        sourceDisplayName = displayName
        loadingImage = true
        cancelPreviewBusy()
        main.removeCallbacks(previewDebounceRunnable)
        busyMessage = if (isRaw) "正在解码 RAW…" else "正在读取照片…"
        contactThumbBatchActive = false
        worker.clearBackground()

        worker.urgent {
            try {
                val exif = ImageIo.readExif(appContext, uri)
                if (isRaw) {
                    NativeBridge.setSourceRaw(ImageIo.openFd(appContext, uri), targetEdge)
                } else {
                    val decoded = ImageIo.decode(appContext, uri, targetEdge)
                    try {
                        NativeBridge.setSourceBitmap(decoded)
                    } finally {
                        decoded.recycle()
                    }
                }
                if (token != imageToken) return@urgent

                val dims = NativeBridge.outputDims(previewEdge)
                val orig = Bitmap.createBitmap(
                    dims[0].coerceAtLeast(1),
                    dims[1].coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888,
                )
                NativeBridge.renderOriginal(previewEdge, orig)
                if (token != imageToken) return@urgent

                val analysis = runCatching { SceneMatcher.analyzeAndMatch(orig) }
                    .onFailure { Log.w(TAG, "scene analysis failed", it) }
                    .getOrNull()
                orig.prepareToDraw()

                // Drop old pool references cleanly without recycling (UI/HWUI may still draw for a frame).
                previewPool.fill(null)
                previewWriteSlot = 0
                workerRawPreview = null
                workerRawOriginal = orig
                workerSourceIsRaw = isRaw
                workerSourceEdge = targetEdge
                workerSourceUri = uri
                lastOriginalFrameSpec = null
                lastOriginalFrameSource = null
                cachedFramedOriginal = null

                val framedOrig = getOrFrameOriginalOnWorker(orig, spec)

                main.post {
                    if (token != imageToken) return@post
                    loadingImage = false
                    sourceIsRaw = isRaw
                    sourceEdge = targetEdge
                    exifSnapshot = exif
                    sceneAnalysis = analysis
                    hasImage = true
                    frameNumber = frameNumberFor(uri)
                    activeRawPreview = null
                    rawOriginal = orig
                    shownOriginal = framedOrig
                    shownPreview = null
                    lastRenderKey = ""
                    lastFilmThumbKey = ""
                    lastFilterThumbToken = -1
                    filmThumbs.clear()
                    filterThumbs.clear()
                    contactThumbs.clear()
                    _comparing = false
                    previewVersion++
                    if (!exporting) busyMessage = null
                    requestPreview(immediate = true)
                }
            } catch (oom: OutOfMemoryError) {
                Log.e(TAG, "image load OOM", oom)
                main.post {
                    if (token == imageToken) {
                        loadingImage = false
                        if (!exporting) busyMessage = null
                        showToast("内存不足，无法解码该图像")
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "image load failed", t)
                main.post {
                    if (token == imageToken) {
                        loadingImage = false
                        if (!exporting) busyMessage = null
                        showToast("无法打开照片：${t.message ?: "格式不支持"}")
                    }
                }
            }
        }
    }

    // =========================================================================
    // Editing Actions (delegated to EditorStore)
    // =========================================================================

    fun applyFilter(filter: StyleFilter) {
        val prev = store.state
        store.applyFilter(filter, preserveFrame = true)
        onStateMutated(prev, immediatePreview = true)
    }

    fun selectFilm(filmId: String) {
        val prev = store.state
        store.selectFilm(filmId)
        onStateMutated(prev, immediatePreview = true)
    }

    fun selectPaper(paperId: String) {
        val prev = store.state
        store.selectPaper(paperId)
        onStateMutated(prev, immediatePreview = true)
    }

    fun setParam(def: ParamDef, value: Any, commitUndo: Boolean = true) {
        val prev = store.state
        store.setParam(def, value, commitUndo = commitUndo)
        syncStoreState()
        if (!hasImage || prev == store.state) return
        if (def.engineParam) {
            requestPreview(immediate = commitUndo)
        } else {
            requestFrameOnly()
        }
    }

    fun commitSnapshot(beforeDrag: EditState) {
        store.commitSnapshot(beforeDrag)
        syncStoreState()
    }

    fun toggleBypass(key: String) {
        val prev = store.state
        store.toggleBypass(key)
        onStateMutated(prev, immediatePreview = true)
    }

    fun resetParam(def: ParamDef) {
        val prev = store.state
        store.resetParam(def)
        onStateMutated(prev, immediatePreview = true)
    }

    fun resetTab(tab: EditorTab) {
        val prev = store.state
        store.resetTab(tab)
        onStateMutated(prev, immediatePreview = true)
    }

    fun resetAll(keepFilm: Boolean = true) {
        val prev = store.state
        store.resetAll(keepFilm = keepFilm)
        onStateMutated(prev, immediatePreview = true)
        showToast("已重置全部参数")
    }

    fun undo() {
        val prev = store.state
        store.undo()
        onStateMutated(prev, immediatePreview = true)
    }

    fun redo() {
        val prev = store.state
        store.redo()
        onStateMutated(prev, immediatePreview = true)
    }

    fun setComparing(value: Boolean) {
        if (_comparing != value) {
            _comparing = value
            previewVersion++
        }
    }

    private fun onStateMutated(prev: EditState, immediatePreview: Boolean) {
        syncStoreState()
        if (!hasImage || prev == store.state) return
        val prevKey = EditorStore.renderKey(prev, profiles)
        val nextKey = EditorStore.renderKey(store.state, profiles)
        if (nextKey != prevKey) {
            requestPreview(immediate = immediatePreview)
        } else {
            val prevSpec = buildFrameSpec(prev, profiles, frameNumber)
            val nextSpec = buildFrameSpec(store.state, profiles, frameNumber)
            if (prevSpec != nextSpec) {
                requestFrameOnly()
            }
        }
    }

    private fun syncStoreState() {
        editState = store.state
        canUndo = store.canUndo
        canRedo = store.canRedo
    }

    // =========================================================================
    // Custom Recipes
    // =========================================================================

    fun createRecipe(name: String): StyleFilter {
        val film = currentFilmProfile()
        val subtitle = film?.shortName ?: "自定义配方"
        val created = RecipeRepository.createFromState(
            context = appContext,
            name = name,
            state = store.state,
            subtitle = subtitle,
        )
        userRecipes = RecipeRepository.load(appContext)
        store.replaceState(store.state.copy(activeFilterId = created.id), clearHistory = false)
        syncStoreState()
        showToast("已保存配方「${created.name}」")
        if (hasImage && engineReady) {
            renderSingleFilterThumb(created)
        }
        return created
    }

    fun renameRecipe(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        userRecipes = RecipeRepository.rename(appContext, id, trimmed)
        showToast("已重命名为「$trimmed」")
    }

    fun deleteRecipe(id: String) {
        val targetName = userRecipes.firstOrNull { it.id == id }?.name
        userRecipes = RecipeRepository.delete(appContext, id)
        filterThumbs.remove(id)
        contactThumbs.remove(id)
        if (store.state.activeFilterId == id) {
            store.replaceState(store.state.copy(activeFilterId = null), clearHistory = false)
            syncStoreState()
        }
        showToast(if (targetName != null) "已删除配方「$targetName」" else "已删除配方")
    }

    // =========================================================================
    // Preferences & Toast
    // =========================================================================

    fun setUseGpu(enabled: Boolean) {
        _useGpu = enabled
        prefs.edit().putBoolean(KEY_GPU, enabled).apply()
        if (enabled) {
            sessionGpuDisabled = false
        }
        if (hasImage && engineReady) {
            lastRenderKey = ""
            requestPreview(immediate = true)
        }
    }

    fun updateExportPrefs(edge: Int, quality: Int, keepExif: Boolean) {
        exportEdge = edge
        exportQuality = quality
        preserveExif = keepExif
        prefs.edit()
            .putInt(KEY_EXPORT_EDGE, edge)
            .putInt(KEY_EXPORT_QUALITY, quality)
            .putBoolean(KEY_PRESERVE_EXIF, keepExif)
            .apply()
    }

    fun showToast(message: String) {
        main.removeCallbacks(dismissToastRunnable)
        toastMessage = message
        main.postDelayed(dismissToastRunnable, TOAST_DURATION_MS)
    }

    // =========================================================================
    // Preview & Off-Main-Thread Framing
    // =========================================================================

    /**
     * Called from the UI thread when [ZoomImageView] binds [bitmap], preserving both the
     * currently bound bitmap and the prior frame's bitmap while HWUI RenderThread may still read it.
     */
    fun onPreviewBound(bitmap: Bitmap?) {
        if (bitmap !== uiBoundPreview) {
            uiPrevPreview = uiBoundPreview
            uiBoundPreview = bitmap
        }
    }

    private fun requestPreview(immediate: Boolean = false) {
        main.removeCallbacks(previewDebounceRunnable)
        if (immediate) {
            runPreview()
        } else {
            main.postDelayed(previewDebounceRunnable, PREVIEW_DEBOUNCE_MS)
        }
    }

    private fun runPreview() {
        if (!hasImage || !engineReady) return
        val s = store.state
        val currentProfiles = profiles
        val key = EditorStore.renderKey(s, currentProfiles)
        if (key == lastRenderKey && activeRawPreview != null) {
            requestFrameOnly()
            return
        }

        val gen = ++previewGen
        val token = imageToken
        val (paper, scan) = EditorStore.resolvePaper(s, currentProfiles)
        val json = s.toParamsJson(scan)
        val spec = buildFrameSpec(s, currentProfiles, frameNumber)
        val gpu = effectiveUseGpu

        schedulePreviewBusy()
        worker.preview {
            if (gen != previewGen || token != imageToken) return@preview
            try {
                val dims = NativeBridge.outputDims(previewEdge)
                val bmp = acquirePreviewBitmapOnWorker(dims[0], dims[1])
                val report = NativeBridge.render(s.film, paper, json, previewEdge, gpu, true, bmp)
                if (token != imageToken) return@preview

                workerRawPreview = bmp

                val framedPreview = FrameRenderer.apply(bmp, spec)
                framedPreview.prepareToDraw()
                val framedOriginal = getOrFrameOriginalOnWorker(workerRawOriginal, spec)
                val telemetry = parseTelemetry(report, dims)

                main.post {
                    if (token != imageToken) return@post
                    activeRawPreview = bmp
                    shownOriginal = framedOriginal
                    shownPreview = framedPreview
                    lastRenderKey = key
                    previewVersion++
                    if (telemetry != null) {
                        lastTelemetry = telemetry
                        if (telemetry.gpuFallback && !sessionGpuDisabled) {
                            sessionGpuDisabled = true
                            showToast("GPU 渲染异常，本次会话已自动回退 CPU")
                        }
                    }
                    if (gen == previewGen) {
                        clearPreviewBusy()
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "preview render failed", t)
                main.post {
                    if (gen == previewGen) {
                        clearPreviewBusy()
                        showToast("渲染失败：${t.message ?: "未知错误"}")
                    }
                }
            }
        }
    }

    private fun requestFrameOnly() {
        if (!hasImage || !engineReady) return
        val currentKey = EditorStore.renderKey(store.state, profiles)
        if (currentKey != lastRenderKey || activeRawPreview == null) {
            requestPreview(immediate = true)
            return
        }
        val token = imageToken
        val gen = ++previewGen
        val spec = buildFrameSpec(store.state, profiles, frameNumber)

        worker.preview {
            if (gen != previewGen || token != imageToken) return@preview
            try {
                val rawOrig = workerRawOriginal
                val rawPrev = workerRawPreview
                val framedOrig = getOrFrameOriginalOnWorker(rawOrig, spec)
                val framedPrev = rawPrev?.let { prev ->
                    FrameRenderer.apply(prev, spec).also { it.prepareToDraw() }
                }
                main.post {
                    if (token != imageToken) return@post
                    shownOriginal = framedOrig
                    if (framedPrev != null) {
                        shownPreview = framedPrev
                        activeRawPreview = rawPrev
                    }
                    previewVersion++
                }
            } catch (t: Throwable) {
                Log.e(TAG, "frame apply failed", t)
            }
        }
    }

    private fun acquirePreviewBitmapOnWorker(w: Int, h: Int): Bitmap {
        val safeW = w.coerceAtLeast(1)
        val safeH = h.coerceAtLeast(1)
        val active = activeRawPreview
        val workerPrev = workerRawPreview
        val bound = uiBoundPreview
        val prev = uiPrevPreview
        fun isInUse(b: Bitmap): Boolean =
            b === active || b === workerPrev || b === bound || b === prev

        for (offset in previewPool.indices) {
            val idx = (previewWriteSlot + offset) % previewPool.size
            val candidate = previewPool[idx]
            if (candidate != null &&
                !candidate.isRecycled &&
                !isInUse(candidate) &&
                candidate.width == safeW &&
                candidate.height == safeH
            ) {
                previewWriteSlot = (idx + 1) % previewPool.size
                return candidate
            }
        }

        val fresh = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        for (offset in previewPool.indices) {
            val idx = (previewWriteSlot + offset) % previewPool.size
            val existing = previewPool[idx]
            if (existing == null || existing.isRecycled || !isInUse(existing)) {
                previewPool[idx] = fresh
                previewWriteSlot = (idx + 1) % previewPool.size
                return fresh
            }
        }
        return fresh
    }

    private fun getOrFrameOriginalOnWorker(rawOrig: Bitmap?, spec: FrameRenderer.Spec): Bitmap? {
        if (rawOrig == null) return null
        val cached = cachedFramedOriginal
        if (cached != null &&
            !cached.isRecycled &&
            lastOriginalFrameSpec == spec &&
            lastOriginalFrameSource === rawOrig
        ) {
            return cached
        }
        val framed = FrameRenderer.apply(rawOrig, spec)
        framed.prepareToDraw()
        lastOriginalFrameSpec = spec
        lastOriginalFrameSource = rawOrig
        cachedFramedOriginal = framed
        return framed
    }

    private fun schedulePreviewBusy() {
        main.removeCallbacks(previewBusyRunnable)
        if (!loadingImage && !exporting) {
            main.postDelayed(previewBusyRunnable, BUSY_DEBOUNCE_MS)
        }
    }

    private fun cancelPreviewBusy() {
        main.removeCallbacks(previewBusyRunnable)
    }

    private fun clearPreviewBusy() {
        main.removeCallbacks(previewBusyRunnable)
        if (!loadingImage && !exporting) {
            busyMessage = null
        }
    }

    private fun parseTelemetry(reportJson: String, fallbackDims: IntArray): RenderTelemetry? = try {
        val r = JSONObject(reportJson)
        RenderTelemetry(
            backend = r.optString("backend", backendName),
            width = r.optInt("width", fallbackDims.getOrElse(0) { 0 }),
            height = r.optInt("height", fallbackDims.getOrElse(1) { 0 }),
            millis = r.optLong("millis", 0L),
            sourceIsRaw = workerSourceIsRaw,
            sourceEdge = workerSourceEdge,
            gpuFallback = r.optBoolean("gpu_fallback", false),
        )
    } catch (_: Exception) {
        null
    }

    // =========================================================================
    // Live Thumbnails (Film Stocks + Style Filters / User Recipes)
    // =========================================================================

    fun scheduleFilmThumbnails() {
        if (!hasImage || !engineReady || films.isEmpty()) return
        val key = filmThumbKey()
        val needsFullRefresh = key != lastFilmThumbKey
        val pendingFilms = if (needsFullRefresh) {
            films
        } else {
            films.filter { !filmThumbs.containsKey(it.id) }
        }
        if (pendingFilms.isEmpty()) return

        lastFilmThumbKey = key
        contactThumbBatchActive = false
        worker.clearBackground()
        val token = imageToken
        val baseState = store.state
        val currentProfiles = profiles
        val ordered = pendingFilms.sortedBy { if (it.id == baseState.film) 0 else 1 }

        for (film in ordered) {
            val s = baseState.copy(film = film.id, paper = "", activeFilterId = null)
            val (paper, scan) = EditorStore.resolvePaper(s, currentProfiles)
            val json = s.toParamsJson(scan)
            worker.background {
                if (token != imageToken) return@background
                try {
                    val dims = NativeBridge.outputDims(THUMB_EDGE)
                    val bmp = Bitmap.createBitmap(
                        dims[0].coerceAtLeast(1),
                        dims[1].coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888,
                    )
                    NativeBridge.render(film.id, paper, json, THUMB_EDGE, false, false, bmp)
                    bmp.prepareToDraw()
                    main.post {
                        if (token == imageToken) {
                            filmThumbs[film.id] = bmp
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "film thumb ${film.id} failed", t)
                }
            }
        }
    }

    fun scheduleFilterThumbnails(priorityBrand: FilterBrand = FilterBrand.RECOMMENDED) {
        if (!hasImage || !engineReady) return
        val token = imageToken
        val allFilters = StyleFilters.builtIn + userRecipes
        val missing = if (lastFilterThumbToken != token) {
            allFilters
        } else {
            allFilters.filter { !filterThumbs.containsKey(it.id) }
        }
        if (missing.isEmpty()) return

        lastFilterThumbToken = token
        contactThumbBatchActive = false
        worker.clearBackground()
        val currentProfiles = profiles
        val activeId = store.state.activeFilterId
        val recommendedOrder: Map<String, Int> = if (priorityBrand == FilterBrand.RECOMMENDED) {
            val matched = sceneAnalysis?.matches?.map { it.filter }
                ?.ifEmpty { null }
                ?: StyleFilters.forBrand(FilterBrand.RECOMMENDED, userRecipes)
            matched.mapIndexed { idx, f -> f.id to idx }.toMap()
        } else {
            emptyMap()
        }

        val ordered = missing.sortedWith(
            compareBy<StyleFilter>(
                { filter ->
                    when {
                        priorityBrand == FilterBrand.RECOMMENDED -> when {
                            recommendedOrder.containsKey(filter.id) -> 0
                            filter.id == activeId -> 1
                            else -> 2
                        }
                        filter.id == activeId -> 0
                        priorityBrand == FilterBrand.ALL -> 1
                        priorityBrand == FilterBrand.CUSTOM && filter.isUserRecipe -> 0
                        filter.brand == priorityBrand -> 0
                        else -> 2
                    }
                },
                { filter ->
                    recommendedOrder[filter.id] ?: Int.MAX_VALUE
                },
            ),
        )

        for (filter in ordered) {
            enqueueStyleThumbJob(
                filter = filter,
                token = token,
                currentProfiles = currentProfiles,
                edge = THUMB_EDGE,
                targetMap = filterThumbs,
                logLabel = "filter thumb",
            )
        }
    }

    /**
     * Renders higher-resolution 420px live stylized previews into [contactThumbs] for the
     * full-screen Contact Sheet Lightbox, prioritizing [filters] in exact display order.
     */
    fun scheduleContactSheetThumbnails(filters: List<StyleFilter>) {
        if (!hasImage || !engineReady || filters.isEmpty()) return
        val token = imageToken
        val missing = filters.distinctBy { it.id }.filter { !contactThumbs.containsKey(it.id) }
        if (missing.isEmpty()) return

        worker.clearBackground()
        contactThumbBatchActive = true
        val currentProfiles = profiles

        for (filter in missing) {
            enqueueStyleThumbJob(
                filter = filter,
                token = token,
                currentProfiles = currentProfiles,
                edge = CONTACT_THUMB_EDGE,
                targetMap = contactThumbs,
                logLabel = "contact thumb",
            )
        }
    }

    /**
     * Cancels any still-queued 420px Contact Sheet background jobs when the lightbox closes
     * without disturbing unrelated film/filter thumbnail queues.
     */
    fun cancelContactSheetThumbnails() {
        if (!contactThumbBatchActive) return
        contactThumbBatchActive = false
        worker.clearBackground()
    }

    private fun renderSingleFilterThumb(filter: StyleFilter) {
        val token = imageToken
        val currentProfiles = profiles
        enqueueStyleThumbJob(
            filter = filter,
            token = token,
            currentProfiles = currentProfiles,
            edge = THUMB_EDGE,
            targetMap = filterThumbs,
            logLabel = "filter thumb",
        )
    }

    private fun enqueueStyleThumbJob(
        filter: StyleFilter,
        token: Int,
        currentProfiles: List<ProfileInfo>,
        edge: Int,
        targetMap: SnapshotStateMap<String, Bitmap>,
        logLabel: String,
    ) {
        val s = EditState(
            film = filter.filmId,
            paper = filter.paperId,
            values = filter.values,
        )
        val (paper, scan) = EditorStore.resolvePaper(s, currentProfiles)
        val json = s.toParamsJson(scan)
        worker.background {
            if (token != imageToken) return@background
            var bmp: Bitmap? = null
            var handoffToMain = false
            try {
                val dims = NativeBridge.outputDims(edge)
                val created = Bitmap.createBitmap(
                    dims[0].coerceAtLeast(1),
                    dims[1].coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888,
                )
                bmp = created
                NativeBridge.render(filter.filmId, paper, json, edge, false, false, created)
                if (token != imageToken) return@background
                created.prepareToDraw()
                handoffToMain = true
                main.post {
                    val stillValid = token == imageToken &&
                        (!filter.isUserRecipe || userRecipes.any { it.id == filter.id })
                    if (stillValid) {
                        targetMap[filter.id] = created
                    } else if (!created.isRecycled) {
                        created.recycle()
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "$logLabel ${filter.id} failed", t)
            } finally {
                if (!handoffToMain && bmp != null && !bmp.isRecycled) {
                    bmp.recycle()
                }
            }
        }
    }

    private fun filmThumbKey(): String =
        "$imageToken|" + store.state.copy(film = "", paper = "", activeFilterId = null).toParamsJson(false)

    // =========================================================================
    // Full-Resolution Export (Guaranteed Unlock + Optional Share)
    // =========================================================================

    fun export(
        edge: Int,
        quality: Int,
        keepExif: Boolean,
        shareAfter: Boolean,
        onShareReady: ((Uri) -> Unit)? = null,
    ) {
        val uri = sourceUri ?: return
        if (!hasImage || !engineReady || exporting) return

        updateExportPrefs(edge, quality, keepExif)
        exporting = true
        cancelPreviewBusy()
        busyMessage = if (edge != sourceEdge) {
            "导出中：解码高分辨率原图…"
        } else {
            "导出中：全分辨率光谱模拟…"
        }

        val s = store.state
        val currentProfiles = profiles
        val currentRecipes = userRecipes
        val gpu = effectiveUseGpu
        val frameNum = frameNumber
        val exifSnap = if (keepExif) exifSnapshot else null

        worker.urgent {
            var savedUri: Uri? = null
            var successMsg: String? = null
            var errorMsg: String? = null
            try {
                // Reload source only when requested export resolution differs; skip wasted renderOriginal.
                if (edge != workerSourceEdge || workerSourceUri != uri) {
                    val isRaw = ImageIo.isRaw(appContext, uri)
                    if (isRaw) {
                        NativeBridge.setSourceRaw(ImageIo.openFd(appContext, uri), edge)
                    } else {
                        val decoded = ImageIo.decode(appContext, uri, edge)
                        try {
                            NativeBridge.setSourceBitmap(decoded)
                        } finally {
                            decoded.recycle()
                        }
                    }
                    workerSourceIsRaw = isRaw
                    workerSourceEdge = edge
                    workerSourceUri = uri
                    main.post {
                        sourceIsRaw = isRaw
                        sourceEdge = edge
                        busyMessage = "导出中：全分辨率光谱模拟…"
                    }
                }

                val (paper, scan) = EditorStore.resolvePaper(s, currentProfiles)
                val json = s.toParamsJson(scan)
                val spec = buildFrameSpec(s, currentProfiles, frameNum)
                val dims = NativeBridge.outputDims(0)
                val bmp = Bitmap.createBitmap(
                    dims[0].coerceAtLeast(1),
                    dims[1].coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888,
                )
                var framed: Bitmap? = null
                try {
                    val report = NativeBridge.render(s.film, paper, json, 0, gpu, true, bmp)
                    val reportObj = runCatching { JSONObject(report) }.getOrNull()
                    if (reportObj?.optBoolean("gpu_fallback", false) == true) {
                        main.post { sessionGpuDisabled = true }
                    }
                    framed = FrameRenderer.apply(bmp, spec)
                    if (framed !== bmp) bmp.recycle()

                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val activeFilter = StyleFilters.find(s.activeFilterId, currentRecipes)
                    val filmProfile = currentProfiles.firstOrNull { it.id == s.film }
                    val lookName = activeFilter?.name ?: filmProfile?.shortName ?: s.film
                    val paperName = if (scan) {
                        "直接扫描"
                    } else {
                        currentProfiles.firstOrNull { it.id == paper }?.shortName ?: paper
                    }
                    val recipeNote = "$lookName · $paperName"

                    savedUri = ImageIo.saveJpeg(
                        context = appContext,
                        bitmap = framed,
                        displayName = "spektrafilm_${s.film}_$stamp.jpg",
                        quality = quality,
                        exif = exifSnap,
                        recipeNote = recipeNote,
                    )
                    val millis = reportObj?.optLong("millis", 0L) ?: 0L
                    successMsg = "已导出 ${framed.width}×${framed.height}（${millis} ms）"
                } finally {
                    if (framed != null && !framed.isRecycled) framed.recycle()
                    if (!bmp.isRecycled) bmp.recycle()
                }
            } catch (oom: OutOfMemoryError) {
                Log.e(TAG, "export OOM", oom)
                errorMsg = "内存不足：请选择更小的导出尺寸"
            } catch (t: Throwable) {
                Log.e(TAG, "export failed", t)
                errorMsg = "导出失败：${t.message ?: "未知错误"}"
            } finally {
                main.post {
                    exporting = false
                    if (!loadingImage) busyMessage = null
                    when {
                        errorMsg != null -> showToast(errorMsg)
                        successMsg != null -> {
                            showToast(if (shareAfter) "$successMsg · 准备分享" else "$successMsg → 相册")
                            if (shareAfter && savedUri != null) {
                                onShareReady?.invoke(savedUri)
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private fun buildFrameSpec(
        s: EditState,
        currentProfiles: List<ProfileInfo>,
        frameNum: Int,
    ): FrameRenderer.Spec {
        val film = currentProfiles.firstOrNull { it.id == s.film }
        val (_, scan) = EditorStore.resolvePaper(s, currentProfiles)
        val look = when {
            !scan -> FrameRenderer.Look.PRINT
            film?.isPositive == true -> FrameRenderer.Look.SCAN_POSITIVE
            else -> FrameRenderer.Look.SCAN_NEGATIVE
        }
        return FrameRenderer.Spec(
            style = s.string("ui.frame_style"),
            size = s.double("ui.frame_size"),
            text = s.bool("ui.frame_text"),
            look = look,
            frameNumber = frameNum,
            isoLabel = FrameRenderer.isoFrom(film?.name.orEmpty()),
        )
    }

    private fun frameNumberFor(uri: Uri): Int = ((uri.hashCode() and 0x7fffffff) % 36) + 1

    companion object {
        private const val TAG = "spektrafilm"
        private const val UI_PREFS = "spektrafilm_ui"
        private const val KEY_GPU = "gpu"
        private const val KEY_EXPORT_EDGE = "export_edge"
        private const val KEY_EXPORT_QUALITY = "export_quality"
        private const val KEY_PRESERVE_EXIF = "preserve_exif"
        private const val THUMB_EDGE = 192
        private const val CONTACT_THUMB_EDGE = 420
        private const val PREVIEW_DEBOUNCE_MS = 85L
        private const val BUSY_DEBOUNCE_MS = 250L
        private const val TOAST_DURATION_MS = 2400L
    }
}
