package com.example.deliverz.features.delivery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.deliverz.R
import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.core.pathfinding.hasSameCoordinatesAs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTaskBottomSheet(
  onDismiss: () -> Unit,
  onSubmit: (Priority, TaskType, String, GridPosition, GridPosition) -> Unit,
  locations: List<GridPosition>,
  availableInventory: List<String>,
  sheetState: SheetState,
  modifier: Modifier = Modifier,
  pathfinder: AStarPathfinder = AStarPathfinder(),
) {
  var selectedPriority by remember { mutableStateOf(Priority.NORMAL) }
  var selectedType by remember { mutableStateOf(TaskType.PICKUP) }
  var packageName by remember { mutableStateOf("") }
  var selectedOrigin by remember { mutableStateOf(locations.firstOrNull()) }
  var selectedDestination by remember { mutableStateOf(locations.getOrNull(1) ?: locations.firstOrNull()) }

  val isInvalid = remember(selectedOrigin, selectedDestination, packageName, selectedType) {
    val origin = selectedOrigin
    val destination = selectedDestination
    origin == null || destination == null || origin.hasSameCoordinatesAs(destination) || packageName.isBlank()
  }

  val etaPreview = remember(selectedOrigin, selectedDestination) {
    val origin = selectedOrigin
    val destination = selectedDestination
    if (origin != null && destination != null && !origin.hasSameCoordinatesAs(destination)) {
      val path = pathfinder.findPath(origin, destination)
      if (path != null) {
          ((path.size - 1).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS).formatEtaMillis()
      } else null
    } else {
      null
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
        .padding(bottom = 32.dp)
    ) {
      Text(
        text = stringResource(R.string.create_task_title),
        style = MaterialTheme.typography.headlineSmall
      )
      Spacer(modifier = Modifier.height(24.dp))

      TaskTypeSelector(
        selected = selectedType,
        onSelected = { 
            selectedType = it 
            if (it == TaskType.DROP_OFF) packageName = "" // Reset to force dropdown selection
        }
      )

      Spacer(modifier = Modifier.height(16.dp))

      if (selectedType == TaskType.PICKUP) {
          OutlinedTextField(
              value = packageName,
              onValueChange = { packageName = it },
              label = { Text("Package Name") },
              modifier = Modifier.fillMaxWidth()
          )
      } else {
          PackageDropdown(
              selected = packageName,
              onSelected = { packageName = it },
              inventory = availableInventory
          )
      }

      Spacer(modifier = Modifier.height(16.dp))

      LocationDropdown(
        label = stringResource(R.string.label_origin),
        selected = selectedOrigin,
        onSelected = { selectedOrigin = it },
        locations = locations
      )

      Spacer(modifier = Modifier.height(16.dp))

      LocationDropdown(
        label = stringResource(R.string.label_destination),
        selected = selectedDestination,
        onSelected = { selectedDestination = it },
        locations = locations
      )

      Spacer(modifier = Modifier.height(16.dp))

      PrioritySelector(
        selected = selectedPriority,
        onSelected = { selectedPriority = it }
      )

      Spacer(modifier = Modifier.height(24.dp))

      if (isInvalid) {
        val errorText = if (packageName.isBlank()) "Package name required" else stringResource(R.string.error_same_location)
        Text(
          text = errorText,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall
        )
      } else {
        etaPreview?.let {
          Text(
            text = stringResource(R.string.eta_preview, it),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
          )
        }
      }

      Spacer(modifier = Modifier.height(32.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
      ) {
        TextButton(onClick = onDismiss) {
          Text(stringResource(R.string.action_cancel))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
          onClick = {
            val origin = selectedOrigin
            val destination = selectedDestination
            if (origin != null && destination != null) {
              onSubmit(selectedPriority, selectedType, packageName, origin, destination)
            }
          },
          enabled = !isInvalid
        ) {
          Text(stringResource(R.string.action_create))
        }
      }
    }
  }
}

@Composable
private fun TaskTypeSelector(
  selected: TaskType,
  onSelected: (TaskType) -> Unit,
) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    TaskType.entries.forEach { type ->
      androidx.compose.material3.FilterChip(
        selected = selected == type,
        onClick = { onSelected(type) },
        label = { Text(type.name) }
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PackageDropdown(
  selected: String,
  onSelected: (String) -> Unit,
  inventory: List<String>,
) {
  var expanded by remember { mutableStateOf(false) }

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = it },
    modifier = Modifier.fillMaxWidth()
  ) {
    OutlinedTextField(
      value = selected,
      onValueChange = {},
      readOnly = true,
      label = { Text("Select Package from Inventory") },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
      modifier = Modifier
        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
        .fillMaxWidth()
    )

    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      if (inventory.isEmpty()) {
          DropdownMenuItem(text = { Text("No items available") }, onClick = {})
      }
      inventory.forEach { name ->
        DropdownMenuItem(
          text = { Text(name) },
          onClick = {
            onSelected(name)
            expanded = false
          },
          contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationDropdown(
  label: String,
  selected: GridPosition?,
  onSelected: (GridPosition) -> Unit,
  locations: List<GridPosition>,
) {
  var expanded by remember { mutableStateOf(false) }

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = it },
    modifier = Modifier.fillMaxWidth()
  ) {
    OutlinedTextField(
      value = selected?.let { it.label ?: "(${it.x}, ${it.y})" } ?: "",
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
      modifier = Modifier
        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
        .fillMaxWidth()
    )

    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      locations.forEach { location ->
        DropdownMenuItem(
          text = { Text(location.label ?: "(${location.x}, ${location.y})") },
          onClick = {
            onSelected(location)
            expanded = false
          },
          contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
        )
      }
    }
  }
}

@Composable
private fun PrioritySelector(
  selected: Priority,
  onSelected: (Priority) -> Unit,
) {
  Column {
    Text(text = stringResource(R.string.label_priority), style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Priority.entries.forEach { priority ->
        val isSelected = selected == priority
        androidx.compose.material3.FilterChip(
          selected = isSelected,
          onClick = { onSelected(priority) },
          label = { Text(priority.name) }
        )
      }
    }
  }
}

private fun Long.formatEtaMillis(): String {
  val totalSeconds = this / 1000
  val minutes = totalSeconds / 60
  val seconds = totalSeconds % 60
  return "%02d:%02d".format(minutes, seconds)
}
