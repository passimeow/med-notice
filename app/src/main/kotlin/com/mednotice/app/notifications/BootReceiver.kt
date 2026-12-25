package com.mednotice.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mednotice.app.MedNoticeApplication
import com.mednotice.app.widget.UpcomingMedsWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (
      action != Intent.ACTION_BOOT_COMPLETED &&
      action != Intent.ACTION_TIME_CHANGED &&
      action != Intent.ACTION_TIMEZONE_CHANGED
    ) {
      return
    }
    val app = context.applicationContext as? MedNoticeApplication ?: return
    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        app.container.repository.rescheduleAllActiveReminders()
        app.container.appUpdateManager.ensureBackgroundScheduleSynced(forceReschedule = true)
        UpcomingMedsWidgetProvider.requestRefresh(app)
      } finally {
        pendingResult.finish()
      }
    }
  }
}
