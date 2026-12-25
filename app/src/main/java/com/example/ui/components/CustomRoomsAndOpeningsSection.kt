package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FloorRoom
import com.example.data.model.GlobalOpeningSizes
import com.example.data.model.OpeningKind
import com.example.data.model.OpeningPreset
import com.example.data.model.formatFeetDecimal
import com.example.data.model.formatNumberSqFt
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomRoomsAndOpeningsSection(
    activeRooms: List<FloorRoom>,
    globalOpenings: GlobalOpeningSizes,
    customPresets: List<OpeningPreset>,
    onAddCustomRoomClick: () -> Unit,
    onEditRoomClick: (FloorRoom) -> Unit,
    onDeleteCustomRoom: (String) -> Unit,
    onGlobalOpeningsChanged: ((GlobalOpeningSizes) -> GlobalOpeningSizes) -> Unit,
    onAddOpeningPresetClick: () -> Unit,
    onDeleteOpeningPreset: (String) -> Unit
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // --- 1. Custom Rooms & Sizes ---
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Custom Rooms & Opening Sizes",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Button(
            onClick = onAddCustomRoomClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_custom_room_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("+ Add Custom Room")
        }

        // Editable list of ALL active rooms (preset + custom)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            activeRooms.forEach { room ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (room.isCustom) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = if (room.isCustom) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = room.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (room.isCustom) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.secondary
                                    ) {
                                        Text(
                                            text = "Custom",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${room.decimalSizeLabel}  •  ${formatNumberSqFt(room.areaSqFt)} sq ft",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { onEditRoomClick(room) },
                            modifier = Modifier.testTag("edit_room_${room.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit ${room.displayName}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        if (room.isCustom) {
                            IconButton(
                                onClick = { onDeleteCustomRoom(room.id) },
                                modifier = Modifier.testTag("delete_room_${room.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${room.displayName}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // --- 2. Global Doors & Windows Sizes ---
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Doors & Windows Sizes",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )

        val customDoorChoices = customPresets
            .filter { it.kind == OpeningKind.DOOR }
            .map { it.widthFt to it.heightFt }
        val customWindowChoices = customPresets
            .filter { it.kind == OpeningKind.WINDOW }
            .map { it.widthFt to it.heightFt }

        OpeningSizeDropdownRow(
            icon = Icons.Rounded.DoorFront,
            title = "Main Door Size",
            currentW = globalOpenings.mainDoorWidthFt,
            currentH = globalOpenings.mainDoorHeightFt,
            options = (listOf(3.5f to 7f, 4f to 7f, 4.5f to 7.5f, 3f to 7f) + customDoorChoices).distinct(),
            onSelected = { w, h ->
                onGlobalOpeningsChanged { it.copy(mainDoorWidthFt = w, mainDoorHeightFt = h) }
            }
        )
        OpeningSizeDropdownRow(
            icon = Icons.Rounded.DoorFront,
            title = "Room Door Size",
            currentW = globalOpenings.roomDoorWidthFt,
            currentH = globalOpenings.roomDoorHeightFt,
            options = (listOf(2.75f to 7f, 3f to 7f, 3.25f to 7f, 3.5f to 7f) + customDoorChoices).distinct(),
            onSelected = { w, h ->
                onGlobalOpeningsChanged { it.copy(roomDoorWidthFt = w, roomDoorHeightFt = h) }
            }
        )
        OpeningSizeDropdownRow(
            icon = Icons.Rounded.DoorFront,
            title = "Bathroom Door Size",
            currentW = globalOpenings.bathDoorWidthFt,
            currentH = globalOpenings.bathDoorHeightFt,
            options = (listOf(2.25f to 7f, 2.5f to 7f, 2.75f to 7f, 3f to 7f) + customDoorChoices).distinct(),
            onSelected = { w, h ->
                onGlobalOpeningsChanged { it.copy(bathDoorWidthFt = w, bathDoorHeightFt = h) }
            }
        )
        OpeningSizeDropdownRow(
            icon = Icons.Rounded.Window,
            title = "Standard Window Size",
            currentW = globalOpenings.standardWindowWidthFt,
            currentH = globalOpenings.standardWindowHeightFt,
            options = (listOf(3f to 4f, 4f to 4f, 5f to 4f, 6f to 5f) + customWindowChoices).distinct(),
            onSelected = { w, h ->
                onGlobalOpeningsChanged { it.copy(standardWindowWidthFt = w, standardWindowHeightFt = h) }
            }
        )
        OpeningSizeDropdownRow(
            icon = Icons.Rounded.Window,
            title = "Kitchen Window Size",
            currentW = globalOpenings.kitchenWindowWidthFt,
            currentH = globalOpenings.kitchenWindowHeightFt,
            options = (listOf(2.5f to 3f, 3f to 3f, 4f to 3f, 4f to 4f) + customWindowChoices).distinct(),
            onSelected = { w, h ->
                onGlobalOpeningsChanged { it.copy(kitchenWindowWidthFt = w, kitchenWindowHeightFt = h) }
            }
        )
        OpeningSizeDropdownRow(
            icon = Icons.Rounded.Window,
            title = "Ventilator Size",
            currentW = globalOpenings.ventilatorWidthFt,
            currentH = globalOpenings.ventilatorHeightFt,
            options = (listOf(1.5f to 1.5f, 2f to 1.5f, 2.5f to 2f, 3f to 2f) + customWindowChoices).distinct(),
            onSelected = { w, h ->
                onGlobalOpeningsChanged { it.copy(ventilatorWidthFt = w, ventilatorHeightFt = h) }
            }
        )

        OutlinedButton(
            onClick = onAddOpeningPresetClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_custom_opening_preset_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("+ Add Custom Door / Window Size")
        }

        if (customPresets.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                customPresets.forEach { preset ->
                    InputChip(
                        selected = true,
                        onClick = { },
                        label = {
                            Text(
                                text = "${preset.kind.shortPrefix}: ${preset.label} (${formatFeetDecimal(preset.widthFt)}'×${formatFeetDecimal(preset.heightFt)}')",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onDeleteOpeningPreset(preset.id) },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_delete_plan),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun OpeningSizeDropdownRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    currentW: Float,
    currentH: Float,
    options: List<Pair<Float, Float>>,
    onSelected: (Float, Float) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
    ) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatFeetDecimal(currentW)}' × ${formatFeetDecimal(currentH)}'",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { (w, h) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${formatFeetDecimal(w)}' × ${formatFeetDecimal(h)}'",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono)
                            )
                        },
                        onClick = {
                            onSelected(w, h)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
