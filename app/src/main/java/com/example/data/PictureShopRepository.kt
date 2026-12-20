package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.local.HistoryEntryEntity
import com.example.data.local.LayerEntity
import com.example.data.local.PictureShopDao
import com.example.data.local.ProjectEntity
import com.example.data.storage.ProjectAssetStorage
import com.example.model.AdjustmentParams
import com.example.model.FilterKind
import com.example.model.FilterParams
import com.example.model.HistoryEntryModel
import com.example.model.LayerBlendMode
import com.example.model.LayerModel
import com.example.model.LayerParams
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.ProjectSummary
import com.example.model.ShapeKind
import com.example.model.ShapeParams
import com.example.model.TextAlignOption
import com.example.model.TextParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class PictureShopRepository(
    private val context: Context,
    private val dao: PictureShopDao,
    val storage: ProjectAssetStorage,
) {
    val projects: Flow<List<ProjectSummary>> = dao.observeProjects().map { list ->
        list.map {
            ProjectSummary(
                id = it.id,
                title = it.title,
                width = it.width,
                height = it.height,
                thumbnailPath = it.thumbnailPath,
                backgroundColor = it.backgroundColor,
                layerCount = it.layerCount,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt,
                isExported = it.isExported,
            )
        }
    }

    /**
     * Seeds 3 starter offline demo projects on first launch so the gallery immediately
     * showcases layered photo editing, masks, shapes, and adjustments.
     */
    suspend fun ensureStarterProjectsSeeded() = withContext(Dispatchers.IO) {
        if (dao.getProjectCount() > 0) return@withContext
        val now = System.currentTimeMillis()

        // 1. Brutalist Courtyard — photo + warm contrast adjustment + subtle editorial text
        seedDemo(
            title = "Courtyard Study",
            resId = R.drawable.img_demo_architecture,
            timestamp = now - 60_000L * 18,
            extraLayers = { projectId ->
                listOf(
                    LayerModel(
                        id = UUID.randomUUID().toString().take(8),
                        projectId = projectId,
                        name = "Golden Contrast",
                        type = LayerType.ADJUSTMENT,
                        orderIndex = 1,
                        opacity = 0.85f,
                        params = LayerParams(
                            adjustment = AdjustmentParams(
                                exposure = 8f,
                                contrast = 18f,
                                shadows = 14f,
                                temperature = 12f,
                                vibrance = 16f,
                            ),
                            filter = FilterParams(FilterKind.VIGNETTE, 28f),
                        ),
                    ),
                    LayerModel(
                        id = UUID.randomUUID().toString().take(8),
                        projectId = projectId,
                        name = "Issue Tag",
                        type = LayerType.TEXT,
                        orderIndex = 2,
                        opacity = 0.92f,
                        offsetY = -0.34f,
                        params = LayerParams(
                            text = TextParams(
                                text = "SOLSTICE",
                                fontSize = 56f,
                                fontWeight = 700,
                                align = TextAlignOption.CENTER,
                                color = 0xFFF5F5F7.toInt(),
                            )
                        ),
                    ),
                )
            },
        )

        // 2. Nordic Coast — photo + matte fade adjustment + masked translucent frame
        seedDemo(
            title = "Blue Hour Coast",
            resId = R.drawable.img_demo_coastal,
            timestamp = now - 60_000L * 140,
            extraLayers = { projectId ->
                listOf(
                    LayerModel(
                        id = UUID.randomUUID().toString().take(8),
                        projectId = projectId,
                        name = "Nordic Matte",
                        type = LayerType.ADJUSTMENT,
                        orderIndex = 1,
                        opacity = 0.9f,
                        params = LayerParams(
                            adjustment = AdjustmentParams(
                                contrast = 10f,
                                highlights = -18f,
                                temperature = -10f,
                                saturation = -8f,
                            ),
                            filter = FilterParams(FilterKind.FADE_MATTE, 22f),
                        ),
                    ),
                    LayerModel(
                        id = UUID.randomUUID().toString().take(8),
                        projectId = projectId,
                        name = "Horizon Glow",
                        type = LayerType.SHAPE,
                        orderIndex = 2,
                        opacity = 0.28f,
                        blendMode = LayerBlendMode.SOFT_LIGHT,
                        maskEnabled = true,
                        maskShape = MaskShape.RADIAL_GRADIENT,
                        maskFeather = 0.6f,
                        params = LayerParams(
                            shape = ShapeParams(
                                kind = ShapeKind.ELLIPSE,
                                fillColor = 0xFF38BDF8.toInt(),
                                widthFraction = 0.72f,
                                heightFraction = 0.50f,
                            )
                        ),
                    ),
                )
            },
        )

        // 3. Rangefinder Still Life — photo + soft warm film curve
        seedDemo(
            title = "Travertine & 35mm",
            resId = R.drawable.img_demo_portrait,
            timestamp = now - 60_000L * 420,
            extraLayers = { projectId ->
                listOf(
                    LayerModel(
                        id = UUID.randomUUID().toString().take(8),
                        projectId = projectId,
                        name = "Warm Film Curve",
                        type = LayerType.ADJUSTMENT,
                        orderIndex = 1,
                        opacity = 0.88f,
                        params = LayerParams(
                            adjustment = AdjustmentParams(
                                exposure = 6f,
                                contrast = 14f,
                                temperature = 8f,
                                curveRgb = listOf(0.03f, 0.24f, 0.52f, 0.77f, 0.97f),
                            ),
                            filter = FilterParams(FilterKind.GRAIN, 18f),
                        ),
                    ),
                )
            },
        )
    }

    private suspend fun seedDemo(
        title: String,
        resId: Int,
        timestamp: Long,
        extraLayers: (String) -> List<LayerModel>,
    ) {
        val projectId = UUID.randomUUID().toString().take(12)
        val assets = storage.importFromDrawable(projectId, resId)
        val baseLayer = LayerModel(
            id = UUID.randomUUID().toString().take(8),
            projectId = projectId,
            name = "Background Photo",
            type = LayerType.IMAGE,
            orderIndex = 0,
            rasterAssetPath = assets.previewPath,
            params = LayerParams(originalSourcePath = assets.originalPath),
        )
        val layers = listOf(baseLayer) + extraLayers(projectId)
        val thumb = storage.loadCachedBitmap(assets.previewPath, 480)
        val thumbPath = thumb?.let { storage.writeThumbnail(projectId, it) }

        dao.upsertProject(
            ProjectEntity(
                id = projectId,
                title = title,
                width = assets.width,
                height = assets.height,
                thumbnailPath = thumbPath,
                backgroundColor = 0xFF111113.toInt(),
                lastTool = "TRANSFORM",
                createdAt = timestamp,
                updatedAt = timestamp,
                isExported = false,
            )
        )
        dao.upsertLayers(layers.map { it.toEntity() })
        dao.insertHistory(
            HistoryEntryEntity(
                projectId = projectId,
                label = "Initial Canvas",
                stepIndex = 0,
                snapshotJson = LayerModel.serializeList(layers),
                timestamp = timestamp,
            )
        )
    }

    suspend fun importImageProject(uri: Uri, title: String = "Untitled Edit"): String =
        withContext(Dispatchers.IO) {
            val projectId = UUID.randomUUID().toString().take(12)
            val assets = storage.importFromUri(projectId, uri)
            val now = System.currentTimeMillis()
            val baseLayer = LayerModel(
                id = UUID.randomUUID().toString().take(8),
                projectId = projectId,
                name = "Photo",
                type = LayerType.IMAGE,
                orderIndex = 0,
                rasterAssetPath = assets.previewPath,
                params = LayerParams(originalSourcePath = assets.originalPath),
            )
            val thumbBmp = storage.loadCachedBitmap(assets.previewPath, 480)
            val thumbPath = thumbBmp?.let { storage.writeThumbnail(projectId, it) }

            dao.upsertProject(
                ProjectEntity(
                    id = projectId,
                    title = title,
                    width = assets.width,
                    height = assets.height,
                    thumbnailPath = thumbPath,
                    backgroundColor = 0xFF111113.toInt(),
                    lastTool = "TRANSFORM",
                    createdAt = now,
                    updatedAt = now,
                )
            )
            dao.upsertLayers(listOf(baseLayer.toEntity()))
            dao.insertHistory(
                HistoryEntryEntity(
                    projectId = projectId,
                    label = "Import Photo",
                    stepIndex = 0,
                    snapshotJson = LayerModel.serializeList(listOf(baseLayer)),
                    timestamp = now,
                )
            )
            projectId
        }

    suspend fun createBlankProject(
        title: String,
        width: Int,
        height: Int,
        backgroundColor: Int = 0xFF1A1A1E.toInt(),
    ): String = withContext(Dispatchers.IO) {
        val projectId = UUID.randomUUID().toString().take(12)
        val now = System.currentTimeMillis()
        val baseLayer = LayerModel(
            id = UUID.randomUUID().toString().take(8),
            projectId = projectId,
            name = "Canvas Fill",
            type = LayerType.PAINT,
            orderIndex = 0,
            params = LayerParams(solidFillColor = backgroundColor),
        )
        dao.upsertProject(
            ProjectEntity(
                id = projectId,
                title = title,
                width = width,
                height = height,
                thumbnailPath = null,
                backgroundColor = backgroundColor,
                lastTool = "BRUSH",
                createdAt = now,
                updatedAt = now,
            )
        )
        dao.upsertLayers(listOf(baseLayer.toEntity()))
        dao.insertHistory(
            HistoryEntryEntity(
                projectId = projectId,
                label = "New Canvas",
                stepIndex = 0,
                snapshotJson = LayerModel.serializeList(listOf(baseLayer)),
                timestamp = now,
            )
        )
        projectId
    }

    suspend fun getProject(projectId: String): ProjectEntity? = withContext(Dispatchers.IO) {
        dao.getProject(projectId)
    }

    suspend fun getLayers(projectId: String): List<LayerModel> = withContext(Dispatchers.IO) {
        dao.getLayersForProject(projectId).map { it.toModel() }
    }

    suspend fun getHistory(projectId: String): List<HistoryEntryModel> = withContext(Dispatchers.IO) {
        dao.getHistory(projectId).map {
            HistoryEntryModel(
                id = it.id,
                projectId = it.projectId,
                label = it.label,
                stepIndex = it.stepIndex,
                snapshotJson = it.snapshotJson,
                timestamp = it.timestamp,
            )
        }
    }

    /**
     * Persists a new history snapshot (pruning forward redo branch if branching from earlier step),
     * caps history to 40 steps, persists active layer metadata, and runs orphan asset GC.
     */
    suspend fun commitSnapshot(
        projectId: String,
        label: String,
        layers: List<LayerModel>,
        currentStepIndex: Int,
        newStepIndex: Int,
    ): List<HistoryEntryModel> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.deleteHistoryAfterStep(projectId, currentStepIndex)
        dao.insertHistory(
            HistoryEntryEntity(
                projectId = projectId,
                label = label,
                stepIndex = newStepIndex,
                snapshotJson = LayerModel.serializeList(layers),
                timestamp = now,
            )
        )
        val minAllowed = (newStepIndex - MAX_HISTORY_STEPS + 1).coerceAtLeast(0)
        if (minAllowed > 0) {
            dao.deleteHistoryBeforeStep(projectId, minAllowed)
        }
        dao.replaceLayers(projectId, layers.map { it.toEntity() }, now)

        val remainingHistory = dao.getHistory(projectId)
        val referencedAssets = collectReferencedAssetPaths(layers, remainingHistory)
        storage.pruneOrphanVersionedAssets(projectId, referencedAssets)

        remainingHistory.map {
            HistoryEntryModel(
                id = it.id,
                projectId = it.projectId,
                label = it.label,
                stepIndex = it.stepIndex,
                snapshotJson = it.snapshotJson,
                timestamp = it.timestamp,
            )
        }
    }

    suspend fun restoreLayersOnly(projectId: String, layers: List<LayerModel>) =
        withContext(Dispatchers.IO) {
            dao.replaceLayers(projectId, layers.map { it.toEntity() }, System.currentTimeMillis())
        }

    suspend fun updateThumbnailPath(projectId: String, path: String) = withContext(Dispatchers.IO) {
        dao.updateThumbnail(projectId, path, System.currentTimeMillis())
    }

    suspend fun markExported(projectId: String) = withContext(Dispatchers.IO) {
        dao.markExported(projectId, System.currentTimeMillis())
    }

    suspend fun renameProject(projectId: String, title: String) = withContext(Dispatchers.IO) {
        dao.renameProject(projectId, title.trim().ifEmpty { "Untitled" }, System.currentTimeMillis())
    }

    suspend fun duplicateProject(projectId: String): String? = withContext(Dispatchers.IO) {
        val original = dao.getProject(projectId) ?: return@withContext null
        val layers = dao.getLayersForProject(projectId)
        val newId = UUID.randomUUID().toString().take(12)
        val assetMap = storage.copyProjectAssets(projectId, newId)
        val now = System.currentTimeMillis()
        dao.upsertProject(
            original.copy(
                id = newId,
                title = "${original.title} Copy",
                thumbnailPath = original.thumbnailPath?.let { assetMap[it] ?: it },
                createdAt = now,
                updatedAt = now,
                isExported = false,
            )
        )
        val copiedLayers = layers.map { entity ->
            val model = entity.toModel()
            val mappedOrig = model.params.originalSourcePath?.let { assetMap[it] ?: it }
            entity.copy(
                id = UUID.randomUUID().toString().take(8),
                projectId = newId,
                rasterAssetPath = entity.rasterAssetPath?.let { assetMap[it] ?: it },
                maskAssetPath = entity.maskAssetPath?.let { assetMap[it] ?: it },
                paramsJson = model.params.copy(originalSourcePath = mappedOrig).toJson(),
            )
        }
        dao.upsertLayers(copiedLayers)
        dao.insertHistory(
            HistoryEntryEntity(
                projectId = newId,
                label = "Duplicated Project",
                stepIndex = 0,
                snapshotJson = LayerModel.serializeList(copiedLayers.map { it.toModel() }),
                timestamp = now,
            )
        )
        newId
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        dao.deleteProjectById(projectId)
        storage.deleteProjectAssets(projectId)
    }

    private fun collectReferencedAssetPaths(
        currentLayers: List<LayerModel>,
        history: List<HistoryEntryEntity>,
    ): Set<String> {
        val refs = mutableSetOf<String>()
        currentLayers.forEach { l ->
            l.rasterAssetPath?.let { refs.add(it) }
            l.maskAssetPath?.let { refs.add(it) }
        }
        history.forEach { entry ->
            LayerModel.deserializeList(entry.snapshotJson).forEach { l ->
                l.rasterAssetPath?.let { refs.add(it) }
                l.maskAssetPath?.let { refs.add(it) }
            }
        }
        return refs
    }

    companion object {
        const val MAX_HISTORY_STEPS = 40
    }
}

private fun LayerModel.toEntity(): LayerEntity = LayerEntity(
    id = id,
    projectId = projectId,
    name = name,
    layerType = type.name,
    orderIndex = orderIndex,
    isVisible = isVisible,
    isLocked = isLocked,
    isClipped = isClipped,
    opacity = opacity,
    blendMode = blendMode.name,
    offsetX = offsetX,
    offsetY = offsetY,
    scale = scale,
    rotation = rotation,
    maskEnabled = maskEnabled,
    maskInverted = maskInverted,
    maskShape = maskShape.name,
    maskFeather = maskFeather,
    rasterAssetPath = rasterAssetPath,
    maskAssetPath = maskAssetPath,
    paramsJson = params.toJson(),
)

private fun LayerEntity.toModel(): LayerModel = LayerModel(
    id = id,
    projectId = projectId,
    name = name,
    type = runCatching { LayerType.valueOf(layerType) }.getOrDefault(LayerType.PAINT),
    orderIndex = orderIndex,
    isVisible = isVisible,
    isLocked = isLocked,
    isClipped = isClipped,
    opacity = opacity,
    blendMode = runCatching { LayerBlendMode.valueOf(blendMode) }.getOrDefault(LayerBlendMode.NORMAL),
    offsetX = offsetX,
    offsetY = offsetY,
    scale = scale,
    rotation = rotation,
    maskEnabled = maskEnabled,
    maskInverted = maskInverted,
    maskShape = runCatching { MaskShape.valueOf(maskShape) }.getOrDefault(MaskShape.NONE),
    maskFeather = maskFeather,
    rasterAssetPath = rasterAssetPath,
    maskAssetPath = maskAssetPath,
    params = LayerParams.fromJson(paramsJson),
)
