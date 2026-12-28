package com.thrux.watchstudio.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thrux.watchstudio.core.model.FontChoice
import com.thrux.watchstudio.core.model.LayerType
import com.thrux.watchstudio.core.model.ThemeCategory
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.core.model.WatchFaceLayer
import com.thrux.watchstudio.data.export.ExportFormat
import com.thrux.watchstudio.data.export.ThemeExportManager
import com.thrux.watchstudio.data.repository.WatchFaceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class EditorUiState(
    val design: WatchFaceDesign = WatchFaceDesign(name = "Untitled Dial"),
    val selectedLayerId: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val previewMode: Boolean = false,
    val statusMessage: String? = null,
    val isSaving: Boolean = false
)

class EditorViewModel(
    private val repository: WatchFaceRepository,
    private val exportManager: ThemeExportManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<WatchFaceDesign>()
    private val redoStack = ArrayDeque<WatchFaceDesign>()

    fun loadDesign(id: String?) {
        viewModelScope.launch {
            undoStack.clear()
            redoStack.clear()
            val loaded = if (id != null) {
                repository.getById(id)
            } else null

            val target = loaded ?: WatchFaceDesign(
                id = UUID.randomUUID().toString(),
                name = "Custom Dial",
                category = ThemeCategory.CUSTOM,
                layers = listOf(
                    WatchFaceLayer(
                        name = "Digital Clock",
                        type = LayerType.DIGITAL_CLOCK,
                        x = 180f, y = 172f, width = 260f, height = 80f,
                        fontSize = 62f, colorHex = 0xFFF3F4F6
                    ),
                    WatchFaceLayer(
                        name = "Date",
                        type = LayerType.DATE_TEXT,
                        x = 180f, y = 236f, width = 160f, height = 30f,
                        fontSize = 18f, fontChoice = FontChoice.MONO, colorHex = 0xFF9CA3AF
                    )
                )
            )
            _uiState.value = EditorUiState(
                design = target,
                selectedLayerId = target.layers.lastOrNull()?.id
            )
        }
    }

    fun startNewBlank() {
        loadDesign(null)
    }

    private fun pushHistory(snapshot: WatchFaceDesign) {
        undoStack.addLast(snapshot)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun mutateDesign(recordHistory: Boolean = true, transform: (WatchFaceDesign) -> WatchFaceDesign) {
        val current = _uiState.value.design
        if (recordHistory) pushHistory(current)
        val next = transform(current)
        _uiState.update {
            it.copy(
                design = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.design)
        _uiState.update {
            it.copy(
                design = previous,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.design)
        _uiState.update {
            it.copy(
                design = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun selectLayer(id: String?) {
        _uiState.update { it.copy(selectedLayerId = id) }
    }

    fun togglePreview() {
        _uiState.update { it.copy(previewMode = !it.previewMode) }
    }

    fun renameDesign(name: String) {
        mutateDesign(recordHistory = false) { it.copy(name = name) }
    }

    fun setCategory(category: ThemeCategory) {
        mutateDesign { it.copy(category = category) }
    }

    fun setBackgroundColor(colorHex: Long) {
        mutateDesign { it.copy(backgroundColorHex = colorHex) }
    }

    fun addLayer(type: LayerType, imageUri: String? = null) {
        val newLayer = when (type) {
            LayerType.BACKGROUND_IMAGE -> WatchFaceLayer(
                name = "Background Photo", type = type,
                x = 180f, y = 180f, width = 360f, height = 360f,
                imageUri = imageUri
            )
            LayerType.DIGITAL_CLOCK -> WatchFaceLayer(
                name = "Digital Clock", type = type,
                x = 180f, y = 168f, width = 260f, height = 76f,
                fontSize = 58f, colorHex = 0xFFF3F4F6
            )
            LayerType.ANALOG_CLOCK -> WatchFaceLayer(
                name = "Analog Hands", type = type,
                x = 180f, y = 180f, width = 280f, height = 280f,
                colorHex = 0xFFF3F4F6, secondaryColorHex = 0xFF38BDF8
            )
            LayerType.DATE_TEXT -> WatchFaceLayer(
                name = "Date", type = type,
                x = 180f, y = 236f, width = 140f, height = 28f,
                fontSize = 18f, fontChoice = FontChoice.MONO, colorHex = 0xFF9CA3AF
            )
            LayerType.DAY_TEXT -> WatchFaceLayer(
                name = "Day", type = type,
                x = 180f, y = 104f, width = 120f, height = 28f,
                fontSize = 16f, fontChoice = FontChoice.MONO, colorHex = 0xFF9CA3AF
            )
            LayerType.BATTERY_INDICATOR -> WatchFaceLayer(
                name = "Battery", type = type,
                x = 180f, y = 284f, width = 96f, height = 28f,
                fontSize = 15f, fontChoice = FontChoice.MONO, colorHex = 0xFF22C55E
            )
            LayerType.SHAPE_CIRCLE -> WatchFaceLayer(
                name = "Circle", type = type,
                x = 180f, y = 180f, width = 300f, height = 300f,
                colorHex = 0xFF38BDF8, strokeWidth = 2f
            )
            LayerType.SHAPE_RECT -> WatchFaceLayer(
                name = "Rectangle", type = type,
                x = 180f, y = 236f, width = 180f, height = 42f,
                colorHex = 0xFF4B5563, strokeWidth = 2f, cornerRadius = 10f
            )
            LayerType.SHAPE_TICK_RING -> WatchFaceLayer(
                name = "Dial Ticks", type = type,
                x = 180f, y = 180f, width = 340f, height = 340f,
                colorHex = 0xFFE5E7EB, secondaryColorHex = 0xFF374151, strokeWidth = 2.5f
            )
            LayerType.TEXT_LABEL -> WatchFaceLayer(
                name = "Text Label", type = type,
                x = 180f, y = 94f, width = 180f, height = 28f,
                text = "THRUX", fontSize = 16f, fontChoice = FontChoice.MONO, colorHex = 0xFFE5E7EB
            )
        }
        mutateDesign { design ->
            val updated = if (type == LayerType.BACKGROUND_IMAGE) {
                listOf(newLayer) + design.layers
            } else {
                design.layers + newLayer
            }
            design.copy(layers = updated)
        }
        _uiState.update { it.copy(selectedLayerId = newLayer.id) }
    }

    fun updateLayerPosition(id: String, newX: Float, newY: Float) {
        mutateDesign(recordHistory = false) { design ->
            design.copy(
                layers = design.layers.map { layer ->
                    if (layer.id == id) layer.copy(x = newX, y = newY) else layer
                }
            )
        }
    }

    fun updateSelectedLayer(transform: (WatchFaceLayer) -> WatchFaceLayer) {
        val targetId = _uiState.value.selectedLayerId ?: return
        mutateDesign { design ->
            design.copy(
                layers = design.layers.map { layer ->
                    if (layer.id == targetId) transform(layer) else layer
                }
            )
        }
    }

    fun toggleLayerVisibility(id: String) {
        mutateDesign { design ->
            design.copy(
                layers = design.layers.map { layer ->
                    if (layer.id == id) layer.copy(visible = !layer.visible) else layer
                }
            )
        }
    }

    fun moveLayerUp(id: String) {
        mutateDesign { design ->
            val list = design.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx in 0 until list.lastIndex) {
                val item = list.removeAt(idx)
                list.add(idx + 1, item)
            }
            design.copy(layers = list)
        }
    }

    fun moveLayerDown(id: String) {
        mutateDesign { design ->
            val list = design.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx > 0) {
                val item = list.removeAt(idx)
                list.add(idx - 1, item)
            }
            design.copy(layers = list)
        }
    }

    fun deleteLayer(id: String) {
        mutateDesign { design ->
            design.copy(layers = design.layers.filterNot { it.id == id })
        }
        if (_uiState.value.selectedLayerId == id) {
            _uiState.update { it.copy(selectedLayerId = it.design.layers.lastOrNull()?.id) }
        }
    }

    fun saveDesign(setAsActive: Boolean = true) {
        val design = _uiState.value.design
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repository.save(design, select = setAsActive)
            _uiState.update {
                it.copy(
                    isSaving = false,
                    statusMessage = "Saved \"${design.name}\" locally."
                )
            }
        }
    }

    fun exportToUri(format: ExportFormat, uri: Uri) {
        viewModelScope.launch {
            val result = exportManager.exportToUri(_uiState.value.design, format, uri)
            _uiState.update {
                it.copy(
                    statusMessage = result.getOrElse { err -> "Export failed: ${err.message}" }
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val repository: WatchFaceRepository,
        private val exportManager: ThemeExportManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EditorViewModel(repository, exportManager) as T
        }
    }
}
