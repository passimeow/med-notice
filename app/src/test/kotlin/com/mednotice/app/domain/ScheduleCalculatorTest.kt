package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleCalculatorTest {

  private val zone = ZoneId.of("America/Chicago")

  @Test
  fun nextTriggerReturnsTodayWhenTimeIsUpcoming() {
    val now = ZonedDateTime.of(2026, 12, 1, 7, 30, 0, 0, zone) // Tuesday 7:30 AM
    val schedule = ScheduleEntity(id = 1L, medicationId = 1L, hour = 8, minute = 0, daysOfWeekMask = DaysOfWeekMask.EVERY_DAY)

    val next = ScheduleCalculator.nextTriggerDateTime(schedule, now)
    assertNotNull(next)
    assertEquals(ZonedDateTime.of(2026, 12, 1, 8, 0, 0, 0, zone), next)
  }

  @Test
  fun nextTriggerRollsToNextMatchingWeekdayWhenTimePassed() {
    val now = ZonedDateTime.of(2026, 12, 4, 21, 0, 0, 0, zone) // Friday 9:00 PM
    val weekdaySchedule = ScheduleEntity(
      id = 2L,
      medicationId = 1L,
      hour = 8,
      minute = 0,
      daysOfWeekMask = DaysOfWeekMask.WEEKDAYS,
    )

    val next = ScheduleCalculator.nextTriggerDateTime(weekdaySchedule, now)
    assertEquals(ZonedDateTime.of(2026, 12, 7, 8, 0, 0, 0, zone), next) // Monday 8:00 AM
  }

  @Test
  fun nextTriggerReturnsNextWeekForSingleDayScheduleAfterTimePassed() {
    val now = ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, zone) // Tuesday 9:00 AM
    val tuesdayOnly = ScheduleEntity(
      id = 3L,
      medicationId = 1L,
      hour = 8,
      minute = 0,
      daysOfWeekMask = DaysOfWeekMask.TUESDAY,
    )

    val next = ScheduleCalculator.nextTriggerDateTime(tuesdayOnly, now)
    assertEquals(ZonedDateTime.of(2026, 12, 8, 8, 0, 0, 0, zone), next)
  }

  @Test
  fun disabledScheduleReturnsNullTrigger() {
    val now = ZonedDateTime.of(2026, 12, 1, 7, 0, 0, 0, zone)
    val disabled = ScheduleEntity(id = 4L, medicationId = 1L, hour = 8, minute = 0, isEnabled = false)
    assertNull(ScheduleCalculator.nextTriggerDateTime(disabled, now))
  }

  @Test
  fun buildTodayDosesComputesStatusesAccurately() {
    val now = ZonedDateTime.of(2026, 12, 1, 10, 0, 0, 0, zone) // Tuesday 10:00 AM
    val med = MedicationEntity(id = 1L, name = "Lisinopril", dosage = "10 mg", type = MedicationType.SCHEDULED)
    val s1 = ScheduleEntity(id = 10L, medicationId = 1L, hour = 8, minute = 0)  // Taken
    val s2 = ScheduleEntity(id = 11L, medicationId = 1L, hour = 9, minute = 0)  // Overdue (>30m ago)
    val s3 = ScheduleEntity(id = 12L, medicationId = 1L, hour = 10, minute = 10) // Due (within 15m)
    val s4 = ScheduleEntity(id = 13L, medicationId = 1L, hour = 20, minute = 0) // Upcoming

    val logForS1 = DoseLogEntity(
      id = 100L,
      medicationId = 1L,
      scheduleId = 10L,
      medicationName = "Lisinopril",
      dosage = "10 mg",
      status = DoseStatus.TAKEN,
      scheduledDateKey = "2026-12-01",
      takenAtMillis = now.minusHours(2).toInstant().toEpochMilli(),
    )

    val doses = ScheduleCalculator.buildTodayDoses(
      medications = listOf(MedicationWithSchedules(med, listOf(s4, s1, s3, s2))),
      allLogs = listOf(logForS1),
      now = now,
    )

    assertEquals(4, doses.size)
    assertEquals(ScheduledDoseState.TAKEN, doses[0].state)
    assertEquals(ScheduledDoseState.OVERDUE, doses[1].state)
    assertEquals(ScheduledDoseState.DUE, doses[2].state)
    assertEquals(ScheduledDoseState.UPCOMING, doses[3].state)
  }
}
