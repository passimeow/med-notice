package com.mednotice.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.ScheduleCalculator
import java.time.ZonedDateTime

class AndroidReminderScheduler(
  private val context: Context,
) : ReminderScheduler {

  private val alarmManager: AlarmManager
    get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

  override fun scheduleNextOccurrence(medication: MedicationEntity, schedule: ScheduleEntity) {
    if (!medication.isActive || medication.type != MedicationType.SCHEDULED || !schedule.isEnabled) {
      cancelSchedule(schedule.id)
      return
    }
    val nextTrigger = ScheduleCalculator.nextTriggerDateTime(schedule, ZonedDateTime.now())
    if (nextTrigger == null) {
      cancelSchedule(schedule.id)
      return
    }

    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REMINDER_TRIGGER
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medication.id)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, schedule.id)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medication.name)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, medication.dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_HOUR, schedule.hour)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_MINUTE, schedule.minute)
      putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, false)
    }

    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForSchedule(schedule.id),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    setSafeAlarm(nextTrigger.toInstant().toEpochMilli(), pendingIntent)
  }

  override fun cancelSchedule(scheduleId: Long) {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REMINDER_TRIGGER
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForSchedule(scheduleId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
    cancelSnooze(scheduleId)
  }

  override fun scheduleSnooze(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    snoozeMinutes: Int,
  ) {
    val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REMINDER_TRIGGER
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, true)
    }

    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForSnooze(scheduleId),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    setSafeAlarm(triggerAtMillis, pendingIntent)
  }

  override fun cancelSnooze(scheduleId: Long) {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REMINDER_TRIGGER
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForSnooze(scheduleId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  override fun rescheduleAll(medications: List<MedicationWithSchedules>) {
    for (item in medications) {
      for (schedule in item.schedules) {
        scheduleNextOccurrence(item.medication, schedule)
      }
    }
  }

  private fun setSafeAlarm(triggerAtMillis: Long, pendingIntent: PendingIntent) {
    val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      alarmManager.canScheduleExactAlarms()
    } else {
      true
    }
    try {
      if (canExact) {
        alarmManager.setExactAndAllowWhileIdle(
          AlarmManager.RTC_WAKEUP,
          triggerAtMillis,
          pendingIntent,
        )
      } else {
        alarmManager.setAndAllowWhileIdle(
          AlarmManager.RTC_WAKEUP,
          triggerAtMillis,
          pendingIntent,
        )
      }
    } catch (_: SecurityException) {
      alarmManager.setAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        triggerAtMillis,
        pendingIntent,
      )
    }
  }

  companion object {
    private const val SNOOZE_CODE_OFFSET = 500_000

    fun requestCodeForSchedule(scheduleId: Long): Int =
      (scheduleId % 400_000L).toInt() + 1_000

    fun requestCodeForSnooze(scheduleId: Long): Int =
      SNOOZE_CODE_OFFSET + (scheduleId % 400_000L).toInt()
  }
}
