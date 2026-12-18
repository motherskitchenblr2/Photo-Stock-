package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.BitDepth
import com.example.model.ColorMode
import com.example.ui.EditorScreen
import com.example.ui.EditorViewModel
import com.example.ui.HomeScreen
import com.example.ui.StudioSheet
import com.example.ui.StudioSheetsHost
import com.example.ui.theme.PhotoCraftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: EditorViewModel = viewModel()
            val uiState by viewModel.state.collectAsStateWithLifecycle()

            val photoPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    viewModel.openPhotoFromUri(uri)
                }
            }

            val triggerPhotoPicker = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }

            LaunchedEffect(uiState.shareIntent) {
                val intent = uiState.shareIntent
                if (intent != null) {
                    startActivity(intent)
                    viewModel.consumeShareIntent()
                }
            }

            BackHandler(enabled = uiState.document != null || uiState.activeSheet != StudioSheet.None) {
                when {
                    uiState.filterPreview != null -> viewModel.cancelFilterPreview()
                    uiState.activeSheet != StudioSheet.None -> viewModel.openSheet(StudioSheet.None)
                    uiState.document != null -> viewModel.closeDocumentToHome()
                }
            }

            PhotoCraftTheme(themeMode = uiState.themeMode) {
                if (uiState.document == null) {
                    HomeScreen(
                        themeMode = uiState.themeMode,
                        savedProjects = uiState.savedProjects,
                        onToggleTheme = viewModel::toggleTheme,
                        onOpenSampleWave = viewModel::openSampleWave,
                        onOpenSampleAlpine = viewModel::openSampleAlpine,
                        onOpenNewDocumentDialog = { viewModel.openSheet(StudioSheet.NewDocument) },
                        onQuickPreset = { title, w, h ->
                            viewModel.createNewDocument(
                                name = title,
                                width = w,
                                height = h,
                                colorMode = ColorMode.RGB,
                                bitDepth = BitDepth.Bits8,
                                backgroundArgb = 0xFFFFFFFF.toInt()
                            )
                        },
                        onPickPhoto = triggerPhotoPicker,
                        onOpenSavedProject = viewModel::openSavedProject,
                        onDeleteSavedProject = viewModel::deleteSavedProject
                    )
                    StudioSheetsHost(
                        uiState = uiState,
                        viewModel = viewModel,
                        onTriggerPhotoPicker = triggerPhotoPicker
                    )
                } else {
                    EditorScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onTriggerPhotoPicker = triggerPhotoPicker
                    )
                }
            }
        }
    }
}
