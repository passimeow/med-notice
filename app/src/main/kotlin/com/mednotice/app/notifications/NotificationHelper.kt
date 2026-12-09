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
import android.view.View
import android.widget.RemoteViews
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
  val remoteViewButtonId: Int,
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
    repeatCount: Int = 0,
  ) {
    ensureChannelsCreated()
    if (!hasNotificationPermission()) return

    // Clear any prior unread card for this schedule, then post under a fresh notification ID
    // and dismissal ID so both Android heads-up and paired Wear OS watches alert freshly.
    cancelAllNotificationsForSchedule(scheduleId)

    val notificationId = notificationIdFor(scheduleId, repeatCount)
    val dateKey = ScheduleCalculator.dateKey(LocalDate.now())
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(ReminderReceiver.EXTRA_OPEN_REMINDER_SHEET, true)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, scheduledTimeText)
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
      if (scheduledTimeText.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append("Scheduled for $scheduledTimeText")
      }
      if (repeatCount >= 1) {
        if (isNotEmpty()) append(" · ")
        append("Reminder #${repeatCount + 1}")
      }
      if (isEmpty()) append("Tap to choose Take, Remind in 5 min, Snooze 1 hr, or Skip")
    }
    val guidanceLine = injectionGuidance?.takeIf { it.isNotBlank() }
    val collapsedText = if (guidanceLine != null) {
      "$guidanceLine · $primaryLine"
    } else {
      primaryLine
    }

    // Custom expanded phone layout displaying all 4 buttons cleanly in a 2x2 grid:
    // Row 1: Take | Remind in 5 min
    // Row 2: Snooze 1 hr | Skip
    val expandedViews = RemoteViews(context.packageName, R.layout.notification_reminder_expanded).apply {
      setTextViewText(R.id.notif_title, title)
      setTextViewText(R.id.notif_subtitle, primaryLine)
      if (guidanceLine != null) {
        setViewVisibility(R.id.notif_injection_guidance, View.VISIBLE)
        setTextViewText(R.id.notif_injection_guidance, guidanceLine)
      } else {
        setViewVisibility(R.id.notif_injection_guidance, View.GONE)
      }
    }

    // WearableExtender delivers all 4 ordered actions directly to Wear OS watches
    val wearableExtender = NotificationCompat.WearableExtender()
      .setBridgeTag(WEAR_BRIDGE_TAG)
      .setDismissalId(dismissalIdFor(scheduleId, dateKey, repeatCount))
      .setContentIntentAvailableOffline(false)

    val baseRequestCode = actionBaseRequestCode(scheduleId)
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
      )

      // Bind phone 2x2 button click
      expandedViews.setTextViewText(spec.remoteViewButtonId, spec.label)
      expandedViews.setOnClickPendingIntent(spec.remoteViewButtonId, pendingIntent)

      // Bind Wear OS watch action
      val actionWearExtender = NotificationCompat.Action.WearableExtender()
        .setHintLaunchesActivity(false)
        .setHintDisplayActionInline(spec.displayInlineOnWatch)

      val wearAction = NotificationCompat.Action.Builder(
        spec.iconRes,
        spec.label,
        pendingIntent,
      )
        .setShowsUserInterface(false)
        .extend(actionWearExtender)
        .build()

      wearableExtender.addAction(wearAction)
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
      .setSmallIcon(R.drawable.ic_notification_pill)
      .setContentTitle(title)
      .setContentText(collapsedText)
      .setStyle(NotificationCompat.DecoratedCustomViewStyle())
      .setCustomBigContentView(expandedViews)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setLocalOnly(false)
      .setOnlyAlertOnce(false)
      .setWhen(System.currentTimeMillis())
      .setShowWhen(true)
      .setAutoCancel(true)
      .setContentIntent(openAppPendingIntent)
      .extend(wearableExtender)
      .build()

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
  ): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      this.action = action
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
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
    const val WEAR_BRIDGE_TAG = "med_reminders"

    const val ACTION_LABEL_TAKE = "Take"
    const val ACTION_LABEL_REMIND_5M = "Remind in 5 min"
    const val ACTION_LABEL_SNOOZE_1H = "Snooze 1 hr"
    const val ACTION_LABEL_SKIP = "Skip"

    fun orderedActionSpecs(): List<ReminderActionSpec> = listOf(
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_MARK_TAKEN,
        label = ACTION_LABEL_TAKE,
        iconRes = R.drawable.ic_action_take,
        remoteViewButtonId = R.id.btn_notif_take,
        displayInlineOnWatch = true,
      ),
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_SNOOZE,
        label = ACTION_LABEL_REMIND_5M,
        iconRes = R.drawable.ic_action_snooze,
        remoteViewButtonId = R.id.btn_notif_remind_5m,
        displayInlineOnWatch = false,
      ),
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_SNOOZE_1H,
        label = ACTION_LABEL_SNOOZE_1H,
        iconRes = R.drawable.ic_action_snooze_hour,
        remoteViewButtonId = R.id.btn_notif_snooze_1h,
        displayInlineOnWatch = false,
      ),
      ReminderActionSpec(
        action = ReminderReceiver.ACTION_SKIP,
        label = ACTION_LABEL_SKIP,
        iconRes = R.drawable.ic_action_skip,
        remoteViewButtonId = R.id.btn_notif_skip,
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

    private fun actionBaseRequestCode(scheduleId: Long): Int =
      ((scheduleId.coerceAtLeast(0L) % 40_000L).toInt() + 1) * 10

    fun dismissalIdFor(scheduleId: Long, dateKey: String, repeatCount: Int = 0): String =
      if (repeatCount <= 0) {
        "med_notice_${scheduleId}_$dateKey"
      } else {
        "med_notice_${scheduleId}_${dateKey}_r$repeatCount"
      }
  }
}
