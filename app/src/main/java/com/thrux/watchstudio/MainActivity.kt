package com.thrux.watchstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.thrux.watchstudio.ble.DirectTransferProgress
import com.thrux.watchstudio.ble.MoYoungDialBinCompiler
import com.thrux.watchstudio.ble.MoYoungWallpaperTransfer
import com.thrux.watchstudio.core.design.AccentPlatinum
import com.thrux.watchstudio.core.design.Charcoal
import com.thrux.watchstudio.core.design.Obsidian
import com.thrux.watchstudio.core.design.TextTertiary
import com.thrux.watchstudio.core.design.ThruxWatchStudioTheme
import com.thrux.watchstudio.core.design.VoidBlack
import com.thrux.watchstudio.core.util.ImageExportUtils
import com.thrux.watchstudio.data.repository.AppSettings
import com.thrux.watchstudio.ui.compatibility.CompatibilityScreen
import com.thrux.watchstudio.ui.dashboard.DashboardScreen
import com.thrux.watchstudio.ui.device.DeviceManagerScreen
import com.thrux.watchstudio.ui.editor.EditorScreen
import com.thrux.watchstudio.ui.editor.EditorViewModel
import com.thrux.watchstudio.ui.library.LibraryScreen
import com.thrux.watchstudio.ui.navigation.AppDestination
import com.thrux.watchstudio.ui.settings.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ThruxApplication

        setContent {
            ThruxWatchStudioTheme {
                val navController = rememberNavController()
                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route ?: AppDestination.DASHBOARD.route
                val scope = rememberCoroutineScope()

                val allDesigns by app.repository.allDesigns.collectAsStateWithLifecycle(initialValue = emptyList())
                val selectedDesign by app.repository.selectedDesign.collectAsStateWithLifecycle(initialValue = null)
                val settings by app.preferences.settings.collectAsStateWithLifecycle(initialValue = AppSettings())

                val isScanning by app.bleScanner.isScanning.collectAsStateWithLifecycle()
                val scanError by app.bleScanner.scanError.collectAsStateWithLifecycle()
                val knownDevices by app.bleScanner.knownDevices.collectAsStateWithLifecycle()
                val scannedDevices by app.bleScanner.devices.collectAsStateWithLifecycle()
                val bleState by app.bleGattClient.session.collectAsStateWithLifecycle()

                var libraryMessage by remember { mutableStateOf<String?>(null) }
                var transferProgress by remember { mutableStateOf<DirectTransferProgress>(DirectTransferProgress.Idle) }

                val editorViewModel: EditorViewModel = viewModel(
                    factory = EditorViewModel.Factory(app.repository, app.exportManager)
                )

                LaunchedEffect(selectedDesign?.id) {
                    if (editorViewModel.uiState.value.design.layers.isEmpty() && selectedDesign != null) {
                        editorViewModel.loadDesign(selectedDesign?.id)
                    }
                }

                LaunchedEffect(libraryMessage) {
                    if (libraryMessage != null) {
                        delay(2600)
                        libraryMessage = null
                    }
                }

                fun navigateTab(destination: AppDestination) {
                    navController.navigate(destination.route) {
                        popUpTo(AppDestination.DASHBOARD.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Scaffold(
                    containerColor = VoidBlack,
                    bottomBar = {
                        NavigationBar(containerColor = Obsidian) {
                            AppDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(dest) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.shortLabel, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AccentPlatinum,
                                        selectedTextColor = AccentPlatinum,
                                        unselectedIconColor = TextTertiary,
                                        unselectedTextColor = TextTertiary,
                                        indicatorColor = Charcoal
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.DASHBOARD.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(AppDestination.DASHBOARD.route) {
                            DashboardScreen(
                                selectedDesign = selectedDesign,
                                recentDesigns = allDesigns.take(6),
                                bleState = bleState,
                                showCircularMask = settings.showCircularMask,
                                onOpenEditor = { id ->
                                    editorViewModel.loadDesign(id)
                                    navigateTab(AppDestination.EDITOR)
                                },
                                onCreateNew = {
                                    editorViewModel.startNewBlank()
                                    navigateTab(AppDestination.EDITOR)
                                },
                                onOpenDeviceManager = { navigateTab(AppDestination.DEVICE) },
                                onOpenCompatibility = { navigateTab(AppDestination.COMPATIBILITY) }
                            )
                        }

                        composable(AppDestination.EDITOR.route) {
                            EditorScreen(
                                viewModel = editorViewModel,
                                showCircularMask = settings.showCircularMask,
                                batteryPercent = bleState.deviceInfo.batteryLevelPercent,
                                transferProgress = transferProgress,
                                onPushDirectToWatch = { design ->
                                    scope.launch(Dispatchers.IO) {
                                        transferProgress = DirectTransferProgress.Preparing("Rendering 360×360 clean wallpaper…")
                                        val bmp = ImageExportUtils.renderToBitmap(
                                            context = this@MainActivity,
                                            design = design,
                                            includeTimeOverlays = false,
                                            applyCircularMask = true
                                        )
                                        try {
                                            MoYoungWallpaperTransfer.pushWallpaper(
                                                gattClient = app.bleGattClient,
                                                source360 = bmp,
                                                onProgress = { progress -> transferProgress = progress }
                                            )
                                        } finally {
                                            bmp.recycle()
                                        }
                                    }
                                },
                                onPushCustomDialBin = { design ->
                                    scope.launch(Dispatchers.IO) {
                                        transferProgress = DirectTransferProgress.Preparing("Compiling custom .bin watch face (font + X/Y)…")
                                        val bgBmp = ImageExportUtils.renderToBitmap(
                                            context = this@MainActivity,
                                            design = design,
                                            includeTimeOverlays = false,
                                            applyCircularMask = true
                                        )
                                        val previewBmp = ImageExportUtils.renderToBitmap(
                                            context = this@MainActivity,
                                            design = design,
                                            includeTimeOverlays = true,
                                            applyCircularMask = true
                                        )
                                        try {
                                            val binBytes = MoYoungDialBinCompiler.compile(design, bgBmp, previewBmp)
                                            MoYoungWallpaperTransfer.pushCustomDialBin(
                                                gattClient = app.bleGattClient,
                                                binPayload = binBytes,
                                                onProgress = { progress -> transferProgress = progress }
                                            )
                                        } catch (err: Exception) {
                                            transferProgress = DirectTransferProgress.Failed("Compile error: ${err.message}")
                                        } finally {
                                            bgBmp.recycle()
                                            previewBmp.recycle()
                                        }
                                    }
                                }
                            )
                        }

                        composable(AppDestination.LIBRARY.route) {
                            LibraryScreen(
                                designs = allDesigns,
                                selectedId = selectedDesign?.id,
                                showCircularMask = settings.showCircularMask,
                                statusMessage = libraryMessage,
                                onSelectActive = { id ->
                                    scope.launch {
                                        app.repository.select(id)
                                        libraryMessage = "Set as active watch face."
                                    }
                                },
                                onEdit = { id ->
                                    editorViewModel.loadDesign(id)
                                    navigateTab(AppDestination.EDITOR)
                                },
                                onDuplicate = { design ->
                                    scope.launch {
                                        val copy = app.repository.duplicate(design)
                                        libraryMessage = "Duplicated \"${copy.name}\"."
                                    }
                                },
                                onDelete = { id ->
                                    scope.launch {
                                        app.repository.delete(id)
                                        libraryMessage = "Deleted design."
                                    }
                                },
                                onCreateNew = {
                                    editorViewModel.startNewBlank()
                                    navigateTab(AppDestination.EDITOR)
                                },
                                onImportJsonUri = { uri ->
                                    scope.launch {
                                        app.exportManager.importDesignFromUri(uri)
                                            .onSuccess { imported ->
                                                app.repository.save(imported, select = false)
                                                libraryMessage = "Imported \"${imported.name}\"."
                                            }
                                            .onFailure { err ->
                                                libraryMessage = "Import failed: ${err.message}"
                                            }
                                    }
                                }
                            )
                        }

                        composable(AppDestination.DEVICE.route) {
                            LaunchedEffect(Unit) {
                                app.bleScanner.refreshKnownDevices()
                            }
                            DeviceManagerScreen(
                                isScanning = isScanning,
                                scanError = scanError,
                                knownDevices = knownDevices,
                                scannedDevices = scannedDevices,
                                bleState = bleState,
                                selectedDesign = selectedDesign,
                                onStartScan = {
                                    app.bleScanner.refreshKnownDevices()
                                    app.bleScanner.startScan()
                                },
                                onStopScan = { app.bleScanner.stopScan() },
                                onRefreshKnown = { app.bleScanner.refreshKnownDevices() },
                                onConnect = { device ->
                                    app.bleScanner.stopScan()
                                    scope.launch { app.preferences.saveLastDevice(device.name, device.address) }
                                    app.bleGattClient.connect(device.address, device.name)
                                },
                                onDisconnect = { app.bleGattClient.disconnect() },
                                onReadCharacteristic = { uuid -> app.bleGattClient.readCharacteristic(uuid) }
                            )
                        }

                        composable(AppDestination.COMPATIBILITY.route) {
                            CompatibilityScreen()
                        }

                        composable(AppDestination.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                onToggleCircularMask = { enabled ->
                                    scope.launch { app.preferences.setShowCircularMask(enabled) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        (application as ThruxApplication).bleScanner.stopScan()
    }
}
