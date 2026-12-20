package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import android.webkit.MimeTypeMap
import androidx.annotation.DrawableRes
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportedImageAssets(
    val originalPath: String,
    val previewPath: String,
    val width: Int,
    val height: Int,
)

/**
 * Manages app-internal binary files for offline PictureShop projects:
 * - original.<ext> (verbatim copy so offline Original exports survive URI permission expiry)
 * - preview_source.jpg (<=1600px working copy for smooth editing)
 * - layer_<id>_v<step>.png & mask_<id>_v<step>.png (immutable versioned buffers for reliable Undo/Redo)
 * - thumb.jpg (fast gallery thumbnail)
 */
class ProjectAssetStorage(private val context: Context) {
    private val projectsRoot = File(context.filesDir, "projects").apply { mkdirs() }

    private val bitmapCache = object : LruCache<String, Bitmap>(32 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    fun projectDir(projectId: String): File = File(projectsRoot, projectId).apply { mkdirs() }

    fun importFromUri(projectId: String, uri: Uri): ImportedImageAssets {
        val dir = projectDir(projectId)
        val mime = context.contentResolver.getType(uri)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()
            ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
        val origFile = File(dir, "original.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(origFile).use { output -> input.copyTo(output) }
        } ?: error("Unable to open selected image")

        return createPreviewFromOriginal(projectId, origFile)
    }

    fun importFromDrawable(projectId: String, @DrawableRes resId: Int): ImportedImageAssets {
        val dir = projectDir(projectId)
        val origFile = File(dir, "original.jpg")
        val bmp = BitmapFactory.decodeResource(context.resources, resId)
            ?: error("Unable to decode starter drawable")
        FileOutputStream(origFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }
        val result = createPreviewFromOriginal(projectId, origFile)
        bmp.recycle()
        return result
    }

    private fun createPreviewFromOriginal(projectId: String, origFile: File): ImportedImageAssets {
        val dir = projectDir(projectId)
        val previewFile = File(dir, "preview_source.jpg")
        val decoded = decodeSampledBitmap(origFile.absolutePath, MAX_PREVIEW_EDGE)
            ?: error("Unable to decode image preview")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(origFile.absolutePath, bounds)
        val rot = readExifRotation(origFile.absolutePath)
        val origW = if (rot == 90 || rot == 270) bounds.outHeight else bounds.outWidth
        val origH = if (rot == 90 || rot == 270) bounds.outWidth else bounds.outHeight

        FileOutputStream(previewFile).use { out ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        bitmapCache.put(previewFile.absolutePath, decoded)

        return ImportedImageAssets(
            originalPath = origFile.absolutePath,
            previewPath = previewFile.absolutePath,
            width = origW.coerceAtLeast(1),
            height = origH.coerceAtLeast(1),
        )
    }

    /**
     * Writes an immutable versioned raster file (`layer_<id>_v<step>.png`) or mask file (`mask_<id>_v<step>.png`)
     * so History snapshots never collide or get overwritten on subsequent strokes.
     */
    fun writeVersionedAsset(
        projectId: String,
        layerId: String,
        stepTag: String,
        isMask: Boolean,
        bitmap: Bitmap,
    ): String {
        val prefix = if (isMask) "mask" else "layer"
        val fileName = "${prefix}_${layerId}_v${stepTag}_${UUID.randomUUID().toString().take(4)}.png"
        val file = File(projectDir(projectId), fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmapCache.put(file.absolutePath, bitmap.copy(Bitmap.Config.ARGB_8888, false))
        return file.absolutePath
    }

    fun writeThumbnail(projectId: String, bitmap: Bitmap): String {
        val file = File(projectDir(projectId), "thumb.jpg")
        val maxSide = 480f
        val ratio = minOf(maxSide / bitmap.width.coerceAtLeast(1), maxSide / bitmap.height.coerceAtLeast(1), 1f)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        if (scaled !== bitmap) scaled.recycle()
        return file.absolutePath
    }

    fun copyProjectAssets(sourceProjectId: String, targetProjectId: String): Map<String, String> {
        val srcDir = projectDir(sourceProjectId)
        val dstDir = projectDir(targetProjectId)
        val mapping = mutableMapOf<String, String>()
        srcDir.listFiles()?.forEach { file ->
            if (file.isFile) {
                val dst = File(dstDir, file.name)
                file.copyTo(dst, overwrite = true)
                mapping[file.absolutePath] = dst.absolutePath
            }
        }
        return mapping
    }

    fun loadCachedBitmap(path: String?, maxLongEdge: Int = MAX_PREVIEW_EDGE): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        val cached = bitmapCache.get(path)
        if (cached != null && !cached.isRecycled) return cached
        val decoded = decodeSampledBitmap(path, maxLongEdge) ?: return null
        bitmapCache.put(path, decoded)
        return decoded
    }

    /**
     * Decodes original.<ext> offline for export with a safe 4096px long-edge cap
     * so 48MP-50MP phone shots never cause OutOfMemoryError on mid-range devices.
     */
    fun decodeForExport(path: String?, maxLongEdge: Int = MAX_EXPORT_EDGE): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return decodeSampledBitmap(path, maxLongEdge.coerceAtMost(MAX_EXPORT_EDGE))
    }

    fun decodeSampledBitmap(path: String, maxLongEdge: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sample > maxLongEdge * 2) {
                sample *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bmp = BitmapFactory.decodeFile(path, opts) ?: return null

            val rotation = readExifRotation(path)
            if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                if (rotated !== bmp) bmp.recycle()
                bmp = rotated
            }

            val curMax = maxOf(bmp.width, bmp.height)
            if (curMax > maxLongEdge) {
                val scale = maxLongEdge.toFloat() / curMax.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
                if (scaled !== bmp) bmp.recycle()
                bmp = scaled
            }
            bmp
        }.getOrNull()
    }

    private fun readExifRotation(path: String): Int = runCatching {
        when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    /**
     * Reference-counted orphan garbage collector: deletes unreferenced versioned
     * `_v<step>.png` files inside a project directory after pruning or branching history.
     */
    fun pruneOrphanVersionedAssets(projectId: String, referencedPaths: Set<String>) {
        val dir = File(projectsRoot, projectId)
        if (!dir.exists()) return
        dir.listFiles()?.forEach { file ->
            val name = file.name
            val isVersioned = (name.startsWith("layer_") || name.startsWith("mask_")) && name.endsWith(".png")
            if (isVersioned && file.absolutePath !in referencedPaths) {
                bitmapCache.remove(file.absolutePath)
                runCatching { file.delete() }
            }
        }
    }

    fun deleteProjectAssets(projectId: String) {
        val dir = File(projectsRoot, projectId)
        if (dir.exists()) {
            dir.listFiles()?.forEach { bitmapCache.remove(it.absolutePath) }
            dir.deleteRecursively()
        }
    }

    companion object {
        const val MAX_PREVIEW_EDGE = 1600
        const val MAX_EXPORT_EDGE = 4096
    }
}
