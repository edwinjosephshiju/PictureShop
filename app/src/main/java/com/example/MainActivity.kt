package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.editor.EditorScreen
import com.example.ui.gallery.GalleryScreen
import com.example.ui.theme.PictureShopTheme
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.GalleryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val galleryVm: GalleryViewModel = viewModel()
            val editorVm: EditorViewModel = viewModel()
            val settings by galleryVm.workspaceSettings.collectAsStateWithLifecycle()
            var activeProjectId by rememberSaveable { mutableStateOf<String?>(null) }

            LaunchedEffect(settings.isDarkTheme) {
                editorVm.syncThemeFlag(settings.isDarkTheme)
            }

            PictureShopTheme(darkTheme = settings.isDarkTheme) {
                AnimatedContent(
                    targetState = activeProjectId,
                    transitionSpec = {
                        (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleIn(initialScale = 0.96f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))) togetherWith
                            (fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                                scaleOut(targetScale = 0.98f))
                    },
                    label = "screenTransition",
                ) { projectId ->
                    if (projectId == null) {
                        GalleryScreen(
                            viewModel = galleryVm,
                            isDarkTheme = settings.isDarkTheme,
                            onOpenProject = { id -> activeProjectId = id },
                        )
                    } else {
                        EditorScreen(
                            projectId = projectId,
                            viewModel = editorVm,
                            onToggleTheme = galleryVm::toggleTheme,
                            onBackToGallery = { activeProjectId = null },
                        )
                    }
                }
            }
        }
    }
}
