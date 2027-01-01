package com.mednotice.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mednotice.app.backup.BackupImportMode
import com.mednotice.app.backup.BackupPreferences
import com.mednotice.app.backup.BackupSerializer
import com.mednotice.app.backup.MedNoticeBackupPayload
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.di.AppContainer
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.ScheduledDoseState
import com.mednotice.app.notifications.NotificationHelper
import com.mednotice.app.notifications.ReminderReceiver
import com.mednotice.app.ui.components.AppUpdateDialog
import com.mednotice.app.ui.components.BackupImportDialog
import com.mednotice.app.ui.components.ExportHistorySheet
import com.mednotice.app.ui.components.ManualDoseSheet
import com.mednotice.app.ui.components.PendingReminderPrompt
import com.mednotice.app.ui.components.PrnReminderDialog
import com.mednotice.app.ui.components.ReminderActionSheet
import com.mednotice.app.update.UpdateDownloadState
import com.mednotice.app.ui.history.HistoryScreen
import com.mednotice.app.ui.history.HistoryViewModel
import com.mednotice.app.ui.medications.AddEditMedicationScreen
import com.mednotice.app.ui.medications.AddEditMedicationViewModel
import com.mednotice.app.ui.medications.MedicationsScreen
import com.mednotice.app.ui.medications.MedicationsViewModel
import com.mednotice.app.ui.settings.ArchivedMedicationsScreen
import com.mednotice.app.ui.settings.SettingsScreen
import com.mednotice.app.ui.settings.SettingsViewModel
import com.mednotice.app.ui.today.TodayScreen
import com.mednotice.app.ui.today.TodayViewModel
import com.mednotice.app.widget.UpcomingMedsWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private enum class BottomTab(val label: String, val icon: ImageVector) {
  TODAY("Today", Icons.Rounded.Today),
  MEDICATIONS("Medications", Icons.Rounded.Medication),
  HISTORY("History", Icons.Rounded.History),
}

private data class EditorTarget(
  val medicationId: Long?,
  val initialType: MedicationType,
  val sessionKey: Int,
)

@Composable
fun MedNoticeApp(
  container: AppContainer,
  pendingReminderPrompt: PendingReminderPrompt? = null,
  onClearReminderPrompt: () -> Unit = {},
  openUpdateDialogSignal: Boolean = false,
  onConsumedUpdateDialogSignal: () -> Unit = {},
  openManualLogSignal: Boolean = false,
  onConsumedManualLogSignal: () -> Unit = {},
  dynamicColorEnabled: Boolean = false,
  onToggleDynamicColor: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val todayViewModel: TodayViewModel = viewModel(
    factory = TodayViewModel.factory(container.repository)
  )
  val medicationsViewModel: MedicationsViewModel = viewModel(
    factory = MedicationsViewModel.factory(container.repository)
  )
  val uiPrefs = remember(context) {
    context.applicationContext.getSharedPreferences("med_notice_ui", Context.MODE_PRIVATE)
  }
  val historyViewModel: HistoryViewModel = viewModel(
    factory = HistoryViewModel.factory(
      repository = container.repository,
      initialFilterExpanded = uiPrefs.getBoolean("history_filter_expanded", true),
      onPersistFilterExpanded = { expanded ->
        uiPrefs.edit().putBoolean("history_filter_expanded", expanded).apply()
      },
    ),
  )
  val settingsViewModel: SettingsViewModel = viewModel(
    factory = SettingsViewModel.factory(container.repository)
  )

  val todayState by todayViewModel.uiState.collectAsStateWithLifecycle()
  val medicationsState by medicationsViewModel.uiState.collectAsStateWithLifecycle()
  val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()
  val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
  val updateState by container.appUpdateManager.uiState.collectAsStateWithLifecycle()

  var currentTab by remember { mutableStateOf(BottomTab.TODAY) }
  var editorTarget by remember { mutableStateOf<EditorTarget?>(null) }
  var editorSessionCounter by remember { mutableStateOf(0) }
  var showSettingsScreen by remember { mutableStateOf(false) }
  var showArchivedManager by remember { mutableStateOf(false) }
  var pendingImportPayload by remember { mutableStateOf<MedNoticeBackupPayload?>(null) }
  var lastBackupAtMillis by remember(uiPrefs) {
    mutableStateOf(uiPrefs.getLong("last_backup_at_millis", 0L).takeIf { it > 0L })
  }

  var showManualSheet by remember { mutableStateOf(false) }
  var manualSheetPreselectedMed by remember { mutableStateOf<MedicationEntity?>(null) }
  var prnReminderTarget by remember { mutableStateOf<AsNeededDoseStatus?>(null) }
  var showExportSheet by remember { mutableStateOf(false) }
  var showUpdateDialog by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    container.appUpdateManager.checkForUpdatesIfStale()
  }

  LaunchedEffect(openUpdateDialogSignal) {
    if (openUpdateDialogSignal) {
      showUpdateDialog = true
      onConsumedUpdateDialogSignal()
    }
  }

  LaunchedEffect(openManualLogSignal) {
    if (openManualLogSignal) {
      manualSheetPreselectedMed = null
      showManualSheet = true
      onConsumedManualLogSignal()
    }
  }

  var hasNotificationPermission by remember {
    mutableStateOf(container.notificationHelper.hasNotificationPermission())
  }
  var canScheduleExactAlarms by remember {
    mutableStateOf(container.reminderScheduler.canScheduleExactAlarms())
  }

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    hasNotificationPermission = container.notificationHelper.hasNotificationPermission()
    canScheduleExactAlarms = container.reminderScheduler.canScheduleExactAlarms()
    container.appUpdateManager.onHostResumed()
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasNotificationPermission = granted || container.notificationHelper.hasNotificationPermission()
    if (granted) {
      scope.launch {
        snackbarHostState.showSnackbar("Medication reminders enabled")
      }
    }
  }

  val createBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val result = runCatching {
        withContext(Dispatchers.IO) {
          val payload = container.repository.exportBackupPayload(
            appVersionName = updateState.currentVersionName,
            preferences = BackupPreferences(
              dynamicColorEnabled = dynamicColorEnabled,
              autoCheckUpdates = updateState.autoCheckEnabled,
              historyFilterExpanded = historyState.isFilterExpanded,
            ),
          )
          val json = BackupSerializer.encode(payload)
          val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Could not open destination file for writing.")
          stream.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
          }
          payload
        }
      }
      result.onSuccess { payload ->
        lastBackupAtMillis = payload.exportedAtMillis
        uiPrefs.edit().putLong("last_backup_at_millis", payload.exportedAtMillis).apply()
        val medWord = if (payload.medications.size == 1) "medication" else "medications"
        val logWord = if (payload.doseLogs.size == 1) "dose log" else "dose logs"
        snackbarHostState.showSnackbar("Backup saved (${payload.medications.size} $medWord, ${payload.doseLogs.size} $logWord)")
      }.onFailure { err ->
        snackbarHostState.showSnackbar("Backup failed: ${err.message ?: "Unable to write file"}")
      }
    }
  }

  val openBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val decoded = runCatching {
        withContext(Dispatchers.IO) {
          val rawText = readUtf8WithLimit(context, uri, maxBytes = 25 * 1024 * 1024)
          BackupSerializer.decode(rawText).getOrThrow()
        }
      }
      decoded.onSuccess { payload ->
        pendingImportPayload = payload
      }.onFailure { err ->
        snackbarHostState.showSnackbar("Couldn't read backup: ${err.message ?: "Invalid file"}")
      }
    }
  }

  val requestNotificationPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      hasNotificationPermission = container.notificationHelper.hasNotificationPermission()
    }
  }

  val requestExactAlarmPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val settingsIntent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.parse("package:${context.packageName}")
      }
      context.startActivity(settingsIntent)
    }
  }

  fun openEditor(medicationId: Long?, initialType: MedicationType = MedicationType.SCHEDULED) {
    editorSessionCounter += 1
    editorTarget = EditorTarget(medicationId, initialType, editorSessionCounter)
  }

  fun showDoseLoggedSnackbar(medName: String, logId: Long) {
    scope.launch {
      val result = snackbarHostState.showSnackbar(
        message = "Logged $medName",
        actionLabel = "Undo",
        duration = SnackbarDuration.Short,
      )
      if (result == SnackbarResult.ActionPerformed) {
        todayViewModel.deleteDoseLog(logId)
      }
    }
  }

  // Full-screen routes (Add/Edit, Settings, Archived Manager) or main 3-tab Scaffold
  val activeEditor = editorTarget
  when {
    activeEditor != null -> {
      BackHandler { editorTarget = null }
      val editorViewModel: AddEditMedicationViewModel = viewModel(
        key = "editor_${activeEditor.sessionKey}",
        factory = AddEditMedicationViewModel.factory(
          repository = container.repository,
          editMedicationId = activeEditor.medicationId,
          initialType = activeEditor.initialType,
        ),
      )
      val editorState by editorViewModel.uiState.collectAsStateWithLifecycle()
      AddEditMedicationScreen(
        uiState = editorState,
        onBack = { editorTarget = null },
        onNameChange = editorViewModel::updateName,
        onDosageChange = editorViewModel::updateDosage,
        onFormChange = editorViewModel::updateForm,
        onTypeChange = editorViewModel::updateType,
        onMinIntervalChange = editorViewModel::updateMinInterval,
        onInstructionsChange = editorViewModel::updateInstructions,
        onColorTagChange = editorViewModel::updateColorTag,
        onInjectionAreaChange = editorViewModel::updateInjectionArea,
        onCustomInjectionAreaChange = editorViewModel::updateCustomInjectionArea,
        onPreferredInjectionSideChange = editorViewModel::updatePreferredInjectionSide,
        onRotateInjectionSitesChange = editorViewModel::updateRotateInjectionSites,
        onAddScheduleTime = editorViewModel::addScheduleTime,
        onRemoveScheduleTime = editorViewModel::removeScheduleTime,
        onUpdateScheduleTime = editorViewModel::updateScheduleTime,
        onToggleScheduleDay = editorViewModel::toggleScheduleDay,
        onSetScheduleDaysMask = editorViewModel::setScheduleDaysMask,
        onSave = {
          editorViewModel.save {
            editorTarget = null
            scope.launch {
              snackbarHostState.showSnackbar("Medication saved")
            }
          }
        },
        onArchive = {
          val archivedMedId = editorState.medicationId
          val archivedName = editorState.name.ifBlank { "Medication" }
          editorViewModel.archive { wasActive ->
            if (archivedMedId != null) {
              container.notificationHelper.cancelAllNotificationsForPrn(archivedMedId)
              scope.launch {
                val medWithSchedules = container.repository.getMedicationWithSchedules(archivedMedId)
                medWithSchedules?.schedules?.forEach { schedule ->
                  container.notificationHelper.cancelAllNotificationsForSchedule(schedule.id)
                }
              }
            }
            editorTarget = null
            scope.launch {
              val result = snackbarHostState.showSnackbar(
                message = "Archived $archivedName (all history & last dose kept)",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short,
              )
              if (result == SnackbarResult.ActionPerformed && archivedMedId != null) {
                medicationsViewModel.unarchiveMedication(archivedMedId, restoreActive = wasActive)
              }
            }
          }
        },
        onUnarchive = {
          val medName = editorState.name.ifBlank { "Medication" }
          editorViewModel.unarchive {
            editorTarget = null
            scope.launch {
              snackbarHostState.showSnackbar("Restored $medName to Active")
            }
          }
        },
        onDelete = {
          editorViewModel.delete {
            editorTarget = null
            scope.launch {
              snackbarHostState.showSnackbar("Medication deleted (history preserved)")
            }
          }
        },
      )
    }

    showSettingsScreen && showArchivedManager -> {
      BackHandler { showArchivedManager = false }
      ArchivedMedicationsScreen(
        archivedItems = settingsState.archivedMedications,
        onBack = { showArchivedManager = false },
        onRestoreMedication = { med ->
          settingsViewModel.restoreMedication(med.id) {
            scope.launch {
              snackbarHostState.showSnackbar("Restored ${med.name} to Active")
            }
          }
        },
        onDeleteFromArchive = { med, alsoDeleteLogs ->
          settingsViewModel.deleteArchivedMedication(
            medicationId = med.id,
            alsoDeleteDoseLogs = alsoDeleteLogs,
          ) {
            scope.launch {
              val detail = if (alsoDeleteLogs) {
                "and its dose logs"
              } else {
                "(dose history kept)"
              }
              snackbarHostState.showSnackbar("Deleted ${med.name} from archive $detail")
            }
          }
        },
        snackbarHostState = snackbarHostState,
      )
    }

    showSettingsScreen -> {
      BackHandler { showSettingsScreen = false }
      SettingsScreen(
        uiState = settingsState,
        updateState = updateState,
        supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        dynamicColorEnabled = dynamicColorEnabled,
        lastBackupAtMillis = lastBackupAtMillis,
        onBack = { showSettingsScreen = false },
        onSelectDynamicColor = onToggleDynamicColor,
        onBackupToStorage = {
          createBackupLauncher.launch(BackupSerializer.suggestedFileName())
        },
        onImportFromStorage = {
          openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        },
        onShareBackupFile = {
          scope.launch {
            val result = runCatching {
              withContext(Dispatchers.IO) {
                val payload = container.repository.exportBackupPayload(
                  appVersionName = updateState.currentVersionName,
                  preferences = BackupPreferences(
                    dynamicColorEnabled = dynamicColorEnabled,
                    autoCheckUpdates = updateState.autoCheckEnabled,
                    historyFilterExpanded = historyState.isFilterExpanded,
                  ),
                )
                val json = BackupSerializer.encode(payload)
                val fileName = BackupSerializer.suggestedFileName(payload.exportedAtMillis)
                Triple(payload, json, fileName)
              }
            }
            result.onSuccess { (payload, json, fileName) ->
              lastBackupAtMillis = payload.exportedAtMillis
              uiPrefs.edit().putLong("last_backup_at_millis", payload.exportedAtMillis).apply()
              shareBackupJsonFile(context, json, fileName)
            }.onFailure { err ->
              snackbarHostState.showSnackbar("Could not prepare backup: ${err.message ?: "Error"}")
            }
          }
        },
        onOpenArchivedMedications = { showArchivedManager = true },
        onPinHomeWidget = {
          val pinned = UpcomingMedsWidgetProvider.requestPinWidget(context)
          scope.launch {
            snackbarHostState.showSnackbar(
              if (pinned) {
                "Confirm on your home screen to place the Upcoming Medications widget"
              } else {
                "Long-press your home screen → Widgets → Med Notice → Upcoming Medications"
              }
            )
          }
        },
        onOpenAppUpdates = {
          showUpdateDialog = true
          if (updateState.availableUpdate == null && !updateState.isChecking) {
            container.appUpdateManager.checkForUpdatesManual()
          }
        },
        onToggleAutoCheckUpdates = container.appUpdateManager::setAutoCheckEnabled,
        snackbarHostState = snackbarHostState,
      )
    }

    else -> {
      Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    floatingActionButton = {
      when (currentTab) {
        BottomTab.TODAY, BottomTab.HISTORY -> {
          ExtendedFloatingActionButton(
            onClick = {
              manualSheetPreselectedMed = null
              showManualSheet = true
            },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            icon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
            text = { Text("Log Dose") },
          )
        }
        BottomTab.MEDICATIONS -> {
          ExtendedFloatingActionButton(
            onClick = { openEditor(medicationId = null, initialType = MedicationType.SCHEDULED) },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Add Med") },
          )
        }
      }
    },
    bottomBar = {
      ShortNavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
      ) {
        BottomTab.entries.forEach { tab ->
          ShortNavigationBarItem(
            selected = currentTab == tab,
            onClick = { currentTab = tab },
            icon = { Icon(tab.icon, contentDescription = tab.label) },
            label = { Text(tab.label) },
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      when (currentTab) {
        BottomTab.TODAY -> {
          TodayScreen(
            uiState = todayState,
            needsNotificationPermission = !hasNotificationPermission,
            needsExactAlarmPermission = !canScheduleExactAlarms,
            updateState = updateState,
            onRequestNotificationPermission = requestNotificationPermission,
            onRequestExactAlarmPermission = requestExactAlarmPermission,
            onOpenUpdateDialog = {
              showUpdateDialog = true
              if (updateState.availableUpdate == null && !updateState.isChecking) {
                container.appUpdateManager.checkForUpdatesManual()
              }
            },
            onDismissUpdateBanner = container.appUpdateManager::dismissBannerForCurrentUpdate,
            onPrimaryUpdateBannerAction = {
              when (updateState.downloadState) {
                is UpdateDownloadState.ReadyToInstall -> {
                  container.appUpdateManager.installDownloadedApk()
                }
                is UpdateDownloadState.NeedsInstallPermission -> {
                  container.appUpdateManager.openUnknownSourcesSettings()
                }
                else -> {
                  showUpdateDialog = true
                }
              }
            },
            onSendTestNotification = {
              if (!container.notificationHelper.hasNotificationPermission()) {
                requestNotificationPermission()
              } else {
                val sampleDose = todayState.scheduledDoses.firstOrNull {
                  it.state != ScheduledDoseState.TAKEN
                } ?: todayState.scheduledDoses.firstOrNull()
                val testMedId = sampleDose?.medication?.id ?: 0L
                val testScheduleId = sampleDose?.schedule?.id ?: 999L
                val testMedName = sampleDose?.medication?.name ?: "Lisinopril"
                val testDosage = sampleDose?.medication?.dosage ?: "10 mg"
                val testTime = sampleDose?.formattedTime ?: "Now"
                val testGuidance = sampleDose?.injectionRotation?.reminderSummaryText()
                val testSite = sampleDose?.injectionRotation?.nextRecommendedSite

                container.notificationHelper.showDoseReminder(
                  medicationId = testMedId,
                  scheduleId = testScheduleId,
                  medicationName = testMedName,
                  dosage = testDosage,
                  scheduledTimeText = testTime,
                  isSnooze = false,
                  injectionGuidance = testGuidance,
                  suggestedInjectionSite = testSite,
                  repeatCount = 0,
                )
                container.reminderScheduler.scheduleRepeatReminder(
                  medicationId = testMedId,
                  scheduleId = testScheduleId,
                  medicationName = testMedName,
                  dosage = testDosage,
                  repeatCount = 1,
                  repeatIntervalMinutes = ReminderReceiver.DEFAULT_REPEAT_INTERVAL_MINUTES,
                  scheduledTimeText = testTime,
                  injectionGuidance = testGuidance,
                  suggestedInjectionSite = testSite,
                )
                scope.launch {
                  snackbarHostState.showSnackbar("Test reminder sent — repeats every 3 min until you tap Take, Snooze 30 min, or Skip")
                }
              }
            },
            onMarkScheduledDose = { dose, status, injectionSite ->
              todayViewModel.markScheduledDose(dose, status, injectionSite)
              container.notificationHelper.cancelAllNotificationsForSchedule(dose.schedule.id)
              scope.launch {
                val verb = if (status == DoseStatus.TAKEN) "Marked taken" else "Skipped"
                val siteSuffix = if (!injectionSite.isNullOrBlank()) " ($injectionSite)" else ""
                snackbarHostState.showSnackbar("$verb: ${dose.medication.name}$siteSuffix")
              }
            },
            onUndoScheduledDose = todayViewModel::undoScheduledDose,
            onQuickLogAsNeeded = { med, injectionSite ->
              container.notificationHelper.cancelAllNotificationsForPrn(med.id)
              todayViewModel.quickLogAsNeeded(med, injectionSite) { logId ->
                val label = if (!injectionSite.isNullOrBlank()) "${med.name} ($injectionSite)" else med.name
                showDoseLoggedSnackbar(label, logId)
              }
            },
            onManagePrnReminder = { status ->
              prnReminderTarget = status
            },
            onOpenManualSheet = { med ->
              manualSheetPreselectedMed = med
              showManualSheet = true
            },
            onAddMedication = { type -> openEditor(medicationId = null, initialType = type) },
            onLoadSampleData = {
              todayViewModel.loadSampleData()
              scope.launch {
                snackbarHostState.showSnackbar("Loaded sample medications")
              }
            },
          )
        }

        BottomTab.MEDICATIONS -> {
          MedicationsScreen(
            uiState = medicationsState,
            onSelectFilter = medicationsViewModel::setFilter,
            onToggleActive = medicationsViewModel::toggleActive,
            onArchiveMedication = { medWithSchedules ->
              val med = medWithSchedules.medication
              medWithSchedules.schedules.forEach { schedule ->
                container.notificationHelper.cancelAllNotificationsForSchedule(schedule.id)
              }
              container.notificationHelper.cancelAllNotificationsForPrn(med.id)
              medicationsViewModel.archiveMedication(med.id) { wasActive ->
                scope.launch {
                  val result = snackbarHostState.showSnackbar(
                    message = "Archived ${med.name} (all history & last dose kept)",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                  )
                  if (result == SnackbarResult.ActionPerformed) {
                    medicationsViewModel.unarchiveMedication(med.id, restoreActive = wasActive)
                  }
                }
              }
            },
            onUnarchiveMedication = { med ->
              medicationsViewModel.unarchiveMedication(med.id, restoreActive = true) {
                scope.launch {
                  snackbarHostState.showSnackbar("Restored ${med.name} to Active")
                }
              }
            },
            onEditMedication = { medId -> openEditor(medicationId = medId) },
            onQuickLogMedication = { med ->
              manualSheetPreselectedMed = med
              showManualSheet = true
            },
            onManagePrnReminder = { status ->
              prnReminderTarget = status
            },
            onAddMedication = { openEditor(medicationId = null, initialType = MedicationType.SCHEDULED) },
          )
        }

        BottomTab.HISTORY -> {
          HistoryScreen(
            uiState = historyState,
            onViewModeChange = historyViewModel::setViewMode,
            onToggleFilterExpanded = historyViewModel::toggleFilterExpanded,
            onSelectDate = historyViewModel::selectDate,
            onStepMonth = historyViewModel::stepMonth,
            onJumpToToday = historyViewModel::jumpToToday,
            onSearchQueryChange = historyViewModel::setSearchQuery,
            onSelectMedicationFilter = historyViewModel::selectMedicationFilter,
            onDeleteLog = { log ->
              historyViewModel.deleteDoseLog(log.id)
              scope.launch {
                snackbarHostState.showSnackbar("Removed ${log.medicationName} entry")
              }
            },
            onOpenExport = { showExportSheet = true },
            hasAppUpdate = updateState.availableUpdate != null,
            onOpenSettings = {
              showArchivedManager = false
              showSettingsScreen = true
            },
          )
        }
      }
    }
      }
    }
  }

  if (showManualSheet) {
    val prnStatusMap = remember(todayState.allAsNeededStatuses) {
      todayState.allAsNeededStatuses.associateBy { it.medication.id }
    }
    ManualDoseSheet(
      savedMedications = todayState.activeMedications,
      asNeededStatuses = prnStatusMap,
      injectionRotationStatuses = todayState.injectionRotationByMedId,
      preselectedMedication = manualSheetPreselectedMed,
      onDismiss = { showManualSheet = false },
      onSubmitSaved = { med, dosage, takenAtMillis, notes, injectionSite, nextReminderAtMillis ->
        showManualSheet = false
        if (nextReminderAtMillis != null && !container.notificationHelper.hasNotificationPermission()) {
          requestNotificationPermission()
        }
        container.notificationHelper.cancelAllNotificationsForPrn(med.id)
        todayViewModel.logSavedDoseManual(
          medication = med,
          dosage = dosage,
          takenAtMillis = takenAtMillis,
          notes = notes,
          injectionSite = injectionSite,
          nextReminderAtMillis = nextReminderAtMillis,
        ) { logId ->
          val baseLabel = if (!injectionSite.isNullOrBlank()) "${med.name} ($injectionSite)" else med.name
          if (nextReminderAtMillis != null) {
            val timeLabel = DoseIntervalCalculator.formatClockOrDateTime(
              nextReminderAtMillis,
              System.currentTimeMillis(),
            )
            scope.launch {
              snackbarHostState.showSnackbar("Logged $baseLabel · Reminder set for $timeLabel")
            }
          } else {
            showDoseLoggedSnackbar(baseLabel, logId)
          }
        }
      },
      onSubmitAdHoc = { name, dosage, takenAtMillis, notes, saveAsNeeded, minIntervalHours, nextReminderAtMillis ->
        showManualSheet = false
        if (nextReminderAtMillis != null && !container.notificationHelper.hasNotificationPermission()) {
          requestNotificationPermission()
        }
        todayViewModel.logAdHocDose(
          name = name,
          dosage = dosage,
          takenAtMillis = takenAtMillis,
          notes = notes,
          saveAsNeeded = saveAsNeeded,
          minIntervalHours = minIntervalHours,
          nextReminderAtMillis = nextReminderAtMillis,
        ) { logId ->
          if (nextReminderAtMillis != null) {
            val timeLabel = DoseIntervalCalculator.formatClockOrDateTime(
              nextReminderAtMillis,
              System.currentTimeMillis(),
            )
            scope.launch {
              snackbarHostState.showSnackbar("Logged $name · Reminder set for $timeLabel")
            }
          } else {
            showDoseLoggedSnackbar(name, logId)
          }
        }
      },
    )
  }

  val activePrnTarget = prnReminderTarget
  if (activePrnTarget != null) {
    val liveStatus = todayState.allAsNeededStatuses.firstOrNull {
      it.medication.id == activePrnTarget.medication.id
    } ?: activePrnTarget
    PrnReminderDialog(
      status = liveStatus,
      onDismiss = { prnReminderTarget = null },
      onSetReminder = { triggerAtMillis ->
        if (!container.notificationHelper.hasNotificationPermission()) {
          requestNotificationPermission()
        }
        todayViewModel.schedulePrnReminder(liveStatus.medication, triggerAtMillis)
        prnReminderTarget = null
        val clockLabel = DoseIntervalCalculator.formatClockOrDateTime(
          triggerAtMillis,
          System.currentTimeMillis(),
        )
        scope.launch {
          snackbarHostState.showSnackbar("Reminder set for ${liveStatus.medication.name} at $clockLabel")
        }
      },
      onCancelReminder = {
        todayViewModel.cancelPrnReminder(liveStatus.medication.id)
        container.notificationHelper.cancelAllNotificationsForPrn(liveStatus.medication.id)
        prnReminderTarget = null
        scope.launch {
          snackbarHostState.showSnackbar("Cancelled reminder for ${liveStatus.medication.name}")
        }
      },
    )
  }

  if (showExportSheet) {
    ExportHistorySheet(
      medications = historyState.allMedications,
      allLogs = historyState.allLogs,
      onDismiss = { showExportSheet = false },
      onShareDoctorSummary = { summaryText ->
        showExportSheet = false
        sharePlainText(context, summaryText)
      },
      onCopyDoctorSummary = { summaryText ->
        showExportSheet = false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Med Notice Summary", summaryText))
        scope.launch {
          snackbarHostState.showSnackbar("Medication summary copied to clipboard")
        }
      },
      onShareCsv = { csvText, fileName ->
        showExportSheet = false
        shareCsvFile(context, csvText, fileName)
      },
    )
  }

  if (showUpdateDialog) {
    AppUpdateDialog(
      updateState = updateState,
      onDismiss = { showUpdateDialog = false },
      onCheckNow = container.appUpdateManager::checkForUpdatesManual,
      onDownloadAndInstall = container.appUpdateManager::startDownloadAndInstall,
      onInstallDownloaded = container.appUpdateManager::installDownloadedApk,
      onCancelDownload = container.appUpdateManager::cancelDownload,
      onOpenInstallPermission = {
        if (!container.appUpdateManager.openUnknownSourcesSettings()) {
          scope.launch {
            snackbarHostState.showSnackbar("Open Settings > Apps > Med Notice to allow app installs")
          }
        }
      },
      onOpenGitHub = {
        container.appUpdateManager.openReleasePageInBrowser()
      },
      onToggleAutoCheck = container.appUpdateManager::setAutoCheckEnabled,
    )
  }

  val importTarget = pendingImportPayload
  if (importTarget != null) {
    BackupImportDialog(
      payload = importTarget,
      hasExistingData = settingsState.totalMedicationsCount > 0 || settingsState.totalDoseLogsCount > 0,
      onDismiss = { pendingImportPayload = null },
      onConfirmImport = { mode ->
        pendingImportPayload = null
        scope.launch {
          val outcome = runCatching {
            withContext(Dispatchers.IO) {
              container.repository.importBackupPayload(importTarget, mode)
            }
          }
          outcome.onSuccess { result ->
            if (mode == BackupImportMode.REPLACE) {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                onToggleDynamicColor(importTarget.preferences.dynamicColorEnabled)
              }
              container.appUpdateManager.setAutoCheckEnabled(importTarget.preferences.autoCheckUpdates)
            }
            snackbarHostState.showSnackbar(result.summaryMessage())
          }.onFailure { err ->
            snackbarHostState.showSnackbar("Import failed: ${err.message ?: "Error restoring backup"}")
          }
        }
      },
    )
  }

  if (pendingReminderPrompt != null) {
    val prompt = pendingReminderPrompt
    val rotationInfo = todayState.injectionRotationByMedId[prompt.medicationId]
    val prnDefaultHours = todayState.allAsNeededStatuses
      .firstOrNull { it.medication.id == prompt.medicationId }
      ?.medication
      ?.minIntervalHours
    ReminderActionSheet(
      prompt = prompt,
      rotationInfo = rotationInfo,
      prnDefaultIntervalHours = prnDefaultHours,
      onDismiss = onClearReminderPrompt,
      onTake = { chosenSite, nextPrnReminderAtMillis ->
        if (prompt.isPrnReminder) {
          container.notificationHelper.cancelAllNotificationsForPrn(prompt.medicationId)
          todayViewModel.takePrnDoseFromPrompt(
            medicationId = prompt.medicationId,
            medicationName = prompt.medicationName,
            dosage = prompt.dosage,
            injectionSite = chosenSite,
            nextReminderAtMillis = nextPrnReminderAtMillis,
          )
          onClearReminderPrompt()
          scope.launch {
            val siteSuffix = if (!chosenSite.isNullOrBlank()) " ($chosenSite)" else ""
            val reminderSuffix = nextPrnReminderAtMillis?.let {
              " · Next reminder at ${DoseIntervalCalculator.formatClockOrDateTime(it, System.currentTimeMillis())}"
            }.orEmpty()
            snackbarHostState.showSnackbar("Logged ${prompt.medicationName}$siteSuffix$reminderSuffix")
          }
        } else {
          container.reminderScheduler.cancelAllFollowUps(prompt.scheduleId)
          container.notificationHelper.cancelAllNotificationsForSchedule(prompt.scheduleId)
          todayViewModel.markScheduledDoseFromPrompt(
            medicationId = prompt.medicationId,
            scheduleId = prompt.scheduleId,
            medicationName = prompt.medicationName,
            dosage = prompt.dosage,
            status = DoseStatus.TAKEN,
            injectionSite = chosenSite,
          )
          onClearReminderPrompt()
          scope.launch {
            val siteSuffix = if (!chosenSite.isNullOrBlank()) " ($chosenSite)" else ""
            snackbarHostState.showSnackbar("Marked taken: ${prompt.medicationName}$siteSuffix")
          }
        }
      },
      onSnooze = {
        if (prompt.isPrnReminder) {
          container.notificationHelper.cancelAllNotificationsForPrn(prompt.medicationId)
          container.repository.snoozePrnReminder(
            medicationId = prompt.medicationId,
            medicationName = prompt.medicationName,
            dosage = prompt.dosage,
            snoozeMinutes = ReminderReceiver.DEFAULT_SNOOZE_MINUTES,
            injectionGuidance = prompt.injectionGuidance,
            suggestedInjectionSite = prompt.suggestedInjectionSite,
          )
        } else {
          container.reminderScheduler.cancelRepeatReminder(prompt.scheduleId)
          container.notificationHelper.cancelAllNotificationsForSchedule(prompt.scheduleId)
          container.reminderScheduler.scheduleSnooze(
            medicationId = prompt.medicationId,
            scheduleId = prompt.scheduleId,
            medicationName = prompt.medicationName,
            dosage = prompt.dosage,
            snoozeMinutes = ReminderReceiver.DEFAULT_SNOOZE_MINUTES,
            scheduledTimeText = prompt.scheduledTimeText,
            injectionGuidance = prompt.injectionGuidance,
            suggestedInjectionSite = prompt.suggestedInjectionSite,
          )
        }
        onClearReminderPrompt()
        scope.launch {
          snackbarHostState.showSnackbar("Snoozed ${prompt.medicationName} for 30 minutes")
        }
      },
      onSkip = {
        if (prompt.isPrnReminder) {
          container.notificationHelper.cancelAllNotificationsForPrn(prompt.medicationId)
          todayViewModel.cancelPrnReminder(prompt.medicationId)
          onClearReminderPrompt()
          scope.launch {
            snackbarHostState.showSnackbar("Dismissed reminder: ${prompt.medicationName}")
          }
        } else {
          container.reminderScheduler.cancelAllFollowUps(prompt.scheduleId)
          container.notificationHelper.cancelAllNotificationsForSchedule(prompt.scheduleId)
          todayViewModel.markScheduledDoseFromPrompt(
            medicationId = prompt.medicationId,
            scheduleId = prompt.scheduleId,
            medicationName = prompt.medicationName,
            dosage = prompt.dosage,
            status = DoseStatus.SKIPPED,
          )
          onClearReminderPrompt()
          scope.launch {
            snackbarHostState.showSnackbar("Skipped: ${prompt.medicationName}")
          }
        }
      },
    )
  }
}

private fun sharePlainText(context: Context, text: String) {
  val sendIntent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, "Med Notice — Medication History Summary")
    putExtra(Intent.EXTRA_TEXT, text)
  }
  context.startActivity(Intent.createChooser(sendIntent, "Share Medication Summary"))
}

private fun shareCsvFile(context: Context, csvText: String, fileName: String) {
  val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
  val csvFile = File(exportDir, fileName)
  csvFile.writeText(csvText)
  val uri = FileProvider.getUriForFile(
    context,
    "${context.packageName}.fileprovider",
    csvFile,
  )
  val sendIntent = Intent(Intent.ACTION_SEND).apply {
    type = "text/csv"
    putExtra(Intent.EXTRA_SUBJECT, "Med Notice — Dose History CSV")
    putExtra(Intent.EXTRA_STREAM, uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  context.startActivity(Intent.createChooser(sendIntent, "Export CSV"))
}

private fun shareBackupJsonFile(context: Context, jsonText: String, fileName: String) {
  val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
  val backupFile = File(exportDir, fileName)
  backupFile.writeText(jsonText, Charsets.UTF_8)
  val uri = FileProvider.getUriForFile(
    context,
    "${context.packageName}.fileprovider",
    backupFile,
  )
  val sendIntent = Intent(Intent.ACTION_SEND).apply {
    type = "application/json"
    putExtra(Intent.EXTRA_SUBJECT, "Med Notice Backup ($fileName)")
    putExtra(Intent.EXTRA_STREAM, uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  context.startActivity(Intent.createChooser(sendIntent, "Save or Share Med Notice Backup"))
}

private fun readUtf8WithLimit(context: Context, uri: Uri, maxBytes: Int): String {
  val input = context.contentResolver.openInputStream(uri)
    ?: throw IllegalStateException("Could not open selected file.")
  return input.use { stream ->
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    var total = 0
    while (true) {
      val read = stream.read(buffer)
      if (read == -1) break
      total += read
      if (total > maxBytes) {
        throw IllegalArgumentException("File is too large to be a Med Notice backup.")
      }
      out.write(buffer, 0, read)
    }
    out.toString(Charsets.UTF_8.name())
  }
}
