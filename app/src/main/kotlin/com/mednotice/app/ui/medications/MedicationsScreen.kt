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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.ui.components.ExpressiveConnectedButtonGroup
import com.mednotice.app.ui.components.ExpressiveSegmentOption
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
  onArchiveMedication: (MedicationWithSchedules) -> Unit = {},
  onUnarchiveMedication: (MedicationEntity) -> Unit = {},
  onEditMedication: (Long) -> Unit,
  onQuickLogMedication: (MedicationEntity) -> Unit,
  onManagePrnReminder: (AsNeededDoseStatus) -> Unit = {},
  onAddMedication: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var archiveConfirmTarget by remember { mutableStateOf<MedicationWithSchedules?>(null) }

  val cabinetSubtitle = remember(uiState.activeCount, uiState.pausedCount, uiState.archivedCount, uiState.totalCount) {
    if (uiState.totalCount == 0) {
      "0 saved in cabinet"
    } else {
      buildList {
        add("${uiState.activeCount} active")
        if (uiState.pausedCount > 0) add("${uiState.pausedCount} paused")
        if (uiState.archivedCount > 0) add("${uiState.archivedCount} archived")
      }.joinToString(" · ")
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    TopAppBar(
      title = {
        Column {
          Text("Medications", style = MaterialTheme.typography.headlineLarge)
          Text(
            text = cabinetSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
      ),
    )

    ExpressiveConnectedButtonGroup(
      options = MedFilter.entries.map { filter ->
        val count = uiState.countFor(filter)
        val label = if (count > 0) "${filter.label} ($count)" else filter.label
        ExpressiveSegmentOption(value = filter, label = label)
      },
      selected = uiState.filter,
      onSelect = onSelectFilter,
      fillMaxWidth = true,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 6.dp),
    )

    if (uiState.isLoading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }

    if (uiState.items.isEmpty()) {
      val (emptyIcon, emptyTitle, emptySubtitle, showAddButton) = when {
        uiState.totalCount == 0 -> Quadruple(
          Icons.Rounded.Medication,
          "No medications yet",
          "Add your scheduled prescriptions or as-needed meds like Advil.",
          true,
        )
        uiState.filter == MedFilter.ACTIVE -> Quadruple(
          Icons.Rounded.Medication,
          "No active medications",
          "Paused or archived medications stay saved in the other tabs with their history intact.",
          true,
        )
        uiState.filter == MedFilter.PAUSED -> Quadruple(
          Icons.Rounded.PauseCircleOutline,
          "No paused medications",
          "Switch any active medication off to temporarily pause its reminders.",
          false,
        )
        else -> Quadruple(
          Icons.Rounded.Inventory2,
          "No archived medications",
          "Archive medications you no longer take to keep your cabinet clean while retaining all data and last dose taken.",
          false,
        )
      }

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
            imageVector = emptyIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
          )
          Text(
            text = emptyTitle,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
          )
          Text(
            text = emptySubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          if (showAddButton) {
            Button(onClick = onAddMedication, shape = RoundedCornerShape(14.dp)) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Add Medication")
            }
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
          onRequestArchive = { archiveConfirmTarget = item.medWithSchedules },
          onUnarchive = { onUnarchiveMedication(item.medWithSchedules.medication) },
          onEdit = { onEditMedication(item.medWithSchedules.medication.id) },
          onLogNow = { onQuickLogMedication(item.medWithSchedules.medication) },
          onManagePrnReminder = item.asNeededStatus?.let { status ->
            { onManagePrnReminder(status) }
          },
        )
      }
    }
  }

  val pendingArchive = archiveConfirmTarget
  if (pendingArchive != null) {
    AlertDialog(
      onDismissRequest = { archiveConfirmTarget = null },
      icon = {
        Icon(
          imageVector = Icons.Rounded.Archive,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = { Text("Archive ${pendingArchive.medication.name}?") },
      text = {
        Text(
          "Reminders will stop and ${pendingArchive.medication.name} will move to the Archived tab. " +
            "All medication details, schedules, dose history, and last dose taken will be retained, and you can restore it anytime."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            archiveConfirmTarget = null
            onArchiveMedication(pendingArchive)
          },
          shape = CircleShape,
        ) {
          Text("Archive")
        }
      },
      dismissButton = {
        TextButton(onClick = { archiveConfirmTarget = null }) {
          Text("Cancel")
        }
      },
    )
  }
}

private data class Quadruple<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)

@Composable
private fun MedicationCabinetCard(
  item: MedicationCardItem,
  onToggleActive: (Boolean) -> Unit,
  onRequestArchive: () -> Unit,
  onUnarchive: () -> Unit,
  onEdit: () -> Unit,
  onLogNow: () -> Unit,
  onManagePrnReminder: (() -> Unit)? = null,
) {
  val med = item.medWithSchedules.medication
  val isArchived = med.isArchived
  val isCurrentlyActive = med.isActive && !isArchived
  val accentColor = MedTagPalette.colorFor(med.colorTag)

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = if (isCurrentlyActive) {
      MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    border = if (isArchived) {
      BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    } else {
      null
    },
    tonalElevation = if (isCurrentlyActive) 1.dp else 0.dp,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .clickable(onClick = onEdit),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(accentColor.copy(alpha = if (isCurrentlyActive) 0.16f else 0.08f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = med.form.icon(),
            contentDescription = null,
            tint = if (isCurrentlyActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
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
              containerColor = if (isArchived) {
                MaterialTheme.colorScheme.surfaceContainerHigh
              } else if (med.type == MedicationType.AS_NEEDED) {
                MaterialTheme.colorScheme.tertiaryContainer
              } else {
                MaterialTheme.colorScheme.primaryContainer
              },
              contentColor = if (isArchived) {
                MaterialTheme.colorScheme.onSurfaceVariant
              } else if (med.type == MedicationType.AS_NEEDED) {
                MaterialTheme.colorScheme.onTertiaryContainer
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            )
          }
          val subtitleLine = buildString {
            append("${med.dosage} · ${med.form.label}")
            if (!isArchived && !med.isActive) append(" · Paused")
          }
          Text(
            text = subtitleLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (isArchived) {
          StatusPill(
            text = "Archived",
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        } else {
          Switch(
            checked = med.isActive,
            onCheckedChange = onToggleActive,
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (isArchived) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
              )
              Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                  text = item.lastTakenSummary,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                val retentionMeta = buildList {
                  if (item.totalTakenDosesCount > 0) {
                    val plural = if (item.totalTakenDosesCount == 1) "dose" else "doses"
                    add("${item.totalTakenDosesCount} $plural retained in history")
                  }
                  item.archivedDateLabel?.let { add(it) }
                }.joinToString(" · ")
                if (retentionMeta.isNotBlank()) {
                  Text(
                    text = retentionMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                  )
                }
              }
            }
          }
          Text(
            text = item.scheduleSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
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
        }

        if (!item.injectionSiteSummary.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isArchived) 0.3f else 0.45f),
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 2.dp),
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
        if (!isArchived && prnStatus != null && prnStatus.hasActiveReminder && prnStatus.activeReminderClockLabel != null) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 2.dp),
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
        if (isArchived) {
          Button(
            onClick = onUnarchive,
            modifier = Modifier.weight(1f),
            shape = CircleShape,
            contentPadding = PaddingValues(vertical = 8.dp),
          ) {
            Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Restore")
          }
          FilledTonalButton(
            onClick = onEdit,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Edit")
          }
        } else {
          FilledTonalButton(
            onClick = onLogNow,
            modifier = Modifier.weight(1f),
            shape = CircleShape,
            contentPadding = PaddingValues(vertical = 8.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Log Dose")
          }
          if (onManagePrnReminder != null && isCurrentlyActive) {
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
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Edit")
          }
          FilledTonalIconButton(
            onClick = onRequestArchive,
          ) {
            Icon(
              imageVector = Icons.Rounded.Archive,
              contentDescription = "Archive ${med.name}",
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Medications Cabinet - Active")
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
      injectionSiteSummary = "Arm (Left ↔ Right) · Last: Left Arm · Next: Right Arm",
    ),
  )

  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      MedicationsScreen(
        uiState = MedicationsUiState(
          isLoading = false,
          filter = MedFilter.ACTIVE,
          items = items,
          activeCount = 3,
          pausedCount = 1,
          archivedCount = 2,
          totalCount = 6,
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

@Preview(showBackground = true, showSystemUi = true, name = "Medications Cabinet - Archived")
@Composable
fun MedicationsArchivedPreview() {
  val archivedItems = listOf(
    MedicationCardItem(
      medWithSchedules = MedicationWithSchedules(
        medication = MedicationEntity(
          id = 10L,
          name = "Amoxicillin",
          dosage = "500 mg",
          form = MedicationForm.CAPSULE,
          type = MedicationType.SCHEDULED,
          instructions = "Finished 10-day course",
          colorTag = 2,
          isActive = false,
          isArchived = true,
          archivedAtMillis = 1798675200000L,
        ),
        schedules = listOf(
          ScheduleEntity(id = 10L, medicationId = 10L, hour = 8, minute = 0),
          ScheduleEntity(id = 11L, medicationId = 10L, hour = 20, minute = 0),
        ),
      ),
      scheduleSummary = "Every day · 8:00 AM, 8:00 PM",
      lastTakenSummary = "Last taken Dec 18, 2026 at 8:05 PM",
      totalTakenDosesCount = 20,
      archivedDateLabel = "Archived Dec 19, 2026",
    ),
    MedicationCardItem(
      medWithSchedules = MedicationWithSchedules(
        medication = MedicationEntity(
          id = 11L,
          name = "Ozempic",
          dosage = "0.5 mg",
          form = MedicationForm.INJECTION,
          type = MedicationType.SCHEDULED,
          instructions = "Switched to 1 mg pen",
          colorTag = 4,
          isActive = false,
          isArchived = true,
          archivedAtMillis = 1798243200000L,
          injectionSitesCsv = "Left Stomach|Right Stomach",
          rotateInjectionSites = true,
        ),
        schedules = listOf(ScheduleEntity(id = 12L, medicationId = 11L, hour = 19, minute = 0)),
      ),
      scheduleSummary = "Fri · 7:00 PM",
      lastTakenSummary = "Last taken Dec 11, 2026 at 7:02 PM",
      injectionSiteSummary = "Stomach (Left ↔ Right) · Last: Right Stomach · Next: Left Stomach",
      totalTakenDosesCount = 8,
      archivedDateLabel = "Archived Dec 15, 2026",
    ),
  )

  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      MedicationsScreen(
        uiState = MedicationsUiState(
          isLoading = false,
          filter = MedFilter.ARCHIVED,
          items = archivedItems,
          activeCount = 3,
          pausedCount = 1,
          archivedCount = 2,
          totalCount = 6,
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
