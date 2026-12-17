package com.mednotice.app

import android.app.Application
import com.mednotice.app.di.AppContainer

class MedNoticeApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    container.notificationHelper.ensureChannelsCreated()
    container.appUpdateManager.ensureBackgroundScheduleSynced()
  }
}
