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
import com.mednotice.app.update.AppUpdateInfo
import com.mednotice.app.update.UpdateCheckReceiver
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

    val updatesChannel = manager.getNotificationChannel(CHANNEL_UPDATES)
    if (updatesChannel == null) {
      val channel = NotificationChannel(
        CHANNEL_UPDATES,
        context.getString(R.string.channel_updates_name),
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = context.getString(R.string.channel_updates_description)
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
    repeatCount: Int = 0,
    isPrnReminder: Boolean = false,
  ) {
    ensureChannelsCreated()
    if (!hasNotificationPermission()) return

    // Clear any prior unread card for this reminder, then post under a fresh notification ID
    // and dismissal ID so both Android heads-up and paired watches alert freshly every 3 min.
    if (isPrnReminder) {
      cancelAllNotificationsForPrn(medicationId)
    } else {
      cancelAllNotificationsForSchedule(scheduleId)
    }

    val notificationId = if (isPrnReminder) {
      prnNotificationIdFor(medicationId, repeatCount)
    } else {
      notificationIdFor(scheduleId, repeatCount)
    }
    val dateKey = ScheduleCalculator.dateKey(LocalDate.now())
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(ReminderReceiver.EXTRA_OPEN_REMINDER_SHEET, true)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, scheduledTimeText)
      putExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, isPrnReminder)
      if (!injectionGuidance.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE, injectionGuidance)
      }
      if (!suggestedInjectionSite.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_SITE, suggestedInjectionSite)
      }
    }
    val openAppPendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val title = buildReminderTitle(medicationName, dosage, isSnooze, repeatCount)
    val primaryLine = buildString {
      if (dosage.isNotBlank()) append(dosage)
      if (isPrnReminder) {
        if (isNotEmpty()) append(" · ")
        append(
          if (scheduledTimeText.isNotBlank()) "As-needed reminder ($scheduledTimeText)"
          else "Next dose reminder"
        )
      } else if (scheduledTimeText.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append("Scheduled for $scheduledTimeText")
      }
      if (repeatCount >= 1) {
        if (isNotEmpty()) append(" · ")
        append("Reminder #${repeatCount + 1}")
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

    // Native 3-action notification in exact order: 1. Take, 2. Snooze 1 hr, 3. Skip.
    // Works natively on Android phones AND bridges cleanly to Wear OS and all paired smartwatches.
    val baseRequestCode = if (isPrnReminder) {
      prnActionBaseRequestCode(medicationId)
    } else {
      actionBaseRequestCode(scheduleId)
    }
    orderedActionSpecs().forEachIndexed { idx, spec ->
      val pendingIntent = buildActionPendingIntent(
        action = spec.action,
        requestCode = baseRequestCode + (idx + 1),
        medicationId = medicationId,
        scheduleId = scheduleId,
        medicationName = medicationName,
        dosage = dosage,
        notificationId = notificationId,
        scheduledTimeText = scheduledTimeText,
        injectionGuidance = injectionGuidance,
        injectionSite = suggestedInjectionSite,
        isPrnReminder = isPrnReminder,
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

    // Bridge metadata for Wear OS (unique dismissal ID per 3-min repeat forces fresh wrist buzz)
    val dismissalKey = if (isPrnReminder) {
      prnDismissalIdFor(medicationId, dateKey, repeatCount)
    } else {
      dismissalIdFor(scheduleId, dateKey, repeatCount)
    }
    builder.extend(
      NotificationCompat.WearableExtender()
        .setBridgeTag(WEAR_BRIDGE_TAG)
        .setDismissalId(dismissalKey)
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

  fun cancelAllNotificationsForSchedule(scheduleId: Long) {
    val manager = NotificationManagerCompat.from(context)
    for (attempt in 0..ReminderReceiver.MAX_REPEAT_ATTEMPTS) {
      manager.cancel(notificationIdFor(scheduleId, attempt))
    }
  }

  fun cancelAllNotificationsForPrn(medicationId: Long) {
    val manager = NotificationManagerCompat.from(context)
    for (attempt in 0..ReminderReceiver.MAX_REPEAT_ATTEMPTS) {
      manager.cancel(prnNotificationIdFor(medicationId, attempt))
    }
  }

  fun showAppUpdateAvailable(update: AppUpdateInfo) {
    ensureChannelsCreated()
    if (!hasNotificationPermission()) return

    val openUpdateIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(UpdateCheckReceiver.EXTRA_OPEN_UPDATE_DIALOG, true)
    }
    val openUpdatePendingIntent = PendingIntent.getActivity(
      context,
      NOTIFICATION_ID_APP_UPDATE,
      openUpdateIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val title = "Med Notice v${update.versionDisplay} available"
    val sizePart = update.formattedSize?.let { " ($it)" }.orEmpty()
    val summary = "Tap to view what's new and install the update$sizePart."
    val firstNotesLine = update.releaseNotes
      .lineSequence()
      .map { it.trim().removePrefix("#").removePrefix("-").removePrefix("*").trim() }
      .firstOrNull { it.isNotBlank() }
    val expanded = if (!firstNotesLine.isNullOrBlank()) {
      "$summary\n$firstNotesLine"
    } else {
      summary
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
      .setSmallIcon(R.drawable.ic_notification_update)
      .setContentTitle(title)
      .setContentText(summary)
      .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setCategory(NotificationCompat.CATEGORY_STATUS)
      .setAutoCancel(true)
      .setContentIntent(openUpdatePendingIntent)
      .addAction(
        R.drawable.ic_notification_update,
        "View Update",
        openUpdatePendingIntent,
      )
      .build()

    try {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_APP_UPDATE, notification)
    } catch (_: SecurityException) {
      // Permission revoked between check and notify
    }
  }

  fun cancelUpdateNotification() {
    NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_APP_UPDATE)
  }

  private fun buildActionPendingIntent(
    action: String,
    requestCode: Int,
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    notificationId: Int,
    scheduledTimeText: String = "",
    injectionGuidance: String? = null,
    injectionSite: String? = null,
    isPrnReminder: Boolean = false,
  ): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      this.action = action
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
      putExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, isPrnReminder)
      if (scheduledTimeText.isNotBlank()) {
        putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, scheduledTimeText)
      }
      if (!injectionGuidance.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE, injectionGuidance)
      }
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
    const val CHANNEL_UPDATES = "app_updates"
    const val WEAR_BRIDGE_TAG = "med_reminders"
    const val NOTIFICATION_ID_APP_UPDATE = 900_001

    const val ACTION_LABEL_TAKE = "Take"
    const val ACTION_LABEL_SNOOZE_1H = "Snooze 1 hr"
    const val ACTION_LABEL_SKIP = "Skip"

    fun orderedActionSpecs(): List<ReminderActionSpec> = listOf(
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_MARK_TAKEN,
        label = ACTION_LABEL_TAKE,
        iconRes = R.drawable.ic_action_take,
        displayInlineOnWatch = true,
      ),
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_SNOOZE_1H,
        label = ACTION_LABEL_SNOOZE_1H,
        iconRes = R.drawable.ic_action_snooze_hour,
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
      repeatCount: Int = 0,
    ): String {
      val medLabel = if (dosage.isNotBlank()) "$medicationName ($dosage)" else medicationName
      return when {
        repeatCount >= 1 -> "Still due: $medLabel"
        isSnooze -> "Reminder: $medLabel"
        else -> "Time for $medLabel"
      }
    }

    fun notificationIdFor(scheduleId: Long, repeatCount: Int = 0): Int {
      val base = ((scheduleId.coerceAtLeast(0L) % 4_000L).toInt() + 1) * 100
      return base + (repeatCount.coerceAtLeast(0) % 50)
    }

    fun prnNotificationIdFor(medicationId: Long, repeatCount: Int = 0): Int {
      val base = PRN_NOTIFICATION_ID_BASE + ((medicationId.coerceAtLeast(0L) % 2_500L).toInt() + 1) * 100
      return base + (repeatCount.coerceAtLeast(0) % 50)
    }

    private fun actionBaseRequestCode(scheduleId: Long): Int =
      ((scheduleId.coerceAtLeast(0L) % 40_000L).toInt() + 1) * 10

    private fun prnActionBaseRequestCode(medicationId: Long): Int =
      PRN_ACTION_CODE_BASE + ((medicationId.coerceAtLeast(0L) % 40_000L).toInt() + 1) * 10

    fun dismissalIdFor(scheduleId: Long, dateKey: String, repeatCount: Int = 0): String =
      if (repeatCount <= 0) {
        "med_notice_${scheduleId}_$dateKey"
      } else {
        "med_notice_${scheduleId}_${dateKey}_r$repeatCount"
      }

    fun prnDismissalIdFor(medicationId: Long, dateKey: String, repeatCount: Int = 0): String =
      if (repeatCount <= 0) {
        "med_notice_prn_${medicationId}_$dateKey"
      } else {
        "med_notice_prn_${medicationId}_${dateKey}_r$repeatCount"
      }

    private const val PRN_NOTIFICATION_ID_BASE = 600_000
    private const val PRN_ACTION_CODE_BASE = 3_200_000
  }
}
