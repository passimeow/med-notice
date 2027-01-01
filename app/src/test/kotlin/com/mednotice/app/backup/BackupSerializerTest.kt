package com.mednotice.app.backup

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.PrnReminderRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BackupSerializerTest {

  private val exportedAt = LocalDate.of(2026, 12, 31)
    .atTime(20, 30)
    .toInstant(ZoneOffset.UTC)
    .toEpochMilli()

  @Test
  fun roundTripPreservesAllMedicationsArchivedDataInjectionSitesLogsRemindersAndPrefs() {
    val activeMed = MedicationEntity(
      id = 1L,
      name = "Weekly \"B12\" Shot",
      dosage = "1 mL",
      form = MedicationForm.INJECTION,
      type = MedicationType.SCHEDULED,
      minIntervalHours = null,
      instructions = "Rotate sides\nKeep refrigerated\\cool",
      colorTag = 4,
      isActive = true,
      createdAtMillis = exportedAt - 10_000_000L,
      injectionSitesCsv = "Left Arm|Right Arm",
      rotateInjectionSites = true,
      isArchived = false,
      archivedAtMillis = null,
    )
    val pausedPrn = MedicationEntity(
      id = 2L,
      name = "Advil (Ibuprofen)",
      dosage = "200 mg",
      form = MedicationForm.TABLET,
      type = MedicationType.AS_NEEDED,
      minIntervalHours = 6,
      instructions = "With food",
      colorTag = 1,
      isActive = false,
      createdAtMillis = exportedAt - 5_000_000L,
      isArchived = false,
    )
    val archivedMed = MedicationEntity(
      id = 3L,
      name = "Amoxicillin",
      dosage = "500 mg",
      form = MedicationForm.CAPSULE,
      type = MedicationType.SCHEDULED,
      instructions = "Completed 10-day course",
      colorTag = 2,
      isActive = false,
      createdAtMillis = exportedAt - 20_000_000L,
      isArchived = true,
      archivedAtMillis = exportedAt - 1_000_000L,
    )

    val schedule = ScheduleEntity(
      id = 10L,
      medicationId = 1L,
      hour = 19,
      minute = 30,
      daysOfWeekMask = DaysOfWeekMask.FRIDAY,
      isEnabled = true,
    )
    val injectionLog = DoseLogEntity(
      id = 100L,
      medicationId = 1L,
      scheduleId = 10L,
      medicationName = "Weekly \"B12\" Shot",
      dosage = "1 mL",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      scheduledDateKey = "2026-12-25",
      scheduledTimeMillis = exportedAt - 500_000L,
      takenAtMillis = exportedAt - 490_000L,
      notes = "Smooth injection\tno soreness",
      injectionSite = "Left Arm",
    )
    val adHocLog = DoseLogEntity(
      id = 101L,
      medicationId = null,
      scheduleId = null,
      medicationName = "Tums",
      dosage = "2 tablets",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.MANUAL_ADHOC,
      takenAtMillis = exportedAt - 60_000L,
      notes = "After dinner",
      injectionSite = null,
    )
    val prnReminder = PrnReminderRecord(
      medicationId = 2L,
      medicationName = "Advil (Ibuprofen)",
      dosage = "200 mg",
      triggerAtMillis = exportedAt + 3_600_000L,
      createdAtMillis = exportedAt - 600_000L,
    )

    val original = MedNoticeBackupPayload(
      appVersionName = "2.2",
      exportedAtMillis = exportedAt,
      medications = listOf(activeMed, pausedPrn, archivedMed),
      schedules = listOf(schedule),
      doseLogs = listOf(injectionLog, adHocLog),
      prnReminders = listOf(prnReminder),
      preferences = BackupPreferences(
        dynamicColorEnabled = true,
        autoCheckUpdates = false,
        historyFilterExpanded = false,
      ),
    )

    val json = BackupSerializer.encode(original)
    val decoded = BackupSerializer.decode("\uFEFF$json").getOrThrow()

    assertEquals(MedNoticeBackupPayload.FORMAT_ID, decoded.format)
    assertEquals(MedNoticeBackupPayload.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
    assertEquals("2.2", decoded.appVersionName)
    assertEquals(exportedAt, decoded.exportedAtMillis)

    assertEquals(3, decoded.medications.size)
    assertEquals(1, decoded.activeMedicationsCount)
    assertEquals(1, decoded.pausedMedicationsCount)
    assertEquals(1, decoded.archivedMedicationsCount)
    assertEquals(activeMed, decoded.medications[0])
    assertEquals(pausedPrn, decoded.medications[1])
    assertEquals(archivedMed, decoded.medications[2])

    assertEquals(listOf(schedule), decoded.schedules)
    assertEquals(listOf(injectionLog, adHocLog), decoded.doseLogs)
    assertNull(decoded.doseLogs[1].medicationId)
    assertEquals(listOf(prnReminder), decoded.prnReminders)
    assertEquals(original.preferences, decoded.preferences)
  }

  @Test
  fun decodeRejectsInvalidNonBackupOrUnsupportedFutureVersion() {
    assertTrue(BackupSerializer.decode("").isFailure)
    assertTrue(BackupSerializer.decode("not json").isFailure)
    assertTrue(BackupSerializer.decode("""{"hello":"world"}""").isFailure)

    val futureVersionJson = """
      {
        "format": "med-notice-backup",
        "schemaVersion": 99,
        "medications": []
      }
    """.trimIndent()
    val futureResult = BackupSerializer.decode(futureVersionJson)
    assertTrue(futureResult.isFailure)
    assertTrue(futureResult.exceptionOrNull()?.message?.contains("Unsupported backup version") == true)
  }

  @Test
  fun decodeNormalizesArchivedMedicationActiveFlagToFalse() {
    val json = """
      {
        "format": "med-notice-backup",
        "schemaVersion": 1,
        "medications": [
          {
            "id": 5,
            "name": "Old Med",
            "dosage": "5 mg",
            "form": "TABLET",
            "type": "SCHEDULED",
            "isActive": true,
            "isArchived": true,
            "archivedAtMillis": 1700000000000
          }
        ]
      }
    """.trimIndent()
    val decoded = BackupSerializer.decode(json).getOrThrow()
    assertEquals(1, decoded.medications.size)
    assertTrue(decoded.medications[0].isArchived)
    assertFalse(decoded.medications[0].isActive)
    assertEquals(1700000000000L, decoded.medications[0].archivedAtMillis)
  }

  @Test
  fun mergeMatcherDeduplicatesCaseInsensitivelyWhileSeparatingDistinctDoses() {
    val medA = MedicationEntity(id = 1L, name = " Lisinopril ", dosage = "10 MG", form = MedicationForm.TABLET, type = MedicationType.SCHEDULED)
    val medB = MedicationEntity(id = 99L, name = "lisinopril", dosage = "10 mg", form = MedicationForm.TABLET, type = MedicationType.SCHEDULED)
    val medDifferentDose = MedicationEntity(id = 2L, name = "Lisinopril", dosage = "20 mg", form = MedicationForm.TABLET, type = MedicationType.SCHEDULED)

    assertEquals(BackupMergeMatcher.medicationKey(medA), BackupMergeMatcher.medicationKey(medB))
    assertNotEquals(BackupMergeMatcher.medicationKey(medA), BackupMergeMatcher.medicationKey(medDifferentDose))

    val log1 = DoseLogEntity(id = 1L, medicationName = "Advil", dosage = "200 mg", status = DoseStatus.TAKEN, takenAtMillis = 1000L)
    val logDup = DoseLogEntity(id = 55L, medicationName = " advil ", dosage = "200 MG", status = DoseStatus.TAKEN, takenAtMillis = 1000L)
    val logLater = DoseLogEntity(id = 56L, medicationName = "Advil", dosage = "200 mg", status = DoseStatus.TAKEN, takenAtMillis = 2000L)

    assertEquals(BackupMergeMatcher.doseLogKey(log1), BackupMergeMatcher.doseLogKey(logDup))
    assertNotEquals(BackupMergeMatcher.doseLogKey(log1), BackupMergeMatcher.doseLogKey(logLater))
  }

  @Test
  fun suggestedFileNameAndImportSummaryFormatCleanly() {
    assertEquals(
      "med-notice-backup-2026-12-31.json",
      BackupSerializer.suggestedFileName(exportedAt, ZoneOffset.UTC),
    )

    val replaceResult = BackupImportResult(
      mode = BackupImportMode.REPLACE,
      medicationsAdded = 4,
      medicationsMatched = 0,
      schedulesAdded = 3,
      doseLogsAdded = 12,
      doseLogsSkippedDuplicates = 0,
      prnRemindersRestored = 1,
    )
    assertEquals("Restored 4 medications and 12 dose logs", replaceResult.summaryMessage())

    val mergeResult = BackupImportResult(
      mode = BackupImportMode.MERGE,
      medicationsAdded = 1,
      medicationsMatched = 3,
      schedulesAdded = 1,
      doseLogsAdded = 1,
      doseLogsSkippedDuplicates = 11,
      prnRemindersRestored = 0,
    )
    assertEquals("Merged 1 new medication and 1 new dose log", mergeResult.summaryMessage())
  }
}
