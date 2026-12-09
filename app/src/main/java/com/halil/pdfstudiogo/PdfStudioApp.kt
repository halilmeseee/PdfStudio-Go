package com.halil.pdfstudiogo

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.halil.pdfstudiogo.model.ToolType
import com.halil.pdfstudiogo.ui.components.DockTab
import com.halil.pdfstudiogo.ui.components.FloatingBottomDock
import com.halil.pdfstudiogo.ui.components.ProcessingOverlay
import com.halil.pdfstudiogo.ui.components.ResultBottomSheet
import com.halil.pdfstudiogo.ui.screens.DeletePagesScreen
import com.halil.pdfstudiogo.ui.screens.EditPagesScreen
import com.halil.pdfstudiogo.ui.screens.FileQueueScreen
import com.halil.pdfstudiogo.ui.screens.PageEditorScreen
import com.halil.pdfstudiogo.ui.screens.RecentScreen
import com.halil.pdfstudiogo.ui.screens.SettingsScreen
import com.halil.pdfstudiogo.ui.screens.ToolsScreen
import java.io.File

@Composable
fun PdfStudioApp(
    viewModel: PdfStudioViewModel
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val recentFiles by viewModel.recentFiles.collectAsStateWithLifecycle()
    val customFonts by viewModel.customFonts.collectAsStateWithLifecycle()
    val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
    val queuedFiles by viewModel.queuedFiles.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val pageEditorSession by viewModel.pageEditorSession.collectAsStateWithLifecycle()
    val processing by viewModel.processing.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val pendingSaveCopy by viewModel.pendingSaveCopyFile.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomDock = currentRoute in setOf(
        DockTab.TOOLS.route,
        DockTab.RECENT.route,
        DockTab.SETTINGS.route
    )

    val singleDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addUrisToQueue(listOf(uri), activeTool)
        }
    }

    val multiDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.addUrisToQueue(uris, activeTool)
        }
    }

    val insertImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.insertImagePageToEditor(uri)
        }
    }

    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        viewModel.completeSaveCopyAs(uri)
    }

    LaunchedEffect(pendingSaveCopy) {
        pendingSaveCopy?.let { file ->
            saveCopyLauncher.launch(file.fileName)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                is NavigationEvent.OpenQueue -> {
                    navController.navigate("queue/${event.tool.routeId}") {
                        launchSingleTop = true
                    }
                }
                NavigationEvent.OpenEditPages -> {
                    navController.navigate("edit_pages") {
                        launchSingleTop = true
                    }
                }
                NavigationEvent.OpenDeletePages -> {
                    navController.navigate("delete_pages") {
                        launchSingleTop = true
                    }
                }
                NavigationEvent.OpenPageEditor -> {
                    navController.navigate("page_editor") {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = DockTab.TOOLS.route
        ) {
            composable(DockTab.TOOLS.route) {
                ToolsScreen(
                    recentFiles = recentFiles,
                    onSelectTool = { tool ->
                        viewModel.selectTool(tool)
                        navController.navigate("queue/${tool.routeId}")
                    },
                    onOpenRecent = viewModel::openRecent,
                    onSeeAllRecent = {
                        navController.navigate(DockTab.RECENT.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(DockTab.RECENT.route) {
                RecentScreen(
                    entries = recentFiles,
                    onOpenEntry = viewModel::openRecent,
                    onShareEntry = viewModel::shareRecent,
                    onDeleteEntry = { viewModel.removeRecentEntry(it.id) },
                    onClearAll = viewModel::clearAllRecent
                )
            }

            composable(DockTab.SETTINGS.route) {
                SettingsScreen(
                    settings = settings,
                    customFonts = customFonts,
                    onSelectLanguage = viewModel::setLanguage,
                    onSelectTheme = viewModel::setThemeMode,
                    onSelectDpi = viewModel::setDefaultExportDpi,
                    onTogglePreserveAspect = viewModel::setPreserveAspectRatio,
                    onToggleAutoSaveDownloads = viewModel::setAutoSaveToDownloads,
                    onImportFontUri = viewModel::importCustomFont,
                    onDeleteCustomFont = viewModel::deleteCustomFont
                )
            }

            composable(
                route = "queue/{toolId}",
                arguments = listOf(navArgument("toolId") { type = NavType.StringType })
            ) { entry ->
                val tool = ToolType.fromRouteId(entry.arguments?.getString("toolId"))
                LaunchedEffect(tool) {
                    viewModel.selectTool(tool)
                }
                FileQueueScreen(
                    tool = tool,
                    queuedFiles = queuedFiles,
                    recentFiles = recentFiles,
                    defaultDpi = settings.defaultExportDpi,
                    onBack = { navController.popBackStack() },
                    onSwitchTool = { nextTool ->
                        viewModel.selectTool(nextTool)
                        navController.navigate("queue/${nextTool.routeId}") {
                            popUpTo("queue/{toolId}") { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onPickFromDevice = {
                        if (tool.allowsMultiple) {
                            multiDocPicker.launch(tool.acceptedMimeTypes)
                        } else {
                            singleDocPicker.launch(tool.acceptedMimeTypes)
                        }
                    },
                    onDroppedUris = { uris -> viewModel.addUrisToQueue(uris, tool) },
                    onPickRecent = { recent -> viewModel.addRecentToQueue(recent, tool) },
                    onMoveFile = viewModel::moveQueuedFile,
                    onRemoveFile = viewModel::removeQueuedFile,
                    onRunMerge = viewModel::runMergePdf,
                    onRunSplit = viewModel::runSplitPdf,
                    onRunCompress = viewModel::runCompressPdf,
                    onRunPdfToPptx = viewModel::runPdfToPptx,
                    onRunPptxToPdf = viewModel::runPptxToPdf,
                    onRunImagesToPdf = viewModel::runImagesToPdf,
                    onOpenPageEditor = { file ->
                        viewModel.openFileInPageEditor(
                            file = file,
                            openDeleteMode = tool == ToolType.DELETE_PAGES
                        )
                    },
                    onOpenSinglePageEditor = { file, pageIndex ->
                        viewModel.openPageContentEditorFromQueue(file, pageIndex)
                    }
                )
            }

            composable("edit_pages") {
                val source = editorState.sourceFile
                if (source != null) {
                    EditPagesScreen(
                        fileName = source.displayName,
                        pdfFile = File(source.localPath),
                        pages = editorState.pages,
                        selectedPageIds = editorState.selectedIds,
                        pdfEngine = viewModel.pdfEngine,
                        onBack = { navController.popBackStack() },
                        onSwitchToDeleteMode = {
                            navController.navigate("delete_pages") {
                                launchSingleTop = true
                            }
                        },
                        onToggleSelect = viewModel::toggleEditSelection,
                        onReorderPages = viewModel::reorderEditorPages,
                        onRotateSelected = viewModel::rotateSelectedPages,
                        onDeleteSelected = viewModel::deleteSelectedEditorPages,
                        onAddBlankPage = viewModel::addBlankPageToEditor,
                        onPickImagePage = {
                            insertImagePicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                        },
                        onEditPageContent = viewModel::openPageContentEditorFromList,
                        onDeleteSinglePage = viewModel::deleteSinglePage,
                        onRotatePageCw = { pageId -> viewModel.rotatePageBy(pageId, 90) },
                        onRotatePageCcw = { pageId -> viewModel.rotatePageBy(pageId, -90) },
                        onInsertBlankAfter = viewModel::insertBlankPageAfter,
                        onExtractPage = viewModel::extractSinglePage,
                        onSave = viewModel::saveEditedPages
                    )
                }
            }

            composable("delete_pages") {
                val source = editorState.sourceFile
                if (source != null) {
                    DeletePagesScreen(
                        fileName = source.displayName,
                        pdfFile = File(source.localPath),
                        pages = editorState.pages,
                        markedPageIds = editorState.deleteMarkedIds,
                        pdfEngine = viewModel.pdfEngine,
                        onBack = { navController.popBackStack() },
                        onToggleMark = viewModel::toggleDeleteMark,
                        onSelectOdd = viewModel::markOddPages,
                        onSelectEven = viewModel::markEvenPages,
                        onClearSelection = viewModel::clearDeleteMarks,
                        onEditPageContent = viewModel::openPageContentEditorFromList,
                        onDeleteSinglePage = viewModel::deleteSinglePage,
                        onRotatePageCw = { pageId -> viewModel.rotatePageBy(pageId, 90) },
                        onRotatePageCcw = { pageId -> viewModel.rotatePageBy(pageId, -90) },
                        onInsertBlankAfter = viewModel::insertBlankPageAfter,
                        onExtractPage = viewModel::extractSinglePage,
                        onReorderPages = viewModel::reorderEditorPages,
                        onConfirmDelete = viewModel::saveAfterDeletingMarkedPages
                    )
                }
            }

            composable("page_editor") {
                val session = pageEditorSession
                if (session != null) {
                    PageEditorScreen(
                        fileName = session.sourceFile.displayName,
                        pdfFile = File(session.sourceFile.localPath),
                        pages = session.pages,
                        pagePosition = session.pagePosition,
                        customFonts = customFonts,
                        pageEditorEngine = viewModel.pageEditorEngine,
                        onBack = { navController.popBackStack() },
                        onApplyChanges = viewModel::applyPageEditorChanges
                    )
                }
            }
        }

        if (showBottomDock) {
            FloatingBottomDock(
                currentRoute = currentRoute,
                onSelectTab = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showBottomDock) 92.dp else 82.dp, start = 16.dp, end = 16.dp)
        )

        if (processing.isRunning) {
            ProcessingOverlay(
                progress = processing.progress,
                statusMessage = processing.statusMessage
            )
        }
    }

    lastResult?.let { result ->
        ResultBottomSheet(
            result = result,
            onOpen = viewModel::openExported,
            onShare = viewModel::shareExported,
            onSaveCopyAs = viewModel::requestSaveCopyAs,
            onDismiss = viewModel::dismissResult
        )
    }
}
