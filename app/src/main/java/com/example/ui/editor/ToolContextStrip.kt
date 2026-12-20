package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ShapeLine
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.EditorCommand
import com.example.model.BrushSubMode
import com.example.model.MaskShape
import com.example.model.MobileTool
import com.example.model.STUDIO_SWATCHES
import com.example.model.ShapeKind
import com.example.model.TextAlignOption
import com.example.ui.components.SdsChip
import com.example.ui.components.SdsIconButton
import com.example.ui.theme.SdsSpace
import com.example.ui.theme.SdsTheme
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.EditorViewModel

/**
 * Single-row Tool Context Strip (56-64dp) replacing the resting dock when a tool is active.
 * Keeps >=70% of the canvas unobstructed on 9:16 portrait phones.
 */
@Composable
fun ToolContextStrip(
    activeTool: MobileTool,
    state: EditorUiState,
    viewModel: EditorViewModel,
    onDone: () -> Unit,
) {
    val c = SdsTheme.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = c.bgSecondary,
        border = BorderStroke(1.dp, c.borderDefault),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = SdsSpace.Space100),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Leading Done / Back button (48dp)
            SdsIconButton(
                icon = Icons.Default.Check,
                contentDescription = stringResource(R.string.cd_done_tool),
                tint = c.studioFocus,
                onClick = onDone,
                modifier = Modifier.testTag("tool_done_button"),
            )

            // Horizontal single-row switcher + contextual actions
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // 6 grouped mobile tool chips
                MobileTool.entries.forEach { tool ->
                    SdsChip(
                        label = tool.displayName,
                        selected = tool == activeTool,
                        onClick = { viewModel.selectTool(tool) },
                        modifier = Modifier.testTag("tool_chip_${tool.name.lowercase()}"),
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(24.dp)
                        .background(c.borderStrong),
                )

                // Sub-mode controls inline for the active tool
                when (activeTool) {
                    MobileTool.TRANSFORM -> {
                        SdsChip("Free", false, { viewModel.applyAspectCrop(null, null) })
                        SdsChip("9:16", false, { viewModel.applyAspectCrop(9f, 16f) })
                        SdsChip("4:5", false, { viewModel.applyAspectCrop(4f, 5f) })
                        SdsChip("1:1", false, { viewModel.applyAspectCrop(1f, 1f) })
                        SdsIconButton(Icons.Default.RotateRight, "Rotate 90", { viewModel.dispatch(EditorCommand.Rotate90) })
                        SdsIconButton(Icons.Default.Flip, "Flip horizontal", { viewModel.dispatch(EditorCommand.FlipHorizontal) })
                        SdsIconButton(Icons.Default.Refresh, "Reset transform", { viewModel.dispatch(EditorCommand.ResetTransform) })
                    }

                    MobileTool.BRUSH -> {
                        BrushSubMode.entries.forEach { mode ->
                            SdsChip(
                                label = mode.displayName,
                                selected = state.brushMode == mode,
                                onClick = { viewModel.setBrushMode(mode) },
                            )
                        }
                        // Quick brush size steps
                        listOf("S" to 0.025f, "M" to 0.05f, "L" to 0.1f).forEach { (lbl, sz) ->
                            SdsChip(
                                label = lbl,
                                selected = kotlin.math.abs(state.brushSize - sz) < 0.01f,
                                onClick = { viewModel.setBrushSize(sz) },
                            )
                        }
                        // Color swatches
                        STUDIO_SWATCHES.forEach { colorInt ->
                            SwatchDot(
                                color = Color(colorInt),
                                selected = state.brushColor == colorInt,
                                onClick = { viewModel.setBrushColor(colorInt) },
                            )
                        }
                    }

                    MobileTool.SHAPE -> {
                        ShapeKind.entries.forEach { kind ->
                            SdsChip(
                                label = kind.displayName,
                                selected = state.selectedLayer?.params?.shape?.kind == kind,
                                onClick = { viewModel.updateShapeParams(kind = kind) },
                            )
                        }
                        STUDIO_SWATCHES.forEach { colorInt ->
                            SwatchDot(
                                color = Color(colorInt),
                                selected = state.selectedLayer?.params?.shape?.fillColor == colorInt,
                                onClick = { viewModel.updateShapeParams(fillColor = colorInt) },
                            )
                        }
                    }

                    MobileTool.TYPE -> {
                        SdsChip("Edit Text", true, { viewModel.setTextDialogOpen(true) }, leadingIcon = Icons.Default.Edit)
                        listOf(400 to "Reg", 600 to "Semi", 700 to "Bold").forEach { (w, lbl) ->
                            SdsChip(
                                label = lbl,
                                selected = state.selectedLayer?.params?.text?.fontWeight == w,
                                onClick = { viewModel.updateTextParams(fontWeight = w) },
                            )
                        }
                        TextAlignOption.entries.forEach { align ->
                            SdsChip(
                                label = align.displayName,
                                selected = state.selectedLayer?.params?.text?.align == align,
                                onClick = { viewModel.updateTextParams(align = align) },
                            )
                        }
                        STUDIO_SWATCHES.forEach { colorInt ->
                            SwatchDot(
                                color = Color(colorInt),
                                selected = state.selectedLayer?.params?.text?.color == colorInt,
                                onClick = { viewModel.updateTextParams(color = colorInt) },
                            )
                        }
                    }

                    MobileTool.MASK -> {
                        val active = state.selectedLayer
                        listOf(
                            MaskShape.RECT,
                            MaskShape.ELLIPSE,
                            MaskShape.LINEAR_GRADIENT,
                            MaskShape.RADIAL_GRADIENT,
                        ).forEach { shape ->
                            SdsChip(
                                label = shape.displayName,
                                selected = active?.maskEnabled == true && active.maskShape == shape,
                                onClick = { viewModel.dispatch(EditorCommand.SetMaskShape(shape)) },
                            )
                        }
                        SdsChip(
                            label = "Brush Mask",
                            selected = false,
                            onClick = {
                                viewModel.setBrushMode(BrushSubMode.MASK_HIDE)
                                viewModel.selectTool(MobileTool.BRUSH)
                            },
                        )
                        SdsChip(
                            label = "Invert",
                            selected = active?.maskInverted == true,
                            onClick = { viewModel.dispatch(EditorCommand.ToggleMaskInvert) },
                        )
                        SdsChip(
                            label = "Clear",
                            selected = false,
                            onClick = { viewModel.dispatch(EditorCommand.ClearMask) },
                        )
                    }

                    MobileTool.FILL_PICK -> {
                        SdsChip(
                            label = "Fill Layer",
                            selected = true,
                            leadingIcon = Icons.Default.FormatColorFill,
                            onClick = { viewModel.applySolidFillToActiveLayer() },
                        )
                        STUDIO_SWATCHES.forEach { colorInt ->
                            SwatchDot(
                                color = Color(colorInt),
                                selected = state.brushColor == colorInt,
                                onClick = { viewModel.setBrushColor(colorInt) },
                            )
                        }
                    }
                }
                Spacer(Modifier.width(SdsSpace.Space200))
            }
        }
    }
}

@Composable
private fun SwatchDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    val c = SdsTheme.colors
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) c.studioFocus else c.borderStrong,
                    shape = CircleShape,
                ),
        )
    }
}
