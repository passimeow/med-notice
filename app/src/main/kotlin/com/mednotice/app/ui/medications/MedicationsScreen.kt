package com.mednotice.app.ui.medications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.ui.components.MedTagPalette
import com.mednotice.app.ui.components.icon
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.ui.today.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationsScreen(
  uiState: MedicationsUiState,
  onSelectFilter: (MedFilter) -> Unit,
  onToggleActive: (Long, Boolean) -> Unit,
  onEditMedication: (Long) -> Unit,
  onQuickLogMedication: (MedicationEntity) -> Unit,
  onManagePrnReminder: (AsNeededDoseStatus) -> Unit = {},
  onAddMedication: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    TopAppBar(
      title = {
        Column {
          Text("Medications", style = MaterialTheme.typography.headlineMedium)
          Text(
            text = "${uiState.totalCount} saved in cabinet",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
      ),
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MedFilter.entries.forEach { filter ->
        FilterChip(
          selected = uiState.filter == filter,
          onClick = { onSelectFilter(filter) },
          label = { Text(filter.label) },
        )
      }
    }

    if (uiState.isLoading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }

    if (uiState.items.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Medication,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
          )
          Text(
            text = if (uiState.totalCount == 0) "No medications yet" else "No matching medications",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = "Add your scheduled prescriptions or as-needed meds like Advil.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(onClick = onAddMedication, shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Medication")
          }
        }
      }
      return
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(
        items = uiState.items,
        key = { it.medWithSchedules.medication.id },
      ) { item ->
        MedicationCabinetCard(
          item = item,
          onToggleActive = { onToggleActive(item.medWithSchedules.medication.id, it) },
          onEdit = { onEditMedication(item.medWithSchedules.medication.id) },
          onLogNow = { onQuickLogMedication(item.medWithSchedules.medication) },
          onManagePrnReminder = item.asNeededStatus?.let { status ->
            { onManagePrnReminder(status) }
          },
        )
      }
    }
  }
}

@Composable
private fun MedicationCabinetCard(
  item: MedicationCardItem,
  onToggleActive: (Boolean) -> Unit,
  onEdit: () -> Unit,
  onLogNow: () -> Unit,
  onManagePrnReminder: (() -> Unit)? = null,
) {
  val med = item.medWithSchedules.medication
  val accentColor = MedTagPalette.colorFor(med.colorTag)

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = if (med.isActive) {
      MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onEdit),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = if (med.isActive) 0.14f else 0.08f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = med.form.icon(),
            contentDescription = null,
            tint = if (med.isActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = med.name,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            StatusPill(
              text = med.type.label,
              containerColor = if (med.type == MedicationType.AS_NEEDED) {
                MaterialTheme.colorScheme.tertiaryContainer
              } else {
                MaterialTheme.colorScheme.primaryContainer
              },
              contentColor = if (med.type == MedicationType.AS_NEEDED) {
                MaterialTheme.colorScheme.onTertiaryContainer
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            )
          }
          Text(
            text = "${med.dosage} · ${med.form.label}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Switch(
          checked = med.isActive,
          onCheckedChange = onToggleActive,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = item.scheduleSummary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = item.lastTakenSummary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!item.injectionSiteSummary.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Vaccines,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = item.injectionSiteSummary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
        val prnStatus = item.asNeededStatus
        if (prnStatus != null && prnStatus.hasActiveReminder && prnStatus.activeReminderClockLabel != null) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = if (prnStatus.isReminderDue) {
                  "Next dose reminder due now"
                } else {
                  "Next dose reminder set for ${prnStatus.activeReminderClockLabel}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
        if (med.instructions.isNotBlank()) {
          Text(
            text = "Note: ${med.instructions}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(
          onClick = onLogNow,
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(vertical = 8.dp),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Log Dose")
        }
        if (onManagePrnReminder != null && med.isActive) {
          val hasActiveReminder = item.asNeededStatus?.hasActiveReminder == true
          FilledTonalIconButton(
            onClick = onManagePrnReminder,
            colors = if (hasActiveReminder) {
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
              )
            } else {
              IconButtonDefaults.filledTonalIconButtonColors()
            },
          ) {
            Icon(
              imageVector = if (hasActiveReminder) {
                Icons.Rounded.NotificationsActive
              } else {
                Icons.Rounded.NotificationAdd
              },
              contentDescription = if (hasActiveReminder) {
                "Edit or cancel next-dose reminder"
              } else {
                "Remind me for next dose"
              },
              modifier = Modifier.size(19.dp),
            )
          }
        }
        FilledTonalButton(
          onClick = onEdit,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Edit")
        }
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Medications Cabinet")
@Composable
fun MedicationsScreenPreview() {
  val items = listOf(
    MedicationCardItem(
      medWithSchedules = MedicationWithSchedules(
        medication = MedicationEntity(
          id = 1L,
          name = "Lisinopril",
          dosage = "10 mg",
          form = MedicationForm.TABLET,
          type = MedicationType.SCHEDULED,
          instructions = "Take in the morning with water",
          colorTag = 0,
        ),
        schedules = listOf(ScheduleEntity(id = 1L, medicationId = 1L, hour = 8, minute = 0)),
      ),
      scheduleSummary = "Every day · 8:00 AM",
      lastTakenSummary = "Last taken 9h 30m ago (8:05 AM)",
    ),
    MedicationCardItem(
      medWithSchedules = MedicationWithSchedules(
        medication = MedicationEntity(
          id = 2L,
          name = "Advil (Ibuprofen)",
          dosage = "200 mg",
          form = MedicationForm.TABLET,
          type = MedicationType.AS_NEEDED,
          minIntervalHours = 6,
          instructions = "Take with food for headache",
          colorTag = 1,
        ),
        schedules = emptyList(),
      ),
      scheduleSummary = "As needed · Min 6h interval",
      lastTakenSummary = "Last taken 2h 15m ago (3:15 PM)",
      asNeededStatus = AsNeededDoseStatus(
        medication = MedicationEntity(
          id = 2L,
          name = "Advil (Ibuprofen)",
          dosage = "200 mg",
          form = MedicationForm.TABLET,
          type = MedicationType.AS_NEEDED,
          minIntervalHours = 6,
          instructions = "Take with food for headache",
          colorTag = 1,
        ),
        lastTakenAtMillis = 1764623700000L,
        lastTakenDosage = "200 mg",
        elapsedLabel = "2h 15m ago",
        lastTakenClockLabel = "3:15 PM",
        nextSafeAtMillis = 1764645300000L,
        nextSafeClockLabel = "9:15 PM",
        remainingCooldownLabel = "3h 45m",
        isInCooldown = true,
        dosesTakenLast24Hours = 1,
        activeReminderAtMillis = 1764645300000L,
        activeReminderClockLabel = "9:15 PM",
        isReminderDue = false,
      ),
    ),
    MedicationCardItem(
      medWithSchedules = MedicationWithSchedules(
        medication = MedicationEntity(
          id = 3L,
          name = "Weekly B12",
          dosage = "1 mL",
          form = MedicationForm.INJECTION,
          type = MedicationType.SCHEDULED,
          instructions = "Rotate arms weekly",
          colorTag = 4,
          injectionSitesCsv = "Left Arm|Right Arm",
          rotateInjectionSites = true,
        ),
        schedules = listOf(ScheduleEntity(id = 3L, medicationId = 3L, hour = 19, minute = 0)),
      ),
      scheduleSummary = "Fri · 7:00 PM",
      lastTakenSummary = "Last taken 7d ago",
      injectionSiteSummary = "Rotates: Left Arm → Right Arm · Last: Left Arm · Next: Right Arm",
    ),
  )

  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      MedicationsScreen(
        uiState = MedicationsUiState(
          isLoading = false,
          filter = MedFilter.ALL,
          items = items,
          totalCount = 3,
        ),
        onSelectFilter = {},
        onToggleActive = { _, _ -> },
        onEditMedication = {},
        onQuickLogMedication = {},
        onAddMedication = {},
      )
    }
  }
}
