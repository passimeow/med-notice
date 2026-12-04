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
    assertTrue(csv.startsWith("Date,Time,Medication,Dosage,Status,Source,Notes"))
    assertTrue(csv.contains("\"Advil, Liqui-Gels\""))
    assertTrue(csv.contains("\"Took for \"\"sharp\"\" headache, with water\""))
    assertTrue(csv.contains("2026-12-01"))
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
