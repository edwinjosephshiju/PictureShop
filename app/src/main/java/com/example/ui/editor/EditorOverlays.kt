package com.example.ui.editor

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.engine.CommandRegistry
import com.example.model.ExportFormat
import com.example.model.ExportResolution
import com.example.ui.components.SdsButton
import com.example.ui.components.SdsButtonVariant
import com.example.ui.components.SdsIconButton
import com.example.ui.components.SdsSegmentedControl
import com.example.ui.components.SdsSlider
import com.example.ui.theme.SdsRadius
import com.example.ui.theme.SdsSpace
import com.example.ui.theme.SdsTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.EditorViewModel
import kotlin.math.roundToInt

@Composable
fun CommandPaletteDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    onExecute: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = SdsTheme.colors
    val filtered = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) CommandRegistry.allCommands
        else CommandRegistry.allCommands.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true) ||
                it.keywords.contains(q, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SdsSpace.Space400)
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(SdsRadius.Radius400),
            color = c.bgTertiary,
            border = BorderStroke(1.dp, c.borderStrong),
        ) {
            Column(modifier = Modifier.padding(SdsSpace.Space300)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Command Palette", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    SdsIconButton(Icons.Default.Close, stringResource(R.string.cd_close), onDismiss)
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.command_palette_hint), color = c.textTertiary) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = c.textSecondary) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("command_palette_input"),
                    shape = RoundedCornerShape(SdsRadius.Radius200),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.studioFocus,
                        unfocusedBorderColor = c.borderDefault,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedContainerColor = c.bgDefault,
                        unfocusedContainerColor = c.bgDefault,
                    ),
                )
                Spacer(Modifier.height(SdsSpace.Space200))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(filtered, key = { it.id }) { cmd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(SdsRadius.Radius200))
                                .background(c.bgSecondary)
                                .clickable { onExecute(cmd.id) }
                                .padding(horizontal = SdsSpace.Space300, vertical = SdsSpace.Space200),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(cmd.title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(cmd.category, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onDismiss: () -> Unit,
) {
    val c = SdsTheme.colors
    val context = LocalContext.current

    val estKb = remember(state.canvasWidth, state.canvasHeight, state.exportFormat, state.exportQuality, state.exportResolution) {
        val ratio = minOf(
            state.exportResolution.maxLongEdge.toFloat() / maxOf(state.canvasWidth, state.canvasHeight, 1),
            1f,
        )
        val pixels = (state.canvasWidth * ratio) * (state.canvasHeight * ratio)
        val bpp = when (state.exportFormat) {
            ExportFormat.PNG -> 1.85f
            ExportFormat.JPEG -> 0.14f + (state.exportQuality / 100f) * 0.28f
            ExportFormat.WEBP -> 0.09f + (state.exportQuality / 100f) * 0.20f
        }
        ((pixels * bpp) / 1024f).roundToInt().coerceAtLeast(18)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.bgTertiary,
        contentColor = c.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = SdsSpace.Space400, vertical = SdsSpace.Space200),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Export Image", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                Text(
                    text = if (estKb > 1024) String.format("~%.1f MB", estKb / 1024f) else "~$estKb KB",
                    style = TabularNumberStyle,
                    color = c.studioFocus,
                )
            }
            Text(
                text = "Zero-permission offline save to Pictures/PictureShop",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            Spacer(Modifier.height(SdsSpace.Space300))

            Text("Format", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            Spacer(Modifier.height(4.dp))
            SdsSegmentedControl(
                options = ExportFormat.entries.map { it to it.label },
                selected = state.exportFormat,
                onSelect = viewModel::setExportFormat,
            )
            Spacer(Modifier.height(SdsSpace.Space300))

            Text("Resolution", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            Spacer(Modifier.height(4.dp))
            SdsSegmentedControl(
                options = ExportResolution.entries.map { it to it.label },
                selected = state.exportResolution,
                onSelect = viewModel::setExportResolution,
            )
            Spacer(Modifier.height(SdsSpace.Space200))

            if (state.exportFormat != ExportFormat.PNG) {
                SdsSlider(
                    label = "Quality",
                    value = state.exportQuality.toFloat(),
                    valueRange = 50f..100f,
                    defaultValue = 92f,
                    valueFormatter = { "${it.roundToInt()}%" },
                    onValueChange = { viewModel.setExportQuality(it.roundToInt()) },
                    onValueChangeFinished = {},
                )
            }

            Spacer(Modifier.height(SdsSpace.Space300))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SdsSpace.Space200),
            ) {
                SdsButton(
                    label = if (state.isExporting) "Saving…" else "Save to Gallery",
                    leadingIcon = if (state.isExporting) null else Icons.Default.Download,
                    variant = SdsButtonVariant.Focus,
                    enabled = !state.isExporting,
                    onClick = { viewModel.exportComposite() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_confirm_button"),
                )
                if (state.lastExportUri != null) {
                    SdsButton(
                        label = "Share",
                        leadingIcon = Icons.Default.Share,
                        variant = SdsButtonVariant.Neutral,
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = state.exportFormat.mimeType
                                putExtra(Intent.EXTRA_STREAM, state.lastExportUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Share image"))
                        },
                    )
                }
            }
            if (state.isExporting) {
                Spacer(Modifier.height(SdsSpace.Space200))
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally).size(24.dp),
                    color = c.studioFocus,
                    strokeWidth = 2.dp,
                )
            }
            Spacer(Modifier.height(SdsSpace.Space400))
        }
    }
}

@Composable
fun TextLayerEditDialog(
    initialText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = SdsTheme.colors
    var text by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgTertiary,
        title = { Text("Edit Text Layer", color = c.textPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.studioFocus,
                    unfocusedBorderColor = c.borderDefault,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary,
                ),
            )
        },
        confirmButton = {
            SdsButton(
                label = "Apply",
                variant = SdsButtonVariant.Focus,
                compact = true,
                onClick = { onConfirm(text.ifBlank { "PictureShop" }) },
            )
        },
        dismissButton = {
            SdsButton(
                label = "Cancel",
                variant = SdsButtonVariant.Subtle,
                compact = true,
                onClick = onDismiss,
            )
        },
    )
}
