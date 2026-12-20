package com.example.engine

import com.example.model.FilterKind
import com.example.model.LayerBlendMode
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.MobileTool

/**
 * PhotoCraft-inspired unified command registry powering both UI buttons
 * and the offline searchable Command Palette modal.
 */
data class PaletteCommand(
    val id: String,
    val title: String,
    val category: String,
    val keywords: String = "",
)

sealed interface EditorCommand {
    data class AddLayer(val type: LayerType) : EditorCommand
    data class SelectLayer(val layerId: String) : EditorCommand
    data class ToggleVisibility(val layerId: String) : EditorCommand
    data class ToggleLock(val layerId: String) : EditorCommand
    data class ToggleClip(val layerId: String) : EditorCommand
    data class MoveLayer(val layerId: String, val delta: Int) : EditorCommand
    data class DuplicateLayer(val layerId: String) : EditorCommand
    data class MergeDown(val layerId: String) : EditorCommand
    data object FlattenImage : EditorCommand
    data class DeleteLayer(val layerId: String) : EditorCommand
    data class SetBlendMode(val mode: LayerBlendMode) : EditorCommand
    data class SetOpacity(val opacity: Float, val commit: Boolean) : EditorCommand
    data class ApplyQuickFilter(val filter: FilterKind, val intensity: Float = 60f) : EditorCommand
    data class SetMaskShape(val shape: MaskShape) : EditorCommand
    data object ToggleMaskInvert : EditorCommand
    data object ClearMask : EditorCommand
    data object FlipHorizontal : EditorCommand
    data object FlipVertical : EditorCommand
    data object Rotate90 : EditorCommand
    data object ResetTransform : EditorCommand
    data class EnterTool(val tool: MobileTool) : EditorCommand
    data object OpenExport : EditorCommand
    data object ToggleTheme : EditorCommand
    data object ResetAdjustments : EditorCommand
    data object AutoEnhance : EditorCommand
}

object CommandRegistry {
    val allCommands: List<PaletteCommand> = buildList {
        add(PaletteCommand("add_adj", "Add Adjustment Layer", "Layers", "curves light color exposure"))
        add(PaletteCommand("add_shape", "Add Shape Layer", "Layers", "rect circle ellipse star vector"))
        add(PaletteCommand("add_text", "Add Text Layer", "Layers", "type typography title"))
        add(PaletteCommand("add_paint", "Add Paint Layer", "Layers", "brush draw canvas"))
        add(PaletteCommand("dup_layer", "Duplicate Active Layer", "Layers", "copy clone"))
        add(PaletteCommand("merge_down", "Merge Layer Down", "Layers", "combine"))
        add(PaletteCommand("flatten", "Flatten Visible Layers", "Layers", "collapse"))
        add(PaletteCommand("del_layer", "Delete Active Layer", "Layers", "remove trash"))
        add(PaletteCommand("clip_layer", "Toggle Clipping Mask", "Layers", "clip below"))

        add(PaletteCommand("auto_enhance", "Auto Enhance Photo", "Adjust", "contrast vibrance balance"))
        add(PaletteCommand("reset_adj", "Reset Adjustments", "Adjust", "clear default"))
        add(PaletteCommand("bw", "Toggle Black & White", "Adjust", "monochrome grayscale"))

        add(PaletteCommand("mask_ellipse", "Apply Ellipse Mask", "Mask", "circle vignette"))
        add(PaletteCommand("mask_linear", "Apply Linear Gradient Mask", "Mask", "fade top bottom"))
        add(PaletteCommand("mask_radial", "Apply Radial Gradient Mask", "Mask", "spotlight"))
        add(PaletteCommand("mask_invert", "Invert Mask", "Mask", "flip reverse"))
        add(PaletteCommand("mask_clear", "Clear Mask", "Mask", "remove"))

        add(PaletteCommand("flip_h", "Flip Horizontal", "Transform", "mirror"))
        add(PaletteCommand("flip_v", "Flip Vertical", "Transform", "mirror"))
        add(PaletteCommand("rot_90", "Rotate 90° Clockwise", "Transform", "turn"))
        add(PaletteCommand("reset_tx", "Reset Transform", "Transform", "crop scale"))

        add(PaletteCommand("tool_brush", "Open Brush Tool", "Tools", "paint erase draw"))
        add(PaletteCommand("tool_shape", "Open Shape Tool", "Tools", "vector polygon"))
        add(PaletteCommand("tool_type", "Open Type Tool", "Tools", "text"))
        add(PaletteCommand("tool_fill", "Open Fill & Eyedropper", "Tools", "pick sample color"))

        LayerBlendMode.entries.forEach { mode ->
            add(PaletteCommand("bm_${mode.name}", "Blend Mode: ${mode.displayName}", "Blend Modes", mode.displayName.lowercase()))
        }

        FilterKind.entries.filter { it != FilterKind.NONE }.forEach { flt ->
            add(PaletteCommand("flt_${flt.name}", "Filter: ${flt.displayName}", "Filters", flt.displayName.lowercase()))
        }

        add(PaletteCommand("export", "Export Image…", "File", "save png jpeg webp share"))
        add(PaletteCommand("theme", "Toggle Dark / Light Studio Theme", "View", "appearance mode"))
    }
}
