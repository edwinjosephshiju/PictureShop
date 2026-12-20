package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PictureShopRepository
import com.example.data.local.PictureShopDatabase
import com.example.data.local.WorkspacePrefs
import com.example.data.local.WorkspaceSettings
import com.example.data.storage.ProjectAssetStorage
import com.example.model.GalleryFilter
import com.example.model.ProjectSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GalleryUiState(
    val projects: List<ProjectSummary> = emptyList(),
    val searchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val selectedFilter: GalleryFilter = GalleryFilter.ALL,
    val isLoading: Boolean = true,
    val message: String? = null,
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val db = PictureShopDatabase.getInstance(application)
    val storage = ProjectAssetStorage(application)
    val repository = PictureShopRepository(application, db.dao(), storage)
    val prefs = WorkspacePrefs(application)

    private val searchQuery = MutableStateFlow("")
    private val isSearchOpen = MutableStateFlow(false)
    private val selectedFilter = MutableStateFlow(GalleryFilter.ALL)
    private val isLoading = MutableStateFlow(true)
    private val message = MutableStateFlow<String?>(null)

    val workspaceSettings: StateFlow<WorkspaceSettings> = prefs.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WorkspaceSettings(),
    )

    val uiState: StateFlow<GalleryUiState> = combine(
        repository.projects,
        searchQuery,
        isSearchOpen,
        selectedFilter,
        isLoading,
    ) { allProjects, query, searchVisible, filter, loading ->
        val filtered = allProjects
            .filter { p ->
                when (filter) {
                    GalleryFilter.ALL -> true
                    GalleryFilter.RECENT -> true
                    GalleryFilter.LAYERED -> p.layerCount > 1
                    GalleryFilter.EXPORTED -> p.isExported
                }
            }
            .filter { p ->
                query.isBlank() || p.title.contains(query.trim(), ignoreCase = true)
            }
            .let { list ->
                if (filter == GalleryFilter.RECENT) list.take(6) else list
            }
        GalleryUiState(
            projects = filtered,
            searchQuery = query,
            isSearchOpen = searchVisible,
            selectedFilter = filter,
            isLoading = loading,
            message = message.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GalleryUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureStarterProjectsSeeded()
            isLoading.value = false
        }
    }

    fun setSearchOpen(open: Boolean) {
        isSearchOpen.value = open
        if (!open) searchQuery.value = ""
    }

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun selectFilter(filter: GalleryFilter) {
        selectedFilter.value = filter
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefs.setDarkTheme(!workspaceSettings.value.isDarkTheme)
        }
    }

    fun importPhoto(uri: Uri, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                repository.importImageProject(uri, "Photo Edit")
            }.onSuccess { id ->
                onCreated(id)
            }.onFailure { err ->
                message.value = err.message ?: "Could not import photo"
            }
        }
    }

    fun createBlankCanvas(label: String, width: Int, height: Int, bgColor: Int, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                repository.createBlankProject(label, width, height, bgColor)
            }.onSuccess { id ->
                onCreated(id)
            }.onFailure { err ->
                message.value = err.message ?: "Could not create canvas"
            }
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            repository.duplicateProject(projectId)
            message.value = "Project duplicated"
        }
    }

    fun renameProject(projectId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameProject(projectId, newTitle)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            message.value = "Project deleted"
        }
    }

    fun clearMessage() {
        message.value = null
    }
}
