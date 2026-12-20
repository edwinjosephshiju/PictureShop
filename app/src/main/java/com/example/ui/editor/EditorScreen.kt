package com.example.ui.editor

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.DockTab
import com.example.ui.components.SdsButton
import com.example.ui.components.SdsButtonVariant
import com.example.ui.components.SdsIconButton
import com.example.ui.theme.SdsRadius
import com.example.ui.theme.SdsSpace
import com.example.ui.theme.SdsTheme
import com.example.viewmodel.BottomZoneState
import com.example.viewmodel.EditorViewModel

@Composable
fun EditorScreen(
    projectId: String,
    viewModel: EditorViewModel,
    onToggleTheme: () -> Unit,
    onBackToGallery: () -> Unit,
) {
    val c = SdsTheme.colors
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(projectId) {
        viewModel.loadProject(projectId)
    }

    LaunchedEffect(state.snackMessage) {
        val msg = state.snackMessage ?: return@LaunchedEffect
        val uri = state.lastExportUri
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (uri != null && msg.contains("Saved")) "Share" else null,
        )
        if (result == SnackbarResult.ActionPerformed && uri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = state.exportFormat.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share image"))
        }
        viewModel.clearSnackMessage()
    }

    BackHandler {
        when {
            state.isCommandPaletteOpen -> viewModel.setCommandPaletteOpen(false)
            state.isExportSheetOpen -> viewModel.closeExportSheet()
            state.bottomZone != BottomZoneState.RestingDock -> viewModel.exitBottomZone()
            else -> onBackToGallery()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvasBackdrop)
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Rule 2: 5-Slot Top Bar Budget (<= 272dp total interactive width on 360dp phones)
            // Left: Back (48), Undo (48), Redo (48) | Right: Command Palette (48), Export pill (64+)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = c.bgDefault,
                border = BorderStroke(1.dp, c.borderDefault),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SdsIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            onClick = onBackToGallery,
                            modifier = Modifier.testTag("editor_back_button"),
                        )
                        SdsIconButton(
                            icon = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.cd_undo),
                            enabled = state.canUndo,
                            onClick = viewModel::undo,
                            modifier = Modifier.testTag("editor_undo_button"),
                        )
                        SdsIconButton(
                            icon = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = stringResource(R.string.cd_redo),
                            enabled = state.canRedo,
                            onClick = viewModel::redo,
                            modifier = Modifier.testTag("editor_redo_button"),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SdsIconButton(
                            icon = Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_command_palette),
                            onClick = { viewModel.setCommandPaletteOpen(true) },
                            modifier = Modifier.testTag("editor_command_palette_button"),
                        )
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(end = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(SdsRadius.RadiusFull),
                                color = c.studioFocus,
                                modifier = Modifier
                                    .clickable { viewModel.openExportSheet() }
                                    .testTag("editor_export_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.export_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.onStudioFocus,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Canvas Stage + Mutually Exclusive Bottom Zone (never stacks!)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val maxSheetHeight = maxHeight * 0.42f // Keeps majority of canvas visible!

                if (state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = c.studioFocus)
                    }
                } else {
                    EditorCanvasStage(
                        state = state,
                        onBrushStrokeCommitted = viewModel::commitBrushStroke,
                        onTransformDelta = viewModel::transformActiveLayerLive,
                        onTransformEnd = viewModel::commitTransform,
                        onSampleColor = viewModel::sampleColorAt,
                        onCompareHoldChange = viewModel::setCompareHold,
                        onToggleSplitWipe = viewModel::toggleSplitWipe,
                        onSplitWipePosition = viewModel::updateSplitWipePosition,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                bottom = if (state.bottomZone is BottomZoneState.ActiveSheet) 0.dp else 56.dp
                            ),
                    )
                }

                // Rule 1: Mutually Exclusive Bottom Zone (Dock ⇄ Tool Strip ⇄ Anchored Sheet)
                AnimatedContent(
                    targetState = state.bottomZone,
                    transitionSpec = {
                        (slideInVertically(
                            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) { it / 3 } + fadeIn()) togetherWith
                            (slideOutVertically { it / 4 } + fadeOut())
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    label = "bottomZoneTransition",
                ) { zone ->
                    when (zone) {
                        BottomZoneState.RestingDock -> {
                            EditorRestingDock(onSelectTab = viewModel::tapDockTab)
                        }

                        is BottomZoneState.ActiveToolStrip -> {
                            ToolContextStrip(
                                activeTool = zone.tool,
                                state = state,
                                viewModel = viewModel,
                                onDone = viewModel::exitBottomZone,
                            )
                        }

                        is BottomZoneState.ActiveSheet -> {
                            when (zone.tab) {
                                DockTab.LAYERS -> LayersSheet(state, maxSheetHeight, viewModel, viewModel::exitBottomZone)
                                DockTab.ADJUST -> AdjustSheet(state, maxSheetHeight, viewModel, viewModel::exitBottomZone)
                                DockTab.FILTERS -> FiltersSheet(state, maxSheetHeight, viewModel, viewModel::exitBottomZone)
                                DockTab.HISTORY -> HistorySheet(state, maxSheetHeight, viewModel, viewModel::exitBottomZone)
                                DockTab.TOOLS -> EditorRestingDock(onSelectTab = viewModel::tapDockTab)
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp),
        )
    }

    if (state.isCommandPaletteOpen) {
        CommandPaletteDialog(
            query = state.commandQuery,
            onQueryChange = viewModel::updateCommandQuery,
            onExecute = { cmdId -> viewModel.executePaletteCommand(cmdId, onToggleTheme) },
            onDismiss = { viewModel.setCommandPaletteOpen(false) },
        )
    }

    if (state.isExportSheetOpen) {
        ExportSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = viewModel::closeExportSheet,
        )
    }

    if (state.isTextEditDialogOpen) {
        TextLayerEditDialog(
            initialText = state.selectedLayer?.params?.text?.text ?: "PictureShop",
            onConfirm = { newText ->
                viewModel.setTextDialogOpen(false)
                viewModel.updateTextParams(text = newText, commit = true)
            },
            onDismiss = { viewModel.setTextDialogOpen(false) },
        )
    }
}

@Composable
private fun EditorRestingDock(
    onSelectTab: (DockTab) -> Unit,
) {
    val c = SdsTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = c.bgDefault,
        border = BorderStroke(1.dp, c.borderDefault),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val items = listOf(
                Triple(DockTab.LAYERS, Icons.Default.Layers, "Layers"),
                Triple(DockTab.TOOLS, Icons.Default.Build, "Tools"),
                Triple(DockTab.ADJUST, Icons.Default.Tune, "Adjust"),
                Triple(DockTab.FILTERS, Icons.Default.AutoFixHigh, "Filters"),
                Triple(DockTab.HISTORY, Icons.Default.History, "History"),
            )
            items.forEach { (tab, icon, label) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clickable { onSelectTab(tab) }
                        .testTag("dock_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = c.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
