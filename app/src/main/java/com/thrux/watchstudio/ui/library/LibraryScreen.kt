package com.thrux.watchstudio.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thrux.watchstudio.core.design.AccentCyan
import com.thrux.watchstudio.core.design.Charcoal
import com.thrux.watchstudio.core.design.HairlineBorder
import com.thrux.watchstudio.core.design.PanelCard
import com.thrux.watchstudio.core.design.StatusBadge
import com.thrux.watchstudio.core.design.StatusConfirmed
import com.thrux.watchstudio.core.design.TextPrimary
import com.thrux.watchstudio.core.design.TextSecondary
import com.thrux.watchstudio.core.design.TextTertiary
import com.thrux.watchstudio.core.design.VoidBlack
import com.thrux.watchstudio.core.model.ThemeCategory
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.ui.editor.WatchFaceCanvas

@Composable
fun LibraryScreen(
    designs: List<WatchFaceDesign>,
    selectedId: String?,
    showCircularMask: Boolean,
    statusMessage: String?,
    onSelectActive: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDuplicate: (WatchFaceDesign) -> Unit,
    onDelete: (String) -> Unit,
    onCreateNew: () -> Unit,
    onImportJsonUri: (android.net.Uri) -> Unit
) {
    var activeFilter by remember { mutableStateOf<ThemeCategory?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportJsonUri(uri)
    }

    val filtered = remember(designs, activeFilter) {
        if (activeFilter == null) designs else designs.filter { it.category == activeFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("THEME LIBRARY", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                    Text("${designs.size} Saved Designs", style = MaterialTheme.typography.headlineSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.FileOpen, null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Import")
                    }
                    OutlinedButton(
                        onClick = onCreateNew,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Charcoal,
                    border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = AccentCyan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = activeFilter == null,
                        onClick = { activeFilter = null },
                        label = { Text("All") }
                    )
                }
                items(ThemeCategory.entries) { cat ->
                    FilterChip(
                        selected = activeFilter == cat,
                        onClick = { activeFilter = if (activeFilter == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { design ->
            val isActive = design.id == selectedId
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Charcoal,
                border = BorderStroke(1.dp, if (isActive) AccentCyan else HairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WatchFaceCanvas(
                        design = design,
                        modifier = Modifier.size(84.dp),
                        showCircularMask = showCircularMask,
                        liveClock = false
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(design.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            if (isActive) StatusBadge("Active", StatusConfirmed)
                        }
                        Text(
                            "${design.category.label} • ${design.layers.size} layers • ${design.widthPx}×${design.heightPx}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row {
                            IconButton(onClick = { onSelectActive(design.id) }) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = "Set Active")
                            }
                            IconButton(onClick = { onEdit(design.id) }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = { onDuplicate(design) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate")
                            }
                            IconButton(onClick = { onDelete(design.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}
