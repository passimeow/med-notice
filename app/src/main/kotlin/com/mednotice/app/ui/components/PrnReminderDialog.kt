package com.mednotice.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.PrnReminderCalculator
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.ui.theme.MedNoticeTheme
import java.time.Instant
import java.time.ZoneId

@Composable
fun PrnReminderDialog(
  status: AsNeededDoseStatus,
  onDismiss: () -> Unit,
  onSetReminder: (triggerAtMillis: Long) -> Unit,
  onCancelReminder: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    PrnReminderDialogContent(
      status = status,
      onDismiss = onDismiss,
      onSetReminder = onSetReminder,
      onCancelReminder = onCancelReminder,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun PrnReminderDialogContent(
  status: AsNeededDoseStatus,
  onDismiss: () -> Unit,
  onSetReminder: (triggerAtMillis: Long) -> Unit,
  onCancelReminder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val nowMillis = remember { System.currentTimeMillis() }
  val canUseNextSafe = status.isInCooldown && status.nextSafeAtMillis != null && status.nextSafeAtMillis > nowMillis
  val defaultDelayHours = status.medication.minIntervalHours
    ?.takeIf { it in PrnReminderCalculator.PRESET_DELAY_HOURS }
    ?: 4

  // Selection mode: -1 = Next safe time, >0 = relative hours preset, 0 = custom clock time
  var selectedMode by remember(status.medication.id) {
    mutableIntStateOf(if (canUseNextSafe) -1 else defaultDelayHours)
  }
  var customTriggerMillis by remember(status.medication.id) {
    mutableLongStateOf(
      status.activeReminderAtMillis?.takeIf { it > nowMillis }
        ?: status.nextSafeAtMillis?.takeIf { it > nowMillis }
        ?: (nowMillis + defaultDelayHours * 3_600_000L)
    )
  }
  var showTimePicker by remember { mutableStateOf(false) }

  val resolvedTriggerMillis = remember(selectedMode, customTriggerMillis, status.nextSafeAtMillis) {
    val currentNow = System.currentTimeMillis()
    when {
      selectedMode == -1 && status.nextSafeAtMillis != null && status.nextSafeAtMillis > currentNow ->
        status.nextSafeAtMillis
      selectedMode == 0 -> customTriggerMillis
      else -> currentNow + selectedMode.coerceAtLeast(1) * 3_600_000L
    }
  }

  val resolvedClockLabel = remember(resolvedTriggerMillis) {
    DoseIntervalCalculator.formatClockOrDateTime(resolvedTriggerMillis, System.currentTimeMillis())
  }

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 6.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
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
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Remind Next Dose",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = buildString {
              append(status.medication.name)
              if (status.medication.dosage.isNotBlank()) append(" · ${status.medication.dosage}")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close")
        }
      }

      if (status.hasActiveReminder && status.activeReminderClockLabel != null) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.NotificationsActive,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (status.isReminderDue) {
                  "Reminder due now (${status.activeReminderClockLabel})"
                } else {
                  "Reminder active for ${status.activeReminderClockLabel}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = "Sends a phone & watch notification with Take, Snooze 30 min, and Skip.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
          }
        }
      } else if (status.elapsedLabel != null) {
        Text(
          text = "Last taken ${status.elapsedLabel}${status.lastTakenClockLabel?.let { " ($it)" }.orEmpty()}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "When should Med Notice remind you?",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (canUseNextSafe && status.nextSafeClockLabel != null) {
            FilterChip(
              selected = selectedMode == -1,
              onClick = { selectedMode = -1 },
              label = { Text("Next safe (${status.nextSafeClockLabel})") },
            )
          }
          PrnReminderCalculator.PRESET_DELAY_HOURS.forEach { hours ->
            FilterChip(
              selected = selectedMode == hours,
              onClick = { selectedMode = hours },
              label = { Text("In ${hours}h") },
            )
          }
          FilterChip(
            selected = selectedMode == 0,
            onClick = { showTimePicker = true },
            leadingIcon = {
              Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = {
              Text(
                if (selectedMode == 0) {
                  ScheduleCalculator.formatTimeMillis(customTriggerMillis)
                } else {
                  "Pick time"
                }
              )
            },
          )
        }
      }

      Button(
        onClick = { onSetReminder(resolvedTriggerMillis) },
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (status.hasActiveReminder) {
            "Update Reminder · $resolvedClockLabel"
          } else {
            "Remind at $resolvedClockLabel"
          },
          style = MaterialTheme.typography.labelLarge,
        )
      }

      if (status.hasActiveReminder) {
        OutlinedButton(
          onClick = onCancelReminder,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Cancel Reminder")
        }
      }
    }
  }

  if (showTimePicker) {
    val initialLocalTime = Instant.ofEpochMilli(customTriggerMillis)
      .atZone(ZoneId.systemDefault())
      .toLocalTime()
    val pickerState = rememberTimePickerState(
      initialHour = initialLocalTime.hour,
      initialMinute = initialLocalTime.minute,
    )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      title = { Text("Reminder time") },
      text = { TimePicker(state = pickerState) },
      confirmButton = {
        TextButton(
          onClick = {
            customTriggerMillis = PrnReminderCalculator.computeNextClockTimeMillis(
              hour = pickerState.hour,
              minute = pickerState.minute,
              nowMillis = System.currentTimeMillis(),
            )
            selectedMode = 0
            showTimePicker = false
          },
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

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun PrnReminderDialogPreview() {
  val now = System.currentTimeMillis()
  val advil = MedicationEntity(
    id = 4L,
    name = "Advil (Ibuprofen)",
    dosage = "200 mg",
    form = MedicationForm.TABLET,
    type = MedicationType.AS_NEEDED,
    minIntervalHours = 6,
    colorTag = 1,
  )
  MedNoticeTheme {
    Box(
      modifier = Modifier
        .background(MaterialTheme.colorScheme.background)
        .padding(16.dp),
    ) {
      PrnReminderDialogContent(
        status = AsNeededDoseStatus(
          medication = advil,
          lastTakenAtMillis = now - 2 * 3_600_000L,
          lastTakenDosage = "200 mg",
          elapsedLabel = "2h ago",
          lastTakenClockLabel = "3:15 PM",
          nextSafeAtMillis = now + 4 * 3_600_000L,
          nextSafeClockLabel = "9:15 PM",
          remainingCooldownLabel = "4h",
          isInCooldown = true,
          dosesTakenLast24Hours = 1,
          activeReminderAtMillis = now + 4 * 3_600_000L,
          activeReminderClockLabel = "9:15 PM",
          isReminderDue = false,
        ),
        onDismiss = {},
        onSetReminder = {},
        onCancelReminder = {},
      )
    }
  }
}
