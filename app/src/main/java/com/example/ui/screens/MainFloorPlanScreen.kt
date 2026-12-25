package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BlueprintTheme
import com.example.data.model.PlotPreset
import com.example.ui.FloorPlanUiState
import com.example.ui.FloorPlanViewModel
import com.example.ui.canvas.InteractiveBlueprintView
import com.example.ui.components.AddCustomRoomDialog
import com.example.ui.components.AddOpeningPresetDialog
import com.example.ui.components.AdvancedRoomEditDialog
import com.example.ui.components.AreaSummaryCard
import com.example.ui.components.ConfigBottomSheet
import com.example.ui.components.ExportShareSheet
import com.example.ui.components.SavePlanDialog
import com.example.ui.components.SavedPlansSheet
import com.example.ui.theme.JetBrainsMono
import kotlin.math.roundToInt

@Composable
fun MainFloorPlanScreen(
    uiState: FloorPlanUiState,
    viewModel: FloorPlanViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddCustomRoomDialog by remember { mutableStateOf(false) }
    var showAddOpeningPresetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Studio Header Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            Text(
                                text = "${uiState.plan.plotWidthFt.roundToInt()}×${uiState.plan.plotLengthFt.roundToInt()} ft • ${uiState.config.layoutPreset.label} • ${uiState.config.facing.label} Facing",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = viewModel::toggleBlueprintTheme,
                            modifier = Modifier.testTag("toggle_theme_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = stringResource(R.string.cd_blueprint_theme),
                                tint = if (uiState.config.blueprintTheme == BlueprintTheme.CLASSIC_BLUE) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setSaveDialogVisible(true) },
                            modifier = Modifier.testTag("save_plan_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = stringResource(R.string.cd_save_plan),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setSavedSheetVisible(true) },
                            modifier = Modifier.testTag("saved_plans_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_saved_plans),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Quick single-tap layer & preset bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = uiState.config.vastuEnabled,
                            onClick = viewModel::toggleVastu,
                            label = { Text("Vastu") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("quick_vastu_chip")
                        )
                        FilterChip(
                            selected = uiState.config.showFurniture,
                            onClick = viewModel::toggleFurniture,
                            label = { Text("Furniture") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Chair,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("quick_furniture_chip")
                        )
                        FilterChip(
                            selected = uiState.config.showGrid,
                            onClick = viewModel::toggleGrid,
                            label = { Text("Grid") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.GridOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("quick_grid_chip")
                        )
                        FilterChip(
                            selected = uiState.config.blueprintTheme == BlueprintTheme.CLASSIC_BLUE,
                            onClick = viewModel::toggleBlueprintTheme,
                            label = {
                                Text(
                                    if (uiState.config.blueprintTheme == BlueprintTheme.CLASSIC_BLUE) "Blue CAD" else "White CAD"
                                )
                            },
                            modifier = Modifier.testTag("quick_blueprint_chip")
                        )

                        Spacer(modifier = Modifier.width(2.dp))

                        listOf(PlotPreset.P_20X40, PlotPreset.P_20X60, PlotPreset.P_25X50, PlotPreset.P_30X40).forEach { preset ->
                            val isSelected = uiState.plan.plotWidthFt.roundToInt() == preset.widthFt.roundToInt() &&
                                uiState.plan.plotLengthFt.roundToInt() == preset.lengthFt.roundToInt()
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.applyPlotPreset(preset) },
                                label = {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono)
                                    )
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            // Full-bleed Interactive 2D Blueprint Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                InteractiveBlueprintView(
                    plan = uiState.plan,
                    zoomScale = uiState.zoomScale,
                    panOffset = uiState.panOffset,
                    selectedRoomId = uiState.selectedRoom?.id,
                    onTransform = viewModel::applyTransform,
                    onRoomTapped = viewModel::selectRoomForEdit,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left live zoom percentage badge
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    tonalElevation = 4.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "${(uiState.zoomScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                // Floating Zoom In, Zoom Out, Reset View pill controls (48dp touch targets!)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 6.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = viewModel::zoomIn,
                            modifier = Modifier.testTag("zoom_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_zoom_in),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.width(28.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        IconButton(
                            onClick = viewModel::zoomOut,
                            modifier = Modifier.testTag("zoom_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.cd_zoom_out),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.width(28.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        IconButton(
                            onClick = viewModel::resetView,
                            modifier = Modifier.testTag("zoom_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = stringResource(R.string.cd_zoom_reset),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // Gentle interaction tip at bottom center of canvas
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.zoomScale <= 1.05f && !uiState.isSummaryExpanded,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        tonalElevation = 3.dp
                    ) {
                        Text(
                            text = "Tap any room to rename • Pinch to zoom",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Expandable Bottom Area Summary & Construction Cost Card
            AreaSummaryCard(
                plan = uiState.plan,
                expanded = uiState.isSummaryExpanded,
                onToggleExpand = viewModel::toggleSummaryExpanded,
                onCostRateChanged = viewModel::setCostRate,
                onOpenCustomize = { viewModel.setConfigSheetVisible(true) },
                onOpenExport = { viewModel.setExportSheetVisible(true) }
            )
        }
    }

    // --- Modal Bottom Sheets & Dialogs ---
    if (uiState.showConfigSheet) {
        ConfigBottomSheet(
            config = uiState.config,
            onDismiss = { viewModel.setConfigSheetVisible(false) },
            onApplyPlotPreset = viewModel::applyPlotPreset,
            onDimensionsChanged = viewModel::setPlotDimensions,
            onFacingChanged = viewModel::setFacing,
            onVastuChanged = viewModel::setVastuEnabled,
            onSetbacksChanged = viewModel::updateSetbacks,
            onLayoutPresetChanged = viewModel::setLayoutPreset,
            onBedroomCountChanged = viewModel::setBedroomCount,
            onIncludeLivingChanged = viewModel::setIncludeLiving,
            onAttachedBathChanged = viewModel::setAttachedBath,
            onCommonBathChanged = viewModel::setCommonBath,
            onKitchenTypeChanged = viewModel::setKitchenType,
            onStaircasePlacementChanged = viewModel::setStaircasePlacement,
            onIncludeParkingChanged = viewModel::setIncludeParking,
            onIncludePoojaChanged = viewModel::setIncludePooja,
            onIncludeStoreChanged = viewModel::setIncludeStore,
            onIncludeOtsChanged = viewModel::setIncludeOts,
            onToggleFurniture = viewModel::toggleFurniture,
            onToggleGrid = viewModel::toggleGrid,
            onBlueprintThemeChanged = viewModel::setBlueprintTheme,
            activeRooms = uiState.plan.rooms,
            onAddCustomRoomClick = { showAddCustomRoomDialog = true },
            onEditRoomClick = { room -> viewModel.selectRoomForEdit(room) },
            onDeleteCustomRoom = viewModel::deleteCustomRoom,
            onGlobalOpeningsChanged = viewModel::updateGlobalOpenings,
            onAddOpeningPresetClick = { showAddOpeningPresetDialog = true },
            onDeleteOpeningPreset = viewModel::deleteCustomOpeningPreset
        )
    }

    if (showAddCustomRoomDialog) {
        AddCustomRoomDialog(
            onDismiss = { showAddCustomRoomDialog = false },
            onAddRoom = { name, type, w, l, anchor ->
                viewModel.addCustomRoom(name, type, w, l, anchor)
                showAddCustomRoomDialog = false
            }
        )
    }

    if (showAddOpeningPresetDialog) {
        AddOpeningPresetDialog(
            onDismiss = { showAddOpeningPresetDialog = false },
            onAddPreset = { label, kind, w, h ->
                viewModel.addCustomOpeningPreset(label, kind, w, h)
                showAddOpeningPresetDialog = false
            }
        )
    }

    if (uiState.showSavedSheet) {
        SavedPlansSheet(
            savedPlans = uiState.savedPlans,
            activePlanId = uiState.config.planId,
            onDismiss = { viewModel.setSavedSheetVisible(false) },
            onSaveCurrentClick = {
                viewModel.setSavedSheetVisible(false)
                viewModel.setSaveDialogVisible(true)
            },
            onLoadPlan = viewModel::loadSavedPlan,
            onDeletePlan = viewModel::deleteSavedPlan,
            onRenamePlan = viewModel::renameSavedPlan
        )
    }

    if (uiState.showExportSheet) {
        ExportShareSheet(
            isExporting = uiState.isExporting,
            onDismiss = { viewModel.setExportSheetVisible(false) },
            onSavePlan = {
                viewModel.setExportSheetVisible(false)
                viewModel.setSaveDialogVisible(true)
            },
            onDownloadPng = { viewModel.downloadPng(context) },
            onExportPdf = { viewModel.exportPdf(context, shareImmediately = false) },
            onSharePdfWhatsApp = { viewModel.exportPdf(context, shareImmediately = true, preferWhatsApp = true) },
            onSharePngWhatsApp = { viewModel.sharePng(context, preferWhatsApp = true) },
            onSharePdfGeneral = { viewModel.exportPdf(context, shareImmediately = true, preferWhatsApp = false) }
        )
    }

    if (uiState.showSaveDialog) {
        SavePlanDialog(
            initialTitle = uiState.config.planTitle,
            onDismiss = { viewModel.setSaveDialogVisible(false) },
            onSave = { title, saveAsCopy -> viewModel.saveCurrentPlanAs(title, saveAsCopy) }
        )
    }

    uiState.selectedRoom?.let { room ->
        AdvancedRoomEditDialog(
            room = room,
            plotFacing = uiState.config.facing,
            customPresets = uiState.config.customOpeningPresets,
            existingRoomOpenings = uiState.config.roomOpeningsOverrides[room.id] ?: emptyList(),
            hasSizeOverride = uiState.config.roomSizeOverrides.containsKey(room.id),
            onDismiss = viewModel::dismissRoomEdit,
            onSaveDetails = { name, w, l, resetSize ->
                viewModel.updateRoomDetails(room.id, name, w, l, resetSize)
            },
            onDeleteCustomRoom = { viewModel.deleteCustomRoom(room.id) },
            onAddOpening = { item -> viewModel.addRoomOpening(room.id, item) },
            onRemoveOpening = { openingId -> viewModel.removeRoomOpening(room.id, openingId) }
        )
    }
}
