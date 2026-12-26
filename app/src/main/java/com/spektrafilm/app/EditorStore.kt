package com.spektrafilm.app

/**
 * Pure-Kotlin state container for the darkroom editor with bounded Undo/Redo history,
 * drag-snapshot coalescing, per-parameter bypass, style filter application, and paper resolution.
 */
class EditorStore(
    initialState: EditState = EditState(),
    private val maxUndo: Int = MAX_UNDO,
) {
    var state: EditState = initialState
        private set

    private val undoStack = ArrayDeque<EditState>()
    private val redoStack = ArrayDeque<EditState>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoCount: Int get() = undoStack.size
    val redoCount: Int get() = redoStack.size

    /** Replace current state directly (e.g. initial restore or profile validation). */
    fun replaceState(newState: EditState, clearHistory: Boolean = false): EditState {
        state = newState
        if (clearHistory) {
            undoStack.clear()
            redoStack.clear()
        }
        return state
    }

    /**
     * Apply a curated [StyleFilter] or custom recipe. Preserves existing `ui.frame_*` settings
     * by default so applying a color look does not discard the user's chosen border.
     */
    fun applyFilter(filter: StyleFilter, preserveFrame: Boolean = true): EditState {
        val mergedValues = mutableMapOf<String, Any>()
        val mergedBypassed = mutableSetOf<String>()
        if (preserveFrame) {
            for ((k, v) in state.values) {
                if (k.startsWith("ui.frame_")) mergedValues[k] = v
            }
            for (k in state.bypassed) {
                if (k.startsWith("ui.frame_") && mergedValues.containsKey(k)) {
                    mergedBypassed.add(k)
                }
            }
        }
        for ((k, raw) in filter.values) {
            val def = Params.byKey[k] ?: continue
            val normalized: Any = when (def) {
                is SliderDef -> (raw as Number).toDouble().coerceIn(def.min, def.max)
                is ToggleDef -> raw as Boolean
                is ChoiceDef -> def.matchOptionValue(raw) ?: continue
            }
            if (!Params.sameValue(normalized, def.default)) {
                mergedValues[def.key] = normalized
            }
        }
        val next = EditState(
            film = filter.filmId,
            paper = filter.paperId,
            values = mergedValues,
            bypassed = mergedBypassed,
            activeFilterId = filter.id,
        )
        return transition(next, commitUndo = true)
    }

    /** Switch film stock and reset paper to auto (`""`), detaching any active style filter. */
    fun selectFilm(filmId: String): EditState {
        if (state.film == filmId) return state
        return transition(
            state.copy(film = filmId, paper = "", activeFilterId = null),
            commitUndo = true,
        )
    }

    /** Switch print paper (`""` = auto, [EditState.SCAN_FILM] = direct scan, or paper id). */
    fun selectPaper(paperId: String): EditState {
        if (state.paper == paperId) return state
        return transition(state.copy(paper = paperId), commitUndo = true)
    }

    /**
     * Update parameter [def] to [value]. Pass `commitUndo = false` during continuous 120Hz ruler
     * drags, followed by [commitSnapshot] on drag end to coalesce the drag into one undo step.
     */
    fun setParam(def: ParamDef, value: Any, commitUndo: Boolean = true): EditState {
        val next = state.withParam(def, value)
        return transition(next, commitUndo = commitUndo)
    }

    /** Commit a pre-drag snapshot to the undo stack if the state actually changed during the gesture. */
    fun commitSnapshot(beforeDrag: EditState) {
        if (beforeDrag == state) return
        pushUndo(beforeDrag)
        redoStack.clear()
    }

    /** Mute or unmute a modified parameter without losing its dialed value. */
    fun toggleBypass(key: String): EditState {
        val next = state.withBypassToggled(key)
        return transition(next, commitUndo = true)
    }

    /** Reset a single parameter to its default value. */
    fun resetParam(def: ParamDef): EditState {
        val next = state.withoutParam(def)
        return transition(next, commitUndo = true)
    }

    /** Reset all parameters belonging to [tab]. */
    fun resetTab(tab: EditorTab): EditState {
        val next = when (tab) {
            EditorTab.LOOKS -> {
                val frameVals = state.values.filterKeys { it.startsWith("ui.frame_") }
                val frameBypassed = state.bypassed.filter { it.startsWith("ui.frame_") && frameVals.containsKey(it) }.toSet()
                state.copy(
                    paper = "",
                    values = frameVals,
                    bypassed = frameBypassed,
                    activeFilterId = null,
                )
            }
            EditorTab.FILM -> state.copy(paper = "", activeFilterId = null)
            EditorTab.ADJUST, EditorTab.OPTICS, EditorTab.FRAME -> {
                val keys = Params.forTab(tab).mapTo(HashSet()) { it.key }
                state.copy(
                    values = state.values.filterKeys { it !in keys },
                    bypassed = state.bypassed.filterNot { it in keys }.toSet(),
                )
            }
        }
        return transition(next, commitUndo = true)
    }

    /** Reset all parameters, paper override, bypasses, and active style filter. */
    fun resetAll(keepFilm: Boolean = true): EditState {
        val next = EditState(
            film = if (keepFilm) state.film else "kodak_portra_400",
            paper = "",
            values = emptyMap(),
            bypassed = emptySet(),
            activeFilterId = null,
        )
        return transition(next, commitUndo = true)
    }

    fun undo(): EditState {
        if (undoStack.isEmpty()) return state
        redoStack.addLast(state)
        state = undoStack.removeLast()
        return state
    }

    fun redo(): EditState {
        if (redoStack.isEmpty()) return state
        pushUndo(state)
        state = redoStack.removeLast()
        return state
    }

    fun resolvePaper(profiles: List<ProfileInfo>): Pair<String, Boolean> =
        Companion.resolvePaper(state, profiles)

    fun renderKey(profiles: List<ProfileInfo>): String =
        Companion.renderKey(state, profiles)

    private fun transition(next: EditState, commitUndo: Boolean): EditState {
        if (next == state) return state
        if (commitUndo) {
            pushUndo(state)
            redoStack.clear()
        }
        state = next
        return state
    }

    private fun pushUndo(snapshot: EditState) {
        undoStack.addLast(snapshot)
        while (undoStack.size > maxUndo) {
            undoStack.removeFirst()
        }
    }

    companion object {
        const val MAX_UNDO = 50

        /**
         * Resolves the effective `(paperId, isScanFilm)` pair for [state] given loaded [profiles].
         * Mirrors the Rust engine's print/scan path selection.
         */
        fun resolvePaper(state: EditState, profiles: List<ProfileInfo>): Pair<String, Boolean> {
            val film = profiles.firstOrNull { it.id == state.film }
            if (state.paper == EditState.SCAN_FILM) return "" to true
            if (state.paper.isNotEmpty()) return state.paper to false
            return when {
                film == null -> "" to false
                film.targetPrint != null -> film.targetPrint to false
                film.isBw && !film.isPositive -> "kodak_2302" to false
                else -> "" to true
            }
        }

        /** Compatible print papers for [film] (empty for positive/reversal film stocks). */
        fun papersFor(film: ProfileInfo?, profiles: List<ProfileInfo>): List<ProfileInfo> {
            if (film == null || film.isPositive) return emptyList()
            return profiles
                .filter { it.stage == "printing" && it.isBw == film.isBw }
                .sortedBy { it.name }
        }

        /** Deterministic engine cache key for [state]. */
        fun renderKey(state: EditState, profiles: List<ProfileInfo>): String {
            val (paper, scan) = resolvePaper(state, profiles)
            return "${state.film}|$paper|${state.toParamsJson(scan)}"
        }
    }
}
