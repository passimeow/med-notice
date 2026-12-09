package com.mednotice.app.ui.medications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.ui.components.MedTagPalette
import com.mednotice.app.ui.theme.MedNoticeTheme
import java.time.DayOfWeek

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditMedicationScreen(
  uiState: AddEditMedicationUiState,
  onBack: () -> Unit,
  onNameChange: (String) -> Unit,
  onDosageChange: (String) -> Unit,
  onFormChange: (MedicationForm) -> Unit,
  onTypeChange: (MedicationType) -> Unit,
  onMinIntervalChange: (Int?) -> Unit,
  onInstructionsChange: (String) -> Unit,
  onColorTagChange: (Int) -> Unit,
  onRotateInjectionSitesChange: (Boolean) -> Unit,
  onToggleInjectionSite: (String) -> Unit,
  onApplyInjectionPreset: (List<String>) -> Unit,
  onAddCustomInjectionSite: (String) -> Unit,
  onRemoveInjectionSite: (String) -> Unit,
  onAddScheduleTime: () -> Unit,
  onRemoveScheduleTime: (Int) -> Unit,
  onUpdateScheduleTime: (Int, Int, Int) -> Unit,
  onToggleScheduleDay: (Int, DayOfWeek) -> Unit,
  onSetScheduleDaysMask: (Int, Int) -> Unit,
  onSave: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingSchedule by remember { mutableStateOf<EditableScheduleDraft?>(null) }
  var showDeleteDialog by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = if (uiState.isEditing) "Edit Medication" else "New Medication",
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (uiState.isEditing) {
            IconButton(onClick = { showDeleteDialog = true }) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete medication",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 3.dp,
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          Button(
            onClick = onSave,
            enabled = !uiState.isSaving,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text(
              text = if (uiState.isEditing) "Save Changes" else "Save Medication",
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // Name & Dosage
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = uiState.name,
          onValueChange = onNameChange,
          label = { Text("Medication name") },
          placeholder = { Text("e.g., Lisinopril, Advil") },
          isError = uiState.nameError != null,
          supportingText = uiState.nameError?.let { err -> { Text(err) } },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = uiState.dosage,
          onValueChange = onDosageChange,
          label = { Text("Dosage") },
          placeholder = { Text("e.g., 200 mg, 1 tablet") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      // Form chips
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Form", style = MaterialTheme.typography.titleSmall)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          MedicationForm.entries.forEach { form ->
            FilterChip(
              selected = uiState.form == form,
              onClick = { onFormChange(form) },
              label = { Text(form.label) },
            )
          }
        }
      }

      // Injectable Site & Rotation Settings
      if (uiState.form == MedicationForm.INJECTION) {
        InjectionSiteConfigCard(
          selectedSites = uiState.injectionSites,
          rotateSites = uiState.rotateInjectionSites,
          onRotateChange = onRotateInjectionSitesChange,
          onToggleSite = onToggleInjectionSite,
          onApplyPreset = onApplyInjectionPreset,
          onAddCustomSite = onAddCustomInjectionSite,
          onRemoveSite = onRemoveInjectionSite,
        )
      }

      // Color Tag
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Color tag", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          MedTagPalette.colors.forEachIndexed { index, color ->
            val selected = uiState.colorTag == index
            Box(
              modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                  if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                  else Modifier
                )
                .clickable { onColorTagChange(index) },
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = "Selected color",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      // Tracking Mode: Scheduled vs As-Needed
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Tracking mode", style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          MedicationType.entries.forEachIndexed { index, type ->
            SegmentedButton(
              selected = uiState.type == type,
              onClick = { onTypeChange(type) },
              shape = SegmentedButtonDefaults.itemShape(
                index = index,
                count = MedicationType.entries.size,
              ),
              label = { Text(type.label) },
            )
          }
        }

        if (uiState.type == MedicationType.SCHEDULED) {
          Text(
            text = "Med Notice sends phone & watch reminders every 3 min until you choose Take, Remind in 5 min, Snooze 1 hr, or Skip.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          uiState.schedules.forEachIndexed { idx, draft ->
            ScheduleDraftCard(
              index = idx + 1,
              draft = draft,
              canRemove = uiState.schedules.size > 1,
              onPickTime = { editingSchedule = draft },
              onRemove = { onRemoveScheduleTime(draft.tempId) },
              onToggleDay = { day -> onToggleScheduleDay(draft.tempId, day) },
              onSelectPreset = { mask -> onSetScheduleDaysMask(draft.tempId, mask) },
            )
          }

          FilledTonalButton(
            onClick = onAddScheduleTime,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Another Reminder Time")
          }
        } else {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "Minimum hours between doses",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = "Shows how long ago you last took a dose and when it is safe to take again (e.g., 6h for Advil).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                val options = listOf<Int?>(null, 4, 6, 8, 12, 24)
                options.forEach { hours ->
                  FilterChip(
                    selected = uiState.minIntervalHours == hours,
                    onClick = { onMinIntervalChange(hours) },
                    label = { Text(hours?.let { "${it} hours" } ?: "No limit") },
                  )
                }
              }
            }
          }
        }
      }

      // Instructions / Notes
      OutlinedTextField(
        value = uiState.instructions,
        onValueChange = onInstructionsChange,
        label = { Text("Instructions or notes (optional)") },
        placeholder = { Text("e.g., Take with food, for headaches") },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth(),
      )

      Spacer(modifier = Modifier.height(16.dp))
    }
  }

  editingSchedule?.let { draft ->
    val pickerState = rememberTimePickerState(
      initialHour = draft.hour,
      initialMinute = draft.minute,
    )
    AlertDialog(
      onDismissRequest = { editingSchedule = null },
      title = { Text("Reminder time") },
      text = { TimePicker(state = pickerState) },
      confirmButton = {
        TextButton(
          onClick = {
            onUpdateScheduleTime(draft.tempId, pickerState.hour, pickerState.minute)
            editingSchedule = null
          }
        ) {
          Text("Save time")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingSchedule = null }) {
          Text("Cancel")
        }
      },
    )
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Delete ${uiState.name}?") },
      text = {
        Text("All future reminders for this medication will be canceled. Your past dose history will remain preserved.")
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            onDelete()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun ScheduleDraftCard(
  index: Int,
  draft: EditableScheduleDraft,
  canRemove: Boolean,
  onPickTime: () -> Unit,
  onRemove: () -> Unit,
  onToggleDay: (DayOfWeek) -> Unit,
  onSelectPreset: (Int) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Reminder $index",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (canRemove) {
          TextButton(onClick = onRemove) {
            Text("Remove", color = MaterialTheme.colorScheme.error)
          }
        }
      }

      OutlinedButton(
        onClick = onPickTime,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = ScheduleCalculator.formatTime(draft.hour, draft.minute),
          style = MaterialTheme.typography.titleMedium,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(
          DaysOfWeekMask.EVERY_DAY to "Every day",
          DaysOfWeekMask.WEEKDAYS to "Weekdays",
          DaysOfWeekMask.WEEKENDS to "Weekends",
        ).forEach { (mask, label) ->
          FilterChip(
            selected = draft.daysOfWeekMask == mask,
            onClick = { onSelectPreset(mask) },
            label = { Text(label) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        DaysOfWeekMask.orderedDays.forEach { day ->
          val selected = DaysOfWeekMask.contains(draft.daysOfWeekMask, day)
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHigh
              )
              .clickable { onToggleDay(day) },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = DaysOfWeekMask.singleLetter(day),
              style = MaterialTheme.typography.labelLarge,
              color = if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InjectionSiteConfigCard(
  selectedSites: List<String>,
  rotateSites: Boolean,
  onRotateChange: (Boolean) -> Unit,
  onToggleSite: (String) -> Unit,
  onApplyPreset: (List<String>) -> Unit,
  onAddCustomSite: (String) -> Unit,
  onRemoveSite: (String) -> Unit,
) {
  var customSiteInput by remember { mutableStateOf("") }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Vaccines,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Injection Site & Rotation",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Rotate injection areas",
            style = MaterialTheme.typography.titleSmall,
          )
          Text(
            text = "Automatically remind you where you injected last time and suggest the next site.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
          checked = rotateSites,
          onCheckedChange = onRotateChange,
        )
      }

      if (rotateSites) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Quick rotation presets",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            InjectionSiteTracker.rotationPresets.forEach { (label, presetSites) ->
              val matches = selectedSites.size == presetSites.size &&
                selectedSites.zip(presetSites).all { (a, b) -> a.equals(b, ignoreCase = true) }
              FilterChip(
                selected = matches,
                onClick = { onApplyPreset(presetSites) },
                leadingIcon = {
                  Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                label = { Text(label) },
              )
            }
          }
        }
      }

      if (selectedSites.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = if (rotateSites) "Rotation order (${selectedSites.size} areas)" else "Injection area",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              selectedSites.forEachIndexed { idx, site ->
                val badgeText = if (rotateSites) "${idx + 1}. $site" else site
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                  Row(
                    modifier = Modifier
                      .clickable { onRemoveSite(site) }
                      .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(badgeText, style = MaterialTheme.typography.labelMedium)
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = "Remove $site",
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = if (rotateSites) "Tap areas to add to rotation" else "Select injection area",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          InjectionSiteTracker.commonSites.forEach { site ->
            val isSelected = selectedSites.any { it.equals(site, ignoreCase = true) }
            FilterChip(
              selected = isSelected,
              onClick = { onToggleSite(site) },
              leadingIcon = if (isSelected) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
              } else null,
              label = { Text(site) },
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = customSiteInput,
          onValueChange = { customSiteInput = it },
          label = { Text("Custom area") },
          placeholder = { Text("e.g., Upper left abdomen") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
          onClick = {
            if (customSiteInput.isNotBlank()) {
              onAddCustomSite(customSiteInput.trim())
              customSiteInput = ""
            }
          },
          enabled = customSiteInput.isNotBlank(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text("Add")
        }
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Add Scheduled Medication")
@Composable
fun AddScheduledMedicationPreview() {
  MedNoticeTheme {
    AddEditMedicationScreen(
      uiState = AddEditMedicationUiState(
        name = "Lisinopril",
        dosage = "10 mg",
        form = MedicationForm.TABLET,
        type = MedicationType.SCHEDULED,
        instructions = "Take in the morning with water",
        schedules = listOf(
          EditableScheduleDraft(1, 8, 0, DaysOfWeekMask.EVERY_DAY),
          EditableScheduleDraft(2, 20, 0, DaysOfWeekMask.WEEKDAYS),
        ),
        isLoaded = true,
      ),
      onBack = {},
      onNameChange = {},
      onDosageChange = {},
      onFormChange = {},
      onTypeChange = {},
      onMinIntervalChange = {},
      onInstructionsChange = {},
      onColorTagChange = {},
      onRotateInjectionSitesChange = {},
      onToggleInjectionSite = {},
      onApplyInjectionPreset = {},
      onAddCustomInjectionSite = {},
      onRemoveInjectionSite = {},
      onAddScheduleTime = {},
      onRemoveScheduleTime = {},
      onUpdateScheduleTime = { _, _, _ -> },
      onToggleScheduleDay = { _, _ -> },
      onSetScheduleDaysMask = { _, _ -> },
      onSave = {},
      onDelete = {},
    )
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Add Injectable Medication")
@Composable
fun AddInjectableMedicationPreview() {
  MedNoticeTheme {
    AddEditMedicationScreen(
      uiState = AddEditMedicationUiState(
        name = "Weekly B12",
        dosage = "1 mL",
        form = MedicationForm.INJECTION,
        type = MedicationType.SCHEDULED,
        colorTag = 4,
        injectionSites = listOf("Left Arm", "Right Arm"),
        rotateInjectionSites = true,
        instructions = "Rotate arms weekly",
        schedules = listOf(
          EditableScheduleDraft(1, 19, 0, DaysOfWeekMask.FRIDAY),
        ),
        isLoaded = true,
      ),
      onBack = {},
      onNameChange = {},
      onDosageChange = {},
      onFormChange = {},
      onTypeChange = {},
      onMinIntervalChange = {},
      onInstructionsChange = {},
      onColorTagChange = {},
      onRotateInjectionSitesChange = {},
      onToggleInjectionSite = {},
      onApplyInjectionPreset = {},
      onAddCustomInjectionSite = {},
      onRemoveInjectionSite = {},
      onAddScheduleTime = {},
      onRemoveScheduleTime = {},
      onUpdateScheduleTime = { _, _, _ -> },
      onToggleScheduleDay = { _, _ -> },
      onSetScheduleDaysMask = { _, _ -> },
      onSave = {},
      onDelete = {},
    )
  }
}
