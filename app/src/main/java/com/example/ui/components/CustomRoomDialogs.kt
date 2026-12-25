package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.FacingDirection
import com.example.data.model.FloorRoom
import com.example.data.model.OpeningItem
import com.example.data.model.OpeningKind
import com.example.data.model.OpeningPreset
import com.example.data.model.RoomAnchor
import com.example.data.model.RoomType
import com.example.data.model.formatFeetDecimal
import com.example.data.model.formatNumberSqFt
import com.example.data.model.formatOpeningTag
import com.example.domain.FloorPlanGenerator
import com.example.ui.theme.JetBrainsMono
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCustomRoomDialog(
    onDismiss: () -> Unit,
    onAddRoom: (name: String, type: RoomType, widthFt: Float, lengthFt: Float, anchor: RoomAnchor) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var widthText by remember { mutableStateOf("10.0") }
    var lengthText by remember { mutableStateOf("12.0") }
    var selectedType by remember { mutableStateOf(RoomType.BEDROOM) }
    var selectedAnchor by remember { mutableStateOf(RoomAnchor.AUTO) }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    val selectableTypes = remember {
        listOf(
            RoomType.BEDROOM,
            RoomType.LIVING,
            RoomType.KITCHEN,
            RoomType.BATHROOM,
            RoomType.POOJA,
            RoomType.STORE,
            RoomType.UTILITY,
            RoomType.OTHER
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Custom Room", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(26) },
                    label = { Text("Room Name") },
                    placeholder = { Text("e.g., Study, Store, Guest Room") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_room_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("Width (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_room_width_input")
                    )
                    OutlinedTextField(
                        value = lengthText,
                        onValueChange = { lengthText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("Length (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_room_length_input")
                    )
                }

                // Room Type Dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Room Type") },
                        trailingIcon = {
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { typeMenuExpanded = true }
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { typeMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = typeMenuExpanded,
                        onDismissRequest = { typeMenuExpanded = false }
                    ) {
                        selectableTypes.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = {
                                    selectedType = t
                                    typeMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Placement / Anchor options
                Text(
                    text = "Placement / Anchor",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoomAnchor.entries.forEach { anchor ->
                        FilterChip(
                            selected = selectedAnchor == anchor,
                            onClick = { selectedAnchor = anchor },
                            label = { Text(anchor.label) }
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = widthText.toFloatOrNull()?.coerceIn(2.5f, 40f) ?: 10f
                    val l = lengthText.toFloatOrNull()?.coerceIn(2.5f, 40f) ?: 12f
                    onAddRoom(name, selectedType, w, l, selectedAnchor)
                },
                modifier = Modifier.testTag("confirm_add_custom_room_button")
            ) {
                Text("Add Room")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOpeningPresetDialog(
    onDismiss: () -> Unit,
    onAddPreset: (label: String, kind: OpeningKind, widthFt: Float, heightFt: Float) -> Unit
) {
    var kind by remember { mutableStateOf(OpeningKind.WINDOW) }
    var label by remember { mutableStateOf("") }
    var widthText by remember { mutableStateOf("6.0") }
    var heightText by remember { mutableStateOf("5.0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Custom Opening Size", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    OpeningKind.entries.forEachIndexed { idx, k ->
                        SegmentedButton(
                            selected = kind == k,
                            onClick = { kind = k },
                            shape = SegmentedButtonDefaults.itemShape(idx, OpeningKind.entries.size),
                            label = { Text(k.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(24) },
                    label = { Text("Preset Label (optional)") },
                    placeholder = { Text("e.g., French Window, Sliding Door") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("Width (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("opening_preset_width_input")
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("Height (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("opening_preset_height_input")
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = widthText.toFloatOrNull()?.coerceIn(1.0f, 12.0f) ?: 4.0f
                    val h = heightText.toFloatOrNull()?.coerceIn(1.0f, 10.0f) ?: 4.0f
                    onAddPreset(label, kind, w, h)
                },
                modifier = Modifier.testTag("confirm_add_opening_preset_button")
            ) {
                Text("Save Preset")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdvancedRoomEditDialog(
    room: FloorRoom,
    plotFacing: FacingDirection,
    customPresets: List<OpeningPreset>,
    existingRoomOpenings: List<OpeningItem>,
    hasSizeOverride: Boolean,
    onDismiss: () -> Unit,
    onSaveDetails: (name: String, widthFt: Float, lengthFt: Float, resetSize: Boolean) -> Unit,
    onDeleteCustomRoom: () -> Unit,
    onAddOpening: (OpeningItem) -> Unit,
    onRemoveOpening: (openingId: String) -> Unit
) {
    var name by remember(room.id) { mutableStateOf(room.displayName) }
    var widthText by remember(room.id) { mutableStateOf(formatFeetDecimal(room.widthFt)) }
    var lengthText by remember(room.id) { mutableStateOf(formatFeetDecimal(room.lengthFt)) }

    var openingKind by remember { mutableStateOf(OpeningKind.WINDOW) }
    var selectedCardinal by remember { mutableStateOf(FacingDirection.NORTH) }
    var opWidthText by remember { mutableStateOf("4.0") }
    var opHeightText by remember { mutableStateOf("4.0") }

    val liveW = widthText.toFloatOrNull() ?: room.widthFt
    val liveL = lengthText.toFloatOrNull() ?: room.lengthFt
    val liveArea = liveW * liveL

    val builtInQuickPresets = remember(openingKind) {
        if (openingKind == OpeningKind.DOOR) {
            listOf(
                OpeningPreset("d_25", "2.5'×7'", OpeningKind.DOOR, 2.5f, 7f),
                OpeningPreset("d_30", "3'×7'", OpeningKind.DOOR, 3.0f, 7f),
                OpeningPreset("d_35", "3.5'×7'", OpeningKind.DOOR, 3.5f, 7f),
                OpeningPreset("d_40", "4'×7'", OpeningKind.DOOR, 4.0f, 7f)
            )
        } else {
            listOf(
                OpeningPreset("w_20", "V 2'×1.5'", OpeningKind.WINDOW, 2.0f, 1.5f),
                OpeningPreset("w_30", "3'×3'", OpeningKind.WINDOW, 3.0f, 3.0f),
                OpeningPreset("w_40", "4'×4'", OpeningKind.WINDOW, 4.0f, 4.0f),
                OpeningPreset("w_50", "5'×4'", OpeningKind.WINDOW, 5.0f, 4.0f)
            )
        }
    }
    val allPresets = builtInQuickPresets + customPresets.filter { it.kind == openingKind }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (room.isCustom) "Edit Custom Room" else "Edit Room",
                    style = MaterialTheme.typography.titleLarge
                )
                if (room.isCustom) {
                    IconButton(onClick = onDeleteCustomRoom) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete custom room",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "${room.type.label}  •  ${formatNumberSqFt(liveArea)} sq ft",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (room.vastuTag != null) {
                            Text(
                                text = "Vastu Zone: ${room.vastuTag}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(26) },
                    label = { Text("Room Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("Width (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("room_width_input")
                    )
                    OutlinedTextField(
                        value = lengthText,
                        onValueChange = { lengthText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("Length (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("room_length_input")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Per-room Door / Window Picker with Wall Selector (N/S/E/W)
                Text(
                    text = "Add / Override Door or Window",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    OpeningKind.entries.forEachIndexed { idx, k ->
                        SegmentedButton(
                            selected = openingKind == k,
                            onClick = {
                                openingKind = k
                                if (k == OpeningKind.DOOR) {
                                    opWidthText = "3.0"
                                    opHeightText = "7.0"
                                } else {
                                    opWidthText = "4.0"
                                    opHeightText = "4.0"
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, OpeningKind.entries.size),
                            icon = {
                                Icon(
                                    imageVector = if (k == OpeningKind.DOOR) Icons.Rounded.DoorFront else Icons.Rounded.Window,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(k.label) }
                        )
                    }
                }

                // Cardinal Wall Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FacingDirection.entries.forEach { dir ->
                        FilterChip(
                            selected = selectedCardinal == dir,
                            onClick = { selectedCardinal = dir },
                            label = { Text(dir.shortLabel, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Preset size chips (built-in + user custom presets!)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allPresets.forEach { preset ->
                        FilterChip(
                            selected = opWidthText.toFloatOrNull() == preset.widthFt && opHeightText.toFloatOrNull() == preset.heightFt,
                            onClick = {
                                opWidthText = formatFeetDecimal(preset.widthFt)
                                opHeightText = formatFeetDecimal(preset.heightFt)
                            },
                            label = {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono)
                                )
                            }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = opWidthText,
                        onValueChange = { opWidthText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("W (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = opHeightText,
                        onValueChange = { opHeightText = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("H (ft)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val w = opWidthText.toFloatOrNull()?.coerceIn(1.0f, 12.0f) ?: 3.0f
                            val h = opHeightText.toFloatOrNull()?.coerceIn(1.0f, 10.0f) ?: 4.0f
                            val wall = FloorPlanGenerator.cardinalToWallSide(selectedCardinal, plotFacing)
                            val prefix = if (openingKind == OpeningKind.DOOR) "D" else if (h <= 2f) "V" else "W"
                            onAddOpening(
                                OpeningItem(
                                    id = "ro_${UUID.randomUUID().toString().take(6)}",
                                    kind = openingKind,
                                    side = wall,
                                    widthFt = w,
                                    heightFt = h,
                                    offsetRatio = 0.5f,
                                    label = formatOpeningTag(prefix, w)
                                )
                            )
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Apply")
                    }
                }

                // Active custom per-room openings list
                if (existingRoomOpenings.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Custom Openings on this Room",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        existingRoomOpenings.forEach { item ->
                            val wallDir = FloorPlanGenerator.wallSideToCardinal(item.side, plotFacing)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${item.kind.label} • ${wallDir.label} wall • ${formatFeetDecimal(item.widthFt)}'×${formatFeetDecimal(item.heightFt)}'",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onRemoveOpening(item.id) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete_plan),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (!room.isCustom && hasSizeOverride) {
                    TextButton(
                        onClick = { onSaveDetails(name, liveW, liveL, true) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Reset Size")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = widthText.toFloatOrNull()?.coerceIn(2.5f, 50f) ?: room.widthFt
                    val l = lengthText.toFloatOrNull()?.coerceIn(2.5f, 50f) ?: room.lengthFt
                    onSaveDetails(name, w, l, false)
                },
                modifier = Modifier.testTag("save_room_label_button")
            ) {
                Text("Save")
            }
        }
    )
}
