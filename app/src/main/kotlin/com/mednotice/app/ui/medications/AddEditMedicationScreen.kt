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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Unarchive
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
import com.mednotice.app.domain.InjectionArea
import com.mednotice.app.domain.InjectionSide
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
  onInjectionAreaChange: (InjectionArea) -> Unit,
  onCustomInjectionAreaChange: (String) -> Unit,
  onPreferredInjectionSideChange: (InjectionSide) -> Unit,
  onRotateInjectionSitesChange: (Boolean) -> Unit,
  onAddScheduleTime: () -> Unit,
  onRemoveScheduleTime: (Int) -> Unit,
  onUpdateScheduleTime: (Int, Int, Int) -> Unit,
  onToggleScheduleDay: (Int, DayOfWeek) -> Unit,
  onSetScheduleDaysMask: (Int, Int) -> Unit,
  onSave: () -> Unit,
  onArchive: () -> Unit = {},
  onUnarchive: () -> Unit = {},
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingSchedule by remember { mutableStateOf<EditableScheduleDraft?>(null) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showArchiveDialog by remember { mutableStateOf(false) }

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
            if (uiState.isArchived) {
              IconButton(onClick = onUnarchive) {
                Icon(
                  imageVector = Icons.Rounded.Unarchive,
                  contentDescription = "Restore medication",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            } else {
              IconButton(onClick = { showArchiveDialog = true }) {
                Icon(
                  imageVector = Icons.Rounded.Archive,
                  contentDescription = "Archive medication",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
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
      if (uiState.isEditing && uiState.isArchived) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Archive,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Archived medication",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                text = "All schedules, settings, and dose history are retained. Restore anytime to resume tracking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
              )
            }
            FilledTonalButton(
              onClick = onUnarchive,
              shape = CircleShape,
            ) {
              Text("Restore")
            }
          }
        }
      }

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

      // Injectable Area & Side Rotation Settings
      if (uiState.form == MedicationForm.INJECTION) {
        InjectionSiteConfigCard(
          selectedArea = uiState.injectionArea,
          customAreaName = uiState.customInjectionArea,
          preferredSide = uiState.preferredInjectionSide,
          rotateSides = uiState.rotateInjectionSites,
          onSelectArea = onInjectionAreaChange,
          onCustomAreaChange = onCustomInjectionAreaChange,
          onSelectSide = onPreferredInjectionSideChange,
          onRotateChange = onRotateInjectionSitesChange,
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
            text = "Med Notice sends phone & watch reminders every 3 min until you choose Take, Snooze 30 min, or Skip.",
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

      if (uiState.isEditing) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = if (uiState.isArchived) "Restore to Active" else "Archive medication",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = if (uiState.isArchived) {
                  "Move back to Active and re-enable scheduled reminders."
                } else {
                  "Stop reminders and move to Archived while keeping all data and last dose taken."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (uiState.isArchived) {
              Button(
                onClick = onUnarchive,
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Restore")
              }
            } else {
              FilledTonalButton(
                onClick = { showArchiveDialog = true },
                shape = CircleShape,
              ) {
                Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Archive")
              }
            }
          }
        }
      }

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

  if (showArchiveDialog) {
    AlertDialog(
      onDismissRequest = { showArchiveDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.Archive,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Archive ${uiState.name.ifBlank { "medication" }}?") },
      text = {
        Text(
          "Reminders will stop and this medication will move to your Archived tab. " +
            "All schedules, settings, dose history, and last dose taken will stay preserved."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showArchiveDialog = false
            onArchive()
          },
          shape = CircleShape,
        ) {
          Text("Archive")
        }
      },
      dismissButton = {
        TextButton(onClick = { showArchiveDialog = false }) {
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
        Text(
          "All future reminders and saved settings for this medication will be removed (past dose logs stay in History). " +
            "Tip: Use Archive instead to keep its settings and schedule in your Archived tab."
        )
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
  selectedArea: InjectionArea,
  customAreaName: String,
  preferredSide: InjectionSide,
  rotateSides: Boolean,
  onSelectArea: (InjectionArea) -> Unit,
  onCustomAreaChange: (String) -> Unit,
  onSelectSide: (InjectionSide) -> Unit,
  onRotateChange: (Boolean) -> Unit,
) {
  val activeAreaLabel = if (selectedArea == InjectionArea.OTHER) {
    customAreaName.trim().ifEmpty { "custom area" }
  } else {
    selectedArea.label
  }
  val builtSites = InjectionSiteTracker.buildSitesForArea(
    area = selectedArea,
    customAreaName = customAreaName,
    rotateSides = rotateSides,
    preferredSide = preferredSide,
  )
  val summaryPreview = InjectionSiteTracker.formatConfiguredSummary(
    sites = builtSites,
    rotate = rotateSides && builtSites.size > 1,
  )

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
          text = "Injection Area & Sides",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Where does the injection take place?",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          InjectionArea.entries.forEach { area ->
            val isSelected = selectedArea == area
            FilterChip(
              selected = isSelected,
              onClick = { onSelectArea(area) },
              leadingIcon = if (isSelected) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
              } else null,
              label = { Text(area.pluralLabel) },
            )
          }
        }
      }

      if (selectedArea == InjectionArea.OTHER) {
        OutlinedTextField(
          value = customAreaName,
          onValueChange = onCustomAreaChange,
          label = { Text("Custom area name") },
          placeholder = { Text("e.g., Hip, Glute, Shoulder") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Alternate Left & Right sides",
            style = MaterialTheme.typography.titleSmall,
          )
          Text(
            text = "Stays on $activeAreaLabel, reminds you which side you used last time, and suggests the opposite side.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
          checked = rotateSides,
          onCheckedChange = onRotateChange,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = if (rotateSides) "Starting side" else "Side to use",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val sideChoices = if (selectedArea == InjectionArea.OTHER && !rotateSides) {
            listOf(InjectionSide.LEFT, InjectionSide.RIGHT, InjectionSide.NONE)
          } else {
            listOf(InjectionSide.LEFT, InjectionSide.RIGHT)
          }
          sideChoices.forEach { side ->
            val isSelected = preferredSide == side
            FilterChip(
              selected = isSelected,
              onClick = { onSelectSide(side) },
              leadingIcon = if (isSelected) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
              } else null,
              label = { Text(side.label) },
            )
          }
        }
      }

      if (summaryPreview != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Vaccines,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = summaryPreview,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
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
      onInjectionAreaChange = {},
      onCustomInjectionAreaChange = {},
      onPreferredInjectionSideChange = {},
      onRotateInjectionSitesChange = {},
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
        injectionArea = InjectionArea.STOMACH,
        preferredInjectionSide = InjectionSide.LEFT,
        rotateInjectionSites = true,
        instructions = "Alternate sides each week",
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
      onInjectionAreaChange = {},
      onCustomInjectionAreaChange = {},
      onPreferredInjectionSideChange = {},
      onRotateInjectionSitesChange = {},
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
