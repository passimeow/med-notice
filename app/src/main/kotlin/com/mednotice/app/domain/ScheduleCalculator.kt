package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ScheduledDoseState {
  OVERDUE,
  DUE,
  UPCOMING,
  TAKEN,
  SKIPPED,
}

data class TodayScheduledDose(
  val medication: MedicationEntity,
  val schedule: ScheduleEntity,
  val dateKey: String,
  val scheduledTimeMillis: Long,
  val formattedTime: String,
  val state: ScheduledDoseState,
  val loggedDose: DoseLogEntity?,
  val injectionRotation: InjectionRotationInfo? = null,
)

object ScheduleCalculator {
  private val timeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

  fun formatTime(hour: Int, minute: Int): String =
    LocalTime.of(hour, minute).format(timeFormatter)

  fun formatTimeMillis(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zoneId).toLocalTime().format(timeFormatter)

  fun dateKey(date: LocalDate): String = date.toString()

  fun nextTriggerDateTime(
    schedule: ScheduleEntity,
    now: ZonedDateTime,
  ): ZonedDateTime? {
    if (!schedule.isEnabled || schedule.daysOfWeekMask == 0) return null
    val baseDate = now.toLocalDate()
    val targetTime = LocalTime.of(schedule.hour, schedule.minute)
    for (dayOffset in 0L..7L) {
      val candidateDate = baseDate.plusDays(dayOffset)
      if (!DaysOfWeekMask.contains(schedule.daysOfWeekMask, candidateDate.dayOfWeek)) continue
      val candidate = candidateDate.atTime(targetTime).atZone(now.zone)
      if (candidate.isAfter(now)) {
        return candidate
      }
    }
    return null
  }

  fun buildTodayDoses(
    medications: List<MedicationWithSchedules>,
    allLogs: List<DoseLogEntity>,
    now: ZonedDateTime,
  ): List<TodayScheduledDose> {
    val today = now.toLocalDate()
    val todayKey = dateKey(today)
    val logsByScheduleId = allLogs
      .filter { it.scheduledDateKey == todayKey && it.scheduleId != null }
      .associateBy { it.scheduleId!! }

    val nowMillis = now.toInstant().toEpochMilli()
    val items = mutableListOf<TodayScheduledDose>()
    for (medWithSchedules in medications) {
      val med = medWithSchedules.medication
      if (!med.isActive || med.isArchived || med.type != MedicationType.SCHEDULED) continue

      val rotationInfo = InjectionSiteTracker.computeRotationInfo(
        medication = med,
        allLogs = allLogs,
        nowMillis = nowMillis,
        zoneId = now.zone,
      )

      for (schedule in medWithSchedules.schedules) {
        if (!schedule.isEnabled) continue
        if (!DaysOfWeekMask.contains(schedule.daysOfWeekMask, today.dayOfWeek)) continue

        val scheduledDateTime = today.atTime(schedule.hour, schedule.minute).atZone(now.zone)
        val scheduledMillis = scheduledDateTime.toInstant().toEpochMilli()
        val matchedLog = logsByScheduleId[schedule.id]

        val state = when (matchedLog?.status) {
          DoseStatus.TAKEN -> ScheduledDoseState.TAKEN
          DoseStatus.SKIPPED -> ScheduledDoseState.SKIPPED
          null -> when {
            !now.isBefore(scheduledDateTime.plusMinutes(30)) -> ScheduledDoseState.OVERDUE
            !now.isBefore(scheduledDateTime.minusMinutes(15)) -> ScheduledDoseState.DUE
            else -> ScheduledDoseState.UPCOMING
          }
        }

        items += TodayScheduledDose(
          medication = med,
          schedule = schedule,
          dateKey = todayKey,
          scheduledTimeMillis = scheduledMillis,
          formattedTime = formatTime(schedule.hour, schedule.minute),
          state = state,
          loggedDose = matchedLog,
          injectionRotation = rotationInfo,
        )
      }
    }

    return items.sortedWith(
      compareBy<TodayScheduledDose> { it.schedule.hour }
        .thenBy { it.schedule.minute }
        .thenBy { it.medication.name.lowercase(Locale.getDefault()) }
    )
  }
}
