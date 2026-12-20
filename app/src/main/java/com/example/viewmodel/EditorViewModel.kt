package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PictureShopRepository
import com.example.data.local.PictureShopDatabase
import com.example.data.local.WorkspacePrefs
import com.example.data.storage.ProjectAssetStorage
import com.example.engine.CommandRegistry
import com.example.engine.DeterministicCompositor
import com.example.engine.EditorCommand
import com.example.engine.HistogramData
import com.example.engine.StrokePoint
import com.example.model.AdjustmentParams
import com.example.model.BrushSubMode
import com.example.model.CurveChannel
import com.example.model.DockTab
import com.example.model.ExportFormat
import com.example.model.ExportResolution
import com.example.model.FilterKind
import com.example.model.FilterParams
import com.example.model.HistoryEntryModel
import com.example.model.LayerBlendMode
import com.example.model.LayerModel
import com.example.model.LayerParams
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.MobileTool
import com.example.model.ShapeKind
import com.example.model.TextAlignOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Mutually exclusive bottom zone rule for compact 9:16 portrait ergonomics:
 * Never stack a context strip, expanded sheet, and bottom dock simultaneously.
 */
sealed interface BottomZoneState {
    data object RestingDock : BottomZoneState
    data class ActiveToolStrip(val tool: MobileTool) : BottomZoneState
    data class ActiveSheet(val tab: DockTab) : BottomZoneState
}

enum class AdjustSubTab(val label: String) {
    LIGHT("Light"),
    COLOR("Color"),
    CURVES("Curves"),
}

data class EditorUiState(
    val projectId: String = "",
    val projectTitle: String = "",
    val canvasWidth: Int = 1080,
    val canvasHeight: Int = 1350,
    val layers: List<LayerModel> = emptyList(),
    val selectedLayerId: String? = null,
    val history: List<HistoryEntryModel> = emptyList(),
    val currentStepIndex: Int = 0,
    val previewBitmap: Bitmap? = null,
    val originalBitmap: Bitmap? = null,
    val histogram: HistogramData = HistogramData(),
    val bottomZone: BottomZoneState = BottomZoneState.RestingDock,
    val adjustSubTab: AdjustSubTab = AdjustSubTab.LIGHT,
    val activeCurveChannel: CurveChannel = CurveChannel.RGB,
    val isSliderDragging: Boolean = false,
    val isCompareHoldActive: Boolean = false,
    val isSplitWipeActive: Boolean = false,
    val splitWipePosition: Float = 0.5f,
    val isCommandPaletteOpen: Boolean = false,
    val commandQuery: String = "",
    val isExportSheetOpen: Boolean = false,
    val isExporting: Boolean = false,
    val lastExportUri: Uri? = null,
    // Tool state
    val brushMode: BrushSubMode = BrushSubMode.PAINT,
    val brushSize: Float = 0.045f,
    val brushHardness: Float = 0.65f,
    val brushColor: Int = 0xFF3B82F6.toInt(),
    val pickedColorHex: String = "#3B82F6",
    val isTextEditDialogOpen: Boolean = false,
    val isLoading: Boolean = true,
    val snackMessage: String? = null,
    val exportFormat: ExportFormat = ExportFormat.JPEG,
    val exportQuality: Int = 92,
    val exportResolution: ExportResolution = ExportResolution.ORIGINAL,
) {
    val selectedLayer: LayerModel?
        get() = layers.firstOrNull { it.id == selectedLayerId } ?: layers.lastOrNull()

    val hasEdits: Boolean
        get() = history.size > 1 || layers.size > 1 || layers.any {
            it.params.adjustment.hasChanges() || it.params.filter.hasChanges() || it.maskEnabled
        }

    val canUndo: Boolean
        get() = history.any { it.stepIndex < currentStepIndex }

    val canRedo: Boolean
        get() = history.any { it.stepIndex > currentStepIndex }
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val db = PictureShopDatabase.getInstance(application)
    val storage = ProjectAssetStorage(application)
    private val repository = PictureShopRepository(application, db.dao(), storage)
    private val compositor = DeterministicCompositor(application, storage)
    private val prefs = WorkspacePrefs(application)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var renderJob: Job? = null
    private var nextStepCounter = 1
    private var isDarkThemeRef = true

    fun syncThemeFlag(dark: Boolean) {
        isDarkThemeRef = dark
    }

    fun loadProject(projectId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, projectId = projectId) }
            val project = repository.getProject(projectId) ?: return@launch
            val layers = repository.getLayers(projectId).sortedBy { it.orderIndex }
            val history = repository.getHistory(projectId)
            val maxStep = history.maxOfOrNull { it.stepIndex } ?: 0
            nextStepCounter = maxStep + 1

            val defaultSelected = layers.lastOrNull { it.type == LayerType.ADJUSTMENT }?.id
                ?: layers.lastOrNull()?.id

            val origBmp = withContext(Dispatchers.Default) {
                compositor.renderComposite(
                    canvasWidth = project.width,
                    canvasHeight = project.height,
                    layers = layers,
                    maxLongEdge = 1200,
                    showBaseOnly = true,
                    backgroundColor = Color.TRANSPARENT,
                )
            }

            _uiState.update {
                it.copy(
                    projectId = project.id,
                    projectTitle = project.title,
                    canvasWidth = project.width,
                    canvasHeight = project.height,
                    layers = layers,
                    selectedLayerId = defaultSelected,
                    history = history,
                    currentStepIndex = maxStep,
                    originalBitmap = origBmp,
                    bottomZone = BottomZoneState.RestingDock,
                    isSplitWipeActive = false,
                    isCompareHoldActive = false,
                    isLoading = false,
                )
            }
            scheduleRender(saveThumb = false)
        }
    }

    // --- Mutually exclusive bottom zone transitions ---

    fun tapDockTab(tab: DockTab) {
        _uiState.update { state ->
            when (tab) {
                DockTab.TOOLS -> state.copy(
                    bottomZone = BottomZoneState.ActiveToolStrip(MobileTool.TRANSFORM),
                    isSplitWipeActive = false,
                )
                else -> state.copy(
                    bottomZone = BottomZoneState.ActiveSheet(tab),
                    isSplitWipeActive = false,
                )
            }
        }
    }

    fun selectTool(tool: MobileTool) {
        _uiState.update { state ->
            val updated = state.copy(
                bottomZone = BottomZoneState.ActiveToolStrip(tool),
                isSplitWipeActive = false,
            )
            // Ensure an active target layer exists when entering Shape or Type
            if (tool == MobileTool.TYPE && state.selectedLayer?.type != LayerType.TEXT) {
                return@update updated
            }
            updated
        }
    }

    fun exitBottomZone() {
        _uiState.update {
            it.copy(
                bottomZone = BottomZoneState.RestingDock,
                isSliderDragging = false,
            )
        }
    }

    fun setAdjustSubTab(subTab: AdjustSubTab) {
        _uiState.update { it.copy(adjustSubTab = subTab) }
    }

    fun setCurveChannel(channel: CurveChannel) {
        _uiState.update { it.copy(activeCurveChannel = channel) }
    }

    fun setSliderDragging(dragging: Boolean) {
        _uiState.update { it.copy(isSliderDragging = dragging) }
    }

    // --- Compare Hold & Split Wipe ---

    fun setCompareHold(active: Boolean) {
        _uiState.update { it.copy(isCompareHoldActive = active) }
    }

    fun toggleSplitWipe() {
        _uiState.update {
            it.copy(
                isSplitWipeActive = !it.isSplitWipeActive,
                splitWipePosition = 0.5f,
            )
        }
    }

    fun updateSplitWipePosition(pos: Float) {
        _uiState.update { it.copy(splitWipePosition = pos.coerceIn(0.05f, 0.95f)) }
    }

    // --- Brush / Tool state ---

    fun setBrushMode(mode: BrushSubMode) = _uiState.update { it.copy(brushMode = mode) }
    fun setBrushSize(size: Float) = _uiState.update { it.copy(brushSize = size.coerceIn(0.01f, 0.2f)) }
    fun setBrushHardness(hardness: Float) = _uiState.update { it.copy(brushHardness = hardness.coerceIn(0.1f, 1f)) }
    fun setBrushColor(color: Int) = _uiState.update {
        it.copy(
            brushColor = color,
            pickedColorHex = String.format("#%06X", 0xFFFFFF and color),
        )
    }

    fun sampleColorAt(nx: Float, ny: Float) {
        val bmp = _uiState.value.previewBitmap ?: return
        val px = (nx * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
        val py = (ny * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
        val color = bmp.getPixel(px, py)
        setBrushColor(color)
        _uiState.update { it.copy(snackMessage = "Picked ${String.format("#%06X", 0xFFFFFF and color)}") }
    }

    fun applySolidFillToActiveLayer() {
        val s = _uiState.value
        val color = s.brushColor
        val active = s.selectedLayer
        if (active != null && active.type == LayerType.PAINT) {
            updateLayerAndCommit(active.id, "Solid Fill") {
                it.copy(params = it.params.copy(solidFillColor = color))
            }
        } else {
            val newLayer = LayerModel(
                id = UUID.randomUUID().toString().take(8),
                projectId = s.projectId,
                name = "Color Fill",
                type = LayerType.PAINT,
                orderIndex = s.layers.size,
                params = LayerParams(solidFillColor = color),
            )
            commitLayers(s.layers + newLayer, "Add Color Fill", selectId = newLayer.id)
        }
    }

    // --- Commit Live Brush / Eraser / Mask Strokes to Immutable Versioned PNGs ---

    fun commitBrushStroke(points: List<StrokePoint>) {
        if (points.isEmpty()) return
        val s = _uiState.value
        val mode = s.brushMode
        val isMaskBrush = mode == BrushSubMode.MASK_REVEAL || mode == BrushSubMode.MASK_HIDE
        val stepTag = nextStepCounter.toString()

        viewModelScope.launch {
            var currentLayers = s.layers
            var target = s.selectedLayer

            if (!isMaskBrush && (target == null || target.type != LayerType.PAINT)) {
                val paintLayer = LayerModel(
                    id = UUID.randomUUID().toString().take(8),
                    projectId = s.projectId,
                    name = "Paint Layer",
                    type = LayerType.PAINT,
                    orderIndex = currentLayers.size,
                )
                currentLayers = currentLayers + paintLayer
                target = paintLayer
            }
            if (target == null || target.isLocked) return@launch

            val isErase = mode == BrushSubMode.ERASER || mode == BrushSubMode.MASK_HIDE
            val existingPath = if (isMaskBrush) target.maskAssetPath else target.rasterAssetPath

            val newPath = withContext(Dispatchers.Default) {
                val bmp = compositor.rasterizeStrokeOntoBitmap(
                    existingPath = existingPath,
                    canvasW = s.canvasWidth,
                    canvasH = s.canvasHeight,
                    points = points,
                    brushSizeFraction = s.brushSize,
                    hardness = s.brushHardness,
                    color = s.brushColor,
                    isErase = isErase,
                    isMask = isMaskBrush,
                )
                val saved = storage.writeVersionedAsset(
                    projectId = s.projectId,
                    layerId = target.id,
                    stepTag = stepTag,
                    isMask = isMaskBrush,
                    bitmap = bmp,
                )
                bmp.recycle()
                saved
            }

            val updatedLayers = currentLayers.map { layer ->
                if (layer.id != target.id) layer
                else if (isMaskBrush) {
                    layer.copy(
                        maskEnabled = true,
                        maskShape = MaskShape.BRUSH_STROKE,
                        maskAssetPath = newPath,
                    )
                } else {
                    layer.copy(rasterAssetPath = newPath)
                }
            }
            val label = when (mode) {
                BrushSubMode.PAINT -> "Brush Stroke"
                BrushSubMode.ERASER -> "Eraser Stroke"
                BrushSubMode.MASK_REVEAL -> "Mask Reveal"
                BrushSubMode.MASK_HIDE -> "Mask Hide"
            }
            commitLayers(updatedLayers, label, selectId = target.id)
        }
    }

    // --- Live Adjustments, Curves & Filters ---

    private fun ensureAdjustmentTarget(): Pair<List<LayerModel>, LayerModel> {
        val s = _uiState.value
        val selected = s.selectedLayer
        if (selected != null) return s.layers to selected
        val newAdj = LayerModel(
            id = UUID.randomUUID().toString().take(8),
            projectId = s.projectId,
            name = "Adjustment",
            type = LayerType.ADJUSTMENT,
            orderIndex = s.layers.size,
        )
        return (s.layers + newAdj) to newAdj
    }

    fun updateAdjustmentLive(transform: (AdjustmentParams) -> AdjustmentParams) {
        val (baseLayers, target) = ensureAdjustmentTarget()
        val updated = baseLayers.map {
            if (it.id == target.id) {
                it.copy(params = it.params.copy(adjustment = transform(it.params.adjustment)))
            } else it
        }
        _uiState.update { it.copy(layers = updated, selectedLayerId = target.id) }
        scheduleRender(saveThumb = false, fast = true)
    }

    fun commitAdjustmentChange(label: String = "Adjustment") {
        val s = _uiState.value
        commitLayers(s.layers, label, selectId = s.selectedLayerId)
    }

    fun updateFilterLive(filter: FilterKind, intensity: Float) {
        val (baseLayers, target) = ensureAdjustmentTarget()
        val updated = baseLayers.map {
            if (it.id == target.id) {
                it.copy(params = it.params.copy(filter = FilterParams(filter, intensity)))
            } else it
        }
        _uiState.update { it.copy(layers = updated, selectedLayerId = target.id) }
        scheduleRender(saveThumb = false, fast = true)
    }

    fun commitFilterChange(label: String = "Filter") {
        val s = _uiState.value
        commitLayers(s.layers, label, selectId = s.selectedLayerId)
    }

    fun updateShapeParams(
        kind: ShapeKind? = null,
        fillColor: Int? = null,
        strokeColor: Int? = null,
        strokeWidth: Float? = null,
        cornerRadius: Float? = null,
        commit: Boolean = true,
    ) {
        val s = _uiState.value
        val active = s.selectedLayer
        if (active == null || active.type != LayerType.SHAPE) {
            val newShape = LayerModel(
                id = UUID.randomUUID().toString().take(8),
                projectId = s.projectId,
                name = "${(kind ?: ShapeKind.ROUNDED_RECT).displayName} Shape",
                type = LayerType.SHAPE,
                orderIndex = s.layers.size,
                params = LayerParams(
                    shape = com.example.model.ShapeParams(
                        kind = kind ?: ShapeKind.ROUNDED_RECT,
                        fillColor = fillColor ?: s.brushColor,
                        strokeColor = strokeColor ?: Color.WHITE,
                        strokeWidth = strokeWidth ?: 0f,
                        cornerRadius = cornerRadius ?: 24f,
                    )
                ),
            )
            commitLayers(s.layers + newShape, "Add Shape", selectId = newShape.id)
            return
        }
        val updated = s.layers.map { layer ->
            if (layer.id != active.id) layer
            else {
                val sp = layer.params.shape
                layer.copy(
                    params = layer.params.copy(
                        shape = sp.copy(
                            kind = kind ?: sp.kind,
                            fillColor = fillColor ?: sp.fillColor,
                            strokeColor = strokeColor ?: sp.strokeColor,
                            strokeWidth = strokeWidth ?: sp.strokeWidth,
                            cornerRadius = cornerRadius ?: sp.cornerRadius,
                        )
                    )
                )
            }
        }
        if (commit) commitLayers(updated, "Edit Shape", selectId = active.id)
        else {
            _uiState.update { it.copy(layers = updated) }
            scheduleRender(saveThumb = false, fast = true)
        }
    }

    fun setTextDialogOpen(open: Boolean) {
        _uiState.update { it.copy(isTextEditDialogOpen = open) }
    }

    fun updateTextParams(
        text: String? = null,
        fontSize: Float? = null,
        fontWeight: Int? = null,
        align: TextAlignOption? = null,
        color: Int? = null,
        commit: Boolean = true,
    ) {
        val s = _uiState.value
        val active = s.selectedLayer
        if (active == null || active.type != LayerType.TEXT) {
            val newText = LayerModel(
                id = UUID.randomUUID().toString().take(8),
                projectId = s.projectId,
                name = text?.take(16)?.ifBlank { "Text" } ?: "Text",
                type = LayerType.TEXT,
                orderIndex = s.layers.size,
                params = LayerParams(
                    text = com.example.model.TextParams(
                        text = text ?: "PictureShop",
                        fontSize = fontSize ?: 44f,
                        fontWeight = fontWeight ?: 600,
                        align = align ?: TextAlignOption.CENTER,
                        color = color ?: Color.WHITE,
                    )
                ),
            )
            commitLayers(s.layers + newText, "Add Text", selectId = newText.id)
            return
        }
        val updated = s.layers.map { layer ->
            if (layer.id != active.id) layer
            else {
                val tp = layer.params.text
                val nextText = text ?: tp.text
                layer.copy(
                    name = nextText.take(16).ifBlank { "Text" },
                    params = layer.params.copy(
                        text = tp.copy(
                            text = nextText,
                            fontSize = fontSize ?: tp.fontSize,
                            fontWeight = fontWeight ?: tp.fontWeight,
                            align = align ?: tp.align,
                            color = color ?: tp.color,
                        )
                    )
                )
            }
        }
        if (commit) commitLayers(updated, "Edit Text", selectId = active.id)
        else {
            _uiState.update { it.copy(layers = updated) }
            scheduleRender(saveThumb = false, fast = true)
        }
    }

    fun applyMaskFeather(feather: Float, commit: Boolean) {
        val active = _uiState.value.selectedLayer ?: return
        val updated = _uiState.value.layers.map {
            if (it.id == active.id) it.copy(maskFeather = feather.coerceIn(0f, 1f)) else it
        }
        if (commit) commitLayers(updated, "Mask Feather", selectId = active.id)
        else {
            _uiState.update { it.copy(layers = updated) }
            scheduleRender(saveThumb = false, fast = true)
        }
    }

    fun transformActiveLayerLive(dx: Float, dy: Float, scaleFactor: Float, rotateDelta: Float) {
        val active = _uiState.value.selectedLayer ?: return
        if (active.isLocked) return
        val updated = _uiState.value.layers.map { layer ->
            if (layer.id != active.id) layer
            else layer.copy(
                offsetX = (layer.offsetX + dx).coerceIn(-1.2f, 1.2f),
                offsetY = (layer.offsetY + dy).coerceIn(-1.2f, 1.2f),
                scale = (layer.scale * scaleFactor).coerceIn(0.25f, 4f),
                rotation = (layer.rotation + rotateDelta) % 360f,
            )
        }
        _uiState.update { it.copy(layers = updated) }
        scheduleRender(saveThumb = false, fast = true)
    }

    fun commitTransform() {
        val s = _uiState.value
        commitLayers(s.layers, "Transform Layer", selectId = s.selectedLayerId)
    }

    fun applyAspectCrop(ratioW: Float?, ratioH: Float?) {
        val active = _uiState.value.selectedLayer ?: return
        if (ratioW == null || ratioH == null) {
            updateLayerAndCommit(active.id, "Crop: Free") {
                it.copy(params = it.params.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f))
            }
            return
        }
        val docRatio = _uiState.value.canvasWidth.toFloat() / _uiState.value.canvasHeight.coerceAtLeast(1).toFloat()
        val targetRatio = ratioW / ratioH
        val cl: Float; val ct: Float; val cr: Float; val cb: Float
        if (targetRatio < docRatio) {
            val keep = (targetRatio / docRatio).coerceIn(0.2f, 1f)
            val pad = (1f - keep) * 0.5f
            cl = pad; cr = 1f - pad; ct = 0f; cb = 1f
        } else {
            val keep = (docRatio / targetRatio).coerceIn(0.2f, 1f)
            val pad = (1f - keep) * 0.5f
            cl = 0f; cr = 1f; ct = pad; cb = 1f - pad
        }
        updateLayerAndCommit(active.id, "Crop Frame") {
            it.copy(params = it.params.copy(cropLeft = cl, cropTop = ct, cropRight = cr, cropBottom = cb))
        }
    }

    // --- Unified Command Dispatcher ---

    fun dispatch(command: EditorCommand, onToggleTheme: () -> Unit = {}) {
        val s = _uiState.value
        when (command) {
            is EditorCommand.AddLayer -> {
                val id = UUID.randomUUID().toString().take(8)
                val name = when (command.type) {
                    LayerType.ADJUSTMENT -> "Adjustment ${s.layers.count { it.type == LayerType.ADJUSTMENT } + 1}"
                    LayerType.SHAPE -> "Shape ${s.layers.count { it.type == LayerType.SHAPE } + 1}"
                    LayerType.TEXT -> "Text ${s.layers.count { it.type == LayerType.TEXT } + 1}"
                    LayerType.PAINT -> "Paint ${s.layers.count { it.type == LayerType.PAINT } + 1}"
                    LayerType.IMAGE -> "Image"
                }
                val newLayer = LayerModel(
                    id = id,
                    projectId = s.projectId,
                    name = name,
                    type = command.type,
                    orderIndex = s.layers.size,
                )
                commitLayers(s.layers + newLayer, "Add ${command.type.displayName}", selectId = id)
            }
            is EditorCommand.SelectLayer -> _uiState.update { it.copy(selectedLayerId = command.layerId) }
            is EditorCommand.ToggleVisibility -> updateLayerAndCommit(command.layerId, "Toggle Visibility") {
                it.copy(isVisible = !it.isVisible)
            }
            is EditorCommand.ToggleLock -> updateLayerAndCommit(command.layerId, "Toggle Lock") {
                it.copy(isLocked = !it.isLocked)
            }
            is EditorCommand.ToggleClip -> updateLayerAndCommit(command.layerId, "Toggle Clipping") {
                it.copy(isClipped = !it.isClipped)
            }
            is EditorCommand.MoveLayer -> {
                val ordered = s.layers.sortedBy { it.orderIndex }.toMutableList()
                val idx = ordered.indexOfFirst { it.id == command.layerId }
                val targetIdx = (idx + command.delta).coerceIn(0, ordered.lastIndex)
                if (idx != -1 && idx != targetIdx) {
                    val item = ordered.removeAt(idx)
                    ordered.add(targetIdx, item)
                    val reindexed = ordered.mapIndexed { i, l -> l.copy(orderIndex = i) }
                    commitLayers(reindexed, "Reorder Layer", selectId = command.layerId)
                }
            }
            is EditorCommand.DuplicateLayer -> {
                val orig = s.layers.firstOrNull { it.id == command.layerId } ?: return
                val copyId = UUID.randomUUID().toString().take(8)
                val copy = orig.copy(
                    id = copyId,
                    name = "${orig.name} Copy",
                    orderIndex = s.layers.size,
                    offsetX = (orig.offsetX + 0.03f).coerceAtMost(0.9f),
                    offsetY = (orig.offsetY + 0.03f).coerceAtMost(0.9f),
                )
                commitLayers(s.layers + copy, "Duplicate Layer", selectId = copyId)
            }
            is EditorCommand.MergeDown -> mergeLayerDown(command.layerId)
            is EditorCommand.FlattenImage -> flattenVisibleLayers()
            is EditorCommand.DeleteLayer -> {
                if (s.layers.size <= 1) {
                    _uiState.update { it.copy(snackMessage = "At least one layer is required") }
                    return
                }
                val filtered = s.layers.filterNot { it.id == command.layerId }
                    .sortedBy { it.orderIndex }
                    .mapIndexed { i, l -> l.copy(orderIndex = i) }
                commitLayers(filtered, "Delete Layer", selectId = filtered.lastOrNull()?.id)
            }
            is EditorCommand.SetBlendMode -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Blend: ${command.mode.displayName}") {
                    it.copy(blendMode = command.mode)
                }
            }
            is EditorCommand.SetOpacity -> {
                val target = s.selectedLayer ?: return
                val updated = s.layers.map {
                    if (it.id == target.id) it.copy(opacity = command.opacity.coerceIn(0f, 1f)) else it
                }
                if (command.commit) commitLayers(updated, "Layer Opacity", selectId = target.id)
                else {
                    _uiState.update { it.copy(layers = updated) }
                    scheduleRender(saveThumb = false, fast = true)
                }
            }
            is EditorCommand.ApplyQuickFilter -> {
                updateFilterLive(command.filter, command.intensity)
                commitFilterChange("Filter: ${command.filter.displayName}")
            }
            is EditorCommand.SetMaskShape -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Mask: ${command.shape.displayName}") {
                    it.copy(
                        maskEnabled = command.shape != MaskShape.NONE,
                        maskShape = command.shape,
                    )
                }
            }
            is EditorCommand.ToggleMaskInvert -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Invert Mask") {
                    it.copy(maskEnabled = true, maskInverted = !it.maskInverted)
                }
            }
            is EditorCommand.ClearMask -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Clear Mask") {
                    it.copy(maskEnabled = false, maskInverted = false, maskShape = MaskShape.NONE, maskAssetPath = null)
                }
            }
            is EditorCommand.FlipHorizontal -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Flip Horizontal") {
                    it.copy(params = it.params.copy(flipHorizontal = !it.params.flipHorizontal))
                }
            }
            is EditorCommand.FlipVertical -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Flip Vertical") {
                    it.copy(params = it.params.copy(flipVertical = !it.params.flipVertical))
                }
            }
            is EditorCommand.Rotate90 -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Rotate 90°") {
                    it.copy(rotation = (it.rotation + 90f) % 360f)
                }
            }
            is EditorCommand.ResetTransform -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Reset Transform") {
                    it.copy(
                        offsetX = 0f, offsetY = 0f, scale = 1f, rotation = 0f,
                        params = it.params.copy(
                            cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f,
                            flipHorizontal = false, flipVertical = false,
                        ),
                    )
                }
            }
            is EditorCommand.EnterTool -> selectTool(command.tool)
            is EditorCommand.OpenExport -> openExportSheet()
            is EditorCommand.ToggleTheme -> onToggleTheme()
            is EditorCommand.ResetAdjustments -> {
                val target = s.selectedLayer ?: return
                updateLayerAndCommit(target.id, "Reset Adjustments") {
                    it.copy(params = it.params.copy(adjustment = AdjustmentParams(), filter = FilterParams()))
                }
            }
            is EditorCommand.AutoEnhance -> {
                val (baseLayers, target) = ensureAdjustmentTarget()
                val updated = baseLayers.map {
                    if (it.id == target.id) {
                        it.copy(
                            params = it.params.copy(
                                adjustment = it.params.adjustment.copy(
                                    exposure = 10f,
                                    contrast = 18f,
                                    shadows = 16f,
                                    highlights = -12f,
                                    vibrance = 20f,
                                )
                            )
                        )
                    } else it
                }
                commitLayers(updated, "Auto Enhance", selectId = target.id)
            }
        }
    }

    fun executePaletteCommand(commandId: String, onToggleTheme: () -> Unit) {
        setCommandPaletteOpen(false)
        when {
            commandId == "add_adj" -> dispatch(EditorCommand.AddLayer(LayerType.ADJUSTMENT))
            commandId == "add_shape" -> dispatch(EditorCommand.AddLayer(LayerType.SHAPE))
            commandId == "add_text" -> dispatch(EditorCommand.AddLayer(LayerType.TEXT))
            commandId == "add_paint" -> dispatch(EditorCommand.AddLayer(LayerType.PAINT))
            commandId == "dup_layer" -> _uiState.value.selectedLayerId?.let { dispatch(EditorCommand.DuplicateLayer(it)) }
            commandId == "merge_down" -> _uiState.value.selectedLayerId?.let { dispatch(EditorCommand.MergeDown(it)) }
            commandId == "flatten" -> dispatch(EditorCommand.FlattenImage)
            commandId == "del_layer" -> _uiState.value.selectedLayerId?.let { dispatch(EditorCommand.DeleteLayer(it)) }
            commandId == "clip_layer" -> _uiState.value.selectedLayerId?.let { dispatch(EditorCommand.ToggleClip(it)) }
            commandId == "auto_enhance" -> dispatch(EditorCommand.AutoEnhance)
            commandId == "reset_adj" -> dispatch(EditorCommand.ResetAdjustments)
            commandId == "bw" -> {
                updateAdjustmentLive { it.copy(blackAndWhite = !it.blackAndWhite) }
                commitAdjustmentChange("Toggle B&W")
            }
            commandId == "mask_ellipse" -> dispatch(EditorCommand.SetMaskShape(MaskShape.ELLIPSE))
            commandId == "mask_linear" -> dispatch(EditorCommand.SetMaskShape(MaskShape.LINEAR_GRADIENT))
            commandId == "mask_radial" -> dispatch(EditorCommand.SetMaskShape(MaskShape.RADIAL_GRADIENT))
            commandId == "mask_invert" -> dispatch(EditorCommand.ToggleMaskInvert)
            commandId == "mask_clear" -> dispatch(EditorCommand.ClearMask)
            commandId == "flip_h" -> dispatch(EditorCommand.FlipHorizontal)
            commandId == "flip_v" -> dispatch(EditorCommand.FlipVertical)
            commandId == "rot_90" -> dispatch(EditorCommand.Rotate90)
            commandId == "reset_tx" -> dispatch(EditorCommand.ResetTransform)
            commandId == "tool_brush" -> dispatch(EditorCommand.EnterTool(MobileTool.BRUSH))
            commandId == "tool_shape" -> dispatch(EditorCommand.EnterTool(MobileTool.SHAPE))
            commandId == "tool_type" -> dispatch(EditorCommand.EnterTool(MobileTool.TYPE))
            commandId == "tool_fill" -> dispatch(EditorCommand.EnterTool(MobileTool.FILL_PICK))
            commandId == "export" -> dispatch(EditorCommand.OpenExport)
            commandId == "theme" -> dispatch(EditorCommand.ToggleTheme, onToggleTheme)
            commandId.startsWith("bm_") -> {
                val mode = runCatching { LayerBlendMode.valueOf(commandId.removePrefix("bm_")) }.getOrNull()
                mode?.let { dispatch(EditorCommand.SetBlendMode(it)) }
            }
            commandId.startsWith("flt_") -> {
                val flt = runCatching { FilterKind.valueOf(commandId.removePrefix("flt_")) }.getOrNull()
                flt?.let { dispatch(EditorCommand.ApplyQuickFilter(it, 60f)) }
            }
        }
    }

    private fun mergeLayerDown(layerId: String) {
        val s = _uiState.value
        val ordered = s.layers.sortedBy { it.orderIndex }
        val idx = ordered.indexOfFirst { it.id == layerId }
        if (idx <= 0) {
            _uiState.update { it.copy(snackMessage = "No layer below to merge") }
            return
        }
        val below = ordered[idx - 1]
        val top = ordered[idx]
        val stepTag = nextStepCounter.toString()

        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.Default) {
                val merged = compositor.renderComposite(
                    canvasWidth = s.canvasWidth,
                    canvasHeight = s.canvasHeight,
                    layers = listOf(below.copy(orderIndex = 0), top.copy(orderIndex = 1)),
                    maxLongEdge = ProjectAssetStorage.MAX_PREVIEW_EDGE,
                )
                val path = storage.writeVersionedAsset(
                    projectId = s.projectId,
                    layerId = below.id,
                    stepTag = stepTag,
                    isMask = false,
                    bitmap = merged,
                )
                merged.recycle()
                path
            }
            val mergedLayer = LayerModel(
                id = below.id,
                projectId = s.projectId,
                name = "${below.name} + ${top.name}".take(24),
                type = LayerType.PAINT,
                orderIndex = idx - 1,
                rasterAssetPath = savedPath,
            )
            val newList = ordered.toMutableList().apply {
                removeAt(idx)
                set(idx - 1, mergedLayer)
            }.mapIndexed { i, l -> l.copy(orderIndex = i) }
            commitLayers(newList, "Merge Down", selectId = mergedLayer.id)
        }
    }

    private fun flattenVisibleLayers() {
        val s = _uiState.value
        val stepTag = nextStepCounter.toString()
        val id = UUID.randomUUID().toString().take(8)
        viewModelScope.launch {
            val path = withContext(Dispatchers.Default) {
                val flat = compositor.renderComposite(
                    canvasWidth = s.canvasWidth,
                    canvasHeight = s.canvasHeight,
                    layers = s.layers,
                    maxLongEdge = ProjectAssetStorage.MAX_PREVIEW_EDGE,
                )
                val saved = storage.writeVersionedAsset(
                    projectId = s.projectId,
                    layerId = id,
                    stepTag = stepTag,
                    isMask = false,
                    bitmap = flat,
                )
                flat.recycle()
                saved
            }
            val flatLayer = LayerModel(
                id = id,
                projectId = s.projectId,
                name = "Flattened Image",
                type = LayerType.PAINT,
                orderIndex = 0,
                rasterAssetPath = path,
            )
            commitLayers(listOf(flatLayer), "Flatten Image", selectId = id)
        }
    }

    // --- Undo / Redo / History Jump ---

    fun undo() {
        val s = _uiState.value
        val prev = s.history.lastOrNull { it.stepIndex < s.currentStepIndex } ?: return
        jumpToHistory(prev.stepIndex)
    }

    fun redo() {
        val s = _uiState.value
        val next = s.history.firstOrNull { it.stepIndex > s.currentStepIndex } ?: return
        jumpToHistory(next.stepIndex)
    }

    fun jumpToHistory(stepIndex: Int) {
        val s = _uiState.value
        val entry = s.history.firstOrNull { it.stepIndex == stepIndex } ?: return
        val restoredLayers = LayerModel.deserializeList(entry.snapshotJson).sortedBy { it.orderIndex }
        val newSel = restoredLayers.firstOrNull { it.id == s.selectedLayerId }?.id
            ?: restoredLayers.lastOrNull()?.id

        _uiState.update {
            it.copy(
                layers = restoredLayers,
                selectedLayerId = newSel,
                currentStepIndex = stepIndex,
            )
        }
        viewModelScope.launch {
            repository.restoreLayersOnly(s.projectId, restoredLayers)
        }
        scheduleRender(saveThumb = true)
    }

    // --- Command Palette & Export ---

    fun setCommandPaletteOpen(open: Boolean) {
        _uiState.update { it.copy(isCommandPaletteOpen = open, commandQuery = if (!open) "" else it.commandQuery) }
    }

    fun updateCommandQuery(q: String) {
        _uiState.update { it.copy(commandQuery = q) }
    }

    fun openExportSheet() {
        _uiState.update { it.copy(isExportSheetOpen = true, lastExportUri = null) }
    }

    fun closeExportSheet() {
        _uiState.update { it.copy(isExportSheetOpen = false) }
    }

    fun setExportFormat(format: ExportFormat) = _uiState.update { it.copy(exportFormat = format) }
    fun setExportQuality(quality: Int) = _uiState.update { it.copy(exportQuality = quality.coerceIn(50, 100)) }
    fun setExportResolution(res: ExportResolution) = _uiState.update { it.copy(exportResolution = res) }

    fun exportComposite() {
        val s = _uiState.value
        if (s.isExporting) return
        _uiState.update { it.copy(isExporting = true) }

        viewModelScope.launch {
            runCatching {
                val uri = withContext(Dispatchers.Default) {
                    val bmp = compositor.renderComposite(
                        canvasWidth = s.canvasWidth,
                        canvasHeight = s.canvasHeight,
                        layers = s.layers,
                        maxLongEdge = s.exportResolution.maxLongEdge,
                        isExport = true,
                    )
                    val savedUri = compositor.exportToMediaStore(
                        bitmap = bmp,
                        title = s.projectTitle,
                        format = s.exportFormat,
                        quality = s.exportQuality,
                    )
                    bmp.recycle()
                    savedUri
                }
                repository.markExported(s.projectId)
                prefs.setExportDefaults(s.exportFormat, s.exportQuality)
                uri
            }.onSuccess { uri ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        isExportSheetOpen = false,
                        lastExportUri = uri,
                        snackMessage = "Saved to Pictures/PictureShop",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        snackMessage = err.message ?: "Export failed",
                    )
                }
            }
        }
    }

    fun clearSnackMessage() = _uiState.update { it.copy(snackMessage = null) }

    private fun updateLayerAndCommit(
        layerId: String,
        label: String,
        transform: (LayerModel) -> LayerModel,
    ) {
        val s = _uiState.value
        val updated = s.layers.map { if (it.id == layerId) transform(it) else it }
        commitLayers(updated, label, selectId = layerId)
    }

    private fun commitLayers(
        newLayers: List<LayerModel>,
        label: String,
        selectId: String? = null,
    ) {
        val s = _uiState.value
        val step = nextStepCounter++
        val sorted = newLayers.sortedBy { it.orderIndex }
        val finalSel = selectId?.takeIf { id -> sorted.any { it.id == id } } ?: sorted.lastOrNull()?.id

        _uiState.update {
            it.copy(
                layers = sorted,
                selectedLayerId = finalSel,
                currentStepIndex = step,
            )
        }
        viewModelScope.launch {
            val updatedHistory = repository.commitSnapshot(
                projectId = s.projectId,
                label = label,
                layers = sorted,
                currentStepIndex = s.currentStepIndex,
                newStepIndex = step,
            )
            _uiState.update { it.copy(history = updatedHistory) }
        }
        scheduleRender(saveThumb = true)
    }

    private fun scheduleRender(saveThumb: Boolean, fast: Boolean = false) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            val s = _uiState.value
            if (s.projectId.isBlank() || s.layers.isEmpty()) return@launch
            val edge = if (fast) 720 else ProjectAssetStorage.MAX_PREVIEW_EDGE
            val rendered = withContext(Dispatchers.Default) {
                compositor.renderComposite(
                    canvasWidth = s.canvasWidth,
                    canvasHeight = s.canvasHeight,
                    layers = s.layers,
                    maxLongEdge = edge,
                )
            }
            val hist = if (!fast) {
                withContext(Dispatchers.Default) { compositor.computeHistogram(rendered) }
            } else {
                s.histogram
            }
            _uiState.update { it.copy(previewBitmap = rendered, histogram = hist) }

            if (saveThumb) {
                withContext(Dispatchers.IO) {
                    val thumbPath = storage.writeThumbnail(s.projectId, rendered)
                    repository.updateThumbnailPath(s.projectId, thumbPath)
                }
            }
        }
    }
}
