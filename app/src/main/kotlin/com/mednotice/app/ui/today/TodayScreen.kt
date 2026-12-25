package com.mednotice.app.ui.today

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.domain.InjectionArea
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSide
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ParsedInjectionSite
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.domain.ScheduledDoseState
import com.mednotice.app.domain.TodayScheduledDose
import com.mednotice.app.ui.components.AppUpdateBanner
import com.mednotice.app.ui.components.ExpressiveProgressRing
import com.mednotice.app.ui.components.ExpressiveScallopShape
import com.mednotice.app.ui.components.InjectionSitePickerDialog
import com.mednotice.app.ui.components.MedTagPalette
import com.mednotice.app.ui.components.icon
import com.mednotice.app.ui.theme.MedNoticeColors
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.update.AppUpdateInfo
import com.mednotice.app.update.AppUpdateUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
  uiState: TodayUiState,
  needsNotificationPermission: Boolean,
  needsExactAlarmPermission: Boolean = false,
  updateState: AppUpdateUiState = AppUpdateUiState(currentVersionName = "1.7"),
  onRequestNotificationPermission: () -> Unit,
  onRequestExactAlarmPermission: () -> Unit = {},
  onOpenUpdateDialog: () -> Unit = {},
  onDismissUpdateBanner: () -> Unit = {},
  onPrimaryUpdateBannerAction: () -> Unit = {},
  onSendTestNotification: () -> Unit,
  onMarkScheduledDose: (TodayScheduledDose, DoseStatus, String?) -> Unit,
  onUndoScheduledDose: (TodayScheduledDose) -> Unit,
  onQuickLogAsNeeded: (MedicationEntity, String?) -> Unit,
  onManagePrnReminder: (AsNeededDoseStatus) -> Unit = {},
  onOpenManualSheet: (MedicationEntity?) -> Unit,
  onAddMedication: (MedicationType) -> Unit,
  onLoadSampleData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var cooldownConfirmTarget by remember { mutableStateOf<AsNeededDoseStatus?>(null) }
  var pendingScheduledSiteDose by remember { mutableStateOf<TodayScheduledDose?>(null) }
  var pendingAsNeededSiteStatus by remember { mutableStateOf<AsNeededDoseStatus?>(null) }

  Column(modifier = modifier.fillMaxSize()) {
    TopAppBar(
      title = {
        Column {
          Text(
            text = "Med Notice",
            style = MaterialTheme.typography.headlineLarge,
          )
          if (uiState.dateSubtitle.isNotBlank()) {
            Text(
              text = uiState.dateSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      },
      actions = {
        IconButton(onClick = onOpenUpdateDialog) {
          BadgedBox(
            badge = {
              if (updateState.availableUpdate != null) {
                Badge(containerColor = MaterialTheme.colorScheme.error)
              }
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.SystemUpdate,
              contentDescription = if (updateState.availableUpdate != null) {
                "App update available"
              } else {
                "Check for app updates"
              },
              tint = if (updateState.availableUpdate != null) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
          }
        }
        if (uiState.hasAnyMedications) {
          IconButton(onClick = onSendTestNotification) {
            Icon(
              imageVector = Icons.Rounded.NotificationsActive,
              contentDescription = "Send test reminder notification",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      },
      colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
      ),
    )

    if (uiState.isLoading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (updateState.showBanner) {
        item(key = "app_update_banner") {
          AppUpdateBanner(
            updateState = updateState,
            onOpenDialog = onOpenUpdateDialog,
            onPrimaryAction = onPrimaryUpdateBannerAction,
            onDismiss = onDismissUpdateBanner,
          )
        }
      }

      if (needsNotificationPermission) {
        item(key = "notif_banner") {
          NotificationPermissionBanner(onEnable = onRequestNotificationPermission)
        }
      } else if (needsExactAlarmPermission && uiState.hasAnyMedications) {
        item(key = "exact_alarm_banner") {
          ExactAlarmPermissionBanner(onEnable = onRequestExactAlarmPermission)
        }
      }

      if (!uiState.hasAnyMedications && uiState.todayManualLogs.isEmpty()) {
        item(key = "empty_home") {
          EmptyTodayCard(
            onAddScheduled = { onAddMedication(MedicationType.SCHEDULED) },
            onAddAsNeeded = { onAddMedication(MedicationType.AS_NEEDED) },
            onLogOneOff = { onOpenManualSheet(null) },
            onLoadSample = onLoadSampleData,
          )
        }
      } else {
        item(key = "hero_summary") {
          DailyProgressHeroCard(
            takenCount = uiState.takenScheduledCount,
            totalCount = uiState.totalScheduledCount,
            manualCountToday = uiState.todayManualLogs.size,
            onQuickManualClick = { onOpenManualSheet(null) },
          )
        }

        // Active As-Needed (PRN) Section — only shown while a PRN med has an active reminder or cooldown
        if (uiState.asNeededStatuses.isNotEmpty()) {
          item(key = "header_prn") {
            SectionHeader(
              title = "Active As-Needed",
              actionLabel = "Log Dose",
              onAction = { onOpenManualSheet(null) },
            )
          }

          items(
            items = uiState.asNeededStatuses,
            key = { "prn_${it.medication.id}" },
          ) { status ->
            AsNeededQuickCard(
              status = status,
              onQuickTake = {
                if (status.isInCooldown) {
                  cooldownConfirmTarget = status
                } else if (status.medication.form == MedicationForm.INJECTION) {
                  pendingAsNeededSiteStatus = status
                } else {
                  onQuickLogAsNeeded(status.medication, null)
                }
              },
              onLogWithDetails = { onOpenManualSheet(status.medication) },
              onManageReminder = { onManagePrnReminder(status) },
            )
          }
        }

        // Scheduled Today Section
        item(key = "header_scheduled") {
          SectionHeader(
            title = "Scheduled Today",
            actionLabel = "Add Med",
            onAction = { onAddMedication(MedicationType.SCHEDULED) },
          )
        }

        if (uiState.scheduledDoses.isEmpty()) {
          item(key = "no_scheduled_today") {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Schedule,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "No scheduled reminders for today. Add a scheduled medication or log an as-needed dose anytime.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(
            items = uiState.scheduledDoses,
            key = { "sched_${it.schedule.id}_${it.dateKey}" },
          ) { dose ->
            ScheduledDoseCard(
              dose = dose,
              onTake = {
                if (dose.medication.form == MedicationForm.INJECTION) {
                  pendingScheduledSiteDose = dose
                } else {
                  onMarkScheduledDose(dose, DoseStatus.TAKEN, null)
                }
              },
              onSkip = { onMarkScheduledDose(dose, DoseStatus.SKIPPED, null) },
              onUndo = { onUndoScheduledDose(dose) },
            )
          }
        }

        // Today's Manual / As-Needed Activity
        if (uiState.todayManualLogs.isNotEmpty()) {
          item(key = "header_manual_today") {
            SectionHeader(
              title = "Logged Manually Today",
              actionLabel = null,
              onAction = null,
            )
          }
          items(
            items = uiState.todayManualLogs,
            key = { "manual_${it.id}" },
          ) { log ->
            TodayManualLogRow(log = log)
          }
        }
      }
    }
  }

  cooldownConfirmTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { cooldownConfirmTarget = null },
      title = { Text("Take ${target.medication.name} early?") },
      text = {
        Text(
          "You logged ${target.medication.name} ${target.elapsedLabel} (${target.lastTakenClockLabel}). " +
            "Your saved minimum interval is ${target.medication.minIntervalHours} hours " +
            "(next recommended dose at ${target.nextSafeClockLabel}). Log this dose anyway?"
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (target.medication.form == MedicationForm.INJECTION) {
              pendingAsNeededSiteStatus = target
            } else {
              onQuickLogAsNeeded(target.medication, null)
            }
            cooldownConfirmTarget = null
          }
        ) {
          Text("Log Anyway")
        }
      },
      dismissButton = {
        TextButton(onClick = { cooldownConfirmTarget = null }) {
          Text("Cancel")
        }
      },
    )
  }

  pendingScheduledSiteDose?.let { dose ->
    InjectionSitePickerDialog(
      medicationName = dose.medication.name,
      dosage = dose.medication.dosage,
      rotationInfo = dose.injectionRotation,
      onDismiss = { pendingScheduledSiteDose = null },
      onConfirm = { chosenSite ->
        onMarkScheduledDose(dose, DoseStatus.TAKEN, chosenSite)
        pendingScheduledSiteDose = null
      },
    )
  }

  pendingAsNeededSiteStatus?.let { status ->
    InjectionSitePickerDialog(
      medicationName = status.medication.name,
      dosage = status.medication.dosage,
      rotationInfo = status.injectionRotation,
      onDismiss = { pendingAsNeededSiteStatus = null },
      onConfirm = { chosenSite ->
        onQuickLogAsNeeded(status.medication, chosenSite)
        pendingAsNeededSiteStatus = null
      },
    )
  }
}

@Composable
private fun NotificationPermissionBanner(onEnable: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MedNoticeColors.extended.warningContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.NotificationsOff,
        contentDescription = null,
        tint = MedNoticeColors.extended.onWarningContainer,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Reminders are muted",
          style = MaterialTheme.typography.titleSmall,
          color = MedNoticeColors.extended.onWarningContainer,
        )
        Text(
          text = "Allow notifications so Med Notice can alert you when doses are due.",
          style = MaterialTheme.typography.bodyMedium,
          color = MedNoticeColors.extended.onWarningContainer,
        )
      }
      FilledTonalButton(onClick = onEnable) {
        Text("Allow")
      }
    }
  }
}

@Composable
private fun ExactAlarmPermissionBanner(onEnable: () -> Unit) {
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
        imageVector = Icons.Rounded.Schedule,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Enable exact timing",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
          text = "Allow Alarms & reminders so 3-min follow-ups and 30-min snoozes fire right on time.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
      FilledTonalButton(onClick = onEnable) {
        Text("Settings")
      }
    }
  }
}

@Composable
private fun DailyProgressHeroCard(
  takenCount: Int,
  totalCount: Int,
  manualCountToday: Int,
  onQuickManualClick: () -> Unit,
) {
  val progress = if (totalCount > 0) takenCount.toFloat() / totalCount.toFloat() else 1f
  val headline = when {
    totalCount == 0 -> "As-Needed Tracking Ready"
    takenCount == totalCount -> "All scheduled doses taken!"
    else -> "$takenCount of $totalCount scheduled taken"
  }
  val subtitle = buildString {
    if (totalCount > 0) {
      val remaining = (totalCount - takenCount).coerceAtLeast(0)
      if (remaining > 0) append("$remaining remaining today")
      else append("Great job staying on track")
    } else {
      append("Tap below to log any medication you took")
    }
    if (manualCountToday > 0) {
      append(" · $manualCountToday manual ")
      append(if (manualCountToday == 1) "log" else "logs")
    }
  }

  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      // Subtle Material 3 Expressive organic scallop motif in the corner
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = 26.dp, y = (-24).dp)
          .size(120.dp)
          .clip(ExpressiveScallopShape(lobes = 8, amplitudeFraction = 0.09f))
          .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.08f)),
      )

      Row(
        modifier = Modifier.padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        ExpressiveProgressRing(
          progress = progress,
          isComplete = totalCount > 0 && takenCount == totalCount,
          indicatorColor = MaterialTheme.colorScheme.primaryContainer,
          trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
          completeEmblemColor = MaterialTheme.colorScheme.primaryContainer,
          strokeWidth = 8.dp,
          modifier = Modifier.size(72.dp),
        ) {
          if (totalCount > 0 && takenCount == totalCount) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(30.dp),
            )
          } else {
            Text(
              text = if (totalCount > 0) "$takenCount/$totalCount" else "PRN",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = headline,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Surface(
            onClick = onQuickManualClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Log custom / earlier dose",
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AsNeededQuickCard(
  status: AsNeededDoseStatus,
  onQuickTake: () -> Unit,
  onLogWithDetails: () -> Unit,
  onManageReminder: () -> Unit,
) {
  val accentColor = MedTagPalette.colorFor(status.medication.colorTag)
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = if (status.isReminderDue) {
      BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
      null
    },
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(accentColor.copy(alpha = 0.15f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = status.medication.form.icon(),
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(22.dp),
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = status.medication.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = buildString {
              append(status.medication.dosage)
              if (status.medication.minIntervalHours != null) {
                append(" · ${status.medication.minIntervalHours}h min")
              }
              if (status.dosesTakenLast24Hours > 0) {
                append(" · ${status.dosesTakenLast24Hours} in 24h")
              }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        FilledTonalIconButton(
          onClick = onManageReminder,
          modifier = Modifier.size(38.dp),
          colors = if (status.hasActiveReminder) {
            IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.primary,
            )
          } else {
            IconButtonDefaults.filledTonalIconButtonColors()
          },
        ) {
          Icon(
            imageVector = if (status.hasActiveReminder) {
              Icons.Rounded.NotificationsActive
            } else {
              Icons.Rounded.NotificationAdd
            },
            contentDescription = if (status.hasActiveReminder) {
              "Edit or cancel next-dose reminder"
            } else {
              "Remind me for next dose"
            },
            modifier = Modifier.size(19.dp),
          )
        }

        FilledTonalIconButton(
          onClick = onLogWithDetails,
          modifier = Modifier.size(38.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AccessTime,
            contentDescription = "Log earlier time or add note",
            modifier = Modifier.size(19.dp),
          )
        }

        Button(
          onClick = onQuickTake,
          shape = CircleShape,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = when {
              status.isReminderDue -> MaterialTheme.colorScheme.primary
              status.isInCooldown -> MaterialTheme.colorScheme.secondaryContainer
              else -> MaterialTheme.colorScheme.tertiary
            },
            contentColor = when {
              status.isReminderDue -> MaterialTheme.colorScheme.onPrimary
              status.isInCooldown -> MaterialTheme.colorScheme.onSecondaryContainer
              else -> MaterialTheme.colorScheme.onTertiary
            },
          ),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Take", style = MaterialTheme.typography.labelLarge)
        }
      }

      // Last-taken & active reminder / cooldown status footer strip
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val lastTakenText = when {
          status.elapsedLabel == null -> "No doses logged yet"
          status.elapsedLabel.startsWith("Yesterday") || status.lastTakenClockLabel == null || status.elapsedLabel == status.lastTakenClockLabel ->
            "Last taken ${status.elapsedLabel}"
          else -> "Last taken ${status.elapsedLabel} (${status.lastTakenClockLabel})"
        }
        Text(
          text = lastTakenText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        if (status.isReminderDue) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onManageReminder),
          ) {
            StatusPill(
              text = "Reminder due",
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            )
          }
        } else if (status.hasActiveReminder && status.activeReminderClockLabel != null) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onManageReminder),
          ) {
            StatusPill(
              text = "Remind ${status.activeReminderClockLabel}",
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        } else if (status.isInCooldown && status.nextSafeClockLabel != null) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onManageReminder),
          ) {
            StatusPill(
              text = "Next at ${status.nextSafeClockLabel}",
              containerColor = MedNoticeColors.extended.warningContainer,
              contentColor = MedNoticeColors.extended.onWarningContainer,
            )
          }
        }
      }

      status.injectionRotation?.let { rotation ->
        InjectionSiteBannerStrip(
          rotation = rotation,
          loggedSite = null,
        )
      }
    }
  }
}

@Composable
private fun ScheduledDoseCard(
  dose: TodayScheduledDose,
  onTake: () -> Unit,
  onSkip: () -> Unit,
  onUndo: () -> Unit,
) {
  val accentColor = MedTagPalette.colorFor(dose.medication.colorTag)
  val isDone = dose.state == ScheduledDoseState.TAKEN || dose.state == ScheduledDoseState.SKIPPED

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = if (isDone) {
      MaterialTheme.colorScheme.surfaceContainerLow
    } else {
      MaterialTheme.colorScheme.surfaceContainerLowest
    },
    border = when (dose.state) {
      ScheduledDoseState.OVERDUE -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f))
      ScheduledDoseState.DUE -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
      else -> null
    },
    tonalElevation = if (isDone) 0.dp else 1.dp,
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
        // Expressive Pill Time Badge
        Surface(
          shape = CircleShape,
          color = accentColor.copy(alpha = if (isDone) 0.08f else 0.16f),
        ) {
          Text(
            text = dose.formattedTime,
            style = MaterialTheme.typography.labelLarge,
            color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else accentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = dose.medication.name,
            style = MaterialTheme.typography.titleMedium,
            color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = buildString {
              append(dose.medication.dosage)
              if (dose.medication.instructions.isNotBlank()) {
                append(" · ")
                append(dose.medication.instructions)
              }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        when (dose.state) {
          ScheduledDoseState.TAKEN -> StatusPill(
            text = dose.loggedDose?.let { "Taken ${ScheduleCalculator.formatTimeMillis(it.takenAtMillis)}" } ?: "Taken",
            containerColor = MedNoticeColors.extended.successContainer,
            contentColor = MedNoticeColors.extended.onSuccessContainer,
          )
          ScheduledDoseState.SKIPPED -> StatusPill(
            text = "Skipped",
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          ScheduledDoseState.OVERDUE -> StatusPill(
            text = "Overdue",
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
          )
          ScheduledDoseState.DUE -> StatusPill(
            text = "Due now",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          ScheduledDoseState.UPCOMING -> StatusPill(
            text = "Upcoming",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (dose.medication.form == MedicationForm.INJECTION) {
        InjectionSiteBannerStrip(
          rotation = dose.injectionRotation,
          loggedSite = dose.loggedDose?.injectionSite,
        )
      }

      if (isDone) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onUndo,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier.height(32.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Undo", style = MaterialTheme.typography.labelMedium)
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onTake,
            modifier = Modifier.weight(1f),
            shape = CircleShape,
            contentPadding = PaddingValues(vertical = 10.dp),
          ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Mark Taken", style = MaterialTheme.typography.labelLarge)
          }
          OutlinedButton(
            onClick = onSkip,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Skip")
          }
        }
      }
    }
  }
}

@Composable
private fun TodayManualLogRow(log: DoseLogEntity) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(10.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.tertiary),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${log.medicationName}${if (log.dosage.isNotBlank()) " · ${log.dosage}" else ""}",
          style = MaterialTheme.typography.titleSmall,
        )
        val detailLine = buildString {
          if (!log.injectionSite.isNullOrBlank()) {
            append("Site: ${log.injectionSite}")
          }
          if (log.notes.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(log.notes)
          }
        }
        if (detailLine.isNotBlank()) {
          Text(
            text = detailLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Text(
        text = ScheduleCalculator.formatTimeMillis(log.takenAtMillis),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
private fun EmptyTodayCard(
  onAddScheduled: () -> Unit,
  onAddAsNeeded: () -> Unit,
  onLogOneOff: () -> Unit,
  onLoadSample: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier
          .size(64.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Medication,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(34.dp),
        )
      }

      Text(
        text = "Welcome to Med Notice",
        style = MaterialTheme.typography.headlineSmall,
      )
      Text(
        text = "Set up daily medication reminders, or add as-needed medications like Advil for 1-tap logging and last-taken tracking.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Button(
        onClick = onAddScheduled,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add Scheduled Medication")
      }

      FilledTonalButton(
        onClick = onAddAsNeeded,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add As-Needed Med (e.g. Advil)")
      }

      OutlinedButton(
        onClick = onLogOneOff,
        modifier = Modifier.fillMaxWidth().height(46.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Text("Log a One-Off Dose Now")
      }

      TextButton(onClick = onLoadSample) {
        Text("Load sample medications to explore")
      }
    }
  }
}

@Composable
private fun SectionHeader(
  title: String,
  actionLabel: String?,
  onAction: (() -> Unit)?,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
    )
    if (actionLabel != null && onAction != null) {
      TextButton(
        onClick = onAction,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
      ) {
        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
private fun InjectionSiteBannerStrip(
  rotation: InjectionRotationInfo?,
  loggedSite: String?,
) {
  val hasLogged = !loggedSite.isNullOrBlank()
  val lastSite = rotation?.lastSite?.takeIf { it.isNotBlank() }
  val nextSite = rotation?.nextRecommendedSite?.takeIf { it.isNotBlank() }
  if (!hasLogged && lastSite == null && nextSite == null) return

  if (hasLogged) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MedNoticeColors.extended.successContainer,
      border = BorderStroke(1.dp, MedNoticeColors.extended.success.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Vaccines,
          contentDescription = null,
          tint = MedNoticeColors.extended.onSuccessContainer,
          modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = "APPLIED TODAY",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MedNoticeColors.extended.onSuccessContainer.copy(alpha = 0.8f),
          )
          Text(
            text = loggedSite,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MedNoticeColors.extended.onSuccessContainer,
          )
        }
      }
    }
    return
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // High-visibility LAST APPLIED panel
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = if (lastSite != null) {
        MedNoticeColors.extended.warningContainer
      } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
      },
      border = BorderStroke(
        width = 1.dp,
        color = if (lastSite != null) {
          MedNoticeColors.extended.warning.copy(alpha = 0.4f)
        } else {
          MaterialTheme.colorScheme.outlineVariant
        },
      ),
      modifier = Modifier.weight(1f),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Vaccines,
            contentDescription = null,
            tint = if (lastSite != null) {
              MedNoticeColors.extended.onWarningContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "LAST APPLIED",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (lastSite != null) {
              MedNoticeColors.extended.onWarningContainer.copy(alpha = 0.85f)
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }
        Text(
          text = lastSite ?: "Not yet logged",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = if (lastSite != null) {
            MedNoticeColors.extended.onWarningContainer
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val elapsed = rotation?.lastInjectedElapsedLabel
        if (!elapsed.isNullOrBlank()) {
          Text(
            text = elapsed,
            style = MaterialTheme.typography.labelSmall,
            color = MedNoticeColors.extended.onWarningContainer.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Suggested NEXT SIDE / Saved Area panel
    if (nextSite != null) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.weight(1f),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = if (rotation.rotateSites) "NEXT SIDE" else "SAVED AREA",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
          )
          Text(
            text = nextSite,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (rotation.rotateSites) "Alternating" else rotation.activeAreaDisplayName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
internal fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = containerColor,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Today — Populated")
@Composable
fun TodayScreenPopulatedPreview() {
  val lisinopril = MedicationEntity(
    id = 1L,
    name = "Lisinopril",
    dosage = "10 mg",
    form = MedicationForm.TABLET,
    type = MedicationType.SCHEDULED,
    instructions = "Morning with water",
    colorTag = 0,
  )
  val vitaminD = MedicationEntity(
    id = 2L,
    name = "Vitamin D3",
    dosage = "2000 IU",
    form = MedicationForm.CAPSULE,
    type = MedicationType.SCHEDULED,
    instructions = "With breakfast",
    colorTag = 2,
  )
  val weeklyInjection = MedicationEntity(
    id = 3L,
    name = "Weekly B12",
    dosage = "1 mL",
    form = MedicationForm.INJECTION,
    type = MedicationType.SCHEDULED,
    instructions = "Alternate sides weekly",
    colorTag = 4,
    injectionSitesCsv = InjectionSiteTracker.encodeSites(listOf("Left Stomach", "Right Stomach")),
    rotateInjectionSites = true,
  )
  val advil = MedicationEntity(
    id = 4L,
    name = "Advil (Ibuprofen)",
    dosage = "200 mg",
    form = MedicationForm.TABLET,
    type = MedicationType.AS_NEEDED,
    minIntervalHours = 6,
    colorTag = 1,
  )

  val state = TodayUiState(
    isLoading = false,
    dateSubtitle = "Tuesday, December 1",
    takenScheduledCount = 1,
    totalScheduledCount = 3,
    hasAnyMedications = true,
    asNeededStatuses = listOf(
      AsNeededDoseStatus(
        medication = advil,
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
    scheduledDoses = listOf(
      TodayScheduledDose(
        medication = lisinopril,
        schedule = ScheduleEntity(id = 1L, medicationId = 1L, hour = 8, minute = 0),
        dateKey = "2026-12-01",
        scheduledTimeMillis = 1764597600000L,
        formattedTime = "8:00 AM",
        state = ScheduledDoseState.TAKEN,
        loggedDose = DoseLogEntity(
          id = 1L,
          medicationId = 1L,
          scheduleId = 1L,
          medicationName = "Lisinopril",
          dosage = "10 mg",
          status = DoseStatus.TAKEN,
          takenAtMillis = 1764597900000L,
        ),
      ),
      TodayScheduledDose(
        medication = weeklyInjection,
        schedule = ScheduleEntity(id = 3L, medicationId = 3L, hour = 19, minute = 0),
        dateKey = "2026-12-01",
        scheduledTimeMillis = 1764637200000L,
        formattedTime = "7:00 PM",
        state = ScheduledDoseState.DUE,
        loggedDose = null,
        injectionRotation = InjectionRotationInfo(
          configuredSites = listOf("Left Stomach", "Right Stomach"),
          rotateSites = true,
          selectedArea = InjectionArea.STOMACH,
          hasExplicitArea = true,
          lastSite = "Left Stomach",
          lastParsedSite = ParsedInjectionSite(InjectionArea.STOMACH, side = InjectionSide.LEFT),
          lastInjectedAtMillis = 1764032400000L,
          lastInjectedElapsedLabel = "7d ago",
          lastInjectedClockLabel = "Nov 24, 7:00 PM",
          nextRecommendedSite = "Right Stomach",
        ),
      ),
      TodayScheduledDose(
        medication = vitaminD,
        schedule = ScheduleEntity(id = 2L, medicationId = 2L, hour = 21, minute = 30),
        dateKey = "2026-12-01",
        scheduledTimeMillis = 1764646200000L,
        formattedTime = "9:30 PM",
        state = ScheduledDoseState.UPCOMING,
        loggedDose = null,
      ),
    ),
    todayManualLogs = listOf(
      DoseLogEntity(
        id = 10L,
        medicationId = 4L,
        medicationName = "Advil (Ibuprofen)",
        dosage = "200 mg",
        status = DoseStatus.TAKEN,
        logSource = DoseSource.AS_NEEDED,
        takenAtMillis = 1764623700000L,
        notes = "Afternoon headache",
      )
    ),
  )

  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      TodayScreen(
        uiState = state,
        needsNotificationPermission = false,
        onRequestNotificationPermission = {},
        onSendTestNotification = {},
        onMarkScheduledDose = { _, _, _ -> },
        onUndoScheduledDose = {},
        onQuickLogAsNeeded = { _, _ -> },
        onOpenManualSheet = {},
        onAddMedication = {},
        onLoadSampleData = {},
      )
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Today — Empty")
@Composable
fun TodayScreenEmptyPreview() {
  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      TodayScreen(
        uiState = TodayUiState(
          isLoading = false,
          dateSubtitle = "Tuesday, December 1",
          hasAnyMedications = false,
        ),
        needsNotificationPermission = true,
        onRequestNotificationPermission = {},
        onSendTestNotification = {},
        onMarkScheduledDose = { _, _, _ -> },
        onUndoScheduledDose = {},
        onQuickLogAsNeeded = { _, _ -> },
        onOpenManualSheet = {},
        onAddMedication = {},
        onLoadSampleData = {},
      )
    }
  }
}

@Preview(showBackground = true, showSystemUi = true, name = "Today — Update Available")
@Composable
fun TodayScreenUpdateBannerPreview() {
  MedNoticeTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      TodayScreen(
        uiState = TodayUiState(
          isLoading = false,
          dateSubtitle = "Wednesday, December 16",
          hasAnyMedications = true,
          takenScheduledCount = 1,
          totalScheduledCount = 2,
          scheduledDoses = listOf(
            TodayScheduledDose(
              medication = MedicationEntity(
                id = 1L,
                name = "Lisinopril",
                dosage = "10 mg",
                form = MedicationForm.TABLET,
                type = MedicationType.SCHEDULED,
                colorTag = 0,
              ),
              schedule = ScheduleEntity(id = 1L, medicationId = 1L, hour = 8, minute = 0),
              dateKey = "2026-12-16",
              scheduledTimeMillis = 1765893600000L,
              formattedTime = "8:00 AM",
              state = ScheduledDoseState.DUE,
              loggedDose = null,
            ),
          ),
        ),
        needsNotificationPermission = false,
        updateState = AppUpdateUiState(
          currentVersionName = "1.7",
          availableUpdate = AppUpdateInfo(
            tagName = "v1.8.0",
            versionDisplay = "1.8.0",
            releaseTitle = "Med Notice v1.8.0",
            releaseNotes = "- New feature highlights",
            releaseUrl = "https://github.com/passimeow/med-notice/releases/tag/v1.8.0",
            apkDownloadUrl = "https://github.com/passimeow/med-notice/releases/download/v1.8.0/MedNotice-v1.8-debug.apk",
            apkFileName = "MedNotice-v1.8-debug.apk",
            apkSizeBytes = 19_922_944L,
            publishedAtIso = "2026-12-16T18:00:00Z",
          ),
        ),
        onRequestNotificationPermission = {},
        onSendTestNotification = {},
        onMarkScheduledDose = { _, _, _ -> },
        onUndoScheduledDose = {},
        onQuickLogAsNeeded = { _, _ -> },
        onOpenManualSheet = {},
        onAddMedication = {},
        onLoadSampleData = {},
      )
    }
  }
}
