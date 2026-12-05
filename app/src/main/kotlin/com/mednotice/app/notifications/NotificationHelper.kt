package com.mednotice.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mednotice.app.MainActivity
import com.mednotice.app.R

class NotificationHelper(private val context: Context) {

  fun ensureChannelsCreated() {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val existing = manager.getNotificationChannel(CHANNEL_REMINDERS)
    if (existing == null) {
      val channel = NotificationChannel(
        CHANNEL_REMINDERS,
        context.getString(R.string.channel_reminders_name),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = context.getString(R.string.channel_reminders_description)
        enableVibration(true)
      }
      manager.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
  }

  fun showDoseReminder(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    scheduledTimeText: String,
    isSnooze: Boolean,
    injectionGuidance: String? = null,
    suggestedInjectionSite: String? = null,
  ) {
    ensureChannelsCreated()
    if (!hasNotificationPermission()) return

    val notificationId = notificationIdFor(scheduleId)
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openAppPendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val takenPendingIntent = buildActionPendingIntent(
      action = ReminderReceiver.ACTION_MARK_TAKEN,
      requestCode = notificationId * 10 + 1,
      medicationId = medicationId,
      scheduleId = scheduleId,
      medicationName = medicationName,
      dosage = dosage,
      notificationId = notificationId,
      injectionSite = suggestedInjectionSite,
    )
    val snoozePendingIntent = buildActionPendingIntent(
      action = ReminderReceiver.ACTION_SNOOZE,
      requestCode = notificationId * 10 + 2,
      medicationId = medicationId,
      scheduleId = scheduleId,
      medicationName = medicationName,
      dosage = dosage,
      notificationId = notificationId,
    )
    val skipPendingIntent = buildActionPendingIntent(
      action = ReminderReceiver.ACTION_SKIP,
      requestCode = notificationId * 10 + 3,
      medicationId = medicationId,
      scheduleId = scheduleId,
      medicationName = medicationName,
      dosage = dosage,
      notificationId = notificationId,
    )

    val title = if (isSnooze) "Snoozed Reminder: $medicationName" else "Time for $medicationName"
    val primaryLine = buildString {
      if (dosage.isNotBlank()) append(dosage)
      if (scheduledTimeText.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append("Scheduled for $scheduledTimeText")
      }
      if (isEmpty()) append("Tap to log your dose in Med Notice")
    }
    val guidanceLine = injectionGuidance?.takeIf { it.isNotBlank() }
    val collapsedText = if (guidanceLine != null) {
      "$guidanceLine · $primaryLine"
    } else {
      primaryLine
    }
    val expandedText = if (guidanceLine != null) {
      "$primaryLine\n$guidanceLine"
    } else {
      primaryLine
    }

    val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
      .setSmallIcon(R.drawable.ic_notification_pill)
      .setContentTitle(title)
      .setContentText(collapsedText)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setAutoCancel(true)
      .setContentIntent(openAppPendingIntent)
      .addAction(0, "Mark Taken", takenPendingIntent)
      .addAction(0, "Snooze 15m", snoozePendingIntent)
      .addAction(0, "Skip", skipPendingIntent)

    if (guidanceLine != null) {
      builder.setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
    }

    val notification = builder.build()

    try {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
    } catch (_: SecurityException) {
      // Permission revoked between check and notify
    }
  }

  fun cancelNotification(notificationId: Int) {
    NotificationManagerCompat.from(context).cancel(notificationId)
  }

  private fun buildActionPendingIntent(
    action: String,
    requestCode: Int,
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    notificationId: Int,
    injectionSite: String? = null,
  ): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      this.action = action
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
      if (!injectionSite.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_SITE, injectionSite)
      }
    }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  companion object {
    const val CHANNEL_REMINDERS = "med_reminders"

    fun notificationIdFor(scheduleId: Long): Int =
      ((scheduleId % 90_000L).toInt() + 10_000)
  }
}
