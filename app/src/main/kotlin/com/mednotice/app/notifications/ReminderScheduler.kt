package com.mednotice.app.notifications

import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity

interface ReminderScheduler {
  fun scheduleNextOccurrence(medication: MedicationEntity, schedule: ScheduleEntity)
  fun cancelSchedule(scheduleId: Long)
  fun scheduleSnooze(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    snoozeMinutes: Int = 15,
  )
  fun rescheduleAll(medications: List<MedicationWithSchedules>)
}
