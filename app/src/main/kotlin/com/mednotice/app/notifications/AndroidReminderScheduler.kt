package com.mednotice.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mednotice.app.MainActivity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.PrnReminderRecord
import com.mednotice.app.domain.ScheduleCalculator
import java.time.ZonedDateTime

class AndroidReminderScheduler(
  private val context: Context,
) : ReminderScheduler {

  private val alarmManager: AlarmManager
    get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

  override fun canScheduleExactAlarms(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      alarmManager.canScheduleExactAlarms()
    } else {
      true
    }
  }

  override fun scheduleNextOccurrence(medication: MedicationEntity, schedule: ScheduleEntity) {
    if (!medication.isActive || medication.isArchived || medication.type != MedicationType.SCHEDULED || !schedule.isEnabled) {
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
      putExtra(ReminderReceiver.EXTRA_REPEAT_COUNT, 0)
    }

    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForSchedule(schedule.id),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    setSafeAlarm(
      triggerAtMillis = nextTrigger.toInstant().toEpochMilli(),
      pendingIntent = pendingIntent,
      useAlarmClockForExactness = false,
    )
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
    cancelAllFollowUps(scheduleId)
  }

  override fun scheduleSnooze(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    snoozeMinutes: Int,
    scheduledTimeText: String,
    injectionGuidance: String?,
    suggestedInjectionSite: String?,
  ) {
    cancelRepeatReminder(scheduleId)
    val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REMINDER_TRIGGER
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, scheduledTimeText)
      putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, true)
      putExtra(ReminderReceiver.EXTRA_REPEAT_COUNT, 0)
      if (!injectionGuidance.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE, injectionGuidance)
      }
      if (!suggestedInjectionSite.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_SITE, suggestedInjectionSite)
      }
    }

    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForSnooze(scheduleId),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    setSafeAlarm(
      triggerAtMillis = triggerAtMillis,
      pendingIntent = pendingIntent,
      useAlarmClockForExactness = true,
    )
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

  override fun scheduleRepeatReminder(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    repeatCount: Int,
    repeatIntervalMinutes: Int,
    scheduledTimeText: String,
    injectionGuidance: String?,
    suggestedInjectionSite: String?,
  ) {
    if (repeatCount > ReminderReceiver.MAX_REPEAT_ATTEMPTS) {
      cancelRepeatReminder(scheduleId)
      return
    }
    val triggerAtMillis = System.currentTimeMillis() + repeatIntervalMinutes * 60_000L
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REPEAT_TRIGGER
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, scheduleId)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, scheduledTimeText)
      putExtra(ReminderReceiver.EXTRA_REPEAT_COUNT, repeatCount)
      if (!injectionGuidance.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE, injectionGuidance)
      }
      if (!suggestedInjectionSite.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_SITE, suggestedInjectionSite)
      }
    }

    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForRepeat(scheduleId),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    setSafeAlarm(
      triggerAtMillis = triggerAtMillis,
      pendingIntent = pendingIntent,
      useAlarmClockForExactness = true,
    )
  }

  override fun cancelRepeatReminder(scheduleId: Long) {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REPEAT_TRIGGER
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForRepeat(scheduleId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  override fun cancelAllFollowUps(scheduleId: Long) {
    cancelSnooze(scheduleId)
    cancelRepeatReminder(scheduleId)
  }

  override fun schedulePrnReminder(
    medicationId: Long,
    medicationName: String,
    dosage: String,
    triggerAtMillis: Long,
    isSnooze: Boolean,
    injectionGuidance: String?,
    suggestedInjectionSite: String?,
  ) {
    cancelPrnRepeatReminder(medicationId)
    val safeTriggerAt = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
    val timeText = ScheduleCalculator.formatTimeMillis(safeTriggerAt)
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_PRN_REMINDER_TRIGGER
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, 0L)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, timeText)
      putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, isSnooze)
      putExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, true)
      putExtra(ReminderReceiver.EXTRA_REPEAT_COUNT, 0)
      if (!injectionGuidance.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE, injectionGuidance)
      }
      if (!suggestedInjectionSite.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_SITE, suggestedInjectionSite)
      }
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForPrn(medicationId),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    setSafeAlarm(
      triggerAtMillis = safeTriggerAt,
      pendingIntent = pendingIntent,
      useAlarmClockForExactness = true,
    )
  }

  override fun schedulePrnRepeatReminder(
    medicationId: Long,
    medicationName: String,
    dosage: String,
    repeatCount: Int,
    repeatIntervalMinutes: Int,
    scheduledTimeText: String,
    injectionGuidance: String?,
    suggestedInjectionSite: String?,
  ) {
    if (repeatCount > ReminderReceiver.MAX_REPEAT_ATTEMPTS) {
      cancelPrnRepeatReminder(medicationId)
      return
    }
    val triggerAtMillis = System.currentTimeMillis() + repeatIntervalMinutes * 60_000L
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REPEAT_TRIGGER
      putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
      putExtra(ReminderReceiver.EXTRA_SCHEDULE_ID, 0L)
      putExtra(ReminderReceiver.EXTRA_MEDICATION_NAME, medicationName)
      putExtra(ReminderReceiver.EXTRA_DOSAGE, dosage)
      putExtra(ReminderReceiver.EXTRA_SCHEDULED_TIME_TEXT, scheduledTimeText)
      putExtra(ReminderReceiver.EXTRA_IS_PRN_REMINDER, true)
      putExtra(ReminderReceiver.EXTRA_REPEAT_COUNT, repeatCount)
      if (!injectionGuidance.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_GUIDANCE, injectionGuidance)
      }
      if (!suggestedInjectionSite.isNullOrBlank()) {
        putExtra(ReminderReceiver.EXTRA_INJECTION_SITE, suggestedInjectionSite)
      }
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForPrnRepeat(medicationId),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    setSafeAlarm(
      triggerAtMillis = triggerAtMillis,
      pendingIntent = pendingIntent,
      useAlarmClockForExactness = true,
    )
  }

  override fun cancelPrnRepeatReminder(medicationId: Long) {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_REPEAT_TRIGGER
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForPrnRepeat(medicationId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  override fun cancelPrnReminder(medicationId: Long) {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = ReminderReceiver.ACTION_PRN_REMINDER_TRIGGER
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      requestCodeForPrn(medicationId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
    cancelPrnRepeatReminder(medicationId)
  }

  override fun reschedulePrnReminders(reminders: List<PrnReminderRecord>) {
    val now = System.currentTimeMillis()
    reminders.forEach { record ->
      if (record.triggerAtMillis > now - 12L * 3_600_000L) {
        schedulePrnReminder(
          medicationId = record.medicationId,
          medicationName = record.medicationName,
          dosage = record.dosage,
          triggerAtMillis = record.triggerAtMillis,
          isSnooze = false,
        )
      }
    }
  }

  override fun rescheduleAll(medications: List<MedicationWithSchedules>) {
    for (item in medications) {
      for (schedule in item.schedules) {
        scheduleNextOccurrence(item.medication, schedule)
      }
    }
  }

  private fun setSafeAlarm(
    triggerAtMillis: Long,
    pendingIntent: PendingIntent,
    useAlarmClockForExactness: Boolean,
  ) {
    val canExact = canScheduleExactAlarms()
    try {
      if (canExact && useAlarmClockForExactness) {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val showPendingIntent = PendingIntent.getActivity(
          context,
          ALARM_CLOCK_SHOW_REQUEST_CODE,
          openAppIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAlarmClock(
          AlarmManager.AlarmClockInfo(triggerAtMillis, showPendingIntent),
          pendingIntent,
        )
      } else if (canExact) {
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
    private const val REPEAT_CODE_OFFSET = 1_000_000
    private const val PRN_CODE_OFFSET = 2_000_000
    private const val PRN_REPEAT_CODE_OFFSET = 2_500_000
    private const val ALARM_CLOCK_SHOW_REQUEST_CODE = 9_999

    fun requestCodeForSchedule(scheduleId: Long): Int =
      (scheduleId % 400_000L).toInt() + 1_000

    fun requestCodeForSnooze(scheduleId: Long): Int =
      SNOOZE_CODE_OFFSET + (scheduleId % 400_000L).toInt()

    fun requestCodeForRepeat(scheduleId: Long): Int =
      REPEAT_CODE_OFFSET + (scheduleId % 400_000L).toInt()

    fun requestCodeForPrn(medicationId: Long): Int =
      PRN_CODE_OFFSET + (medicationId.coerceAtLeast(0L) % 400_000L).toInt()

    fun requestCodeForPrnRepeat(medicationId: Long): Int =
      PRN_REPEAT_CODE_OFFSET + (medicationId.coerceAtLeast(0L) % 400_000L).toInt()
  }
}
