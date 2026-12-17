package com.mednotice.app.update

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * Schedules a battery-friendly, inexact daily background check for GitHub releases.
 * Uses [AlarmManager.RTC] (non-wakeup) so Android batches it with normal maintenance windows.
 */
class UpdateCheckScheduler(private val context: Context) {
  private val appContext = context.applicationContext
  private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

  fun scheduleDailyCheck(replaceExisting: Boolean = false) {
    if (!replaceExisting && isScheduled()) return
    val firstTriggerAt = System.currentTimeMillis() + INITIAL_DELAY_MS
    alarmManager.setInexactRepeating(
      AlarmManager.RTC,
      firstTriggerAt,
      AlarmManager.INTERVAL_DAY,
      buildPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
    )
  }

  fun isScheduled(): Boolean =
    PendingIntent.getBroadcast(
      appContext,
      REQUEST_CODE_DAILY_CHECK,
      buildIntent(),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    ) != null

  fun cancelDailyCheck() {
    val existing = PendingIntent.getBroadcast(
      appContext,
      REQUEST_CODE_DAILY_CHECK,
      buildIntent(),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (existing != null) {
      alarmManager.cancel(existing)
      existing.cancel()
    }
  }

  private fun buildIntent(): Intent =
    Intent(appContext, UpdateCheckReceiver::class.java).apply {
      action = UpdateCheckReceiver.ACTION_DAILY_UPDATE_CHECK
    }

  private fun buildPendingIntent(flags: Int): PendingIntent =
    PendingIntent.getBroadcast(
      appContext,
      REQUEST_CODE_DAILY_CHECK,
      buildIntent(),
      flags,
    )

  companion object {
    private const val REQUEST_CODE_DAILY_CHECK = 910_001
    private const val INITIAL_DELAY_MS = 6L * 60L * 60L * 1000L // First background check after 6h
  }
}
