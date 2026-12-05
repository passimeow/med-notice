package com.mednotice.app.notifications

import android.Manifest
import android.app.Notification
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
import com.mednotice.app.domain.ScheduleCalculator
import java.time.LocalDate

data class ReminderActionSpec(
  val action: String,
  val label: String,
  val iconRes: Int,
  val displayInlineOnWatch: Boolean = false,
)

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
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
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
    val dateKey = ScheduleCalculator.dateKey(LocalDate.now())
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openAppPendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val title = buildReminderTitle(medicationName, dosage, isSnooze)
    val primaryLine = buildString {
      if (dosage.isNotBlank()) append(dosage)
      if (scheduledTimeText.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append("Scheduled for $scheduledTimeText")
      }
      if (isEmpty()) append("Tap an action below to log your dose")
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
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setLocalOnly(false)
      .setOnlyAlertOnce(false)
      .setWhen(System.currentTimeMillis())
      .setShowWhen(true)
      .setAutoCancel(true)
      .setContentIntent(openAppPendingIntent)

    // Add actions in exact order: 1. Take, 2. Remind in 5 min, 3. Skip.
    // Configured with icons + showsUserInterface(false) + WearableExtender hints so
    // Wear OS and paired smartwatches bridge all three actions directly to the wrist.
    orderedActionSpecs().forEachIndexed { idx, spec ->
      val pendingIntent = buildActionPendingIntent(
        action = spec.action,
        requestCode = notificationId * 10 + (idx + 1),
        medicationId = medicationId,
        scheduleId = scheduleId,
        medicationName = medicationName,
        dosage = dosage,
        notificationId = notificationId,
        injectionSite = if (spec.action == ReminderReceiver.ACTION_MARK_TAKEN) suggestedInjectionSite else null,
      )
      val actionWearExtender = NotificationCompat.Action.WearableExtender()
        .setHintLaunchesActivity(false)
        .setHintDisplayActionInline(spec.displayInlineOnWatch)

      val compatAction = NotificationCompat.Action.Builder(
        spec.iconRes,
        spec.label,
        pendingIntent,
      )
        .setShowsUserInterface(false)
        .extend(actionWearExtender)
        .build()

      builder.addAction(compatAction)
    }

    // Bridge metadata for Wear OS (syncs dismissal between watch & phone without hiding phone actions)
    builder.extend(
      NotificationCompat.WearableExtender()
        .setBridgeTag(WEAR_BRIDGE_TAG)
        .setDismissalId(dismissalIdFor(scheduleId, dateKey))
        .setContentIntentAvailableOffline(false)
    )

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
    const val WEAR_BRIDGE_TAG = "med_reminders"

    const val ACTION_LABEL_TAKE = "Take"
    const val ACTION_LABEL_REMIND_5M = "Remind in 5 min"
    const val ACTION_LABEL_SKIP = "Skip"

    fun orderedActionSpecs(): List<ReminderActionSpec> = listOf(
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_MARK_TAKEN,
        label = ACTION_LABEL_TAKE,
        iconRes = R.drawable.ic_action_take,
        displayInlineOnWatch = true,
      ),
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_SNOOZE,
        label = ACTION_LABEL_REMIND_5M,
        iconRes = R.drawable.ic_action_snooze,
        displayInlineOnWatch = false,
      ),
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_SKIP,
        label = ACTION_LABEL_SKIP,
        iconRes = R.drawable.ic_action_skip,
        displayInlineOnWatch = false,
      ),
    )

    fun buildReminderTitle(
      medicationName: String,
      dosage: String,
      isSnooze: Boolean,
    ): String {
      val medLabel = if (dosage.isNotBlank()) "$medicationName ($dosage)" else medicationName
      return if (isSnooze) "Reminder: $medLabel" else "Time for $medLabel"
    }

    fun notificationIdFor(scheduleId: Long): Int =
      ((scheduleId % 90_000L).toInt() + 10_000)

    fun dismissalIdFor(scheduleId: Long, dateKey: String): String =
      "med_notice_${scheduleId}_$dateKey"
  }
}
