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
        val repeatCount = intent.getIntExtra(EXTRA_REPEAT_COUNT, 0)
        val isPrnReminder = intent.getBooleanExtra(EXTRA_IS_PRN_REMINDER, false) ||
          action == ACTION_PRN_REMINDER_TRIGGER
        val notificationId = intent.getIntExtra(
          EXTRA_NOTIFICATION_ID,
          if (isPrnReminder) {
            NotificationHelper.prnNotificationIdFor(medicationId, repeatCount)
          } else {
            NotificationHelper.notificationIdFor(scheduleId, repeatCount)
          },
        )

        when (action) {
          ACTION_PRN_REMINDER_TRIGGER -> {
            handlePrnReminderFire(
              container = container,
              intent = intent,
              medicationId = medicationId,
              medName = medName,
              dosage = dosage,
              isRepeat = false,
              repeatCount = 0,
            )
          }

          ACTION_REMINDER_TRIGGER, ACTION_REPEAT_TRIGGER -> {
            if (isPrnReminder) {
              handlePrnReminderFire(
                container = container,
                intent = intent,
                medicationId = medicationId,
                medName = medName,
                dosage = dosage,
                isRepeat = action == ACTION_REPEAT_TRIGGER,
                repeatCount = repeatCount,
              )
              return@launch
            }
            val isRepeat = action == ACTION_REPEAT_TRIGGER
            val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
            val schedule = if (scheduleId > 0L) container.repository.getScheduleById(scheduleId) else null
            val medication = if (medicationId > 0L) container.repository.getMedicationById(medicationId) else null

            val todayKey = ScheduleCalculator.dateKey(LocalDate.now())
            val existingTodayLog = if (scheduleId > 0L && medication != null) {
              container.repository.getDoseLogForScheduleOnDate(scheduleId, todayKey)
            } else {
              null
            }

            val shouldNotify = existingTodayLog == null &&
              (medication == null || (medication.isActive && !medication.isArchived)) &&
              (schedule == null || schedule.isEnabled)

            if (shouldNotify) {
              val displayName = medication?.name ?: medName.ifBlank { "Medication" }
              val displayDosage = medication?.dosage ?: dosage
              val timeText = when {
                schedule != null -> ScheduleCalculator.formatTime(schedule.hour, schedule.minute)
                !intent.getStringExtra(EXTRA_SCHEDULED_TIME_TEXT).isNullOrBlank() ->
                  intent.getStringExtra(EXTRA_SCHEDULED_TIME_TEXT).orEmpty()
                else -> {
                  val hour = intent.getIntExtra(EXTRA_SCHEDULED_HOUR, -1)
                  val minute = intent.getIntExtra(EXTRA_SCHEDULED_MINUTE, -1)
                  if (hour >= 0 && minute >= 0) ScheduleCalculator.formatTime(hour, minute) else ""
                }
              }
              val rotationInfo = medication?.let { container.repository.getInjectionRotationInfo(it) }
              val guidance = rotationInfo?.reminderSummaryText()
                ?: intent.getStringExtra(EXTRA_INJECTION_GUIDANCE)
              val suggestedSite = rotationInfo?.nextRecommendedSite
                ?: intent.getStringExtra(EXTRA_INJECTION_SITE)

              val resolvedRepeatCount = if (isRepeat) repeatCount.coerceAtLeast(1) else 0
              container.notificationHelper.showDoseReminder(
                medicationId = medication?.id ?: medicationId,
                scheduleId = schedule?.id ?: scheduleId,
                medicationName = displayName,
                dosage = displayDosage,
                scheduledTimeText = timeText,
                isSnooze = isSnooze,
                injectionGuidance = guidance,
                suggestedInjectionSite = suggestedSite,
                repeatCount = resolvedRepeatCount,
              )

              // Schedule the next 3-minute follow-up until user interacts (Take / Remind in 5 min / Skip)
              val nextRepeat = resolvedRepeatCount + 1
              if (scheduleId > 0L && nextRepeat <= MAX_REPEAT_ATTEMPTS) {
                container.reminderScheduler.scheduleRepeatReminder(
                  medicationId = medication?.id ?: medicationId,
                  scheduleId = schedule?.id ?: scheduleId,
                  medicationName = displayName,
                  dosage = displayDosage,
                  repeatCount = nextRepeat,
                  repeatIntervalMinutes = DEFAULT_REPEAT_INTERVAL_MINUTES,
                  scheduledTimeText = timeText,
                  injectionGuidance = guidance,
                  suggestedInjectionSite = suggestedSite,
                )
              }
            } else if (scheduleId > 0L) {
              container.reminderScheduler.cancelAllFollowUps(scheduleId)
              container.notificationHelper.cancelAllNotificationsForSchedule(scheduleId)
            }

            if (!isRepeat && !isSnooze && medication != null && schedule != null) {
              container.reminderScheduler.scheduleNextOccurrence(medication, schedule)
            }
          }

          ACTION_MARK_TAKEN -> {
            if (isPrnReminder) {
              if (medicationId > 0L) {
                container.repository.cancelPrnReminder(medicationId)
                container.notificationHelper.cancelAllNotificationsForPrn(medicationId)
                val med = container.repository.getMedicationById(medicationId)
                val siteExtra = intent.getStringExtra(EXTRA_INJECTION_SITE)
                if (med != null) {
                  container.repository.logAsNeededDose(
                    medication = med,
                    dosageOverride = dosage.takeIf { it.isNotBlank() },
                    injectionSite = siteExtra,
                  )
                } else if (medName.isNotBlank()) {
                  container.repository.logAdHocManualDose(
                    medicationName = medName,
                    dosage = dosage,
                    injectionSite = siteExtra,
                  )
                }
              }
              container.notificationHelper.cancelNotification(notificationId)
            } else {
              if (scheduleId > 0L) {
                container.reminderScheduler.cancelAllFollowUps(scheduleId)
                container.notificationHelper.cancelAllNotificationsForSchedule(scheduleId)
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
          }

          ACTION_SKIP -> {
            if (isPrnReminder) {
              if (medicationId > 0L) {
                container.repository.cancelPrnReminder(medicationId)
                container.notificationHelper.cancelAllNotificationsForPrn(medicationId)
              }
              container.notificationHelper.cancelNotification(notificationId)
            } else {
              if (scheduleId > 0L) {
                container.reminderScheduler.cancelAllFollowUps(scheduleId)
                container.notificationHelper.cancelAllNotificationsForSchedule(scheduleId)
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
          }

          ACTION_SNOOZE, ACTION_SNOOZE_1H -> {
            if (isPrnReminder) {
              if (medicationId > 0L) {
                container.notificationHelper.cancelAllNotificationsForPrn(medicationId)
                val med = container.repository.getMedicationById(medicationId)
                val resolvedName = med?.name ?: medName.ifBlank { "Medication" }
                val resolvedDosage = med?.dosage ?: dosage
                container.repository.snoozePrnReminder(
                  medicationId = medicationId,
                  medicationName = resolvedName,
                  dosage = resolvedDosage,
                  snoozeMinutes = DEFAULT_SNOOZE_MINUTES,
                  injectionGuidance = intent.getStringExtra(EXTRA_INJECTION_GUIDANCE),
                  suggestedInjectionSite = intent.getStringExtra(EXTRA_INJECTION_SITE),
                )
              }
              container.notificationHelper.cancelNotification(notificationId)
            } else {
              if (scheduleId > 0L) {
                container.reminderScheduler.cancelRepeatReminder(scheduleId)
                container.notificationHelper.cancelAllNotificationsForSchedule(scheduleId)
                container.reminderScheduler.scheduleSnooze(
                  medicationId = medicationId,
                  scheduleId = scheduleId,
                  medicationName = medName,
                  dosage = dosage,
                  snoozeMinutes = DEFAULT_SNOOZE_MINUTES,
                  scheduledTimeText = intent.getStringExtra(EXTRA_SCHEDULED_TIME_TEXT).orEmpty(),
                  injectionGuidance = intent.getStringExtra(EXTRA_INJECTION_GUIDANCE),
                  suggestedInjectionSite = intent.getStringExtra(EXTRA_INJECTION_SITE),
                )
              }
              container.notificationHelper.cancelNotification(notificationId)
            }
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  private suspend fun handlePrnReminderFire(
    container: com.mednotice.app.di.AppContainer,
    intent: Intent,
    medicationId: Long,
    medName: String,
    dosage: String,
    isRepeat: Boolean,
    repeatCount: Int,
  ) {
    if (medicationId <= 0L) return
    val activeRecord = container.prnReminderStore.get(medicationId)
    val medication = container.repository.getMedicationById(medicationId)
    val shouldNotify = activeRecord != null &&
      (medication == null || (medication.isActive && !medication.isArchived))

    if (!shouldNotify) {
      container.reminderScheduler.cancelPrnReminder(medicationId)
      container.notificationHelper.cancelAllNotificationsForPrn(medicationId)
      return
    }

    val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
    val displayName = medication?.name ?: activeRecord.medicationName.ifBlank { medName.ifBlank { "Medication" } }
    val displayDosage = medication?.dosage ?: activeRecord.dosage.ifBlank { dosage }
    val timeText = intent.getStringExtra(EXTRA_SCHEDULED_TIME_TEXT)
      ?.takeIf { it.isNotBlank() }
      ?: ScheduleCalculator.formatTimeMillis(activeRecord.triggerAtMillis)

    val rotationInfo = medication?.let { container.repository.getInjectionRotationInfo(it) }
    val guidance = rotationInfo?.reminderSummaryText()
      ?: intent.getStringExtra(EXTRA_INJECTION_GUIDANCE)
    val suggestedSite = rotationInfo?.nextRecommendedSite
      ?: intent.getStringExtra(EXTRA_INJECTION_SITE)

    val resolvedRepeatCount = if (isRepeat) repeatCount.coerceAtLeast(1) else 0
    container.notificationHelper.showDoseReminder(
      medicationId = medicationId,
      scheduleId = 0L,
      medicationName = displayName,
      dosage = displayDosage,
      scheduledTimeText = timeText,
      isSnooze = isSnooze,
      injectionGuidance = guidance,
      suggestedInjectionSite = suggestedSite,
      repeatCount = resolvedRepeatCount,
      isPrnReminder = true,
    )

    val nextRepeat = resolvedRepeatCount + 1
    if (nextRepeat <= MAX_REPEAT_ATTEMPTS) {
      container.reminderScheduler.schedulePrnRepeatReminder(
        medicationId = medicationId,
        medicationName = displayName,
        dosage = displayDosage,
        repeatCount = nextRepeat,
        repeatIntervalMinutes = DEFAULT_REPEAT_INTERVAL_MINUTES,
        scheduledTimeText = timeText,
        injectionGuidance = guidance,
        suggestedInjectionSite = suggestedSite,
      )
    }
  }

  companion object {
    const val ACTION_REMINDER_TRIGGER = "com.mednotice.app.action.REMINDER_TRIGGER"
    const val ACTION_PRN_REMINDER_TRIGGER = "com.mednotice.app.action.PRN_REMINDER_TRIGGER"
    const val ACTION_REPEAT_TRIGGER = "com.mednotice.app.action.REPEAT_TRIGGER"
    const val ACTION_MARK_TAKEN = "com.mednotice.app.action.MARK_TAKEN"
    const val ACTION_SNOOZE = "com.mednotice.app.action.SNOOZE"
    const val ACTION_SNOOZE_1H = "com.mednotice.app.action.SNOOZE_1H"
    const val ACTION_SKIP = "com.mednotice.app.action.SKIP"

    const val EXTRA_OPEN_REMINDER_SHEET = "extra_open_reminder_sheet"
    const val EXTRA_IS_PRN_REMINDER = "extra_is_prn_reminder"
    const val EXTRA_MEDICATION_ID = "extra_medication_id"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_MEDICATION_NAME = "extra_medication_name"
    const val EXTRA_DOSAGE = "extra_dosage"
    const val EXTRA_SCHEDULED_HOUR = "extra_scheduled_hour"
    const val EXTRA_SCHEDULED_MINUTE = "extra_scheduled_minute"
    const val EXTRA_SCHEDULED_TIME_TEXT = "extra_scheduled_time_text"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_REPEAT_COUNT = "extra_repeat_count"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_INJECTION_GUIDANCE = "extra_injection_guidance"
    const val EXTRA_INJECTION_SITE = "extra_injection_site"

    const val DEFAULT_SNOOZE_MINUTES = 30
    const val DEFAULT_REPEAT_INTERVAL_MINUTES = 3
    const val MAX_REPEAT_ATTEMPTS = 20
  }
}
