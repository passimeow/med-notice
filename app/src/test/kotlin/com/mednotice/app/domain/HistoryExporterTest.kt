package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HistoryExporterTest {

  private val zone = ZoneId.of("America/Chicago")

  @Test
  fun csvEscapesCommasAndQuotesProperly() {
    val takenMillis = ZonedDateTime.of(2026, 12, 1, 15, 15, 0, 0, zone).toInstant().toEpochMilli()
    val log = DoseLogEntity(
      id = 1L,
      medicationName = "Advil, Liqui-Gels",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.AS_NEEDED,
      takenAtMillis = takenMillis,
      notes = "Took for \"sharp\" headache, with water",
    )

    val csv = HistoryExporter.buildCsv(listOf(log), zone)
    assertTrue(csv.startsWith("Date,Time,Medication,Dosage,Status,Source,Injection Site,Notes"))
    assertTrue(csv.contains("\"Advil, Liqui-Gels\""))
    assertTrue(csv.contains("\"Took for \"\"sharp\"\" headache, with water\""))
    assertTrue(csv.contains("2026-12-01"))
  }

  @Test
  fun exportIncludesInjectionSiteInCsvAndDoctorSummary() {
    val now = ZonedDateTime.of(2026, 12, 4, 19, 0, 0, 0, zone)
    val shot = MedicationEntity(
      id = 2L,
      name = "Weekly B12",
      dosage = "1 mL",
      form = com.mednotice.app.data.model.MedicationForm.INJECTION,
      type = MedicationType.SCHEDULED,
      injectionSitesCsv = "Left Arm|Right Arm",
      rotateInjectionSites = true,
    )
    val log = DoseLogEntity(
      id = 2L,
      medicationId = 2L,
      medicationName = "Weekly B12",
      dosage = "1 mL",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.SCHEDULED,
      takenAtMillis = now.minusDays(7).toInstant().toEpochMilli(),
      injectionSite = "Left Arm",
    )

    val csv = HistoryExporter.buildCsv(listOf(log), zone)
    assertTrue(csv.contains(",Left Arm,"))

    val summary = HistoryExporter.buildDoctorSummaryText(
      medications = listOf(MedicationWithSchedules(shot, emptyList())),
      allLogs = listOf(log),
      range = ExportRange.LAST_30_DAYS,
      now = now,
      zoneId = zone,
    )
    assertTrue(summary.contains("Rotates: Left Arm → Right Arm"))
    assertTrue(summary.contains("Last: Left Arm · Next: Right Arm"))
    assertTrue(summary.contains("[Site: Left Arm]"))
  }

  @Test
  fun doctorSummaryIncludesMedicationsLastTakenAndLogs() {
    val now = ZonedDateTime.of(2026, 12, 1, 17, 30, 0, 0, zone)
    val advil = MedicationEntity(
      id = 1L,
      name = "Advil",
      dosage = "200 mg",
      type = MedicationType.AS_NEEDED,
      minIntervalHours = 6,
    )
    val log = DoseLogEntity(
      id = 1L,
      medicationId = 1L,
      medicationName = "Advil",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.AS_NEEDED,
      takenAtMillis = now.minusHours(2).toInstant().toEpochMilli(),
      notes = "Headache",
    )

    val summary = HistoryExporter.buildDoctorSummaryText(
      medications = listOf(MedicationWithSchedules(advil, emptyList())),
      allLogs = listOf(log),
      range = ExportRange.LAST_7_DAYS,
      now = now,
      zoneId = zone,
    )

    assertTrue(summary.contains("Med Notice — Medication Summary"))
    assertTrue(summary.contains("Advil (200 mg Tablet)"))
    assertTrue(summary.contains("Min 6h interval"))
    assertTrue(summary.contains("Last taken:"))
    assertTrue(summary.contains("Headache"))
  }
}
