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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.deliverz.R
import com.example.deliverz.core.pathfinding.AStarPathfinder
import com.example.deliverz.core.pathfinding.GridPosition
import com.example.deliverz.core.util.RobotConstants
import com.example.deliverz.features.delivery.domain.model.Priority
import com.example.deliverz.features.delivery.domain.model.TaskType
import com.example.deliverz.core.pathfinding.hasSameCoordinatesAs
import com.example.deliverz.theme.DeliverzTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTaskBottomSheet(
  onDismiss: () -> Unit,
  onSubmit: (Priority, TaskType, String, GridPosition, GridPosition) -> Unit,
  locations: List<GridPosition>,
  packageOptions: List<String>,
  inventory: List<String>,
  robotPosition: GridPosition,
  sheetState: SheetState,
  modifier: Modifier = Modifier,
  pathfinder: AStarPathfinder = AStarPathfinder(),
) {
  var selectedType by remember { mutableStateOf(TaskType.DELIVERY) }
  var selectedPriority by remember { mutableStateOf(Priority.NORMAL) }
  var selectedPackage by remember { mutableStateOf("") }
  
  var selectedOrigin by remember { mutableStateOf(locations.getOrNull(1)) }
  var selectedDestination by remember { mutableStateOf(locations.getOrNull(2)) }

  // Effective logic for calculations
  val effectiveOrigin = when (selectedType) {
      TaskType.DROP_OFF -> robotPosition
      else -> selectedOrigin
  }
  val effectiveDestination = when (selectedType) {
      TaskType.PICKUP -> selectedOrigin // For Pickup Only, we move to the selected origin and stop
      else -> selectedDestination
  }

  val isInvalid = remember(effectiveOrigin, effectiveDestination, selectedType, selectedPackage) {
    selectedPackage.isEmpty() || when (selectedType) {
        TaskType.DROP_OFF -> {
            effectiveDestination == null || !inventory.contains(selectedPackage)
        }
        TaskType.PICKUP -> {
            effectiveOrigin == null
        }
        else -> {
            effectiveOrigin == null || effectiveDestination == null || effectiveOrigin.hasSameCoordinatesAs(
                effectiveDestination
            )
        }
    }
  }

  val etaPreview = remember(effectiveOrigin, effectiveDestination, selectedType) {
    val start = if (selectedType == TaskType.DROP_OFF) robotPosition else effectiveOrigin
    val end = if (selectedType == TaskType.PICKUP) effectiveOrigin else effectiveDestination
    
    if (start != null && end != null && !start.hasSameCoordinatesAs(end)) {
      val path = pathfinder.findPath(start, end)
      if (path != null) {
          ((path.size - 1).coerceAtLeast(0) * RobotConstants.STEP_DELAY_MS).formatEtaMillis()
      } else null
    } else null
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
      Spacer(modifier = Modifier.height(16.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TaskType.entries.forEach { type ->
              val isEnabled = type != TaskType.DROP_OFF || inventory.isNotEmpty()
              FilterChip(
                  selected = selectedType == type,
                  onClick = { 
                      selectedType = type 
                      selectedPackage = "" // Force selection after type change
                  },
                  label = { Text(type.name.replace("_", " ").lowercase().capitalize()) },
                  enabled = isEnabled
              )
          }
      }

      Spacer(modifier = Modifier.height(16.dp))

      PackageDropdown(
          selected = selectedPackage,
          onSelected = { selectedPackage = it },
          options = if (selectedType == TaskType.DROP_OFF) inventory else packageOptions,
          label = if (selectedType == TaskType.DROP_OFF) "Select Item from Cargo" else "Package Type"
      )

      Spacer(modifier = Modifier.height(16.dp))

      if (selectedType != TaskType.DROP_OFF) {
          LocationDropdown(
            label = if (selectedType == TaskType.PICKUP) "Pick up location" else "Pick up from",
            selected = selectedOrigin,
            onSelected = { selectedOrigin = it },
            locations = locations
          )
          Spacer(modifier = Modifier.height(16.dp))
      }

      if (selectedType != TaskType.PICKUP) {
          LocationDropdown(
            label = "Deliver to",
            selected = selectedDestination,
            onSelected = { selectedDestination = it },
            locations = locations
          )
          Spacer(modifier = Modifier.height(16.dp))
      }

      PrioritySelector(
        selected = selectedPriority,
        onSelected = { selectedPriority = it }
      )

      Spacer(modifier = Modifier.height(24.dp))

      if (isInvalid) {
        val errorText = when {
            selectedPackage.isEmpty() -> "Please select a package type"
            selectedType == TaskType.DROP_OFF && inventory.isEmpty() -> "No items in cargo to drop off"
            effectiveOrigin?.hasSameCoordinatesAs(effectiveDestination ?: GridPosition(0,0)) == true -> "Origin and destination must differ"
            else -> "Please complete all selections"
        }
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
            val finalOrigin = effectiveOrigin ?: GridPosition(0,0)
            val finalDest = effectiveDestination ?: GridPosition(0,0)
            onSubmit(selectedPriority, selectedType, selectedPackage, finalOrigin, finalDest)
          },
          enabled = !isInvalid
        ) {
          Text(stringResource(R.string.action_create))
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PackageDropdown(
  selected: String,
  onSelected: (String) -> Unit,
  options: List<String>,
  label: String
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
      options.forEach { option ->
        DropdownMenuItem(
          text = { Text(option) },
          onClick = {
            onSelected(option)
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
  locations: List<GridPosition>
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
        FilterChip(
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

private fun String.capitalize(): String = this.replaceFirstChar { it.uppercase() }

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
private fun CreateTaskBottomSheetPreview() {
    DeliverzTheme {
        CreateTaskBottomSheet(
            onDismiss = {},
            onSubmit = { _, _, _, _, _ -> },
            locations = listOf(GridPosition(1,1, "Dock"), GridPosition(10,10, "Pharmacy")),
            packageOptions = listOf("Food", "Water"),
            inventory = listOf("Medication"),
            robotPosition = GridPosition(1,1),
            sheetState = rememberModalBottomSheetState()
        )
    }
}
