package com.mednotice.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mednotice.app.MedNoticeApplication
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.domain.ScheduleCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReminderReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val app = context.applicationContext as? MedNoticeApplication ?: return
    val container = app.container
    val pendingResult = goAsync()

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        val medicationId = intent.getLongExtra(EXTRA_MEDICATION_ID, -1L)
        val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, -1L)
        val medName = intent.getStringExtra(EXTRA_MEDICATION_NAME).orEmpty()
        val dosage = intent.getStringExtra(EXTRA_DOSAGE).orEmpty()
        val notificationId = intent.getIntExtra(
          EXTRA_NOTIFICATION_ID,
          NotificationHelper.notificationIdFor(scheduleId),
        )

        when (action) {
          ACTION_REMINDER_TRIGGER -> {
            val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
            val schedule = if (scheduleId > 0L) container.repository.getScheduleById(scheduleId) else null
            val medication = if (medicationId > 0L) container.repository.getMedicationById(medicationId) else null

            val todayKey = ScheduleCalculator.dateKey(LocalDate.now())
            val existingTodayLog = if (scheduleId > 0L) {
              container.repository.getDoseLogForScheduleOnDate(scheduleId, todayKey)
            } else {
              null
            }

            val shouldNotify = existingTodayLog == null &&
              (medication == null || medication.isActive) &&
              (schedule == null || schedule.isEnabled)

            if (shouldNotify) {
              val displayName = medication?.name ?: medName.ifBlank { "Medication" }
              val displayDosage = medication?.dosage ?: dosage
              val timeText = if (schedule != null) {
                ScheduleCalculator.formatTime(schedule.hour, schedule.minute)
              } else {
                val hour = intent.getIntExtra(EXTRA_SCHEDULED_HOUR, -1)
                val minute = intent.getIntExtra(EXTRA_SCHEDULED_MINUTE, -1)
                if (hour >= 0 && minute >= 0) ScheduleCalculator.formatTime(hour, minute) else ""
              }
              val rotationInfo = medication?.let { container.repository.getInjectionRotationInfo(it) }
              container.notificationHelper.showDoseReminder(
                medicationId = medication?.id ?: medicationId,
                scheduleId = schedule?.id ?: scheduleId,
                medicationName = displayName,
                dosage = displayDosage,
                scheduledTimeText = timeText,
                isSnooze = isSnooze,
                injectionGuidance = rotationInfo?.reminderSummaryText(),
                suggestedInjectionSite = rotationInfo?.nextRecommendedSite,
              )
            }

            if (!isSnooze && medication != null && schedule != null) {
              container.reminderScheduler.scheduleNextOccurrence(medication, schedule)
            }
          }

          ACTION_MARK_TAKEN -> {
            if (scheduleId > 0L) {
              container.reminderScheduler.cancelSnooze(scheduleId)
            }
            if (scheduleId > 0L && medicationId > 0L) {
              val siteExtra = intent.getStringExtra(EXTRA_INJECTION_SITE)
              container.repository.markScheduledDose(
                medicationId = medicationId,
                scheduleId = scheduleId,
                medicationName = medName,
                dosage = dosage,
                status = DoseStatus.TAKEN,
                injectionSite = siteExtra,
              )
            }
            container.notificationHelper.cancelNotification(notificationId)
          }

          ACTION_SKIP -> {
            if (scheduleId > 0L) {
              container.reminderScheduler.cancelSnooze(scheduleId)
            }
            if (scheduleId > 0L && medicationId > 0L) {
              container.repository.markScheduledDose(
                medicationId = medicationId,
                scheduleId = scheduleId,
                medicationName = medName,
                dosage = dosage,
                status = DoseStatus.SKIPPED,
              )
            }
            container.notificationHelper.cancelNotification(notificationId)
          }

          ACTION_SNOOZE -> {
            if (scheduleId > 0L) {
              container.reminderScheduler.scheduleSnooze(
                medicationId = medicationId,
                scheduleId = scheduleId,
                medicationName = medName,
                dosage = dosage,
                snoozeMinutes = DEFAULT_SNOOZE_MINUTES,
              )
            }
            container.notificationHelper.cancelNotification(notificationId)
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    const val ACTION_REMINDER_TRIGGER = "com.mednotice.app.action.REMINDER_TRIGGER"
    const val ACTION_MARK_TAKEN = "com.mednotice.app.action.MARK_TAKEN"
    const val ACTION_SNOOZE = "com.mednotice.app.action.SNOOZE"
    const val ACTION_SKIP = "com.mednotice.app.action.SKIP"

    const val EXTRA_MEDICATION_ID = "extra_medication_id"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_MEDICATION_NAME = "extra_medication_name"
    const val EXTRA_DOSAGE = "extra_dosage"
    const val EXTRA_SCHEDULED_HOUR = "extra_scheduled_hour"
    const val EXTRA_SCHEDULED_MINUTE = "extra_scheduled_minute"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_INJECTION_SITE = "extra_injection_site"

    const val DEFAULT_SNOOZE_MINUTES = 5
  }
}
