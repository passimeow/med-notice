package com.mednotice.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mednotice.app.backup.BackupImportMode
import com.mednotice.app.backup.MedNoticeBackupPayload
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.ui.theme.MedNoticeColors
import com.mednotice.app.ui.theme.MedNoticeTheme
import java.text.DateFormat
import java.util.Date

@Composable
fun BackupImportDialog(
  payload: MedNoticeBackupPayload,
  hasExistingData: Boolean,
  onDismiss: () -> Unit,
  onConfirmImport: (BackupImportMode) -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    BackupImportDialogContent(
      payload = payload,
      hasExistingData = hasExistingData,
      onDismiss = onDismiss,
      onConfirmImport = onConfirmImport,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    )
  }
}

@Composable
fun BackupImportDialogContent(
  payload: MedNoticeBackupPayload,
  hasExistingData: Boolean,
  onDismiss: () -> Unit,
  onConfirmImport: (BackupImportMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedMode by remember(hasExistingData) {
    mutableStateOf(if (hasExistingData) BackupImportMode.MERGE else BackupImportMode.REPLACE)
  }
  val extended = MedNoticeColors.extended

  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 6.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.FileOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Import Backup",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
          )
          val dateStr = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(payload.exportedAtMillis))
          val versionSuffix = payload.appVersionName.takeIf { it.isNotBlank() }?.let { " · v$it" }.orEmpty()
          Text(
            text = "$dateStr$versionSuffix",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close")
        }
      }

      // Backup contents summary
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "BACKUP CONTENTS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          val medBreakdown = buildList {
            if (payload.activeMedicationsCount > 0) add("${payload.activeMedicationsCount} active")
            if (payload.pausedMedicationsCount > 0) add("${payload.pausedMedicationsCount} paused")
            if (payload.archivedMedicationsCount > 0) add("${payload.archivedMedicationsCount} archived")
          }.joinToString(" · ")
          Text(
            text = "${payload.medications.size} medications" +
              if (medBreakdown.isNotBlank()) " ($medBreakdown)" else "",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
          )
          Text(
            text = "${payload.schedules.size} reminder schedules · ${payload.doseLogs.size} dose history logs" +
              if (payload.prnReminders.isNotEmpty()) " · ${payload.prnReminders.size} active PRN reminders" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Import Mode selector (Replace vs Merge)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "How should this backup be imported?",
          style = MaterialTheme.typography.titleSmall,
        )
        BackupImportMode.entries.forEach { mode ->
          val isSelected = selectedMode == mode
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) {
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
              MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
              width = if (isSelected) 1.5.dp else 1.dp,
              color = if (isSelected) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
              },
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .clickable { selectedMode = mode },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              RadioButton(
                selected = isSelected,
                onClick = { selectedMode = mode },
              )
              Column(
                modifier = Modifier
                  .weight(1f)
                  .padding(top = 6.dp, end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = mode.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = mode.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      if (hasExistingData && selectedMode == BackupImportMode.REPLACE) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = extended.warningContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = extended.onWarningContainer,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Replace will clear your current medications and history on this device before restoring the backup.",
              style = MaterialTheme.typography.bodySmall,
              color = extended.onWarningContainer,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f),
          shape = CircleShape,
        ) {
          Text("Cancel")
        }
        Button(
          onClick = { onConfirmImport(selectedMode) },
          modifier = Modifier.weight(1.3f),
          shape = CircleShape,
        ) {
          Text(
            if (selectedMode == BackupImportMode.REPLACE) "Restore Backup" else "Merge Backup"
          )
        }
      }
    }
  }
}

@Preview(showBackground = true, widthDp = 390, name = "Import Backup Dialog")
@Composable
fun BackupImportDialogPreview() {
  MedNoticeTheme {
    Box(
      modifier = Modifier
        .background(MaterialTheme.colorScheme.background)
        .padding(16.dp),
    ) {
      BackupImportDialogContent(
        payload = MedNoticeBackupPayload(
          appVersionName = "2.2",
          exportedAtMillis = 1798740000000L,
          medications = listOf(
            MedicationEntity(id = 1L, name = "Lisinopril", dosage = "10 mg", isActive = true),
            MedicationEntity(id = 2L, name = "Advil", dosage = "200 mg", isActive = true),
            MedicationEntity(id = 3L, name = "Vitamin D3", dosage = "2000 IU", isActive = false),
            MedicationEntity(id = 4L, name = "Amoxicillin", dosage = "500 mg", isActive = false, isArchived = true),
          ),
          schedules = listOf(
            ScheduleEntity(id = 1L, medicationId = 1L, hour = 8, minute = 0),
            ScheduleEntity(id = 2L, medicationId = 3L, hour = 9, minute = 0),
          ),
          doseLogs = List(24) { idx ->
            DoseLogEntity(
              id = idx + 1L,
              medicationId = 1L,
              medicationName = "Lisinopril",
              dosage = "10 mg",
              takenAtMillis = 1798740000000L - idx * 86_400_000L,
            )
          },
        ),
        hasExistingData = true,
        onDismiss = {},
        onConfirmImport = {},
      )
    }
  }
}
