package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BlueprintTheme
import com.example.data.model.FacingDirection
import com.example.data.model.FloorPlanConfig
import com.example.data.model.KitchenType
import com.example.data.model.LayoutPreset
import com.example.data.model.PlotPreset
import com.example.data.model.Setbacks
import com.example.data.model.StaircasePlacement
import com.example.ui.theme.JetBrainsMono
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConfigBottomSheet(
    config: FloorPlanConfig,
    onDismiss: () -> Unit,
    onApplyPlotPreset: (PlotPreset) -> Unit,
    onDimensionsChanged: (Float, Float) -> Unit,
    onFacingChanged: (FacingDirection) -> Unit,
    onVastuChanged: (Boolean) -> Unit,
    onSetbacksChanged: (Setbacks) -> Unit,
    onLayoutPresetChanged: (LayoutPreset) -> Unit,
    onBedroomCountChanged: (Int) -> Unit,
    onIncludeLivingChanged: (Boolean) -> Unit,
    onAttachedBathChanged: (Boolean) -> Unit,
    onCommonBathChanged: (Boolean) -> Unit,
    onKitchenTypeChanged: (KitchenType) -> Unit,
    onStaircasePlacementChanged: (StaircasePlacement) -> Unit,
    onIncludeParkingChanged: (Boolean) -> Unit,
    onIncludePoojaChanged: (Boolean) -> Unit,
    onIncludeStoreChanged: (Boolean) -> Unit,
    onIncludeOtsChanged: (Boolean) -> Unit,
    onToggleFurniture: () -> Unit,
    onToggleGrid: () -> Unit,
    onBlueprintThemeChanged: (BlueprintTheme) -> Unit,
    activeRooms: List<com.example.data.model.FloorRoom> = emptyList(),
    onAddCustomRoomClick: () -> Unit = {},
    onEditRoomClick: (com.example.data.model.FloorRoom) -> Unit = {},
    onDeleteCustomRoom: (String) -> Unit = {},
    onGlobalOpeningsChanged: ((com.example.data.model.GlobalOpeningSizes) -> com.example.data.model.GlobalOpeningSizes) -> Unit = {},
    onAddOpeningPresetClick: () -> Unit = {},
    onDeleteOpeningPreset: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Plan Configuration",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Plot & Vastu") },
                    modifier = Modifier.testTag("tab_plot_vastu")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Rooms & Style") },
                    modifier = Modifier.testTag("tab_rooms_style")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedTab == 0) {
                    PlotAndVastuTab(
                        config = config,
                        onApplyPlotPreset = onApplyPlotPreset,
                        onDimensionsChanged = onDimensionsChanged,
                        onFacingChanged = onFacingChanged,
                        onVastuChanged = onVastuChanged,
                        onSetbacksChanged = onSetbacksChanged
                    )
                } else {
                    RoomsAndStyleTab(
                        config = config,
                        onLayoutPresetChanged = onLayoutPresetChanged,
                        onBedroomCountChanged = onBedroomCountChanged,
                        onIncludeLivingChanged = onIncludeLivingChanged,
                        onAttachedBathChanged = onAttachedBathChanged,
                        onCommonBathChanged = onCommonBathChanged,
                        onKitchenTypeChanged = onKitchenTypeChanged,
                        onStaircasePlacementChanged = onStaircasePlacementChanged,
                        onIncludeParkingChanged = onIncludeParkingChanged,
                        onIncludePoojaChanged = onIncludePoojaChanged,
                        onIncludeStoreChanged = onIncludeStoreChanged,
                        onIncludeOtsChanged = onIncludeOtsChanged,
                        onToggleFurniture = onToggleFurniture,
                        onToggleGrid = onToggleGrid,
                        onBlueprintThemeChanged = onBlueprintThemeChanged,
                        activeRooms = activeRooms,
                        onAddCustomRoomClick = onAddCustomRoomClick,
                        onEditRoomClick = onEditRoomClick,
                        onDeleteCustomRoom = onDeleteCustomRoom,
                        onGlobalOpeningsChanged = onGlobalOpeningsChanged,
                        onAddOpeningPresetClick = onAddOpeningPresetClick,
                        onDeleteOpeningPreset = onDeleteOpeningPreset
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlotAndVastuTab(
    config: FloorPlanConfig,
    onApplyPlotPreset: (PlotPreset) -> Unit,
    onDimensionsChanged: (Float, Float) -> Unit,
    onFacingChanged: (FacingDirection) -> Unit,
    onVastuChanged: (Boolean) -> Unit,
    onSetbacksChanged: (Setbacks) -> Unit
) {
    var widthText by remember(config.plotWidthFt) { mutableStateOf(config.plotWidthFt.roundToInt().toString()) }
    var lengthText by remember(config.plotLengthFt) { mutableStateOf(config.plotLengthFt.roundToInt().toString()) }

    SectionHeader("Quick Indian Plot Presets")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(PlotPreset.P_20X40, PlotPreset.P_20X60, PlotPreset.P_25X50, PlotPreset.P_30X40).forEach { preset ->
            val selected = config.plotWidthFt.roundToInt() == preset.widthFt.roundToInt() &&
                config.plotLengthFt.roundToInt() == preset.lengthFt.roundToInt()
            FilterChip(
                selected = selected,
                onClick = { onApplyPlotPreset(preset) },
                label = {
                    Text(
                        text = "${preset.label} ft",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono)
                    )
                },
                modifier = Modifier.testTag("preset_${preset.widthFt.toInt()}x${preset.lengthFt.toInt()}")
            )
        }
    }

    SectionHeader("Custom Dimensions (ft)")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = widthText,
            onValueChange = { raw ->
                widthText = raw.filter { it.isDigit() || it == '.' }.take(5)
                val parsed = widthText.toFloatOrNull()
                if (parsed != null && parsed in 12f..100f) {
                    onDimensionsChanged(parsed, config.plotLengthFt)
                }
            },
            label = { Text("Width (ft)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            suffix = { Text("ft") },
            modifier = Modifier
                .weight(1f)
                .testTag("plot_width_input")
        )
        OutlinedTextField(
            value = lengthText,
            onValueChange = { raw ->
                lengthText = raw.filter { it.isDigit() || it == '.' }.take(5)
                val parsed = lengthText.toFloatOrNull()
                if (parsed != null && parsed in 20f..120f) {
                    onDimensionsChanged(config.plotWidthFt, parsed)
                }
            },
            label = { Text("Length (ft)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            suffix = { Text("ft") },
            modifier = Modifier
                .weight(1f)
                .testTag("plot_length_input")
        )
    }

    SectionHeader("Plot Facing Direction")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FacingDirection.entries.forEach { dir ->
            val selected = config.facing == dir
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .clickable { onFacingChanged(dir) }
                    .testTag("facing_${dir.name.lowercase()}")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = dir.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    // Vastu Toggle Card
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (config.vastuEnabled) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Basic Vastu Alignment",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Auto-aligns Kitchen (SE / Agni Kon) & Master Bedroom (SW / Nairutya).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = config.vastuEnabled,
                onCheckedChange = onVastuChanged,
                modifier = Modifier.testTag("vastu_switch")
            )
        }
    }

    SectionHeader("Setback / Open Margins (ft)")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SetbackStepper(
                label = "Front",
                valueFt = config.setbacks.frontFt,
                onChange = { onSetbacksChanged(config.setbacks.copy(frontFt = it)) },
                modifier = Modifier.weight(1f)
            )
            SetbackStepper(
                label = "Back",
                valueFt = config.setbacks.backFt,
                onChange = { onSetbacksChanged(config.setbacks.copy(backFt = it)) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SetbackStepper(
                label = "Left",
                valueFt = config.setbacks.leftFt,
                onChange = { onSetbacksChanged(config.setbacks.copy(leftFt = it)) },
                modifier = Modifier.weight(1f)
            )
            SetbackStepper(
                label = "Right",
                valueFt = config.setbacks.rightFt,
                onChange = { onSetbacksChanged(config.setbacks.copy(rightFt = it)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RoomsAndStyleTab(
    config: FloorPlanConfig,
    onLayoutPresetChanged: (LayoutPreset) -> Unit,
    onBedroomCountChanged: (Int) -> Unit,
    onIncludeLivingChanged: (Boolean) -> Unit,
    onAttachedBathChanged: (Boolean) -> Unit,
    onCommonBathChanged: (Boolean) -> Unit,
    onKitchenTypeChanged: (KitchenType) -> Unit,
    onStaircasePlacementChanged: (StaircasePlacement) -> Unit,
    onIncludeParkingChanged: (Boolean) -> Unit,
    onIncludePoojaChanged: (Boolean) -> Unit,
    onIncludeStoreChanged: (Boolean) -> Unit,
    onIncludeOtsChanged: (Boolean) -> Unit,
    onToggleFurniture: () -> Unit,
    onToggleGrid: () -> Unit,
    onBlueprintThemeChanged: (BlueprintTheme) -> Unit,
    activeRooms: List<com.example.data.model.FloorRoom>,
    onAddCustomRoomClick: () -> Unit,
    onEditRoomClick: (com.example.data.model.FloorRoom) -> Unit,
    onDeleteCustomRoom: (String) -> Unit,
    onGlobalOpeningsChanged: ((com.example.data.model.GlobalOpeningSizes) -> com.example.data.model.GlobalOpeningSizes) -> Unit,
    onAddOpeningPresetClick: () -> Unit,
    onDeleteOpeningPreset: (String) -> Unit
) {
    SectionHeader("Layout Preset")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        LayoutPreset.entries.forEachIndexed { idx, preset ->
            SegmentedButton(
                selected = config.layoutPreset == preset,
                onClick = { onLayoutPresetChanged(preset) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = LayoutPreset.entries.size),
                label = { Text(preset.label, maxLines = 1) },
                modifier = Modifier.testTag("layout_${preset.name.lowercase()}")
            )
        }
    }

    SectionHeader("Bedrooms & Bathrooms")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf(1, 2).forEachIndexed { idx, count ->
            SegmentedButton(
                selected = config.bedroomCount == count,
                onClick = { onBedroomCountChanged(count) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                icon = {
                    if (config.bedroomCount == count) {
                        Icon(Icons.Rounded.Bed, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                },
                label = { Text("$count Bedroom${if (count > 1) "s" else ""}") }
            )
        }
    }

    ToggleRow("Living Room / Hall", "Spacious main reception area", Icons.Rounded.Weekend, config.includeLiving, onIncludeLivingChanged)
    ToggleRow("Attached Bathroom", "En-suite attached to Master Bedroom", Icons.Rounded.CheckCircle, config.attachedBathEnabled, onAttachedBathChanged)
    ToggleRow("Common Bathroom", "Accessible from hall / bedroom 2", Icons.Rounded.CheckCircle, config.commonBathEnabled, onCommonBathChanged)

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    SectionHeader("Kitchen & Staircase")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        KitchenType.entries.forEachIndexed { idx, type ->
            SegmentedButton(
                selected = config.kitchenType == type,
                onClick = { onKitchenTypeChanged(type) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = KitchenType.entries.size),
                icon = {
                    if (config.kitchenType == type) {
                        Icon(Icons.Rounded.Kitchen, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                },
                label = { Text("${type.label} Kitchen") }
            )
        }
    }

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        StaircasePlacement.entries.forEachIndexed { idx, place ->
            SegmentedButton(
                selected = config.staircasePlacement == place,
                onClick = { onStaircasePlacementChanged(place) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = StaircasePlacement.entries.size),
                icon = {
                    if (config.staircasePlacement == place) {
                        Icon(Icons.Rounded.Stairs, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                },
                label = { Text(place.label, maxLines = 1) }
            )
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    SectionHeader("Optional Indian Home Spaces")
    ToggleRow("Parking / Porch", "Front car/bike parking area with main gate", Icons.Rounded.DirectionsCar, config.includeParking, onIncludeParkingChanged)
    ToggleRow("Pooja Room", "Compact prayer room aligned toward Ishanya", Icons.Rounded.AutoAwesome, config.includePooja, onIncludePoojaChanged)
    ToggleRow("Store Room", "Utility / pantry storage space", Icons.Rounded.CheckCircle, config.includeStore, onIncludeStoreChanged)
    ToggleRow("OTS Ventilation Duct", "Open-to-sky shaft for light & air in narrow plots", Icons.Rounded.WbSunny, config.includeOts, onIncludeOtsChanged)

    CustomRoomsAndOpeningsSection(
        activeRooms = activeRooms,
        globalOpenings = config.globalOpenings,
        customPresets = config.customOpeningPresets,
        onAddCustomRoomClick = onAddCustomRoomClick,
        onEditRoomClick = onEditRoomClick,
        onDeleteCustomRoom = onDeleteCustomRoom,
        onGlobalOpeningsChanged = onGlobalOpeningsChanged,
        onAddOpeningPresetClick = onAddOpeningPresetClick,
        onDeleteOpeningPreset = onDeleteOpeningPreset
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    SectionHeader("Blueprint Appearance")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        BlueprintTheme.entries.forEachIndexed { idx, theme ->
            SegmentedButton(
                selected = config.blueprintTheme == theme,
                onClick = { onBlueprintThemeChanged(theme) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = BlueprintTheme.entries.size),
                label = { Text(theme.label, maxLines = 1) },
                modifier = Modifier.testTag("blueprint_theme_${theme.name.lowercase()}")
            )
        }
    }
    ToggleRow("Furniture Silhouettes", "Bed, sofa, dining, kitchen slab & WC icons", Icons.Rounded.LightMode, config.showFurniture) { onToggleFurniture() }
    ToggleRow("Drafting Grid Lines", "Show 1 ft minor / 5 ft major CAD grid", Icons.Rounded.GridOn, config.showGrid) { onToggleGrid() }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SetbackStepper(
    label: String,
    valueFt: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { onChange((valueFt - 1f).coerceAtLeast(0f)) }
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label setback", modifier = Modifier.size(18.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "${valueFt.roundToInt()} ft",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = { onChange((valueFt + 1f).coerceAtMost(15f)) }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $label setback", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
