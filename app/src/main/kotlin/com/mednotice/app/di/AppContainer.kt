package com.mednotice.app.di

import android.content.Context
import com.mednotice.app.data.local.MedNoticeDatabase
import com.mednotice.app.data.repository.MedNoticeRepository
import com.mednotice.app.notifications.AndroidReminderScheduler
import com.mednotice.app.notifications.NotificationHelper
import com.mednotice.app.notifications.PrnReminderStore
import com.mednotice.app.notifications.ReminderScheduler
import com.mednotice.app.update.AppUpdateManager
import com.mednotice.app.widget.UpcomingMedsWidgetProvider

class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  val database: MedNoticeDatabase by lazy {
    MedNoticeDatabase.build(appContext)
  }

  val notificationHelper: NotificationHelper by lazy {
    NotificationHelper(appContext)
  }

  val prnReminderStore: PrnReminderStore by lazy {
    PrnReminderStore(appContext)
  }

  val reminderScheduler: ReminderScheduler by lazy {
    AndroidReminderScheduler(appContext)
  }

  val repository: MedNoticeRepository by lazy {
    MedNoticeRepository(
      database = database,
      dao = database.medNoticeDao(),
      reminderScheduler = reminderScheduler,
      prnReminderStore = prnReminderStore,
      onDataChanged = { UpcomingMedsWidgetProvider.requestRefresh(appContext) },
    )
  }

  val appUpdateManager: AppUpdateManager by lazy {
    AppUpdateManager(
      context = appContext,
      notificationHelper = notificationHelper,
    )
  }
}
