package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.storage.ProjectAssetStorage
import com.example.model.AdjustmentParams
import com.example.model.ExportFormat
import com.example.model.FilterKind
import com.example.model.FilterParams
import com.example.model.LayerModel
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.ShapeKind
import com.example.model.TextAlignOption
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class HistogramData(
    val red: FloatArray = FloatArray(64),
    val green: FloatArray = FloatArray(64),
    val blue: FloatArray = FloatArray(64),
)

data class StrokePoint(val nx: Float, val ny: Float) // normalized 0..1 on canvas

/**
 * Unified Deterministic Bottom-Up Layer Compositor shared by both live preview
 * (<= 1600px working resolution) and full-resolution MediaStore export (<= 4096px).
 * Uses native API 29+ android.graphics.BlendMode and deterministic 256-entry RGB LUTs.
 */
class DeterministicCompositor(
    private val context: Context,
    private val storage: ProjectAssetStorage,
) {
    private val interTypeface: Typeface by lazy {
        ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.SANS_SERIF
    }

    fun renderComposite(
        canvasWidth: Int,
        canvasHeight: Int,
        layers: List<LayerModel>,
        maxLongEdge: Int,
        isExport: Boolean = false,
        showBaseOnly: Boolean = false,
        backgroundColor: Int = Color.TRANSPARENT,
    ): Bitmap {
        val ratio = minOf(
            maxLongEdge.toFloat() / max(canvasWidth, 1).toFloat(),
            maxLongEdge.toFloat() / max(canvasHeight, 1).toFloat(),
            if (isExport) 1f else 1f,
        ).coerceAtMost(1f)
        val outW = (canvasWidth * ratio).roundToInt().coerceAtLeast(1)
        val outH = (canvasHeight * ratio).roundToInt().coerceAtLeast(1)

        val composite = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val compCanvas = Canvas(composite)
        if (Color.alpha(backgroundColor) > 0) {
            compCanvas.drawColor(backgroundColor)
        }

        val ordered = if (showBaseOnly) {
            layers.sortedBy { it.orderIndex }.take(1)
        } else {
            layers.sortedBy { it.orderIndex }
        }

        var lastNonAdjustmentBitmap: Bitmap? = null

        for (layer in ordered) {
            if (!layer.isVisible || layer.opacity <= 0.001f) continue

            if (layer.type == LayerType.ADJUSTMENT) {
                val adj = layer.params.adjustment
                val flt = layer.params.filter
                if (!adj.hasChanges() && !flt.hasChanges()) continue

                if (layer.isClipped && lastNonAdjustmentBitmap != null) {
                    // Apply adjustment solely to the underlying layer buffer
                    val adjusted = applyAdjustmentsAndFilters(lastNonAdjustmentBitmap.copy(Bitmap.Config.ARGB_8888, true), adj, flt)
                    if (layer.maskEnabled) {
                        applyMaskInPlace(adjusted, layer, outW, outH)
                    }
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
                        blendMode = layer.blendMode.androidMode
                    }
                    compCanvas.drawBitmap(adjusted, 0f, 0f, p)
                    adjusted.recycle()
                } else {
                    // True Adjustment Layer: processes the entire accumulated composite below
                    val copy = composite.copy(Bitmap.Config.ARGB_8888, true)
                    val adjusted = applyAdjustmentsAndFilters(copy, adj, flt)
                    if (layer.maskEnabled) {
                        applyMaskInPlace(adjusted, layer, outW, outH)
                    }
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
                        blendMode = layer.blendMode.androidMode
                    }
                    if (!layer.maskEnabled && layer.opacity >= 0.999f && layer.blendMode.androidMode == BlendMode.SRC_OVER) {
                        compCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                    }
                    compCanvas.drawBitmap(adjusted, 0f, 0f, p)
                    adjusted.recycle()
                }
            } else {
                val layerBmp = renderStandardLayer(layer, outW, outH, isExport)
                if (layer.params.adjustment.hasChanges() || layer.params.filter.hasChanges()) {
                    applyAdjustmentsAndFilters(layerBmp, layer.params.adjustment, layer.params.filter)
                }
                if (layer.maskEnabled) {
                    applyMaskInPlace(layerBmp, layer, outW, outH)
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
                    blendMode = layer.blendMode.androidMode
                }
                compCanvas.drawBitmap(layerBmp, 0f, 0f, paint)
                lastNonAdjustmentBitmap?.recycle()
                lastNonAdjustmentBitmap = layerBmp
            }
        }

        lastNonAdjustmentBitmap?.recycle()
        return composite
    }

    private fun renderStandardLayer(layer: LayerModel, outW: Int, outH: Int, isExport: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cx = outW * 0.5f + layer.offsetX * outW
        val cy = outH * 0.5f + layer.offsetY * outH
        val sx = layer.scale * if (layer.params.flipHorizontal) -1f else 1f
        val sy = layer.scale * if (layer.params.flipVertical) -1f else 1f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotation)
        canvas.scale(sx, sy)
        canvas.translate(-outW * 0.5f, -outH * 0.5f)

        when (layer.type) {
            LayerType.IMAGE -> {
                val sourcePath = if (isExport && !layer.params.originalSourcePath.isNullOrBlank()) {
                    layer.params.originalSourcePath
                } else {
                    layer.rasterAssetPath
                }
                val src = if (isExport) {
                    storage.decodeForExport(sourcePath, max(outW, outH).coerceAtMost(ProjectAssetStorage.MAX_EXPORT_EDGE))
                } else {
                    storage.loadCachedBitmap(sourcePath, max(outW, outH))
                }
                if (src != null) {
                    val cl = layer.params.cropLeft.coerceIn(0f, 0.9f)
                    val ct = layer.params.cropTop.coerceIn(0f, 0.9f)
                    val cr = layer.params.cropRight.coerceIn(cl + 0.1f, 1f)
                    val cb = layer.params.cropBottom.coerceIn(ct + 0.1f, 1f)
                    val srcRect = android.graphics.Rect(
                        (src.width * cl).roundToInt(),
                        (src.height * ct).roundToInt(),
                        (src.width * cr).roundToInt(),
                        (src.height * cb).roundToInt(),
                    )
                    // Aspect-fill into canvas
                    val srcW = srcRect.width().coerceAtLeast(1).toFloat()
                    val srcH = srcRect.height().coerceAtLeast(1).toFloat()
                    val fillScale = max(outW / srcW, outH / srcH)
                    val drawW = srcW * fillScale
                    val drawH = srcH * fillScale
                    val left = (outW - drawW) * 0.5f
                    val top = (outH - drawH) * 0.5f
                    val dstRect = RectF(left, top, left + drawW, top + drawH)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(src, srcRect, dstRect, paint)
                    if (isExport) src.recycle()
                }
            }

            LayerType.PAINT -> {
                layer.params.solidFillColor?.let { fill ->
                    canvas.drawColor(fill)
                }
                val src = if (isExport) {
                    storage.decodeForExport(layer.rasterAssetPath, max(outW, outH))
                } else {
                    storage.loadCachedBitmap(layer.rasterAssetPath, max(outW, outH))
                }
                if (src != null) {
                    val dst = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
                    canvas.drawBitmap(src, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    if (isExport) src.recycle()
                }
            }

            LayerType.SHAPE -> {
                drawShape(canvas, layer, outW.toFloat(), outH.toFloat())
            }

            LayerType.TEXT -> {
                drawText(canvas, layer, outW.toFloat(), outH.toFloat())
            }

            LayerType.ADJUSTMENT -> Unit
        }

        canvas.restore()
        return bmp
    }

    private fun drawShape(canvas: Canvas, layer: LayerModel, w: Float, h: Float) {
        val sp = layer.params.shape
        val shapeW = w * sp.widthFraction.coerceIn(0.08f, 1.5f)
        val shapeH = h * sp.heightFraction.coerceIn(0.08f, 1.5f)
        val rect = RectF(
            (w - shapeW) * 0.5f,
            (h - shapeH) * 0.5f,
            (w + shapeW) * 0.5f,
            (h + shapeH) * 0.5f,
        )
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = sp.fillColor
        }
        val strokePx = sp.strokeWidth * (min(w, h) / 600f)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = sp.strokeColor
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        when (sp.kind) {
            ShapeKind.RECT -> {
                if (Color.alpha(sp.fillColor) > 0) canvas.drawRect(rect, fillPaint)
                if (strokePx > 0.5f) canvas.drawRect(rect, strokePaint)
            }
            ShapeKind.ROUNDED_RECT -> {
                val r = (sp.cornerRadius / 100f) * min(shapeW, shapeH) * 0.5f
                if (Color.alpha(sp.fillColor) > 0) canvas.drawRoundRect(rect, r, r, fillPaint)
                if (strokePx > 0.5f) canvas.drawRoundRect(rect, r, r, strokePaint)
            }
            ShapeKind.ELLIPSE -> {
                if (Color.alpha(sp.fillColor) > 0) canvas.drawOval(rect, fillPaint)
                if (strokePx > 0.5f) canvas.drawOval(rect, strokePaint)
            }
            ShapeKind.LINE -> {
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = sp.fillColor
                    strokeWidth = max(strokePx, min(w, h) * 0.015f)
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), linePaint)
            }
            ShapeKind.POLYGON -> {
                val path = createPolygonPath(rect.centerX(), rect.centerY(), min(shapeW, shapeH) * 0.5f, 6)
                if (Color.alpha(sp.fillColor) > 0) canvas.drawPath(path, fillPaint)
                if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
            }
            ShapeKind.STAR -> {
                val path = createStarPath(rect.centerX(), rect.centerY(), min(shapeW, shapeH) * 0.5f, min(shapeW, shapeH) * 0.22f, 5)
                if (Color.alpha(sp.fillColor) > 0) canvas.drawPath(path, fillPaint)
                if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
            }
        }
    }

    private fun drawText(canvas: Canvas, layer: LayerModel, w: Float, h: Float) {
        val tp = layer.params.text
        if (tp.text.isBlank()) return
        val scaledPx = tp.fontSize * (w / 420f)
        val weightTypeface = Typeface.create(interTypeface, tp.fontWeight.coerceIn(400, 700), false)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tp.color
            textSize = scaledPx
            typeface = weightTypeface
        }
        val alignment = when (tp.align) {
            TextAlignOption.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val boxW = (w * 0.88f).roundToInt().coerceAtLeast(16)
        val layout = StaticLayout.Builder
            .obtain(tp.text, 0, tp.text.length, textPaint, boxW)
            .setAlignment(alignment)
            .setIncludePad(false)
            .build()

        canvas.save()
        canvas.translate((w - boxW) * 0.5f, (h - layout.height) * 0.5f)
        layout.draw(canvas)
        canvas.restore()
    }

    /**
     * Applies layer mask using native BlendMode.DST_IN.
     * Respects separate `maskAssetPath` for BRUSH_STROKE masks and `maskInverted` for all modes.
     */
    private fun applyMaskInPlace(target: Bitmap, layer: LayerModel, outW: Int, outH: Int) {
        val maskBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val mc = Canvas(maskBmp)
        val feather = layer.maskFeather.coerceIn(0f, 1f)

        val insideColor = if (layer.maskInverted) Color.TRANSPARENT else Color.WHITE
        val outsideColor = if (layer.maskInverted) Color.WHITE else Color.TRANSPARENT

        when (layer.maskShape) {
            MaskShape.NONE -> {
                mc.drawColor(Color.WHITE)
            }
            MaskShape.RECT -> {
                mc.drawColor(outsideColor)
                val padX = outW * 0.14f
                val padY = outH * 0.14f
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = insideColor }
                mc.drawRoundRect(padX, padY, outW - padX, outH - padY, outW * 0.04f, outW * 0.04f, p)
                if (feather > 0.04f) {
                    val radius = (feather * min(outW, outH) * 0.08f).roundToInt().coerceIn(1, 36)
                    fastStackBlur(maskBmp, radius)
                }
            }
            MaskShape.ELLIPSE -> {
                mc.drawColor(outsideColor)
                val padX = outW * 0.12f
                val padY = outH * 0.12f
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = insideColor }
                mc.drawOval(padX, padY, outW - padX, outH - padY, p)
                if (feather > 0.04f) {
                    val radius = (feather * min(outW, outH) * 0.1f).roundToInt().coerceIn(1, 42)
                    fastStackBlur(maskBmp, radius)
                }
            }
            MaskShape.LINEAR_GRADIENT -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        outH * (0.25f - feather * 0.25f),
                        0f,
                        outH * (0.75f + feather * 0.25f),
                        intArrayOf(insideColor, outsideColor),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                mc.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), p)
            }
            MaskShape.RADIAL_GRADIENT -> {
                val maxR = min(outW, outH) * (0.42f + feather * 0.2f)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        outW * 0.5f,
                        outH * 0.5f,
                        maxR,
                        intArrayOf(insideColor, outsideColor),
                        floatArrayOf((0.6f - feather * 0.5f).coerceIn(0f, 0.9f), 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                mc.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), p)
            }
            MaskShape.BRUSH_STROKE -> {
                val src = storage.loadCachedBitmap(layer.maskAssetPath, max(outW, outH))
                if (src != null) {
                    val dst = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
                    mc.drawBitmap(src, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    if (layer.maskInverted) {
                        invertAlphaInPlace(maskBmp)
                    }
                } else {
                    mc.drawColor(if (layer.maskInverted) Color.TRANSPARENT else Color.WHITE)
                }
            }
        }

        val c = Canvas(target)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { blendMode = BlendMode.DST_IN }
        c.drawBitmap(maskBmp, 0f, 0f, maskPaint)
        maskBmp.recycle()
    }

    private fun invertAlphaInPlace(bmp: Bitmap) {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val a = 255 - Color.alpha(pixels[i])
            pixels[i] = Color.argb(a, 255, 255, 255)
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    /**
     * Applies adjustments (via fast 256-entry RGB + per-channel LUT) and live filters.
     */
    private fun applyAdjustmentsAndFilters(
        bitmap: Bitmap,
        adj: AdjustmentParams,
        flt: FilterParams,
    ): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val hasAdj = adj.hasChanges()
        val hasFlt = flt.hasChanges()
        if (!hasAdj && !hasFlt) return bitmap

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        if (hasAdj) {
            val lutRgb = buildCurveLut(adj.curveRgb)
            val lutR = buildCurveLut(adj.curveR)
            val lutG = buildCurveLut(adj.curveG)
            val lutB = buildCurveLut(adj.curveB)

            val expMult = 2.0.pow((adj.exposure / 55.0)).toFloat()
            val contrastFactor = ((100f + adj.contrast) / 100f).pow(1.4f)
            val blackPt = adj.levelsBlack * 2.55f * 0.65f
            val whitePt = (100f - (100f - adj.levelsWhite) * 0.65f) * 2.55f
            val lvlSpan = (whitePt - blackPt).coerceAtLeast(10f)
            val satFactor = (1f + adj.saturation / 100f).coerceIn(0f, 2.5f)
            val vibFactor = adj.vibrance / 100f
            val tempShift = adj.temperature * 0.45f
            val tintShift = adj.tint * 0.35f
            val hiShift = adj.highlights * 0.6f
            val shShift = adj.shadows * 0.6f
            val hueRad = adj.hue * (PI / 180.0).toFloat()
            val cosH = cos(hueRad)
            val sinH = sin(hueRad)

            for (i in pixels.indices) {
                val px = pixels[i]
                val a = (px ushr 24) and 0xFF
                if (a == 0) continue

                var r = ((px ushr 16) and 0xFF).toFloat()
                var g = ((px ushr 8) and 0xFF).toFloat()
                var b = (px and 0xFF).toFloat()

                // Exposure + Levels
                r = (r * expMult - blackPt) * (255f / lvlSpan)
                g = (g * expMult - blackPt) * (255f / lvlSpan)
                b = (b * expMult - blackPt) * (255f / lvlSpan)

                // Highlights & Shadows
                val lum = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f) / 255f
                val shadowWeight = (1f - lum) * (1f - lum)
                val highlightWeight = lum * lum
                val hsDelta = shShift * shadowWeight + hiShift * highlightWeight
                r += hsDelta
                g += hsDelta
                b += hsDelta

                // Contrast around mid-gray
                r = (r - 127.5f) * contrastFactor + 127.5f
                g = (g - 127.5f) * contrastFactor + 127.5f
                b = (b - 127.5f) * contrastFactor + 127.5f

                // Temperature & Tint
                r += tempShift
                g += tintShift
                b -= tempShift

                // Hue rotation (if non-zero)
                if (abs(adj.hue) > 0.5f) {
                    val rr = r * (0.299f + 0.701f * cosH + 0.168f * sinH) +
                        g * (0.587f - 0.587f * cosH + 0.330f * sinH) +
                        b * (0.114f - 0.114f * cosH - 0.497f * sinH)
                    val gg = r * (0.299f - 0.299f * cosH - 0.328f * sinH) +
                        g * (0.587f + 0.413f * cosH + 0.035f * sinH) +
                        b * (0.114f - 0.114f * cosH + 0.292f * sinH)
                    val bb = r * (0.299f - 0.300f * cosH + 1.250f * sinH) +
                        g * (0.587f - 0.588f * cosH - 1.050f * sinH) +
                        b * (0.114f + 0.886f * cosH - 0.203f * sinH)
                    r = rr; g = gg; b = bb
                }

                // B&W / Vibrance / Saturation
                val gray = 0.299f * r + 0.587f * g + 0.114f * b
                if (adj.blackAndWhite) {
                    r = gray; g = gray; b = gray
                } else {
                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val curSat = if (maxC > 1f) (maxC - minC) / maxC else 0f
                    val effSat = (satFactor + vibFactor * (1f - curSat)).coerceIn(0f, 3f)
                    r = gray + (r - gray) * effSat
                    g = gray + (g - gray) * effSat
                    b = gray + (b - gray) * effSat
                }

                // 256-entry RGB + Per-channel Tone Curves
                val ri = lutRgb[lutR[r.roundToInt().coerceIn(0, 255)]]
                val gi = lutRgb[lutG[g.roundToInt().coerceIn(0, 255)]]
                val bi = lutRgb[lutB[b.roundToInt().coerceIn(0, 255)]]
                pixels[i] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        }

        if (hasFlt) {
            val t = (flt.intensity / 100f).coerceIn(0f, 1f)
            when (flt.filter) {
                FilterKind.NONE -> Unit
                FilterKind.GAUSSIAN_BLUR -> {
                    val radius = (t * 28f).roundToInt().coerceIn(1, 32)
                    fastStackBlur(bitmap, radius)
                }
                FilterKind.SHARPEN -> {
                    applyUnsharpSharpen(bitmap, t)
                }
                FilterKind.VIGNETTE -> {
                    val c = Canvas(bitmap)
                    val r = max(w, h) * 0.72f
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            w * 0.5f, h * 0.5f, r,
                            intArrayOf(Color.TRANSPARENT, Color.argb((t * 215).roundToInt(), 0, 0, 0)),
                            floatArrayOf(0.45f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                }
                FilterKind.GRAIN -> {
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    var seed = 0x5F3759DF
                    val amp = (t * 46f).roundToInt()
                    for (i in pixels.indices) {
                        val px = pixels[i]
                        val a = (px ushr 24) and 0xFF
                        if (a == 0) continue
                        seed = seed * 1664525 + 1013904223
                        val n = ((seed ushr 16) and 0xFF) * amp / 128 - amp
                        val r = (((px ushr 16) and 0xFF) + n).coerceIn(0, 255)
                        val g = (((px ushr 8) and 0xFF) + n).coerceIn(0, 255)
                        val b = ((px and 0xFF) + n).coerceIn(0, 255)
                        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
                }
                FilterKind.DUOTONE -> {
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    for (i in pixels.indices) {
                        val px = pixels[i]
                        val a = (px ushr 24) and 0xFF
                        if (a == 0) continue
                        val or = (px ushr 16) and 0xFF
                        val og = (px ushr 8) and 0xFF
                        val ob = px and 0xFF
                        val l = (0.299f * or + 0.587f * og + 0.114f * ob) / 255f
                        // Indigo shadows -> Amber highlights
                        val dr = (24f + l * 226f).roundToInt()
                        val dg = (38f + l * 172f).roundToInt()
                        val db = (108f + l * 28f).roundToInt()
                        val r = (or * (1f - t) + dr * t).roundToInt().coerceIn(0, 255)
                        val g = (og * (1f - t) + dg * t).roundToInt().coerceIn(0, 255)
                        val b = (ob * (1f - t) + db * t).roundToInt().coerceIn(0, 255)
                        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
                }
                FilterKind.POSTERIZE -> {
                    val levels = (10f - t * 7f).roundToInt().coerceIn(2, 10)
                    val step = 255f / (levels - 1)
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    for (i in pixels.indices) {
                        val px = pixels[i]
                        val a = (px ushr 24) and 0xFF
                        if (a == 0) continue
                        val r = ((((px ushr 16) and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
                        val g = ((((px ushr 8) and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
                        val b = (((px and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
                        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
                }
                FilterKind.INVERT -> {
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    for (i in pixels.indices) {
                        val px = pixels[i]
                        val a = (px ushr 24) and 0xFF
                        if (a == 0) continue
                        val or = (px ushr 16) and 0xFF
                        val og = (px ushr 8) and 0xFF
                        val ob = px and 0xFF
                        val r = (or * (1f - t) + (255 - or) * t).roundToInt().coerceIn(0, 255)
                        val g = (og * (1f - t) + (255 - og) * t).roundToInt().coerceIn(0, 255)
                        val b = (ob * (1f - t) + (255 - ob) * t).roundToInt().coerceIn(0, 255)
                        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
                }
                FilterKind.SEPIA -> {
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    for (i in pixels.indices) {
                        val px = pixels[i]
                        val a = (px ushr 24) and 0xFF
                        if (a == 0) continue
                        val or = (px ushr 16) and 0xFF
                        val og = (px ushr 8) and 0xFF
                        val ob = px and 0xFF
                        val sr = (or * 0.393f + og * 0.769f + ob * 0.189f).coerceAtMost(255f)
                        val sg = (or * 0.349f + og * 0.686f + ob * 0.168f).coerceAtMost(255f)
                        val sb = (or * 0.272f + og * 0.534f + ob * 0.131f).coerceAtMost(255f)
                        val r = (or * (1f - t) + sr * t).roundToInt().coerceIn(0, 255)
                        val g = (og * (1f - t) + sg * t).roundToInt().coerceIn(0, 255)
                        val b = (ob * (1f - t) + sb * t).roundToInt().coerceIn(0, 255)
                        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
                }
                FilterKind.FADE_MATTE -> {
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    val lift = t * 44f
                    val compress = 1f - t * 0.24f
                    for (i in pixels.indices) {
                        val px = pixels[i]
                        val a = (px ushr 24) and 0xFF
                        if (a == 0) continue
                        val r = (lift + ((px ushr 16) and 0xFF) * compress).roundToInt().coerceIn(0, 255)
                        val g = (lift + ((px ushr 8) and 0xFF) * compress).roundToInt().coerceIn(0, 255)
                        val b = (lift + (px and 0xFF) * compress).roundToInt().coerceIn(0, 255)
                        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
                }
                FilterKind.EDGE_GLOW -> {
                    val glow = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                    fastStackBlur(glow, (4 + t * 14f).roundToInt().coerceIn(4, 20))
                    val c = Canvas(bitmap)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        alpha = (t * 175f).roundToInt().coerceIn(0, 255)
                        blendMode = BlendMode.SCREEN
                    }
                    c.drawBitmap(glow, 0f, 0f, p)
                    glow.recycle()
                }
            }
        }
        return bitmap
    }

    private fun applyUnsharpSharpen(bitmap: Bitmap, amount: Float) {
        val blur = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        fastStackBlur(blur, 2)
        val w = bitmap.width
        val h = bitmap.height
        val origPx = IntArray(w * h)
        val blurPx = IntArray(w * h)
        bitmap.getPixels(origPx, 0, w, 0, 0, w, h)
        blur.getPixels(blurPx, 0, w, 0, 0, w, h)
        val gain = amount * 1.4f
        for (i in origPx.indices) {
            val op = origPx[i]
            val bp = blurPx[i]
            val a = (op ushr 24) and 0xFF
            if (a == 0) continue
            val r = (((op ushr 16) and 0xFF) + (((op ushr 16) and 0xFF) - ((bp ushr 16) and 0xFF)) * gain).roundToInt().coerceIn(0, 255)
            val g = (((op ushr 8) and 0xFF) + (((op ushr 8) and 0xFF) - ((bp ushr 8) and 0xFF)) * gain).roundToInt().coerceIn(0, 255)
            val b = ((op and 0xFF) + ((op and 0xFF) - (bp and 0xFF)) * gain).roundToInt().coerceIn(0, 255)
            origPx[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(origPx, 0, w, 0, 0, w, h)
        blur.recycle()
    }

    /**
     * Smooth piecewise cubic-like interpolation across the 5 tone curve knots
     * into a fast 256-entry lookup table.
     */
    private fun buildCurveLut(points: List<Float>): IntArray {
        val p = if (points.size == 5) points else AdjustmentParams.DEFAULT_CURVE
        val lut = IntArray(256)
        for (i in 0..255) {
            val x = i / 255f
            val seg = (x * 4f).toInt().coerceIn(0, 3)
            val t = (x * 4f) - seg
            // Catmull-Rom spline for smooth natural curves
            val p0 = p[(seg - 1).coerceIn(0, 4)]
            val p1 = p[seg]
            val p2 = p[seg + 1]
            val p3 = p[(seg + 2).coerceIn(0, 4)]
            val t2 = t * t
            val t3 = t2 * t
            val y = 0.5f * (
                (2f * p1) +
                    (-p0 + p2) * t +
                    (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                    (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                )
            lut[i] = (y * 255f).roundToInt().coerceIn(0, 255)
        }
        return lut
    }

    /**
     * Deterministic fast box/stack blur working identically on API 29-30 and API 31+.
     */
    private fun fastStackBlur(bitmap: Bitmap, radius: Int) {
        if (radius < 1) return
        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        val tmp = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)
        val r = radius.coerceIn(1, 28)

        // Two-pass separable box blur approximating smooth Gaussian blur
        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                var rSum = 0; var gSum = 0; var bSum = 0; var aSum = 0
                val span = r * 2 + 1
                for (i in -r..r) {
                    val p = pix[rowOff + i.coerceIn(0, w - 1)]
                    aSum += (p ushr 24) and 0xFF
                    rSum += (p ushr 16) and 0xFF
                    gSum += (p ushr 8) and 0xFF
                    bSum += p and 0xFF
                }
                for (x in 0 until w) {
                    tmp[rowOff + x] = ((aSum / span) shl 24) or ((rSum / span) shl 16) or ((gSum / span) shl 8) or (bSum / span)
                    val outP = pix[rowOff + (x - r).coerceIn(0, w - 1)]
                    val inP = pix[rowOff + (x + r + 1).coerceIn(0, w - 1)]
                    aSum += ((inP ushr 24) and 0xFF) - ((outP ushr 24) and 0xFF)
                    rSum += ((inP ushr 16) and 0xFF) - ((outP ushr 16) and 0xFF)
                    gSum += ((inP ushr 8) and 0xFF) - ((outP ushr 8) and 0xFF)
                    bSum += (inP and 0xFF) - (outP and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0; var gSum = 0; var bSum = 0; var aSum = 0
                val span = r * 2 + 1
                for (i in -r..r) {
                    val p = tmp[i.coerceIn(0, h - 1) * w + x]
                    aSum += (p ushr 24) and 0xFF
                    rSum += (p ushr 16) and 0xFF
                    gSum += (p ushr 8) and 0xFF
                    bSum += p and 0xFF
                }
                for (y in 0 until h) {
                    pix[y * w + x] = ((aSum / span) shl 24) or ((rSum / span) shl 16) or ((gSum / span) shl 8) or (bSum / span)
                    val outP = tmp[(y - r).coerceIn(0, h - 1) * w + x]
                    val inP = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                    aSum += ((inP ushr 24) and 0xFF) - ((outP ushr 24) and 0xFF)
                    rSum += ((inP ushr 16) and 0xFF) - ((outP ushr 16) and 0xFF)
                    gSum += ((inP ushr 8) and 0xFF) - ((outP ushr 8) and 0xFF)
                    bSum += (inP and 0xFF) - (outP and 0xFF)
                }
            }
        }
        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    }

    /**
     * Commits a painted/erased stroke onto a brand-new immutable copy of the layer or mask bitmap.
     */
    fun rasterizeStrokeOntoBitmap(
        existingPath: String?,
        canvasW: Int,
        canvasH: Int,
        points: List<StrokePoint>,
        brushSizeFraction: Float,
        hardness: Float,
        color: Int,
        isErase: Boolean,
        isMask: Boolean,
    ): Bitmap {
        val workScale = minOf(1200f / max(canvasW, 1), 1200f / max(canvasH, 1), 1f)
        val w = (canvasW * workScale).roundToInt().coerceAtLeast(1)
        val h = (canvasH * workScale).roundToInt().coerceAtLeast(1)

        val existing = storage.loadCachedBitmap(existingPath, max(w, h))
        val target = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(target)
        if (existing != null) {
            canvas.drawBitmap(existing, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        } else if (isMask) {
            // New brush mask starts opaque (fully visible) so Hide strokes carve out cleanly
            canvas.drawColor(Color.WHITE)
        }

        if (points.isEmpty()) return target

        val strokePx = (brushSizeFraction * min(w, h)).coerceAtLeast(4f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (isErase) {
                blendMode = BlendMode.CLEAR
                this.color = Color.TRANSPARENT
            } else {
                this.color = if (isMask) Color.WHITE else color
            }
            if (hardness < 0.92f) {
                val blurR = ((1f - hardness) * strokePx * 0.45f).coerceAtLeast(1f)
                maskFilter = android.graphics.BlurMaskFilter(blurR, android.graphics.BlurMaskFilter.Blur.NORMAL)
            }
        }

        val path = Path()
        path.moveTo(points.first().nx * w, points.first().ny * h)
        if (points.size == 1) {
            path.lineTo(points.first().nx * w + 0.5f, points.first().ny * h + 0.5f)
        } else {
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.nx + curr.nx) * 0.5f * w
                val midY = (prev.ny + curr.ny) * 0.5f * h
                path.quadTo(prev.nx * w, prev.ny * h, midX, midY)
            }
            val last = points.last()
            path.lineTo(last.nx * w, last.ny * h)
        }
        canvas.drawPath(path, paint)
        return target
    }

    fun computeHistogram(bitmap: Bitmap): HistogramData {
        val bins = 64
        val rBins = FloatArray(bins)
        val gBins = FloatArray(bins)
        val bBins = FloatArray(bins)
        val sampleStep = max(1, (bitmap.width * bitmap.height) / 14_000)
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var i = 0
        while (i < pixels.size) {
            val px = pixels[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            rBins[r / 4]++
            gBins[g / 4]++
            bBins[b / 4]++
            i += sampleStep
        }
        val maxVal = max(rBins.maxOrNull() ?: 1f, max(gBins.maxOrNull() ?: 1f, bBins.maxOrNull() ?: 1f)).coerceAtLeast(1f)
        for (k in 0 until bins) {
            rBins[k] = (rBins[k] / maxVal).coerceIn(0f, 1f)
            gBins[k] = (gBins[k] / maxVal).coerceIn(0f, 1f)
            bBins[k] = (bBins[k] / maxVal).coerceIn(0f, 1f)
        }
        return HistogramData(rBins, gBins, bBins)
    }

    /**
     * Zero-permission MediaStore gallery export (API 29+).
     */
    fun exportToMediaStore(
        bitmap: Bitmap,
        title: String,
        format: ExportFormat,
        quality: Int,
    ): Uri {
        val cleanName = title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "PictureShop" }
        val fileName = "${cleanName}_${System.currentTimeMillis()}.${format.extension}"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PictureShop")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to create MediaStore entry")

        resolver.openOutputStream(uri)?.use { out ->
            val compressFmt = when (format) {
                ExportFormat.PNG -> Bitmap.CompressFormat.PNG
                ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ExportFormat.WEBP -> Bitmap.CompressFormat.WEBP_LOSSY
            }
            bitmap.compress(compressFmt, quality.coerceIn(50, 100), out)
        } ?: error("Unable to open export stream")

        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }

    private fun createPolygonPath(cx: Float, cy: Float, radius: Float, sides: Int): Path {
        val path = Path()
        for (i in 0 until sides) {
            val angle = (2.0 * PI * i / sides) - PI / 2.0
            val x = cx + radius * cos(angle).toFloat()
            val y = cy + radius * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun createStarPath(cx: Float, cy: Float, outerR: Float, innerR: Float, points: Int): Path {
        val path = Path()
        val total = points * 2
        for (i in 0 until total) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = (PI * i / points) - PI / 2.0
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }
}
