package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class ProjectWithLayerCount(
    val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
    val backgroundColor: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val isExported: Boolean,
    val layerCount: Int,
)

@Dao
interface PictureShopDao {
    @Query(
        """
        SELECT p.id, p.title, p.width, p.height, p.thumbnailPath, p.backgroundColor,
               p.createdAt, p.updatedAt, p.isExported,
               (SELECT COUNT(*) FROM layers l WHERE l.projectId = p.id) AS layerCount
        FROM projects p
        ORDER BY p.updatedAt DESC
        """
    )
    fun observeProjects(): Flow<List<ProjectWithLayerCount>>

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun getProjectCount(): Int

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProject(projectId: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Query("UPDATE projects SET title = :title, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: String, title: String, updatedAt: Long)

    @Query("UPDATE projects SET thumbnailPath = :path, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateThumbnail(projectId: String, path: String, updatedAt: Long)

    @Query("UPDATE projects SET isExported = 1, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun markExported(projectId: String, updatedAt: Long)

    @Query("UPDATE projects SET width = :width, height = :height, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateDimensions(projectId: String, width: Int, height: Int, updatedAt: Long)

    @Query("SELECT * FROM layers WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getLayersForProject(projectId: String): List<LayerEntity>

    @Query("SELECT * FROM layers WHERE projectId = :projectId ORDER BY orderIndex ASC")
    fun observeLayers(projectId: String): Flow<List<LayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLayers(layers: List<LayerEntity>)

    @Query("DELETE FROM layers WHERE projectId = :projectId")
    suspend fun deleteLayersForProject(projectId: String)

    @Transaction
    suspend fun replaceLayers(projectId: String, layers: List<LayerEntity>, updatedAt: Long) {
        deleteLayersForProject(projectId)
        if (layers.isNotEmpty()) upsertLayers(layers)
        touchProject(projectId, updatedAt)
    }

    @Query("UPDATE projects SET updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun touchProject(projectId: String, updatedAt: Long)

    @Query("SELECT * FROM history_entries WHERE projectId = :projectId ORDER BY stepIndex ASC")
    suspend fun getHistory(projectId: String): List<HistoryEntryEntity>

    @Query("SELECT * FROM history_entries WHERE projectId = :projectId ORDER BY stepIndex ASC")
    fun observeHistory(projectId: String): Flow<List<HistoryEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: HistoryEntryEntity): Long

    @Query("DELETE FROM history_entries WHERE projectId = :projectId AND stepIndex > :maxStepIndex")
    suspend fun deleteHistoryAfterStep(projectId: String, maxStepIndex: Int)

    @Query("DELETE FROM history_entries WHERE projectId = :projectId AND stepIndex < :minStepIndex")
    suspend fun deleteHistoryBeforeStep(projectId: String, minStepIndex: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: CustomPresetEntity)

    @Query("SELECT * FROM custom_presets ORDER BY createdAt DESC")
    fun observePresets(): Flow<List<CustomPresetEntity>>
}
