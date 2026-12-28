package com.thrux.watchstudio.ui.editor

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thrux.watchstudio.ble.DirectTransferProgress
import com.thrux.watchstudio.core.design.AccentCyan
import com.thrux.watchstudio.core.design.AccentPlatinum
import com.thrux.watchstudio.core.design.Charcoal
import com.thrux.watchstudio.core.design.HairlineBorder
import com.thrux.watchstudio.core.design.PanelCard
import com.thrux.watchstudio.core.design.SectionHeader
import com.thrux.watchstudio.core.design.StatusConfirmed
import com.thrux.watchstudio.core.design.StatusUnsupported
import com.thrux.watchstudio.core.design.TextPrimary
import com.thrux.watchstudio.core.design.TextSecondary
import com.thrux.watchstudio.core.design.TextTertiary
import com.thrux.watchstudio.core.design.VoidBlack
import com.thrux.watchstudio.core.model.FontChoice
import com.thrux.watchstudio.core.model.LayerType
import com.thrux.watchstudio.core.model.ThemeCategory
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.core.util.GalleryExportUtils
import com.thrux.watchstudio.data.export.ExportFormat

private val swatchPalette = listOf(
    0xFF050506L, 0xFF111318L, 0xFF1F2937L,
    0xFFF3F4F6L, 0xFF9CA3AFL, 0xFF38BDF8L,
    0xFF22C55EL, 0xFFF59E0BL, 0xFFEF4444L,
    0xFFA855F7L, 0xFFFDE68AL
)

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    showCircularMask: Boolean,
    batteryPercent: Int?,
    transferProgress: DirectTransferProgress = DirectTransferProgress.Idle,
    onPushDirectToWatch: (WatchFaceDesign) -> Unit = {}
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedLayer = state.design.layers.firstOrNull { it.id == state.selectedLayerId }

    var activeTab by remember { mutableStateOf(0) } // 0=Add, 1=Layers, 2=Style
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingFormat by remember { mutableStateOf(ExportFormat.PNG_WALLPAPER) }
    var wallpaperOnlyMode by remember { mutableStateOf(false) }
    var localBanner by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.addLayer(LayerType.BACKGROUND_IMAGE, imageUri = uri.toString())
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            viewModel.exportToUri(pendingFormat, uri)
        }
    }

    val bannerText = localBanner ?: state.statusMessage
    if (bannerText != null) {
        LaunchedEffect(bannerText) {
            kotlinx.coroutines.delay(3200)
            localBanner = null
            viewModel.clearStatusMessage()
        }
    }

    if (state.previewMode) {
        AlertDialog(
            onDismissRequest = viewModel::togglePreview,
            containerColor = VoidBlack,
            title = { Text("${state.design.name} — 360×360 Preview") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    WatchFaceCanvas(
                        design = state.design,
                        modifier = Modifier.size(260.dp),
                        showCircularMask = showCircularMask,
                        liveClock = true,
                        showDynamicOverlays = !wallpaperOnlyMode,
                        batteryPercent = batteryPercent
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::togglePreview) {
                    Text("Close")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        // Top action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedTextField(
                value = state.design.name,
                onValueChange = viewModel::renameDesign,
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.titleMedium,
                label = { Text("Watch face name") }
            )
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                Icon(Icons.Outlined.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                Icon(Icons.Outlined.Redo, contentDescription = "Redo")
            }
            IconButton(onClick = viewModel::togglePreview) {
                Icon(Icons.Outlined.Visibility, contentDescription = "Preview")
            }
            IconButton(onClick = { viewModel.saveDesign(setAsActive = true) }) {
                Icon(Icons.Outlined.Save, contentDescription = "Save")
            }
            Box {
                IconButton(onClick = { showExportMenu = true }) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = "Export")
                }
                DropdownMenu(
                    expanded = showExportMenu,
                    onDismissRequest = { showExportMenu = false }
                ) {
                    ExportFormat.entries.forEach { fmt ->
                        DropdownMenuItem(
                            text = { Text(fmt.label) },
                            onClick = {
                                showExportMenu = false
                                pendingFormat = fmt
                                val safeName = state.design.name
                                    .lowercase()
                                    .replace(Regex("[^a-z0-9]+"), "_")
                                    .trim('_')
                                    .ifBlank { "thrux_dial" }
                                exportLauncher.launch("${safeName}.${fmt.extension}")
                            }
                        )
                    }
                }
            }
        }

        bannerText?.let { msg ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = Charcoal,
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.4f))
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentCyan,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Interactive 360x360 drag-and-drop canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            WatchFaceCanvas(
                design = state.design,
                modifier = Modifier.size(228.dp),
                selectedLayerId = state.selectedLayerId,
                showCircularMask = showCircularMask,
                interactive = true,
                liveClock = true,
                showDynamicOverlays = !wallpaperOnlyMode,
                batteryPercent = batteryPercent,
                onSelectLayer = viewModel::selectLayer,
                onDragLayer = viewModel::updateLayerPosition
            )
        }

        // Direct BLE Push + Wallpaper-only actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isTransferring = transferProgress is DirectTransferProgress.Preparing ||
                transferProgress is DirectTransferProgress.Transferring
            Button(
                onClick = { onPushDirectToWatch(state.design) },
                enabled = !isTransferring,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentCyan,
                    contentColor = VoidBlack
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.BluetoothConnected, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isTransferring) "Sending…" else "Push to Watch", maxLines = 1)
            }
            FilterChip(
                selected = wallpaperOnlyMode,
                onClick = { wallpaperOnlyMode = !wallpaperOnlyMode },
                label = { Text(if (wallpaperOnlyMode) "No Clock" else "Full View") }
            )
            IconButton(
                onClick = {
                    val result = GalleryExportUtils.saveWallpaperToGallery(
                        context = context,
                        design = state.design,
                        includeClockOverlays = false
                    )
                    localBanner = result.fold(
                        onSuccess = {
                            "Saved clean 360×360 wallpaper to Pictures/ThruxWatchStudio!"
                        },
                        onFailure = { err -> "Save failed: ${err.message}" }
                    )
                }
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Save to Gallery")
            }
            IconButton(
                onClick = {
                    if (!GalleryExportUtils.launchGoBoultFit(context)) {
                        localBanner = "GOBOULT Fit (${GalleryExportUtils.GOBOULT_FIT_PACKAGE}) is not installed."
                    }
                }
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = "Open GOBOULT Fit")
            }
        }

        // Live transfer progress bar
        when (transferProgress) {
            is DirectTransferProgress.Preparing -> {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AccentCyan)
                    Text(transferProgress.message, style = MaterialTheme.typography.labelSmall, color = AccentCyan)
                }
            }
            is DirectTransferProgress.Transferring -> {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    LinearProgressIndicator(
                        progress = { transferProgress.percent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentCyan
                    )
                    Text(
                        "Uploading directly via 0xFEE5: ${transferProgress.percent}% (chunk ${transferProgress.chunk}/${transferProgress.totalChunks})",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentCyan
                    )
                }
            }
            is DirectTransferProgress.Success -> {
                Text(
                    transferProgress.message,
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusConfirmed,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
            is DirectTransferProgress.Failed -> {
                Text(
                    transferProgress.error,
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusUnsupported,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
            DirectTransferProgress.Idle -> Unit
        }

        // Sub-panel tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Elements", "Layers (${state.design.layers.size})", "Style").forEachIndexed { idx, title ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(title) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item {
                        SectionHeader(title = "Add Element")
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                AssistChip(
                                    onClick = {
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    label = { Text("Image") },
                                    leadingIcon = { Icon(Icons.Outlined.Image, null, Modifier.size(16.dp)) }
                                )
                            }
                            items(LayerType.entries.filter { it != LayerType.BACKGROUND_IMAGE }) { type ->
                                AssistChip(
                                    onClick = { viewModel.addLayer(type) },
                                    label = { Text(type.label) }
                                )
                            }
                        }
                    }

                    item {
                        SectionHeader(title = "Canvas Background")
                        Spacer(modifier = Modifier.height(6.dp))
                        ColorSwatchRow(
                            selected = state.design.backgroundColorHex,
                            onSelect = viewModel::setBackgroundColor
                        )
                    }

                    item {
                        SectionHeader(title = "Theme Category")
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ThemeCategory.entries) { cat ->
                                FilterChip(
                                    selected = state.design.category == cat,
                                    onClick = { viewModel.setCategory(cat) },
                                    label = { Text(cat.label) }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    items(state.design.layers.asReversed(), key = { it.id }) { layer ->
                        val isSelected = layer.id == state.selectedLayerId
                        Surface(
                            onClick = { viewModel.selectLayer(layer.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFF1E293B) else Charcoal,
                            border = BorderStroke(1.dp, if (isSelected) AccentCyan else HairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(layer.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        "${layer.type.label} • (${layer.x.toInt()}, ${layer.y.toInt()})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextTertiary
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleLayerVisibility(layer.id) }) {
                                    Icon(
                                        if (layer.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                        contentDescription = "Toggle visibility"
                                    )
                                }
                                IconButton(onClick = { viewModel.moveLayerUp(layer.id) }) {
                                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                                }
                                IconButton(onClick = { viewModel.moveLayerDown(layer.id) }) {
                                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                                }
                                IconButton(onClick = { viewModel.deleteLayer(layer.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (selectedLayer == null) {
                        item {
                            PanelCard {
                                Text("Select a layer on the canvas or in Layers to edit its properties.", color = TextSecondary)
                            }
                        }
                    } else {
                        item {
                            PanelCard {
                                Text("Editing: ${selectedLayer.name}", style = MaterialTheme.typography.titleMedium)

                                if (selectedLayer.type == LayerType.TEXT_LABEL) {
                                    OutlinedTextField(
                                        value = selectedLayer.text,
                                        onValueChange = { txt ->
                                            viewModel.updateSelectedLayer { it.copy(text = txt) }
                                        },
                                        label = { Text("Text content") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Text("Color", style = MaterialTheme.typography.labelMedium)
                                ColorSwatchRow(
                                    selected = selectedLayer.colorHex,
                                    onSelect = { color ->
                                        viewModel.updateSelectedLayer { it.copy(colorHex = color) }
                                    }
                                )

                                Text("Position X: ${selectedLayer.x.toInt()} px", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = selectedLayer.x,
                                    onValueChange = { nx -> viewModel.updateLayerPosition(selectedLayer.id, nx, selectedLayer.y) },
                                    valueRange = 0f..360f
                                )

                                Text("Position Y: ${selectedLayer.y.toInt()} px", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = selectedLayer.y,
                                    onValueChange = { ny -> viewModel.updateLayerPosition(selectedLayer.id, selectedLayer.x, ny) },
                                    valueRange = 0f..360f
                                )

                                Text("Font / Size: ${selectedLayer.fontSize.toInt()}", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = selectedLayer.fontSize,
                                    onValueChange = { sz -> viewModel.updateSelectedLayer { it.copy(fontSize = sz) } },
                                    valueRange = 10f..96f
                                )

                                Text("Scale Width: ${selectedLayer.width.toInt()} px", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = selectedLayer.width,
                                    onValueChange = { w -> viewModel.updateSelectedLayer { it.copy(width = w, height = w) } },
                                    valueRange = 24f..360f
                                )

                                Text("Opacity: ${(selectedLayer.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = selectedLayer.opacity,
                                    onValueChange = { op -> viewModel.updateSelectedLayer { it.copy(opacity = op) } },
                                    valueRange = 0.1f..1f
                                )

                                Text("Typography", style = MaterialTheme.typography.labelMedium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(FontChoice.entries) { font ->
                                        FilterChip(
                                            selected = selectedLayer.fontChoice == font,
                                            onClick = { viewModel.updateSelectedLayer { it.copy(fontChoice = font) } },
                                            label = { Text(font.label) }
                                        )
                                    }
                                }

                                if (selectedLayer.type == LayerType.DIGITAL_CLOCK) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("24-hour clock", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = selectedLayer.use24Hour,
                                            onCheckedChange = { checked ->
                                                viewModel.updateSelectedLayer { it.copy(use24Hour = checked) }
                                            }
                                        )
                                    }
                                }

                                if (selectedLayer.type == LayerType.DIGITAL_CLOCK || selectedLayer.type == LayerType.ANALOG_CLOCK) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Show seconds", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = selectedLayer.showSeconds,
                                            onCheckedChange = { checked ->
                                                viewModel.updateSelectedLayer { it.copy(showSeconds = checked) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    selected: Long,
    onSelect: (Long) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(swatchPalette) { hex ->
            val isSelected = hex == selected
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .clickable { onSelect(hex) }
                    .padding(2.dp)
            ) {
                if (isSelected) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(2.dp, AccentCyan)
                    ) {}
                }
            }
        }
    }
}
