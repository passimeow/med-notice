package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ExportRange(val label: String, val daysBack: Long?) {
  LAST_7_DAYS("Last 7 days", 7L),
  LAST_30_DAYS("Last 30 days", 30L),
  ALL_TIME("All history", null),
}

object HistoryExporter {
  private val dateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
  private val readableDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
  private val timeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
  private val fullDateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a", Locale.getDefault())

  fun filterLogsByRange(
    logs: List<DoseLogEntity>,
    range: ExportRange,
    now: ZonedDateTime,
  ): List<DoseLogEntity> {
    val days = range.daysBack ?: return logs.sortedByDescending { it.takenAtMillis }
    val cutoffMillis = now.minusDays(days).toInstant().toEpochMilli()
    return logs
      .filter { it.takenAtMillis >= cutoffMillis }
      .sortedByDescending { it.takenAtMillis }
  }

  fun buildDoctorSummaryText(
    medications: List<MedicationWithSchedules>,
    allLogs: List<DoseLogEntity>,
    range: ExportRange,
    now: ZonedDateTime,
    zoneId: ZoneId = now.zone,
  ): String {
    val filteredLogs = filterLogsByRange(allLogs, range, now)
    val sb = StringBuilder()
    sb.appendLine("Med Notice — Medication Summary")
    sb.appendLine("Generated: ${now.format(fullDateTimeFormatter)}")
    sb.appendLine("Period: ${range.label}")
    sb.appendLine()

    sb.appendLine("MEDICATIONS & LAST TAKEN")
    sb.appendLine("------------------------")
    val activeMeds = medications.filter { it.medication.isActive && !it.medication.isArchived }
    val archivedMeds = medications.filter { it.medication.isArchived }
    if (activeMeds.isEmpty()) {
      sb.appendLine("No active medications saved.")
    } else {
      for (item in activeMeds) {
        appendMedicationSummary(sb, item, allLogs, now, zoneId)
      }
    }

    if (archivedMeds.isNotEmpty()) {
      sb.appendLine()
      sb.appendLine("ARCHIVED MEDICATIONS (RETAINED HISTORY)")
      sb.appendLine("------------------------")
      for (item in archivedMeds) {
        appendMedicationSummary(sb, item, allLogs, now, zoneId)
      }
    }

    sb.appendLine()
    sb.appendLine("DOSE LOG (${filteredLogs.size} entries)")
    sb.appendLine("------------------------")
    if (filteredLogs.isEmpty()) {
      sb.appendLine("No doses logged in this period.")
    } else {
      for (log in filteredLogs) {
        val zoned = Instant.ofEpochMilli(log.takenAtMillis).atZone(zoneId)
        val datePart = zoned.format(readableDateFormatter)
        val timePart = zoned.format(timeFormatter)
        val dosagePart = if (log.dosage.isNotBlank()) " (${log.dosage})" else ""
        val sitePart = log.injectionSite?.takeIf { it.isNotBlank() }?.let { " [Site: $it]" } ?: ""
        val notesPart = if (log.notes.isNotBlank()) " — ${log.notes}" else ""
        sb.appendLine("[$datePart · $timePart] ${log.medicationName}$dosagePart — ${log.status.label} (${log.logSource.label})$sitePart$notesPart")
      }
    }

    return sb.toString().trimEnd()
  }

  private fun appendMedicationSummary(
    sb: StringBuilder,
    item: MedicationWithSchedules,
    allLogs: List<DoseLogEntity>,
    now: ZonedDateTime,
    zoneId: ZoneId,
  ) {
    val med = item.medication
    val scheduleDesc = when (med.type) {
      MedicationType.SCHEDULED -> {
        val times = item.schedules
          .filter { it.isEnabled }
          .sortedWith(compareBy({ it.hour }, { it.minute }))
          .joinToString(", ") {
            "${ScheduleCalculator.formatTime(it.hour, it.minute)} (${DaysOfWeekMask.formatSummary(it.daysOfWeekMask)})"
          }
        if (times.isBlank()) "Scheduled (paused)" else "Scheduled: $times"
      }
      MedicationType.AS_NEEDED -> {
        val interval = med.minIntervalHours?.takeIf { it > 0 }?.let { " · Min ${it}h interval" } ?: ""
        "As needed$interval"
      }
    }
    val lastTaken = allLogs
      .filter { it.status == DoseStatus.TAKEN && it.medicationId == med.id }
      .maxByOrNull { it.takenAtMillis }
    val lastTakenText = lastTaken?.let {
      Instant.ofEpochMilli(it.takenAtMillis).atZone(zoneId).format(fullDateTimeFormatter)
    } ?: "Not logged yet"

    val archivedTag = if (med.isArchived) " [Archived]" else ""
    sb.appendLine("• ${med.name} (${med.dosage} ${med.form.label})$archivedTag")
    sb.appendLine("  Regimen: $scheduleDesc")
    val rotationInfo = InjectionSiteTracker.computeRotationInfo(
      medication = med,
      allLogs = allLogs,
      nowMillis = now.toInstant().toEpochMilli(),
      zoneId = zoneId,
    )
    if (rotationInfo != null) {
      InjectionSiteTracker.formatConfiguredSummary(
        rotationInfo.configuredSites,
        rotationInfo.rotateSites,
      )?.let { sb.appendLine("  Injection Sites: $it") }
      rotationInfo.reminderSummaryText()?.let { sb.appendLine("  Site Status: $it") }
    }
    if (med.instructions.isNotBlank()) {
      sb.appendLine("  Notes: ${med.instructions}")
    }
    if (med.isArchived && med.archivedAtMillis != null) {
      val archivedDate = Instant.ofEpochMilli(med.archivedAtMillis).atZone(zoneId).format(readableDateFormatter)
      sb.appendLine("  Archived: $archivedDate")
    }
    sb.appendLine("  Last taken: $lastTakenText")
  }

  fun buildCsv(
    logs: List<DoseLogEntity>,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): String {
    val sb = StringBuilder()
    sb.appendLine("Date,Time,Medication,Dosage,Status,Source,Injection Site,Notes")
    for (log in logs.sortedByDescending { it.takenAtMillis }) {
      val zoned = Instant.ofEpochMilli(log.takenAtMillis).atZone(zoneId)
      val dateStr = zoned.format(dateFormatter)
      val timeStr = zoned.format(timeFormatter)
      sb.appendLine(
        listOf(
          dateStr,
          timeStr,
          log.medicationName,
          log.dosage,
          log.status.label,
          log.logSource.label,
          log.injectionSite.orEmpty(),
          log.notes,
        ).joinToString(",") { escapeCsv(it) }
      )
    }
    return sb.toString()
  }

  internal fun escapeCsv(value: String): String {
    val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
    return if (needsQuotes) {
      "\"${value.replace("\"", "\"\"")}\""
    } else {
      value
    }
  }
}
