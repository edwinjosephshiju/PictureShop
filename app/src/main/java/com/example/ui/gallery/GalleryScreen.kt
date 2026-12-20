package com.example.ui.gallery

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CanvasPreset
import com.example.model.DEFAULT_CANVAS_PRESETS
import com.example.model.GalleryFilter
import com.example.model.ProjectSummary
import com.example.ui.components.SdsButton
import com.example.ui.components.SdsButtonVariant
import com.example.ui.components.SdsCard
import com.example.ui.components.SdsChip
import com.example.ui.components.SdsIconButton
import com.example.ui.theme.SdsRadius
import com.example.ui.theme.SdsSpace
import com.example.ui.theme.SdsTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.GalleryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    isDarkTheme: Boolean,
    onOpenProject: (String) -> Unit,
) {
    val c = SdsTheme.colors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showNewCanvasSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectSummary?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importPhoto(uri) { newId -> onOpenProject(newId) }
            }
        },
    )

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        containerColor = c.bgDefault,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgDefault)
                    .statusBarsPadding()
                    .padding(horizontal = SdsSpace.Space400, vertical = SdsSpace.Space200),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_icon_pictureshop),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(SdsRadius.Radius200))
                                .border(1.dp, c.borderStrong, RoundedCornerShape(SdsRadius.Radius200)),
                            contentScale = ContentScale.Crop,
                        )
                        Spacer(Modifier.width(SdsSpace.Space300))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = c.textPrimary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(c.positive),
                                )
                                Text(
                                    text = stringResource(R.string.offline_badge) + " · " + stringResource(R.string.gallery_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SdsIconButton(
                            icon = if (state.isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            onClick = { viewModel.setSearchOpen(!state.isSearchOpen) },
                            modifier = Modifier.testTag("gallery_search_toggle"),
                        )
                        SdsIconButton(
                            icon = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            onClick = { viewModel.toggleTheme() },
                            modifier = Modifier.testTag("gallery_theme_toggle"),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.isSearchOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::updateSearch,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_projects),
                                color = c.textTertiary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = SdsSpace.Space200)
                            .testTag("gallery_search_input"),
                        shape = RoundedCornerShape(SdsRadius.Radius200),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.studioFocus,
                            unfocusedBorderColor = c.borderDefault,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedContainerColor = c.bgSecondary,
                            unfocusedContainerColor = c.bgSecondary,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = SdsSpace.Space400,
                end = SdsSpace.Space400,
                top = SdsSpace.Space200,
                bottom = SdsSpace.Space600,
            ),
            horizontalArrangement = Arrangement.spacedBy(SdsSpace.Space300),
            verticalArrangement = Arrangement.spacedBy(SdsSpace.Space300),
        ) {
            // Primary Import Photo / New Canvas action card
            item(span = { GridItemSpan(2) }) {
                SdsCard(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SdsSpace.Space400),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Start a layered edit",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Zero-permission import · Full offline layers, masks & curves",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(SdsSpace.Space300))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SdsSpace.Space200),
                        ) {
                            SdsButton(
                                label = stringResource(R.string.import_photo),
                                leadingIcon = Icons.Default.AddPhotoAlternate,
                                variant = SdsButtonVariant.Focus,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_photo_button"),
                            )
                            SdsButton(
                                label = stringResource(R.string.new_canvas),
                                leadingIcon = Icons.Default.Add,
                                variant = SdsButtonVariant.Neutral,
                                onClick = { showNewCanvasSheet = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("new_canvas_button"),
                            )
                        }
                    }
                }
            }

            // Filter Chips
            item(span = { GridItemSpan(2) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(SdsSpace.Space200),
                ) {
                    GalleryFilter.entries.forEach { filter ->
                        SdsChip(
                            label = filter.displayName,
                            selected = state.selectedFilter == filter,
                            onClick = { viewModel.selectFilter(filter) },
                            modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            // Empty state
            if (!state.isLoading && state.projects.isEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = if (state.searchQuery.isNotBlank()) Icons.Default.Search else Icons.Default.Layers,
                            contentDescription = null,
                            tint = c.textTertiary,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.height(SdsSpace.Space300))
                        Text(
                            text = stringResource(
                                if (state.searchQuery.isNotBlank()) R.string.empty_search_title else R.string.empty_gallery_title
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                        )
                        Spacer(Modifier.height(SdsSpace.Space100))
                        Text(
                            text = stringResource(
                                if (state.searchQuery.isNotBlank()) R.string.empty_search_subtitle else R.string.empty_gallery_subtitle
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }
                }
            } else {
                items(state.projects, key = { it.id }) { project ->
                    ProjectGridCard(
                        project = project,
                        onClick = { onOpenProject(project.id) },
                        onDuplicate = { viewModel.duplicateProject(project.id) },
                        onRename = { renameTarget = project },
                        onDelete = { viewModel.deleteProject(project.id) },
                    )
                }
            }
        }
    }

    if (showNewCanvasSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewCanvasSheet = false },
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
                Text(
                    text = "Create Blank Canvas",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.textPrimary,
                )
                Spacer(Modifier.height(SdsSpace.Space100))
                Text(
                    text = "Choose a preset aspect ratio for offline layered design.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Spacer(Modifier.height(SdsSpace.Space400))

                DEFAULT_CANVAS_PRESETS.forEach { preset: CanvasPreset ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = SdsSpace.Space200)
                            .clip(RoundedCornerShape(SdsRadius.Radius200))
                            .clickable {
                                showNewCanvasSheet = false
                                val bg = if (isDarkTheme) 0xFF1A1A1E.toInt() else 0xFFFFFFFF.toInt()
                                viewModel.createBlankCanvas(preset.label, preset.width, preset.height, bg) { id ->
                                    onOpenProject(id)
                                }
                            }
                            .testTag("preset_${preset.label.lowercase().replace(" ", "_")}"),
                        color = c.bgSecondary,
                        border = BorderStroke(1.dp, c.borderDefault),
                        shape = RoundedCornerShape(SdsRadius.Radius200),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SdsSpace.Space300),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                )
                                Text(
                                    text = preset.subtitle + " px",
                                    style = TabularNumberStyle,
                                    color = c.textSecondary,
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = c.studioFocus,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(SdsSpace.Space400))
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = c.bgTertiary,
            title = { Text("Rename Project", color = c.textPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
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
                    label = "Save",
                    variant = SdsButtonVariant.Focus,
                    compact = true,
                    onClick = {
                        viewModel.renameProject(target.id, text)
                        renameTarget = null
                    },
                )
            },
            dismissButton = {
                SdsButton(
                    label = "Cancel",
                    variant = SdsButtonVariant.Subtle,
                    compact = true,
                    onClick = { renameTarget = null },
                )
            },
        )
    }
}

@Composable
private fun ProjectGridCard(
    project: ProjectSummary,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = SdsTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    val thumb by produceState<ImageBitmap?>(initialValue = null, project.thumbnailPath, project.updatedAt) {
        value = withContext(Dispatchers.IO) {
            val path = project.thumbnailPath ?: return@withContext null
            val f = File(path)
            if (!f.exists()) return@withContext null
            BitmapFactory.decodeFile(path)?.asImageBitmap()
        }
    }

    val dateLabel = remember(project.updatedAt) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(project.updatedAt))
    }

    SdsCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}"),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.86f)
                    .background(Color(project.backgroundColor)),
                contentAlignment = Alignment.Center,
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!,
                        contentDescription = stringResource(R.string.cd_project_thumbnail),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = c.textTertiary,
                        modifier = Modifier.size(32.dp),
                    )
                }

                // Layer count pill top-left
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(SdsSpace.Space200)
                        .clip(RoundedCornerShape(SdsRadius.RadiusFull))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = "${project.layerCount}",
                        style = TabularNumberStyle,
                        color = Color.White,
                    )
                }

                if (project.isExported) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Exported",
                        tint = c.positive,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(SdsSpace.Space200)
                            .size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = SdsSpace.Space300, top = 6.dp, bottom = 6.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${project.width}×${project.height} · $dateLabel",
                        style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                        color = c.textSecondary,
                        maxLines = 1,
                    )
                }
                Box {
                    SdsIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        onClick = { menuExpanded = true },
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(c.bgTertiary),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rename", color = c.textPrimary) },
                            leadingIcon = { Icon(Icons.Default.Edit, null, tint = c.textSecondary) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate", color = c.textPrimary) },
                            leadingIcon = { Icon(Icons.Default.FileCopy, null, tint = c.textSecondary) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = c.danger) },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = c.danger) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}
