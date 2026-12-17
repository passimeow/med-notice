package com.mednotice.app.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mednotice.app.MedNoticeApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UpdateCheckReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ACTION_DAILY_UPDATE_CHECK) return
    val app = context.applicationContext as? MedNoticeApplication ?: return
    if (!app.container.appUpdateManager.uiState.value.autoCheckEnabled) return
    if (!isNetworkConnected(context.applicationContext)) return

    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        app.container.appUpdateManager.checkForUpdates(UpdateCheckSource.BACKGROUND)
      } finally {
        pendingResult.finish()
      }
    }
  }

  private fun isNetworkConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return true
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  companion object {
    const val ACTION_DAILY_UPDATE_CHECK = "com.mednotice.app.ACTION_DAILY_UPDATE_CHECK"
    const val EXTRA_OPEN_UPDATE_DIALOG = "extra_open_update_dialog"
  }
}
