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
import com.mednotice.app.notifications.ReminderReceiver
import com.mednotice.app.ui.MedNoticeApp
import com.mednotice.app.ui.theme.MedNoticeTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val container = (application as MedNoticeApplication).container
    handleLaunchIntent(intent)

    enableEdgeToEdge()
    setContent {
      MedNoticeTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MedNoticeApp(container = container)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleLaunchIntent(intent)
  }

  private fun handleLaunchIntent(intent: Intent?) {
    val scheduleId = intent?.getLongExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, -1L) ?: -1L
    val medicationId = intent?.getLongExtra(ReminderReceiver.EXTRA_MEDICATION_ID, -1L) ?: -1L
    // If opened from a synthetic test reminder (no real medication row), stop its test repeat loop
    if (scheduleId > 0L && medicationId <= 0L) {
      val container = (application as MedNoticeApplication).container
      container.reminderScheduler.cancelAllFollowUps(scheduleId)
      container.notificationHelper.cancelAllNotificationsForSchedule(scheduleId)
    }
  }
}
