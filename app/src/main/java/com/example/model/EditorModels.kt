package com.example.model

import android.graphics.BlendMode as AndroidBlendMode
import org.json.JSONArray
import org.json.JSONObject

enum class LayerType(val displayName: String) {
    IMAGE("Image"),
    PAINT("Paint"),
    SHAPE("Shape"),
    TEXT("Text"),
    ADJUSTMENT("Adjustment"),
}

enum class LayerBlendMode(val displayName: String, val androidMode: AndroidBlendMode) {
    NORMAL("Normal", AndroidBlendMode.SRC_OVER),
    MULTIPLY("Multiply", AndroidBlendMode.MULTIPLY),
    SCREEN("Screen", AndroidBlendMode.SCREEN),
    OVERLAY("Overlay", AndroidBlendMode.OVERLAY),
    DARKEN("Darken", AndroidBlendMode.DARKEN),
    LIGHTEN("Lighten", AndroidBlendMode.LIGHTEN),
    SOFT_LIGHT("Soft Light", AndroidBlendMode.SOFT_LIGHT),
    HARD_LIGHT("Hard Light", AndroidBlendMode.HARD_LIGHT),
    COLOR_DODGE("Color Dodge", AndroidBlendMode.COLOR_DODGE),
    COLOR_BURN("Color Burn", AndroidBlendMode.COLOR_BURN),
    DIFFERENCE("Difference", AndroidBlendMode.DIFFERENCE),
    EXCLUSION("Exclusion", AndroidBlendMode.EXCLUSION),
}

enum class MaskShape(val displayName: String) {
    NONE("None"),
    RECT("Rect"),
    ELLIPSE("Ellipse"),
    LINEAR_GRADIENT("Linear"),
    RADIAL_GRADIENT("Radial"),
    BRUSH_STROKE("Brush"),
}

enum class ShapeKind(val displayName: String) {
    RECT("Rect"),
    ROUNDED_RECT("Rounded"),
    ELLIPSE("Ellipse"),
    POLYGON("Hex"),
    LINE("Line"),
    STAR("Star"),
}

enum class FilterKind(val displayName: String) {
    NONE("None"),
    GAUSSIAN_BLUR("Blur"),
    SHARPEN("Sharpen"),
    VIGNETTE("Vignette"),
    GRAIN("Grain"),
    DUOTONE("Duotone"),
    POSTERIZE("Posterize"),
    INVERT("Invert"),
    SEPIA("Sepia"),
    FADE_MATTE("Fade"),
    EDGE_GLOW("Edge Glow"),
}

enum class MobileTool(val displayName: String) {
    TRANSFORM("Transform"),
    BRUSH("Brush"),
    SHAPE("Shape"),
    TYPE("Type"),
    MASK("Mask"),
    FILL_PICK("Fill"),
}

enum class BrushSubMode(val displayName: String) {
    PAINT("Paint"),
    ERASER("Eraser"),
    MASK_REVEAL("Reveal"),
    MASK_HIDE("Hide"),
}

enum class CurveChannel(val displayName: String) {
    RGB("RGB"),
    RED("R"),
    GREEN("G"),
    BLUE("B"),
}

enum class ExportFormat(val label: String, val mimeType: String, val extension: String) {
    PNG("PNG", "image/png", "png"),
    JPEG("JPEG", "image/jpeg", "jpg"),
    WEBP("WEBP", "image/webp", "webp"),
}

enum class ExportResolution(val label: String, val maxLongEdge: Int) {
    ORIGINAL("Original", 4096),
    RES_2K("2K", 2048),
    RES_1080P("1080p", 1080),
}

enum class TextAlignOption(val displayName: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
}

enum class DockTab(val displayName: String) {
    LAYERS("Layers"),
    TOOLS("Tools"),
    ADJUST("Adjust"),
    FILTERS("Filters"),
    HISTORY("History"),
}

enum class GalleryFilter(val displayName: String) {
    ALL("All"),
    RECENT("Recent"),
    LAYERED("Layered"),
    EXPORTED("Exported"),
}

data class AdjustmentParams(
    val exposure: Float = 0f,      // -100..100
    val contrast: Float = 0f,      // -100..100
    val highlights: Float = 0f,    // -100..100
    val shadows: Float = 0f,       // -100..100
    val levelsBlack: Float = 0f,   // 0..100
    val levelsWhite: Float = 100f, // 0..100
    val vibrance: Float = 0f,      // -100..100
    val saturation: Float = 0f,    // -100..100
    val hue: Float = 0f,           // -180..180
    val temperature: Float = 0f,   // -100..100
    val tint: Float = 0f,          // -100..100
    val blackAndWhite: Boolean = false,
    // 5-point tone curve Y values for X = [0.0, 0.25, 0.5, 0.75, 1.0]
    val curveRgb: List<Float> = DEFAULT_CURVE,
    val curveR: List<Float> = DEFAULT_CURVE,
    val curveG: List<Float> = DEFAULT_CURVE,
    val curveB: List<Float> = DEFAULT_CURVE,
) {
    fun hasChanges(): Boolean =
        exposure != 0f || contrast != 0f || highlights != 0f || shadows != 0f ||
            levelsBlack != 0f || levelsWhite != 100f || vibrance != 0f || saturation != 0f ||
            hue != 0f || temperature != 0f || tint != 0f || blackAndWhite ||
            curveRgb != DEFAULT_CURVE || curveR != DEFAULT_CURVE ||
            curveG != DEFAULT_CURVE || curveB != DEFAULT_CURVE

    fun curveFor(channel: CurveChannel): List<Float> = when (channel) {
        CurveChannel.RGB -> curveRgb
        CurveChannel.RED -> curveR
        CurveChannel.GREEN -> curveG
        CurveChannel.BLUE -> curveB
    }

    fun withCurve(channel: CurveChannel, points: List<Float>): AdjustmentParams = when (channel) {
        CurveChannel.RGB -> copy(curveRgb = points)
        CurveChannel.RED -> copy(curveR = points)
        CurveChannel.GREEN -> copy(curveG = points)
        CurveChannel.BLUE -> copy(curveB = points)
    }

    companion object {
        val DEFAULT_CURVE = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
    }
}

data class FilterParams(
    val filter: FilterKind = FilterKind.NONE,
    val intensity: Float = 0f, // 0..100
) {
    fun hasChanges(): Boolean = filter != FilterKind.NONE && intensity > 0f
}

data class ShapeParams(
    val kind: ShapeKind = ShapeKind.ROUNDED_RECT,
    val fillColor: Int = 0xFF3B82F6.toInt(),
    val strokeColor: Int = 0xFFFFFFFF.toInt(),
    val strokeWidth: Float = 0f,   // 0..40 normalized
    val cornerRadius: Float = 24f, // 0..100
    val widthFraction: Float = 0.52f,
    val heightFraction: Float = 0.34f,
)

data class TextParams(
    val text: String = "PictureShop",
    val fontSize: Float = 44f, // relative to 1000px width
    val fontWeight: Int = 600, // 400, 500, 600, 700
    val align: TextAlignOption = TextAlignOption.CENTER,
    val color: Int = 0xFFFFFFFF.toInt(),
)

data class LayerParams(
    val adjustment: AdjustmentParams = AdjustmentParams(),
    val filter: FilterParams = FilterParams(),
    val shape: ShapeParams = ShapeParams(),
    val text: TextParams = TextParams(),
    val originalSourcePath: String? = null,
    val solidFillColor: Int? = null,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
) {
    fun toJson(): String {
        val root = JSONObject()
        val adj = JSONObject().apply {
            put("ex", adjustment.exposure.toDouble())
            put("co", adjustment.contrast.toDouble())
            put("hi", adjustment.highlights.toDouble())
            put("sh", adjustment.shadows.toDouble())
            put("lb", adjustment.levelsBlack.toDouble())
            put("lw", adjustment.levelsWhite.toDouble())
            put("vi", adjustment.vibrance.toDouble())
            put("sa", adjustment.saturation.toDouble())
            put("hu", adjustment.hue.toDouble())
            put("te", adjustment.temperature.toDouble())
            put("ti", adjustment.tint.toDouble())
            put("bw", adjustment.blackAndWhite)
            put("crgb", JSONArray(adjustment.curveRgb.map { it.toDouble() }))
            put("cr", JSONArray(adjustment.curveR.map { it.toDouble() }))
            put("cg", JSONArray(adjustment.curveG.map { it.toDouble() }))
            put("cb", JSONArray(adjustment.curveB.map { it.toDouble() }))
        }
        root.put("adj", adj)
        root.put(
            "flt",
            JSONObject().apply {
                put("k", filter.filter.name)
                put("i", filter.intensity.toDouble())
            },
        )
        root.put(
            "shp",
            JSONObject().apply {
                put("k", shape.kind.name)
                put("fc", shape.fillColor)
                put("sc", shape.strokeColor)
                put("sw", shape.strokeWidth.toDouble())
                put("cr", shape.cornerRadius.toDouble())
                put("wf", shape.widthFraction.toDouble())
                put("hf", shape.heightFraction.toDouble())
            },
        )
        root.put(
            "txt",
            JSONObject().apply {
                put("t", text.text)
                put("fs", text.fontSize.toDouble())
                put("fw", text.fontWeight)
                put("al", text.align.name)
                put("c", text.color)
            },
        )
        originalSourcePath?.let { root.put("orig", it) }
        solidFillColor?.let { root.put("sf", it) }
        root.put("cl", cropLeft.toDouble())
        root.put("ct", cropTop.toDouble())
        root.put("cr", cropRight.toDouble())
        root.put("cb", cropBottom.toDouble())
        root.put("fh", flipHorizontal)
        root.put("fv", flipVertical)
        return root.toString()
    }

    companion object {
        private fun JSONObject.readCurve(key: String): List<Float> {
            val arr = optJSONArray(key) ?: return AdjustmentParams.DEFAULT_CURVE
            if (arr.length() != 5) return AdjustmentParams.DEFAULT_CURVE
            return List(5) { idx -> arr.optDouble(idx, idx * 0.25).toFloat().coerceIn(0f, 1f) }
        }

        fun fromJson(json: String?): LayerParams {
            if (json.isNullOrBlank()) return LayerParams()
            return runCatching {
                val root = JSONObject(json)
                val adjObj = root.optJSONObject("adj")
                val adj = if (adjObj != null) {
                    AdjustmentParams(
                        exposure = adjObj.optDouble("ex", 0.0).toFloat(),
                        contrast = adjObj.optDouble("co", 0.0).toFloat(),
                        highlights = adjObj.optDouble("hi", 0.0).toFloat(),
                        shadows = adjObj.optDouble("sh", 0.0).toFloat(),
                        levelsBlack = adjObj.optDouble("lb", 0.0).toFloat(),
                        levelsWhite = adjObj.optDouble("lw", 100.0).toFloat(),
                        vibrance = adjObj.optDouble("vi", 0.0).toFloat(),
                        saturation = adjObj.optDouble("sa", 0.0).toFloat(),
                        hue = adjObj.optDouble("hu", 0.0).toFloat(),
                        temperature = adjObj.optDouble("te", 0.0).toFloat(),
                        tint = adjObj.optDouble("ti", 0.0).toFloat(),
                        blackAndWhite = adjObj.optBoolean("bw", false),
                        curveRgb = adjObj.readCurve("crgb"),
                        curveR = adjObj.readCurve("cr"),
                        curveG = adjObj.readCurve("cg"),
                        curveB = adjObj.readCurve("cb"),
                    )
                } else AdjustmentParams()

                val fltObj = root.optJSONObject("flt")
                val flt = if (fltObj != null) {
                    FilterParams(
                        filter = runCatching { FilterKind.valueOf(fltObj.optString("k")) }
                            .getOrDefault(FilterKind.NONE),
                        intensity = fltObj.optDouble("i", 0.0).toFloat(),
                    )
                } else FilterParams()

                val shpObj = root.optJSONObject("shp")
                val shp = if (shpObj != null) {
                    ShapeParams(
                        kind = runCatching { ShapeKind.valueOf(shpObj.optString("k")) }
                            .getOrDefault(ShapeKind.ROUNDED_RECT),
                        fillColor = shpObj.optInt("fc", 0xFF3B82F6.toInt()),
                        strokeColor = shpObj.optInt("sc", 0xFFFFFFFF.toInt()),
                        strokeWidth = shpObj.optDouble("sw", 0.0).toFloat(),
                        cornerRadius = shpObj.optDouble("cr", 24.0).toFloat(),
                        widthFraction = shpObj.optDouble("wf", 0.52).toFloat(),
                        heightFraction = shpObj.optDouble("hf", 0.34).toFloat(),
                    )
                } else ShapeParams()

                val txtObj = root.optJSONObject("txt")
                val txt = if (txtObj != null) {
                    TextParams(
                        text = txtObj.optString("t", "PictureShop"),
                        fontSize = txtObj.optDouble("fs", 44.0).toFloat(),
                        fontWeight = txtObj.optInt("fw", 600),
                        align = runCatching { TextAlignOption.valueOf(txtObj.optString("al")) }
                            .getOrDefault(TextAlignOption.CENTER),
                        color = txtObj.optInt("c", 0xFFFFFFFF.toInt()),
                    )
                } else TextParams()

                LayerParams(
                    adjustment = adj,
                    filter = flt,
                    shape = shp,
                    text = txt,
                    originalSourcePath = if (root.has("orig")) root.optString("orig") else null,
                    solidFillColor = if (root.has("sf")) root.optInt("sf") else null,
                    cropLeft = root.optDouble("cl", 0.0).toFloat(),
                    cropTop = root.optDouble("ct", 0.0).toFloat(),
                    cropRight = root.optDouble("cr", 1.0).toFloat(),
                    cropBottom = root.optDouble("cb", 1.0).toFloat(),
                    flipHorizontal = root.optBoolean("fh", false),
                    flipVertical = root.optBoolean("fv", false),
                )
            }.getOrDefault(LayerParams())
        }
    }
}

data class LayerModel(
    val id: String,
    val projectId: String,
    val name: String,
    val type: LayerType,
    val orderIndex: Int,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val isClipped: Boolean = false,
    val opacity: Float = 1f,
    val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val maskEnabled: Boolean = false,
    val maskInverted: Boolean = false,
    val maskShape: MaskShape = MaskShape.NONE,
    val maskFeather: Float = 0.25f,
    val rasterAssetPath: String? = null, // Immutable versioned layer_<id>_v<step>.png or preview_source.jpg
    val maskAssetPath: String? = null,   // Immutable versioned mask_<id>_v<step>.png
    val params: LayerParams = LayerParams(),
) {
    fun toSnapshotJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("pid", projectId)
        put("n", name)
        put("t", type.name)
        put("oi", orderIndex)
        put("v", isVisible)
        put("lk", isLocked)
        put("cl", isClipped)
        put("op", opacity.toDouble())
        put("bm", blendMode.name)
        put("ox", offsetX.toDouble())
        put("oy", offsetY.toDouble())
        put("sc", scale.toDouble())
        put("rt", rotation.toDouble())
        put("me", maskEnabled)
        put("mi", maskInverted)
        put("ms", maskShape.name)
        put("mf", maskFeather.toDouble())
        rasterAssetPath?.let { put("rap", it) }
        maskAssetPath?.let { put("map", it) }
        put("p", params.toJson())
    }

    companion object {
        fun fromSnapshotJson(obj: JSONObject): LayerModel = LayerModel(
            id = obj.getString("id"),
            projectId = obj.getString("pid"),
            name = obj.optString("n", "Layer"),
            type = runCatching { LayerType.valueOf(obj.getString("t")) }.getOrDefault(LayerType.PAINT),
            orderIndex = obj.optInt("oi", 0),
            isVisible = obj.optBoolean("v", true),
            isLocked = obj.optBoolean("lk", false),
            isClipped = obj.optBoolean("cl", false),
            opacity = obj.optDouble("op", 1.0).toFloat().coerceIn(0f, 1f),
            blendMode = runCatching { LayerBlendMode.valueOf(obj.optString("bm")) }
                .getOrDefault(LayerBlendMode.NORMAL),
            offsetX = obj.optDouble("ox", 0.0).toFloat(),
            offsetY = obj.optDouble("oy", 0.0).toFloat(),
            scale = obj.optDouble("sc", 1.0).toFloat(),
            rotation = obj.optDouble("rt", 0.0).toFloat(),
            maskEnabled = obj.optBoolean("me", false),
            maskInverted = obj.optBoolean("mi", false),
            maskShape = runCatching { MaskShape.valueOf(obj.optString("ms")) }
                .getOrDefault(MaskShape.NONE),
            maskFeather = obj.optDouble("mf", 0.25).toFloat(),
            rasterAssetPath = if (obj.has("rap")) obj.optString("rap") else null,
            maskAssetPath = if (obj.has("map")) obj.optString("map") else null,
            params = LayerParams.fromJson(obj.optString("p")),
        )

        fun serializeList(layers: List<LayerModel>): String {
            val arr = JSONArray()
            layers.forEach { arr.put(it.toSnapshotJson()) }
            return arr.toString()
        }

        fun deserializeList(json: String): List<LayerModel> = runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx -> fromSnapshotJson(arr.getJSONObject(idx)) }
        }.getOrDefault(emptyList())
    }
}

data class ProjectSummary(
    val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
    val backgroundColor: Int,
    val layerCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val isExported: Boolean,
)

data class HistoryEntryModel(
    val id: Long,
    val projectId: String,
    val label: String,
    val stepIndex: Int,
    val snapshotJson: String,
    val timestamp: Long,
)

data class CanvasPreset(
    val label: String,
    val subtitle: String,
    val width: Int,
    val height: Int,
)

val DEFAULT_CANVAS_PRESETS = listOf(
    CanvasPreset("9:16 Story", "1080 × 1920", 1080, 1920),
    CanvasPreset("4:5 Portrait", "1080 × 1350", 1080, 1350),
    CanvasPreset("1:1 Square", "1080 × 1080", 1080, 1080),
    CanvasPreset("16:9 Wide", "1920 × 1080", 1920, 1080),
)

val STUDIO_SWATCHES = listOf(
    0xFFFFFFFF.toInt(),
    0xFF111113.toInt(),
    0xFF3B82F6.toInt(),
    0xFF14AE5C.toInt(),
    0xFFE5A00D.toInt(),
    0xFFEC221F.toInt(),
    0xFFF472B6.toInt(),
    0xFFA78BFA.toInt(),
    0xFF06B6D4.toInt(),
)
