package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
    val backgroundColor: Int,
    val lastTool: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isExported: Boolean = false,
)

@Entity(
    tableName = "layers",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("projectId")],
)
data class LayerEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val layerType: String,
    val orderIndex: Int,
    val isVisible: Boolean,
    val isLocked: Boolean,
    val isClipped: Boolean,
    val opacity: Float,
    val blendMode: String,
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float,
    val rotation: Float,
    val maskEnabled: Boolean,
    val maskInverted: Boolean,
    val maskShape: String,
    val maskFeather: Float,
    val rasterAssetPath: String?, // Nullable pointer to immutable layer_<id>_v<step>.png or source preview
    val maskAssetPath: String?,   // Nullable pointer to immutable mask_<id>_v<step>.png
    val paramsJson: String,       // Lightweight typed JSON (< 4 KB)
)

@Entity(
    tableName = "history_entries",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("projectId")],
)
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val label: String,
    val stepIndex: Int,
    val snapshotJson: String,
    val timestamp: Long,
)

@Entity(tableName = "custom_presets")
data class CustomPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val payloadJson: String,
    val createdAt: Long,
)
