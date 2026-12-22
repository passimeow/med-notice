package com.mednotice.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mednotice.app.notifications.ReminderReceiver
import com.mednotice.app.ui.MedNoticeApp
import com.mednotice.app.ui.components.PendingReminderPrompt
import com.mednotice.app.ui.theme.MedNoticeTheme
import com.mednotice.app.update.UpdateCheckReceiver
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
  private val pendingReminderPrompt = MutableStateFlow<PendingReminderPrompt?>(null)
  private val openUpdateDialogRequest = MutableStateFlow(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val container = (application as MedNoticeApplication).container
    handleLaunchIntent(intent)

    enableEdgeToEdge()
    setContent {
      MedNoticeTheme {
        val activePrompt = pendingReminderPrompt.collectAsStateWithLifecycle().value
        val shouldOpenUpdateDialog = openUpdateDialogRequest.collectAsStateWithLifecycle().value
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MedNoticeApp(
            container = container,
            pendingReminderPrompt = activePrompt,
            onClearReminderPrompt = { pendingReminderPrompt.value = null },
            openUpdateDialogSignal = shouldOpenUpdateDialog,
            onConsumedUpdateDialogSignal = { openUpdateDialogRequest.value = false },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleLaunchIntent(intent)
  }

  private fun handleLaunchIntent(intent: Intent?) {
    if (intent == null) return
    val openSheet = intent.getBooleanExtra(ReminderReceiver.EXTRA_OPEN_REMINDER_SHEET, false)
    val scheduleId = intent.getLongExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, -1L)
    val medicationId = intent.getLongExtra(ReminderReceiver.EXTRA_MEDICATION_ID, -1L)
    val isPrnReminder = intent.getBooleanExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, false)

    if (openSheet && (scheduleId > 0L || (isPrnReminder && medicationId > 0L))) {
      pendingReminderPrompt.value = PendingReminderPrompt(
        medicationId = medicationId,
        scheduleId = scheduleId.coerceAtLeast(0L),
        medicationName = intent.getStringExtra(ReminderReceiver.EXTRA_MEDICATION_NAME).orEmpty(),
        dosage = intent.getStringExtra(ReminderReceiver.EXTRA_DOSAGE).orEmpty(),
        scheduledTimeText = intent.getStringExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT).orEmpty(),
        injectionGuidance = intent.getStringExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE),
        suggestedInjectionSite = intent.getStringExtra(ReminderReceiver.EXTRA_INJECTION_SITE),
        isPrnReminder = isPrnReminder,
      )
      intent.removeExtra(ReminderReceiver.EXTRA_OPEN_REMINDER_SHEET)
    }

    if (intent.getBooleanExtra(UpdateCheckReceiver.EXTRA_OPEN_UPDATE_DIALOG, false)) {
      openUpdateDialogRequest.value = true
      intent.removeExtra(UpdateCheckReceiver.EXTRA_OPEN_UPDATE_DIALOG)
    }
  }
}
