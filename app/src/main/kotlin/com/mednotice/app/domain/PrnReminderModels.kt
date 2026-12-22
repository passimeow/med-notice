package com.mednotice.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class PrnReminderRecord(
  val medicationId: Long,
  val medicationName: String,
  val dosage: String,
  val triggerAtMillis: Long,
  val createdAtMillis: Long = System.currentTimeMillis(),
) {
  companion object {
    private const val FIELD_SEPARATOR = "\u001F"
    private const val RECORD_SEPARATOR = "\u001E"

    fun encodeAll(records: Collection<PrnReminderRecord>): String {
      if (records.isEmpty()) return ""
      return records.joinToString(RECORD_SEPARATOR) { record ->
        listOf(
          record.medicationId.toString(),
          sanitize(record.medicationName),
          sanitize(record.dosage),
          record.triggerAtMillis.toString(),
          record.createdAtMillis.toString(),
        ).joinToString(FIELD_SEPARATOR)
      }
    }

    fun decodeAll(raw: String): Map<Long, PrnReminderRecord> {
      if (raw.isBlank()) return emptyMap()
      val result = LinkedHashMap<Long, PrnReminderRecord>()
      raw.split(RECORD_SEPARATOR).forEach { entry ->
        if (entry.isBlank()) return@forEach
        val parts = entry.split(FIELD_SEPARATOR)
        if (parts.size < 4) return@forEach
        val medId = parts[0].toLongOrNull() ?: return@forEach
        val triggerAt = parts[3].toLongOrNull() ?: return@forEach
        val createdAt = parts.getOrNull(4)?.toLongOrNull() ?: triggerAt
        result[medId] = PrnReminderRecord(
          medicationId = medId,
          medicationName = parts[1],
          dosage = parts[2],
          triggerAtMillis = triggerAt,
          createdAtMillis = createdAt,
        )
      }
      return result
    }

    private fun sanitize(value: String): String =
      value.replace(FIELD_SEPARATOR, " ").replace(RECORD_SEPARATOR, " ")
  }
}

object PrnReminderCalculator {
  private const val HOUR_MS = 3_600_000L
  private const val MINUTE_MS = 60_000L

  val PRESET_DELAY_HOURS: List<Int> = listOf(2, 4, 6, 8, 12)

  /**
   * Computes a future reminder timestamp based on [baseTakenAtMillis] + [delayHours].
   * If a backdated dose already exceeded the interval, falls back to [nowMillis] + [delayHours]
   * so the reminder is always strictly in the future.
   */
  fun computeReminderFromDoseMillis(
    baseTakenAtMillis: Long,
    delayHours: Int,
    nowMillis: Long,
  ): Long {
    val safeHours = delayHours.coerceAtLeast(1)
    val candidate = baseTakenAtMillis + safeHours * HOUR_MS
    return if (candidate > nowMillis + MINUTE_MS) {
      candidate
    } else {
      nowMillis + safeHours * HOUR_MS
    }
  }

  /**
   * Resolves a user-picked wall-clock [hour]:[minute] to the next upcoming instant
   * (today if strictly after [nowMillis], otherwise tomorrow at the same time).
   */
  fun computeNextClockTimeMillis(
    hour: Int,
    minute: Int,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Long {
    val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
    val todayTarget = LocalDate.from(nowZoned)
      .atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
      .atZone(zoneId)
    val resolved = if (todayTarget.toInstant().toEpochMilli() > nowMillis + 30_000L) {
      todayTarget
    } else {
      todayTarget.plusDays(1)
    }
    return resolved.toInstant().toEpochMilli()
  }
}
