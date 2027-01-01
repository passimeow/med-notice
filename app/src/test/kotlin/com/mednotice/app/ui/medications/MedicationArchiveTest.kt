package com.mednotice.app.ui.medications

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.ExportRange
import com.mednotice.app.domain.HistoryExporter
import com.mednotice.app.domain.PrnReminderRecord
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.widget.UpcomingWidgetStateBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class MedicationArchiveTest {

  private val zone = ZoneOffset.UTC
  private val now: ZonedDateTime = LocalDate.of(2026, 12, 31).atTime(10, 0).atZone(zone)

  @Test
  fun filterMedicationsSeparatesActivePausedAndArchivedCleanly() {
    val activeMed = MedicationWithSchedules(
      medication = MedicationEntity(id = 1L, name = "Lisinopril", dosage = "10 mg", isActive = true, isArchived = false),
      schedules = listOf(ScheduleEntity(id = 11L, medicationId = 1L, hour = 8, minute = 0)),
    )
    val pausedMed = MedicationWithSchedules(
      medication = MedicationEntity(id = 2L, name = "Vitamin D3", dosage = "2000 IU", isActive = false, isArchived = false),
      schedules = listOf(ScheduleEntity(id = 12L, medicationId = 2L, hour = 9, minute = 0)),
    )
    val archivedMed = MedicationWithSchedules(
      medication = MedicationEntity(
        id = 3L,
        name = "Amoxicillin",
        dosage = "500 mg",
        isActive = false,
        isArchived = true,
        archivedAtMillis = now.minusDays(5).toInstant().toEpochMilli(),
      ),
      schedules = listOf(ScheduleEntity(id = 13L, medicationId = 3L, hour = 8, minute = 0)),
    )
    // Edge case: even if isActive were somehow still true, isArchived must win
    val archivedLegacyActiveFlag = MedicationWithSchedules(
      medication = MedicationEntity(
        id = 4L,
        name = "Old Steroid",
        dosage = "20 mg",
        isActive = true,
        isArchived = true,
        archivedAtMillis = now.minusDays(10).toInstant().toEpochMilli(),
      ),
      schedules = emptyList(),
    )

    val all = listOf(activeMed, pausedMed, archivedMed, archivedLegacyActiveFlag)

    val active = MedicationsViewModel.filterMedications(all, MedFilter.ACTIVE)
    val paused = MedicationsViewModel.filterMedications(all, MedFilter.PAUSED)
    val archived = MedicationsViewModel.filterMedications(all, MedFilter.ARCHIVED)

    assertEquals(listOf(1L), active.map { it.medication.id })
    assertEquals(listOf(2L), paused.map { it.medication.id })
    assertEquals(listOf(3L, 4L), archived.map { it.medication.id })

    val uiState = MedicationsUiState(
      isLoading = false,
      activeCount = active.size,
      pausedCount = paused.size,
      archivedCount = archived.size,
      totalCount = all.size,
    )
    assertEquals(1, uiState.countFor(MedFilter.ACTIVE))
    assertEquals(1, uiState.countFor(MedFilter.PAUSED))
    assertEquals(2, uiState.countFor(MedFilter.ARCHIVED))
  }

  @Test
  fun archivedMedicationsAreExcludedFromTodayAndHomeWidget() {
    val activeScheduled = MedicationWithSchedules(
      medication = MedicationEntity(id = 1L, name = "Lisinopril", dosage = "10 mg", isActive = true, isArchived = false),
      schedules = listOf(ScheduleEntity(id = 11L, medicationId = 1L, hour = 12, minute = 0)),
    )
    val archivedScheduled = MedicationWithSchedules(
      medication = MedicationEntity(
        id = 2L,
        name = "Amoxicillin",
        dosage = "500 mg",
        isActive = true, // Defense-in-depth check
        isArchived = true,
        archivedAtMillis = now.minusDays(1).toInstant().toEpochMilli(),
      ),
      schedules = listOf(ScheduleEntity(id = 12L, medicationId = 2L, hour = 10, minute = 0)),
    )
    val archivedPrn = MedicationWithSchedules(
      medication = MedicationEntity(
        id = 3L,
        name = "Old Advil",
        dosage = "200 mg",
        type = MedicationType.AS_NEEDED,
        isActive = false,
        isArchived = true,
      ),
      schedules = emptyList(),
    )

    val meds = listOf(activeScheduled, archivedScheduled, archivedPrn)
    val todayDoses = ScheduleCalculator.buildTodayDoses(meds, emptyList(), now)
    assertEquals(1, todayDoses.size)
    assertEquals("Lisinopril", todayDoses.first().medication.name)

    val stalePrnReminders = mapOf(
      3L to PrnReminderRecord(
        medicationId = 3L,
        medicationName = "Old Advil",
        dosage = "200 mg",
        triggerAtMillis = now.plusHours(1).toInstant().toEpochMilli(),
      ),
    )
    val widgetState = UpcomingWidgetStateBuilder.build(
      medicationsWithSchedules = meds,
      allLogs = emptyList(),
      prnReminders = stalePrnReminders,
      now = now,
      maxRows = 4,
    )
    assertEquals(1, widgetState.visibleItems.size)
    assertEquals("Lisinopril", widgetState.visibleItems.first().medicationName)
  }

  @Test
  fun doctorSummaryRetainsArchivedMedicationDetailsAndLastDoseTaken() {
    val activeMed = MedicationWithSchedules(
      medication = MedicationEntity(id = 1L, name = "Lisinopril", dosage = "10 mg", isActive = true, isArchived = false),
      schedules = listOf(ScheduleEntity(id = 11L, medicationId = 1L, hour = 8, minute = 0)),
    )
    val archivedInjection = MedicationWithSchedules(
      medication = MedicationEntity(
        id = 2L,
        name = "Ozempic",
        dosage = "0.5 mg",
        form = MedicationForm.INJECTION,
        type = MedicationType.SCHEDULED,
        instructions = "Switched to 1 mg pen",
        isActive = false,
        isArchived = true,
        archivedAtMillis = now.minusDays(2).toInstant().toEpochMilli(),
        injectionSitesCsv = "Left Stomach|Right Stomach",
        rotateInjectionSites = true,
      ),
      schedules = listOf(ScheduleEntity(id = 12L, medicationId = 2L, hour = 19, minute = 0)),
    )
    val archivedLog = DoseLogEntity(
      id = 50L,
      medicationId = 2L,
      scheduleId = 12L,
      medicationName = "Ozempic",
      dosage = "0.5 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = now.minusDays(5).toInstant().toEpochMilli(),
      injectionSite = "Right Stomach",
    )

    val summary = HistoryExporter.buildDoctorSummaryText(
      medications = listOf(activeMed, archivedInjection),
      allLogs = listOf(archivedLog),
      range = ExportRange.ALL_TIME,
      now = now,
      zoneId = zone,
    )

    assertTrue(summary.contains("ARCHIVED MEDICATIONS (RETAINED HISTORY)"))
    assertTrue(summary.contains("Ozempic (0.5 mg Injectable) [Archived]"))
    assertTrue(summary.contains("Switched to 1 mg pen"))
    assertTrue(summary.contains("Last: Right Stomach"))
    assertTrue(summary.contains("Last taken: Dec 26, 2026"))
    assertFalse(summary.substringBefore("ARCHIVED MEDICATIONS").contains("Ozempic"))
  }
}
