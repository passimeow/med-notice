package com.mednotice.app.notifications

import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.domain.PrnReminderRecord

interface ReminderScheduler {
  fun scheduleNextOccurrence(medication: MedicationEntity, schedule: ScheduleEntity)
  fun cancelSchedule(scheduleId: Long)
  fun scheduleSnooze(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    snoozeMinutes: Int = ReminderReceiver.DEFAULT_SNOOZE_1H_MINUTES,
    scheduledTimeText: String = "",
    injectionGuidance: String? = null,
    suggestedInjectionSite: String? = null,
  )
  fun cancelSnooze(scheduleId: Long)
  fun scheduleRepeatReminder(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    repeatCount: Int,
    repeatIntervalMinutes: Int = ReminderReceiver.DEFAULT_REPEAT_INTERVAL_MINUTES,
    scheduledTimeText: String = "",
    injectionGuidance: String? = null,
    suggestedInjectionSite: String? = null,
  )
  fun cancelRepeatReminder(scheduleId: Long)
  fun cancelAllFollowUps(scheduleId: Long)
  fun schedulePrnReminder(
    medicationId: Long,
    medicationName: String,
    dosage: String,
    triggerAtMillis: Long,
    isSnooze: Boolean = false,
    injectionGuidance: String? = null,
    suggestedInjectionSite: String? = null,
  )
  fun schedulePrnRepeatReminder(
    medicationId: Long,
    medicationName: String,
    dosage: String,
    repeatCount: Int,
    repeatIntervalMinutes: Int = ReminderReceiver.DEFAULT_REPEAT_INTERVAL_MINUTES,
    scheduledTimeText: String = "",
    injectionGuidance: String? = null,
    suggestedInjectionSite: String? = null,
  )
  fun cancelPrnRepeatReminder(medicationId: Long)
  fun cancelPrnReminder(medicationId: Long)
  fun reschedulePrnReminders(reminders: List<PrnReminderRecord>)
  fun canScheduleExactAlarms(): Boolean
  fun rescheduleAll(medications: List<MedicationWithSchedules>)
}
