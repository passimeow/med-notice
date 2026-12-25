package com.mednotice.app.widget

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.PrnReminderRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class UpcomingWidgetStateBuilderTest {

  private val zone = ZoneOffset.UTC
  private val now: ZonedDateTime = LocalDate.of(2026, 12, 25).atTime(12, 10).atZone(zone)

  @Test
  fun combinesPendingScheduledAndActivePrnRemindersDueFirst() {
    val morningMed = MedicationEntity(id = 1L, name = "Lisinopril", dosage = "10 mg")
    val noonMed = MedicationEntity(id = 2L, name = "Metformin", dosage = "500 mg")
    val eveningInjection = MedicationEntity(
      id = 3L,
      name = "Weekly B12",
      dosage = "1 mL",
      form = MedicationForm.INJECTION,
      injectionSitesCsv = InjectionSiteTracker.encodeSites(listOf("Left Stomach", "Right Stomach")),
      rotateInjectionSites = true,
    )
    val prnAdvil = MedicationEntity(
      id = 4L,
      name = "Advil",
      dosage = "200 mg",
      type = MedicationType.AS_NEEDED,
      minIntervalHours = 6,
    )

    val meds = listOf(
      MedicationWithSchedules(morningMed, listOf(ScheduleEntity(id = 11L, medicationId = 1L, hour = 8, minute = 0))),
      MedicationWithSchedules(noonMed, listOf(ScheduleEntity(id = 12L, medicationId = 2L, hour = 12, minute = 0))),
      MedicationWithSchedules(eveningInjection, listOf(ScheduleEntity(id = 13L, medicationId = 3L, hour = 19, minute = 0))),
      MedicationWithSchedules(prnAdvil, emptyList()),
    )

    val logs = listOf(
      DoseLogEntity(
        id = 100L,
        medicationId = 1L,
        scheduleId = 11L,
        medicationName = "Lisinopril",
        dosage = "10 mg",
        status = DoseStatus.TAKEN,
        scheduledDateKey = "2026-12-25",
        takenAtMillis = now.minusHours(4).toInstant().toEpochMilli(),
      ),
      DoseLogEntity(
        id = 101L,
        medicationId = 3L,
        medicationName = "Weekly B12",
        dosage = "1 mL",
        status = DoseStatus.TAKEN,
        takenAtMillis = now.minusDays(7).toInstant().toEpochMilli(),
        injectionSite = "Left Stomach",
      ),
    )

    val prnReminders = mapOf(
      4L to PrnReminderRecord(
        medicationId = 4L,
        medicationName = "Advil",
        dosage = "200 mg",
        triggerAtMillis = now.plusHours(3).toInstant().toEpochMilli(),
      ),
    )

    val state = UpcomingWidgetStateBuilder.build(
      medicationsWithSchedules = meds,
      allLogs = logs,
      prnReminders = prnReminders,
      now = now,
      maxRows = 2,
    )

    assertEquals("1/3 taken", state.progressPillText)
    assertEquals(2, state.visibleItems.size)
    assertEquals(1, state.overflowCount)

    // First item must be the due 12:00 PM Metformin
    assertEquals("Metformin", state.visibleItems[0].medicationName)
    assertTrue(state.visibleItems[0].isDue)
    assertFalse(state.visibleItems[0].isPrnReminder)

    // Second item must be the 3:10 PM PRN Advil (sooner than 7:00 PM B12)
    assertEquals("Advil", state.visibleItems[1].medicationName)
    assertTrue(state.visibleItems[1].isPrnReminder)

    // With maxRows = 4, Weekly B12 is also included with its next recommended site
    val expanded = UpcomingWidgetStateBuilder.build(meds, logs, prnReminders, now, maxRows = 4)
    assertEquals(3, expanded.visibleItems.size)
    assertEquals(0, expanded.overflowCount)
    assertEquals("Weekly B12", expanded.visibleItems[2].medicationName)
    assertTrue(expanded.visibleItems[2].isInjectable)
    assertEquals("Right Stomach", expanded.visibleItems[2].suggestedInjectionSite)
  }

  @Test
  fun showsAllDoneCelebrationWhenEveryScheduledDoseIsTaken() {
    val morningMed = MedicationEntity(id = 1L, name = "Lisinopril", dosage = "10 mg")
    val meds = listOf(
      MedicationWithSchedules(morningMed, listOf(ScheduleEntity(id = 11L, medicationId = 1L, hour = 8, minute = 0))),
    )
    val logs = listOf(
      DoseLogEntity(
        id = 1L,
        medicationId = 1L,
        scheduleId = 11L,
        medicationName = "Lisinopril",
        dosage = "10 mg",
        status = DoseStatus.TAKEN,
        scheduledDateKey = "2026-12-25",
        takenAtMillis = now.minusHours(4).toInstant().toEpochMilli(),
      ),
    )

    val state = UpcomingWidgetStateBuilder.build(meds, logs, emptyMap(), now)
    assertTrue(state.visibleItems.isEmpty())
    assertEquals("All done ✓", state.progressPillText)
    assertEquals("All 1 doses taken ✓", state.emptyTitle)
  }

  @Test
  fun scalesVisibleRowLimitWithWidgetHeight() {
    assertEquals(2, UpcomingWidgetStateBuilder.maxRowsForWidgetHeightDp(120))
    assertEquals(3, UpcomingWidgetStateBuilder.maxRowsForWidgetHeightDp(180))
    assertEquals(4, UpcomingWidgetStateBuilder.maxRowsForWidgetHeightDp(260))
  }
}
