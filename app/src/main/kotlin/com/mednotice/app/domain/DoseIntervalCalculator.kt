package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AsNeededDoseStatus(
  val medication: MedicationEntity,
  val lastTakenAtMillis: Long?,
  val lastTakenDosage: String?,
  val elapsedLabel: String?,
  val lastTakenClockLabel: String?,
  val nextSafeAtMillis: Long?,
  val nextSafeClockLabel: String?,
  val remainingCooldownLabel: String?,
  val isInCooldown: Boolean,
  val dosesTakenLast24Hours: Int,
  val injectionRotation: InjectionRotationInfo? = null,
  val activeReminderAtMillis: Long? = null,
  val activeReminderClockLabel: String? = null,
  val isReminderDue: Boolean = false,
) {
  val hasActiveReminder: Boolean
    get() = activeReminderAtMillis != null

  val shouldShowOnToday: Boolean
    get() = isInCooldown || hasActiveReminder
}

object DoseIntervalCalculator {
  private const val MINUTE_MS = 60_000L
  private const val HOUR_MS = 3_600_000L
  private const val DAY_MS = 86_400_000L

  private val timeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
  private val shortDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
  private val dateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())

  fun formatRelativeElapsed(
    timestampMillis: Long,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): String {
    val diffMs = nowMillis - timestampMillis
    if (diffMs < 0L) {
      return Instant.ofEpochMilli(timestampMillis).atZone(zoneId).format(dateTimeFormatter)
    }
    if (diffMs < MINUTE_MS) return "Just now"
    if (diffMs < HOUR_MS) {
      val minutes = diffMs / MINUTE_MS
      return "${minutes}m ago"
    }
    if (diffMs < DAY_MS) {
      val hours = diffMs / HOUR_MS
      val remMinutes = (diffMs % HOUR_MS) / MINUTE_MS
      return if (remMinutes == 0L) "${hours}h ago" else "${hours}h ${remMinutes}m ago"
    }
    val thenZoned = Instant.ofEpochMilli(timestampMillis).atZone(zoneId)
    val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
    val yesterday = nowZoned.toLocalDate().minusDays(1)
    if (thenZoned.toLocalDate() == yesterday) {
      return "Yesterday at ${thenZoned.toLocalTime().format(timeFormatter)}"
    }
    val days = diffMs / DAY_MS
    return if (days < 7L) {
      "${days}d ago"
    } else {
      thenZoned.format(shortDateFormatter)
    }
  }

  fun formatRemainingDuration(remainingMillis: Long): String {
    val totalMinutes = ((remainingMillis + MINUTE_MS - 1L) / MINUTE_MS).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
      hours == 0L -> "${minutes}m"
      minutes == 0L -> "${hours}h"
      else -> "${hours}h ${minutes}m"
    }
  }

  fun formatClockOrDateTime(
    timestampMillis: Long,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): String {
    val target = Instant.ofEpochMilli(timestampMillis).atZone(zoneId)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    return when (target.toLocalDate()) {
      today -> target.toLocalTime().format(timeFormatter)
      today.plusDays(1) -> "Tomorrow ${target.toLocalTime().format(timeFormatter)}"
      today.minusDays(1) -> "Yesterday ${target.toLocalTime().format(timeFormatter)}"
      else -> target.format(dateTimeFormatter)
    }
  }

  fun computeAsNeededStatus(
    medication: MedicationEntity,
    allLogs: List<DoseLogEntity>,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
    activeReminderAtMillis: Long? = null,
  ): AsNeededDoseStatus {
    val matchingTakenLogs = allLogs.filter { log ->
      log.status == DoseStatus.TAKEN && (
        log.medicationId == medication.id ||
          (log.medicationId == null && log.medicationName.equals(medication.name, ignoreCase = true))
        )
    }

    val lastLog = matchingTakenLogs.maxByOrNull { it.takenAtMillis }
    val cutoff24h = nowMillis - DAY_MS
    val dosesLast24h = matchingTakenLogs.count { it.takenAtMillis >= cutoff24h }

    val intervalHours = medication.minIntervalHours?.takeIf { it > 0 }
    val nextSafeAt = if (lastLog != null && intervalHours != null) {
      lastLog.takenAtMillis + intervalHours * HOUR_MS
    } else {
      null
    }
    val isInCooldown = nextSafeAt != null && nextSafeAt > nowMillis
    val remainingLabel = if (isInCooldown) {
      formatRemainingDuration(nextSafeAt - nowMillis)
    } else {
      null
    }

    val rotationInfo = InjectionSiteTracker.computeRotationInfo(
      medication = medication,
      allLogs = allLogs,
      nowMillis = nowMillis,
      zoneId = zoneId,
    )

    val isReminderDue = activeReminderAtMillis != null && activeReminderAtMillis <= nowMillis
    val activeReminderClock = activeReminderAtMillis?.let { formatClockOrDateTime(it, nowMillis, zoneId) }

    return AsNeededDoseStatus(
      medication = medication,
      lastTakenAtMillis = lastLog?.takenAtMillis,
      lastTakenDosage = lastLog?.dosage,
      elapsedLabel = lastLog?.let { formatRelativeElapsed(it.takenAtMillis, nowMillis, zoneId) },
      lastTakenClockLabel = lastLog?.let { formatClockOrDateTime(it.takenAtMillis, nowMillis, zoneId) },
      nextSafeAtMillis = nextSafeAt,
      nextSafeClockLabel = nextSafeAt?.let { formatClockOrDateTime(it, nowMillis, zoneId) },
      remainingCooldownLabel = remainingLabel,
      isInCooldown = isInCooldown,
      dosesTakenLast24Hours = dosesLast24h,
      injectionRotation = rotationInfo,
      activeReminderAtMillis = activeReminderAtMillis,
      activeReminderClockLabel = activeReminderClock,
      isReminderDue = isReminderDue,
    )
  }
}
