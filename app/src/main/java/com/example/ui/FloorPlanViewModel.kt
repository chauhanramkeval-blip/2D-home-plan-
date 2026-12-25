package com.example.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BlueprintTheme
import com.example.data.model.FacingDirection
import com.example.data.model.FloorPlanConfig
import com.example.data.model.FloorRoom
import com.example.data.model.GeneratedFloorPlan
import com.example.data.model.KitchenType
import com.example.data.model.LayoutPreset
import com.example.data.model.PlotPreset
import com.example.data.model.SavedPlanEntry
import com.example.data.model.Setbacks
import com.example.data.model.StaircasePlacement
import com.example.data.repository.PlanStorageRepository
import com.example.domain.FloorPlanGenerator
import com.example.util.FloorPlanExporter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class FloorPlanUiState(
    val config: FloorPlanConfig = FloorPlanConfig(),
    val plan: GeneratedFloorPlan = FloorPlanGenerator.generate(FloorPlanConfig()),
    val savedPlans: List<SavedPlanEntry> = emptyList(),
    val zoomScale: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    val selectedRoom: FloorRoom? = null,
    val showConfigSheet: Boolean = false,
    val showSavedSheet: Boolean = false,
    val showExportSheet: Boolean = false,
    val showSaveDialog: Boolean = false,
    val isSummaryExpanded: Boolean = false,
    val isExporting: Boolean = false,
    val snackbarMessage: String? = null
)

class FloorPlanViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PlanStorageRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(FloorPlanUiState())
    val uiState: StateFlow<FloorPlanUiState> = _uiState.asStateFlow()

    private var persistJob: Job? = null

    init {
        viewModelScope.launch {
            val initialConfig = repository.activeConfigFlow.first()
            _uiState.update { state ->
                state.copy(
                    config = initialConfig,
                    plan = FloorPlanGenerator.generate(initialConfig)
                )
            }
        }
        viewModelScope.launch {
            repository.savedPlansFlow.collect { list ->
                _uiState.update { it.copy(savedPlans = list) }
            }
        }
    }

    private fun updateConfig(transform: (FloorPlanConfig) -> FloorPlanConfig) {
        _uiState.update { state ->
            val updated = transform(state.config)
            val generated = FloorPlanGenerator.generate(updated)
            state.copy(config = updated, plan = generated)
        }
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(250)
            repository.saveActiveConfig(_uiState.value.config)
        }
    }

    fun applyPlotPreset(preset: PlotPreset) {
        if (preset == PlotPreset.CUSTOM) return
        updateConfig {
            it.copy(
                plotWidthFt = preset.widthFt,
                plotLengthFt = preset.lengthFt,
                planTitle = "${preset.widthFt.toInt()}×${preset.lengthFt.toInt()} ${it.layoutPreset.label} Plan"
            )
        }
        resetView()
    }

    fun setPlotDimensions(widthFt: Float, lengthFt: Float) {
        val w = widthFt.coerceIn(12f, 100f)
        val l = lengthFt.coerceIn(20f, 120f)
        updateConfig { it.copy(plotWidthFt = w, plotLengthFt = l) }
    }

    fun setFacing(facing: FacingDirection) {
        updateConfig { it.copy(facing = facing) }
    }

    fun toggleVastu() {
        updateConfig { it.copy(vastuEnabled = !it.vastuEnabled) }
    }

    fun setVastuEnabled(enabled: Boolean) {
        updateConfig { it.copy(vastuEnabled = enabled) }
    }

    fun updateSetbacks(setbacks: Setbacks) {
        updateConfig {
            it.copy(
                setbacks = Setbacks(
                    frontFt = setbacks.frontFt.coerceIn(0f, 20f),
                    backFt = setbacks.backFt.coerceIn(0f, 20f),
                    leftFt = setbacks.leftFt.coerceIn(0f, 15f),
                    rightFt = setbacks.rightFt.coerceIn(0f, 15f)
                )
            )
        }
    }

    fun setLayoutPreset(preset: LayoutPreset) {
        updateConfig { current ->
            when (preset) {
                LayoutPreset.ONE_BHK -> current.copy(
                    layoutPreset = preset,
                    bedroomCount = 1,
                    includeLiving = true
                )
                LayoutPreset.TWO_BHK -> current.copy(
                    layoutPreset = preset,
                    bedroomCount = 2,
                    includeLiving = true
                )
                LayoutPreset.DUPLEX_GROUND -> current.copy(
                    layoutPreset = preset,
                    bedroomCount = 2,
                    includeLiving = true,
                    staircasePlacement = StaircasePlacement.INSIDE_HALL
                )
            }
        }
    }

    fun setBedroomCount(count: Int) {
        updateConfig { it.copy(bedroomCount = count.coerceIn(1, 2)) }
    }

    fun setIncludeLiving(enabled: Boolean) = updateConfig { it.copy(includeLiving = enabled) }
    fun setAttachedBath(enabled: Boolean) = updateConfig { it.copy(attachedBathEnabled = enabled) }
    fun setCommonBath(enabled: Boolean) = updateConfig { it.copy(commonBathEnabled = enabled) }
    fun setKitchenType(type: KitchenType) = updateConfig { it.copy(kitchenType = type) }
    fun setStaircasePlacement(placement: StaircasePlacement) = updateConfig { it.copy(staircasePlacement = placement) }
    fun setIncludeParking(enabled: Boolean) = updateConfig { it.copy(includeParking = enabled) }
    fun setIncludePooja(enabled: Boolean) = updateConfig { it.copy(includePooja = enabled) }
    fun setIncludeStore(enabled: Boolean) = updateConfig { it.copy(includeStore = enabled) }
    fun setIncludeOts(enabled: Boolean) = updateConfig { it.copy(includeOts = enabled) }
    fun toggleFurniture() = updateConfig { it.copy(showFurniture = !it.showFurniture) }
    fun toggleGrid() = updateConfig { it.copy(showGrid = !it.showGrid) }

    fun toggleBlueprintTheme() {
        updateConfig {
            val next = if (it.blueprintTheme == BlueprintTheme.WHITE) {
                BlueprintTheme.CLASSIC_BLUE
            } else {
                BlueprintTheme.WHITE
            }
            it.copy(blueprintTheme = next)
        }
    }

    fun setBlueprintTheme(theme: BlueprintTheme) = updateConfig { it.copy(blueprintTheme = theme) }

    fun setCostRate(ratePerSqFt: Float) {
        updateConfig { it.copy(costRatePerSqFt = ratePerSqFt.coerceIn(1500f, 2200f)) }
    }

    fun setPlanTitle(title: String) {
        val clean = title.trim().ifBlank { "Untitled Floor Plan" }
        updateConfig { it.copy(planTitle = clean) }
    }

    // --- Room Tap-to-Edit, Custom Rooms & Opening Sizes ---
    fun selectRoomForEdit(room: FloorRoom) {
        _uiState.update { it.copy(selectedRoom = room) }
    }

    fun dismissRoomEdit() {
        _uiState.update { it.copy(selectedRoom = null) }
    }

    fun renameRoom(roomId: String, newName: String) {
        val clean = newName.trim()
        updateConfig { current ->
            val updatedNames = current.customRoomNames.toMutableMap()
            if (clean.isBlank()) {
                updatedNames.remove(roomId)
            } else {
                updatedNames[roomId] = clean.take(26)
            }
            current.copy(customRoomNames = updatedNames)
        }
        _uiState.update { it.copy(selectedRoom = null, snackbarMessage = "Room label updated") }
    }

    fun addCustomRoom(
        name: String,
        type: com.example.data.model.RoomType,
        widthFt: Float,
        lengthFt: Float,
        anchor: com.example.data.model.RoomAnchor
    ) {
        val cleanName = name.trim().ifBlank { type.label }.take(26)
        val spec = com.example.data.model.CustomRoomSpec(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            type = type,
            widthFt = widthFt.coerceIn(2.5f, 40f),
            lengthFt = lengthFt.coerceIn(2.5f, 40f),
            anchor = anchor
        )
        updateConfig { current ->
            current.copy(customRooms = current.customRooms + spec)
        }
        _uiState.update { it.copy(snackbarMessage = "Added \"$cleanName\" (${widthFt}′ × ${lengthFt}′)") }
    }

    fun updateRoomDetails(
        roomId: String,
        newName: String,
        newWidthFt: Float,
        newLengthFt: Float,
        resetSize: Boolean = false
    ) {
        val cleanName = newName.trim().take(26)
        val safeW = newWidthFt.coerceIn(2.5f, 50f)
        val safeL = newLengthFt.coerceIn(2.5f, 50f)
        updateConfig { current ->
            val updatedNames = current.customRoomNames.toMutableMap()
            if (cleanName.isBlank()) updatedNames.remove(roomId) else updatedNames[roomId] = cleanName

            val isCustom = current.customRooms.any { it.id == roomId }
            if (isCustom) {
                val updatedCustom = current.customRooms.map {
                    if (it.id == roomId) {
                        it.copy(
                            name = cleanName.ifBlank { it.name },
                            widthFt = safeW,
                            lengthFt = safeL
                        )
                    } else it
                }
                current.copy(customRoomNames = updatedNames, customRooms = updatedCustom)
            } else {
                val updatedSizes = current.roomSizeOverrides.toMutableMap()
                if (resetSize) {
                    updatedSizes.remove(roomId)
                } else {
                    updatedSizes[roomId] = com.example.data.model.RoomSizeOverride(safeW, safeL)
                }
                current.copy(customRoomNames = updatedNames, roomSizeOverrides = updatedSizes)
            }
        }
        _uiState.update { it.copy(selectedRoom = null, snackbarMessage = "Room updated") }
    }

    fun deleteCustomRoom(roomId: String) {
        updateConfig { current ->
            val updatedOpenings = current.roomOpeningsOverrides.toMutableMap().apply { remove(roomId) }
            val updatedNames = current.customRoomNames.toMutableMap().apply { remove(roomId) }
            current.copy(
                customRooms = current.customRooms.filterNot { it.id == roomId },
                roomOpeningsOverrides = updatedOpenings,
                customRoomNames = updatedNames
            )
        }
        _uiState.update { state ->
            state.copy(
                selectedRoom = state.selectedRoom?.takeUnless { it.id == roomId },
                snackbarMessage = "Custom room removed"
            )
        }
    }

    fun updateGlobalOpenings(
        transform: (com.example.data.model.GlobalOpeningSizes) -> com.example.data.model.GlobalOpeningSizes
    ) {
        updateConfig { current ->
            current.copy(globalOpenings = transform(current.globalOpenings))
        }
    }

    fun addCustomOpeningPreset(
        label: String,
        kind: com.example.data.model.OpeningKind,
        widthFt: Float,
        heightFt: Float
    ) {
        val safeW = widthFt.coerceIn(1.0f, 12.0f)
        val safeH = heightFt.coerceIn(1.0f, 10.0f)
        val cleanLabel = label.trim().ifBlank { "${kind.label} ${safeW}'×${safeH}'" }.take(24)
        val preset = com.example.data.model.OpeningPreset(
            id = "op_${UUID.randomUUID().toString().take(8)}",
            label = cleanLabel,
            kind = kind,
            widthFt = safeW,
            heightFt = safeH
        )
        updateConfig { current ->
            current.copy(customOpeningPresets = current.customOpeningPresets + preset)
        }
        _uiState.update { it.copy(snackbarMessage = "Added preset \"$cleanLabel\"") }
    }

    fun deleteCustomOpeningPreset(presetId: String) {
        updateConfig { current ->
            current.copy(customOpeningPresets = current.customOpeningPresets.filterNot { it.id == presetId })
        }
    }

    fun addRoomOpening(
        roomId: String,
        opening: com.example.data.model.OpeningItem
    ) {
        updateConfig { current ->
            val map = current.roomOpeningsOverrides.toMutableMap()
            val list = (map[roomId] ?: emptyList()).filterNot {
                it.kind == opening.kind && it.side == opening.side
            } + opening
            map[roomId] = list
            current.copy(roomOpeningsOverrides = map)
        }
        // Keep open dialog synced with freshly generated room
        _uiState.update { state ->
            val refreshed = state.plan.rooms.firstOrNull { it.id == roomId }
            state.copy(selectedRoom = refreshed ?: state.selectedRoom)
        }
    }

    fun removeRoomOpening(roomId: String, openingId: String) {
        updateConfig { current ->
            val map = current.roomOpeningsOverrides.toMutableMap()
            val updated = (map[roomId] ?: emptyList()).filterNot { it.id == openingId }
            if (updated.isEmpty()) map.remove(roomId) else map[roomId] = updated
            current.copy(roomOpeningsOverrides = map)
        }
        _uiState.update { state ->
            val refreshed = state.plan.rooms.firstOrNull { it.id == roomId }
            state.copy(selectedRoom = refreshed ?: state.selectedRoom)
        }
    }

    // --- Zoom & Pan ---
    fun applyTransform(zoomDelta: Float, panDelta: Offset) {
        _uiState.update { state ->
            val newScale = (state.zoomScale * zoomDelta).coerceIn(0.75f, 4.5f)
            val maxPan = 900f * newScale
            val newPan = Offset(
                x = (state.panOffset.x + panDelta.x).coerceIn(-maxPan, maxPan),
                y = (state.panOffset.y + panDelta.y).coerceIn(-maxPan, maxPan)
            )
            state.copy(zoomScale = newScale, panOffset = newPan)
        }
    }

    fun zoomIn() = applyTransform(1.25f, Offset.Zero)
    fun zoomOut() = applyTransform(0.8f, Offset.Zero)
    fun resetView() {
        _uiState.update { it.copy(zoomScale = 1f, panOffset = Offset.Zero) }
    }

    // --- Sheets & Summary ---
    fun setConfigSheetVisible(visible: Boolean) = _uiState.update { it.copy(showConfigSheet = visible) }
    fun setSavedSheetVisible(visible: Boolean) = _uiState.update { it.copy(showSavedSheet = visible) }
    fun setExportSheetVisible(visible: Boolean) = _uiState.update { it.copy(showExportSheet = visible) }
    fun setSaveDialogVisible(visible: Boolean) = _uiState.update { it.copy(showSaveDialog = visible) }
    fun toggleSummaryExpanded() = _uiState.update { it.copy(isSummaryExpanded = !it.isSummaryExpanded) }
    fun clearSnackbar() = _uiState.update { it.copy(snackbarMessage = null) }

    // --- Saved Plans CRUD ---
    fun saveCurrentPlanAs(title: String, saveAsCopy: Boolean = false) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifBlank { _uiState.value.config.planTitle }
            val currentCfg = _uiState.value.config
            val targetId = if (saveAsCopy || currentCfg.planId.startsWith("default_")) {
                "plan_${UUID.randomUUID().toString().take(8)}"
            } else {
                currentCfg.planId
            }
            val finalConfig = currentCfg.copy(planId = targetId, planTitle = cleanTitle)
            repository.saveActiveConfig(finalConfig)
            repository.upsertSavedPlan(
                SavedPlanEntry(
                    id = targetId,
                    title = cleanTitle,
                    updatedAtMillis = System.currentTimeMillis(),
                    config = finalConfig
                )
            )
            _uiState.update {
                it.copy(
                    config = finalConfig,
                    plan = FloorPlanGenerator.generate(finalConfig),
                    showSaveDialog = false,
                    snackbarMessage = "Saved \"$cleanTitle\" locally"
                )
            }
        }
    }

    fun loadSavedPlan(entry: SavedPlanEntry) {
        viewModelScope.launch {
            repository.saveActiveConfig(entry.config)
            _uiState.update {
                it.copy(
                    config = entry.config,
                    plan = FloorPlanGenerator.generate(entry.config),
                    showSavedSheet = false,
                    zoomScale = 1f,
                    panOffset = Offset.Zero,
                    snackbarMessage = "Loaded \"${entry.title}\""
                )
            }
        }
    }

    fun renameSavedPlan(entry: SavedPlanEntry, newTitle: String) {
        viewModelScope.launch {
            val clean = newTitle.trim().ifBlank { return@launch }
            val updatedConfig = entry.config.copy(planTitle = clean)
            repository.upsertSavedPlan(
                entry.copy(title = clean, updatedAtMillis = System.currentTimeMillis(), config = updatedConfig)
            )
            if (_uiState.value.config.planId == entry.id) {
                updateConfig { it.copy(planTitle = clean) }
            }
        }
    }

    fun deleteSavedPlan(planId: String) {
        viewModelScope.launch {
            repository.deleteSavedPlan(planId)
            _uiState.update { it.copy(snackbarMessage = "Plan deleted") }
        }
    }

    // --- Export & Sharing ---
    fun downloadPng(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                val res = FloorPlanExporter.exportPngToGallery(context, _uiState.value.plan)
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        showExportSheet = false,
                        snackbarMessage = "PNG saved to ${res.displayLocation}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        snackbarMessage = "Could not export PNG: ${e.localizedMessage ?: "error"}"
                    )
                }
            }
        }
    }

    fun exportPdf(context: Context, shareImmediately: Boolean, preferWhatsApp: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                val plan = _uiState.value.plan
                val res = FloorPlanExporter.exportPdf(context, plan)
                _uiState.update { it.copy(isExporting = false, showExportSheet = false) }
                if (shareImmediately) {
                    val sentWa = FloorPlanExporter.shareExportedFile(context, res, plan, preferWhatsApp)
                    if (preferWhatsApp && !sentWa) {
                        _uiState.update { it.copy(snackbarMessage = "WhatsApp not found — opened share sheet") }
                    }
                } else {
                    _uiState.update { it.copy(snackbarMessage = "PDF saved to ${res.displayLocation}") }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        snackbarMessage = "Could not export PDF: ${e.localizedMessage ?: "error"}"
                    )
                }
            }
        }
    }

    fun sharePng(context: Context, preferWhatsApp: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                val plan = _uiState.value.plan
                val res = FloorPlanExporter.exportPngToGallery(context, plan)
                _uiState.update { it.copy(isExporting = false, showExportSheet = false) }
                val sentWa = FloorPlanExporter.shareExportedFile(context, res, plan, preferWhatsApp)
                if (preferWhatsApp && !sentWa) {
                    _uiState.update { it.copy(snackbarMessage = "WhatsApp not found — opened share sheet") }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        snackbarMessage = "Could not share PNG: ${e.localizedMessage ?: "error"}"
                    )
                }
            }
        }
    }
}
