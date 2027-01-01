package com.mednotice.app.ui.settings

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import com.mednotice.app.ui.components.MedTagPalette
import com.mednotice.app.ui.components.icon
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.ui.today.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedMedicationsScreen(
  archivedItems: List<ArchivedMedicationItem>,
  onBack: () -> Unit,
  onRestoreMedication: (MedicationEntity) -> Unit,
  onDeleteFromArchive: (medication: MedicationEntity, alsoDeleteDoseLogs: Boolean) -> Unit,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  modifier: Modifier = Modifier,
) {
  var pendingDeleteTarget by remember { mutableStateOf<ArchivedMedicationItem?>(null) }
  var deleteDoseHistoryToo by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Archived Medications", style = MaterialTheme.typography.headlineSmall)
            val subtitle = when (archivedItems.size) {
              0 -> "No archived medications"
              1 -> "1 archived medication"
              else -> "${archivedItems.size} archived medications"
            }
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Settings")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
      )
    },
  ) { innerPadding ->
    if (archivedItems.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(28.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Inventory2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
          )
          Text(
            text = "No archived medications",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "Medications you archive from your cabinet appear here with their full dose history and last dose taken. You can restore or permanently delete them anytime.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
      return@Scaffold
    }

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(
        items = archivedItems,
        key = { it.medWithSchedules.medication.id },
      ) { item ->
        ArchivedManageCard(
          item = item,
          onRestore = { onRestoreMedication(item.medWithSchedules.medication) },
          onRequestDelete = {
            deleteDoseHistoryToo = false
            pendingDeleteTarget = item
          },
        )
      }
    }
  }

  val target = pendingDeleteTarget
  if (target != null) {
    val med = target.medWithSchedules.medication
    AlertDialog(
      onDismissRequest = { pendingDeleteTarget = null },
      icon = {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = { Text("Delete ${med.name} from archive?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            "This permanently deletes ${med.name} and its saved schedule from your archive and cannot be undone."
          )
          if (target.totalDoseLogsCount > 0) {
            val entryWord = if (target.totalDoseLogsCount == 1) "entry" else "entries"
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { deleteDoseHistoryToo = !deleteDoseHistoryToo },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Checkbox(
                  checked = deleteDoseHistoryToo,
                  onCheckedChange = { deleteDoseHistoryToo = it },
                )
                Column {
                  Text(
                    text = "Also delete ${target.totalDoseLogsCount} dose history $entryWord",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Leave unchecked to keep past timestamps in History.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteTarget = null
            onDeleteFromArchive(med, deleteDoseHistoryToo)
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) {
          Text("Delete Permanently")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteTarget = null }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun ArchivedManageCard(
  item: ArchivedMedicationItem,
  onRestore: () -> Unit,
  onRequestDelete: () -> Unit,
) {
  val med = item.medWithSchedules.medication
  val accentColor = MedTagPalette.colorFor(med.colorTag)

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    modifier = Modifier.fillMaxWidth(),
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
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accentColor.copy(alpha = 0.12f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = med.form.icon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "${med.dosage} · ${med.form.label}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = "Archived",
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }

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
            val meta = buildList {
              if (item.totalDoseLogsCount > 0) {
                val word = if (item.totalDoseLogsCount == 1) "dose" else "doses"
                add("${item.totalDoseLogsCount} $word in history")
              }
              add(item.archivedDateLabel)
            }.joinToString(" · ")
            Text(
              text = meta,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
          }
        }
      }

      Text(
        text = item.scheduleSummary,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (!item.injectionSiteSummary.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
          modifier = Modifier.fillMaxWidth(),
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

      if (med.instructions.isNotBlank()) {
        Text(
          text = "Note: ${med.instructions}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(
          onClick = onRestore,
          modifier = Modifier.weight(1f),
          shape = CircleShape,
          contentPadding = PaddingValues(vertical = 8.dp),
        ) {
          Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Restore")
        }
        OutlinedButton(
          onClick = onRequestDelete,
          shape = CircleShape,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Delete")
        }
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Archived Medications Manager")
@Composable
fun ArchivedMedicationsScreenPreview() {
  MedNoticeTheme {
    ArchivedMedicationsScreen(
      archivedItems = listOf(
        ArchivedMedicationItem(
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
            ),
            schedules = listOf(ScheduleEntity(id = 1L, medicationId = 10L, hour = 8, minute = 0)),
          ),
          scheduleSummary = "Every day · 8:00 AM, 8:00 PM",
          lastTakenSummary = "Last taken Dec 18, 2026 at 8:05 PM",
          totalDoseLogsCount = 20,
          archivedDateLabel = "Archived Dec 19, 2026",
        ),
        ArchivedMedicationItem(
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
            ),
            schedules = listOf(ScheduleEntity(id = 2L, medicationId = 11L, hour = 19, minute = 0)),
          ),
          scheduleSummary = "Fri · 7:00 PM",
          lastTakenSummary = "Last taken Dec 11, 2026 at 7:02 PM",
          injectionSiteSummary = "Stomach (Left ↔ Right) · Last: Right Stomach · Next: Left Stomach",
          totalDoseLogsCount = 8,
          archivedDateLabel = "Archived Dec 15, 2026",
        ),
      ),
      onBack = {},
      onRestoreMedication = {},
      onDeleteFromArchive = { _, _ -> },
    )
  }
}
