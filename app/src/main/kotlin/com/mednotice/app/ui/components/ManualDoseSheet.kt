package com.mednotice.app.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.ui.theme.MedNoticeColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualDoseSheet(
  savedMedications: List<MedicationEntity>,
  asNeededStatuses: Map<Long, AsNeededDoseStatus>,
  injectionRotationStatuses: Map<Long, InjectionRotationInfo>,
  preselectedMedication: MedicationEntity? = null,
  onDismiss: () -> Unit,
  onSubmitSaved: (medication: MedicationEntity, dosage: String, takenAtMillis: Long, notes: String, injectionSite: String?) -> Unit,
  onSubmitAdHoc: (name: String, dosage: String, takenAtMillis: Long, notes: String, saveAsNeeded: Boolean, minIntervalHours: Int?) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var selectedMed by remember(preselectedMedication) { mutableStateOf(preselectedMedication) }
  var nameInput by remember(preselectedMedication) { mutableStateOf(preselectedMedication?.name.orEmpty()) }
  var dosageInput by remember(preselectedMedication) { mutableStateOf(preselectedMedication?.dosage.orEmpty()) }
  var notesInput by remember { mutableStateOf("") }
  var saveToAsNeeded by remember { mutableStateOf(true) }
  var selectedIntervalHours by remember { mutableStateOf<Int?>(6) }

  val initialRotation = preselectedMedication?.id?.let { injectionRotationStatuses[it] }
  var selectedInjectionSite by remember(preselectedMedication, initialRotation) {
    mutableStateOf(initialRotation?.nextRecommendedSite.orEmpty())
  }
  var customSiteInput by remember(preselectedMedication) { mutableStateOf("") }

  // Time preset: 0=Now, 1=15m ago, 2=30m ago, 3=1h ago, 4=2h ago, 5=Custom
  var timePreset by remember { mutableIntStateOf(0) }
  var customTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var showTimePicker by remember { mutableStateOf(false) }

  val resolvedTakenAtMillis = remember(timePreset, customTimeMillis) {
    val now = System.currentTimeMillis()
    when (timePreset) {
      0 -> now
      1 -> now - 15 * 60_000L
      2 -> now - 30 * 60_000L
      3 -> now - 60 * 60_000L
      4 -> now - 120 * 60_000L
      else -> customTimeMillis
    }
  }

  val selectedStatus = selectedMed?.id?.let { asNeededStatuses[it] }
  val selectedRotation = selectedMed?.id?.let { injectionRotationStatuses[it] }
  val isSelectedInjectable = selectedMed?.form == MedicationForm.INJECTION

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "Log a Dose",
        style = MaterialTheme.typography.headlineSmall,
      )

      if (savedMedications.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Choose saved medication or enter a new one",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            FilterChip(
              selected = selectedMed == null,
              onClick = {
                selectedMed = null
                nameInput = ""
                dosageInput = ""
                selectedInjectionSite = ""
                customSiteInput = ""
              },
              label = { Text("Custom / One-Off") },
            )
            savedMedications.forEach { med ->
              val isSelected = selectedMed?.id == med.id
              FilterChip(
                selected = isSelected,
                onClick = {
                  selectedMed = med
                  nameInput = med.name
                  dosageInput = med.dosage
                  selectedInjectionSite = injectionRotationStatuses[med.id]?.nextRecommendedSite.orEmpty()
                  customSiteInput = ""
                },
                leadingIcon = if (isSelected) {
                  { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
                label = { Text("${med.name}${if (med.dosage.isNotBlank()) " · ${med.dosage}" else ""}") },
              )
            }
          }
        }
      }

      if (selectedStatus != null && selectedStatus.lastTakenAtMillis != null) {
        val containerColor = if (selectedStatus.isInCooldown) {
          MedNoticeColors.extended.warningContainer
        } else {
          MaterialTheme.colorScheme.secondaryContainer
        }
        val contentColor = if (selectedStatus.isInCooldown) {
          MedNoticeColors.extended.onWarningContainer
        } else {
          MaterialTheme.colorScheme.onSecondaryContainer
        }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = containerColor,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Info,
              contentDescription = null,
              tint = contentColor,
              modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Last taken ${selectedStatus.elapsedLabel} (${selectedStatus.lastTakenClockLabel})",
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
              )
              if (selectedStatus.isInCooldown && selectedStatus.nextSafeClockLabel != null) {
                Text(
                  text = "Recommended ${selectedStatus.medication.minIntervalHours}h interval — next dose at ${selectedStatus.nextSafeClockLabel} (${selectedStatus.remainingCooldownLabel} left)",
                  style = MaterialTheme.typography.bodyMedium,
                  color = contentColor,
                )
              }
            }
          }
        }
      }

      if (selectedMed == null) {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          label = { Text("Medication name") },
          placeholder = { Text("e.g., Advil, Tylenol, Tums") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      OutlinedTextField(
        value = dosageInput,
        onValueChange = { dosageInput = it },
        label = { Text("Dosage") },
        placeholder = { Text("e.g., 200 mg, 2 tablets") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      if (isSelectedInjectable) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Vaccines,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Injection site",
                style = MaterialTheme.typography.titleSmall,
              )
            }
            selectedRotation?.reminderSummaryText()?.let { summary ->
              Text(
                text = summary,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            val siteChips = remember(selectedRotation) {
              val list = linkedSetOf<String>()
              selectedRotation?.configuredSites?.forEach { list += it }
              InjectionSiteTracker.commonSites.forEach { s ->
                if (list.none { it.equals(s, ignoreCase = true) }) list += s
              }
              list.toList()
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              siteChips.forEach { site ->
                val isSelected = customSiteInput.isBlank() && selectedInjectionSite.equals(site, ignoreCase = true)
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    selectedInjectionSite = site
                    customSiteInput = ""
                  },
                  leadingIcon = if (isSelected) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                  label = { Text(site) },
                )
              }
            }
            OutlinedTextField(
              value = customSiteInput,
              onValueChange = { customSiteInput = it },
              label = { Text("Custom injection area (optional)") },
              placeholder = { Text("e.g., Upper left abdomen") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "When did you take it?",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val presets = listOf(
            0 to "Now",
            1 to "15m ago",
            2 to "30m ago",
            3 to "1h ago",
            4 to "2h ago",
          )
          presets.forEach { (index, label) ->
            FilterChip(
              selected = timePreset == index,
              onClick = { timePreset = index },
              label = { Text(label) },
            )
          }
          FilterChip(
            selected = timePreset == 5,
            onClick = { showTimePicker = true },
            leadingIcon = {
              Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = {
              Text(
                if (timePreset == 5) {
                  ScheduleCalculator.formatTimeMillis(customTimeMillis)
                } else {
                  "Pick time"
                }
              )
            },
          )
        }
      }

      OutlinedTextField(
        value = notesInput,
        onValueChange = { notesInput = it },
        label = { Text("Notes (optional)") },
        placeholder = { Text("e.g., Headache, taken with food") },
        maxLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )

      if (selectedMed == null) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Save to Quick Log list",
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = "Enables 1-tap logging & last-taken tracking on Today",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = saveToAsNeeded,
                onCheckedChange = { saveToAsNeeded = it },
              )
            }
            if (saveToAsNeeded) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "Minimum hours between doses (optional)",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  val options = listOf<Int?>(null, 4, 6, 8, 12, 24)
                  options.forEach { hours ->
                    FilterChip(
                      selected = selectedIntervalHours == hours,
                      onClick = { selectedIntervalHours = hours },
                      label = { Text(hours?.let { "${it}h" } ?: "None") },
                    )
                  }
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      val canSave = selectedMed != null || nameInput.trim().isNotEmpty()
      Button(
        onClick = {
          val med = selectedMed
          if (med != null) {
            val resolvedSite = if (med.form == MedicationForm.INJECTION) {
              customSiteInput.trim().ifEmpty { selectedInjectionSite.trim() }.takeIf { it.isNotEmpty() }
            } else {
              null
            }
            onSubmitSaved(med, dosageInput.trim(), resolvedTakenAtMillis, notesInput.trim(), resolvedSite)
          } else {
            onSubmitAdHoc(
              nameInput.trim(),
              dosageInput.trim(),
              resolvedTakenAtMillis,
              notesInput.trim(),
              saveToAsNeeded,
              if (saveToAsNeeded) selectedIntervalHours else null,
            )
          }
        },
        enabled = canSave,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Text(
          text = "Save Dose Log",
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }

  if (showTimePicker) {
    val initialTime = Instant.ofEpochMilli(customTimeMillis).atZone(ZoneId.systemDefault()).toLocalTime()
    val pickerState = rememberTimePickerState(
      initialHour = initialTime.hour,
      initialMinute = initialTime.minute,
    )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      title = { Text("Time taken today") },
      text = { TimePicker(state = pickerState) },
      confirmButton = {
        TextButton(
          onClick = {
            val chosen = LocalDate.now()
              .atTime(LocalTime.of(pickerState.hour, pickerState.minute))
              .atZone(ZoneId.systemDefault())
              .toInstant()
              .toEpochMilli()
            customTimeMillis = chosen
            timePreset = 5
            showTimePicker = false
          }
        ) {
          Text("Set time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) {
          Text("Cancel")
        }
      },
    )
  }
}
