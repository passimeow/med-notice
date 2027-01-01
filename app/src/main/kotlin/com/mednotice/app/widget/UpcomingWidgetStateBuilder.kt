package com.mednotice.app.widget

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.PrnReminderRecord
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.domain.ScheduledDoseState
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class UpcomingWidgetDoseItem(
  val medicationId: Long,
  val scheduleId: Long,
  val dateKey: String,
  val medicationName: String,
  val dosage: String,
  val metaLine: String,
  val isDue: Boolean,
  val isPrnReminder: Boolean,
  val isInjectable: Boolean,
  val triggerAtMillis: Long,
  val scheduledTimeText: String,
  val injectionGuidance: String? = null,
  val suggestedInjectionSite: String? = null,
)

data class UpcomingWidgetState(
  val dateSubtitle: String,
  val progressPillText: String,
  val visibleItems: List<UpcomingWidgetDoseItem>,
  val overflowCount: Int,
  val emptyTitle: String,
  val emptySubtitle: String,
)

object UpcomingWidgetStateBuilder {
  private val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

  fun build(
    medicationsWithSchedules: List<MedicationWithSchedules>,
    allLogs: List<DoseLogEntity>,
    prnReminders: Map<Long, PrnReminderRecord>,
    now: ZonedDateTime = ZonedDateTime.now(),
    maxRows: Int = 3,
  ): UpcomingWidgetState {
    val nowMillis = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()
    val todayKey = ScheduleCalculator.dateKey(today)
    val zoneId = now.zone

    val scheduledToday = ScheduleCalculator.buildTodayDoses(medicationsWithSchedules, allLogs, now)
    val totalScheduled = scheduledToday.size
    val takenScheduled = scheduledToday.count { it.state == ScheduledDoseState.TAKEN }

    val activeMedsById = medicationsWithSchedules
      .map { it.medication }
      .filter { it.isActive && !it.isArchived }
      .associateBy { it.id }

    val pendingScheduledItems = scheduledToday
      .filter { it.state != ScheduledDoseState.TAKEN && it.state != ScheduledDoseState.SKIPPED }
      .map { dose ->
        val isDue = dose.state == ScheduledDoseState.DUE || dose.state == ScheduledDoseState.OVERDUE
        val isInjectable = dose.medication.form == MedicationForm.INJECTION
        val nextSite = dose.injectionRotation?.nextRecommendedSite
        val statusPrefix = when (dose.state) {
          ScheduledDoseState.OVERDUE -> "Overdue (${dose.formattedTime})"
          ScheduledDoseState.DUE -> "Due now · ${dose.formattedTime}"
          else -> dose.formattedTime
        }
        val meta = buildString {
          append(statusPrefix)
          if (dose.medication.dosage.isNotBlank()) append(" · ${dose.medication.dosage}")
          if (isInjectable && !nextSite.isNullOrBlank()) append(" · $nextSite")
        }
        UpcomingWidgetDoseItem(
          medicationId = dose.medication.id,
          scheduleId = dose.schedule.id,
          dateKey = dose.dateKey,
          medicationName = dose.medication.name,
          dosage = dose.medication.dosage,
          metaLine = meta,
          isDue = isDue,
          isPrnReminder = false,
          isInjectable = isInjectable,
          triggerAtMillis = dose.scheduledTimeMillis,
          scheduledTimeText = dose.formattedTime,
          injectionGuidance = dose.injectionRotation?.reminderSummaryText(),
          suggestedInjectionSite = nextSite,
        )
      }

    val activePrnItems = prnReminders.values
      .mapNotNull { record ->
        val med = activeMedsById[record.medicationId] ?: return@mapNotNull null
        val triggerDate = Instant.ofEpochMilli(record.triggerAtMillis).atZone(zoneId).toLocalDate()
        // Show PRN reminders that are due or scheduled within today/next 24h
        if (triggerDate.isAfter(today.plusDays(1))) return@mapNotNull null

        val isDue = record.triggerAtMillis <= nowMillis
        val isInjectable = med.form == MedicationForm.INJECTION
        val rotation = InjectionSiteTracker.computeRotationInfo(med, allLogs, nowMillis, zoneId)
        val clockLabel = DoseIntervalCalculator.formatClockOrDateTime(record.triggerAtMillis, nowMillis, zoneId)
        val meta = buildString {
          append(if (isDue) "PRN due now" else "PRN · $clockLabel")
          if (med.dosage.isNotBlank()) append(" · ${med.dosage}")
          if (isInjectable && !rotation?.nextRecommendedSite.isNullOrBlank()) {
            append(" · ${rotation.nextRecommendedSite}")
          }
        }
        UpcomingWidgetDoseItem(
          medicationId = med.id,
          scheduleId = 0L,
          dateKey = todayKey,
          medicationName = med.name,
          dosage = med.dosage,
          metaLine = meta,
          isDue = isDue,
          isPrnReminder = true,
          isInjectable = isInjectable,
          triggerAtMillis = record.triggerAtMillis,
          scheduledTimeText = clockLabel,
          injectionGuidance = rotation?.reminderSummaryText(),
          suggestedInjectionSite = rotation?.nextRecommendedSite,
        )
      }

    val combined = (pendingScheduledItems + activePrnItems).sortedWith(
      compareByDescending<UpcomingWidgetDoseItem> { it.isDue }
        .thenBy { it.triggerAtMillis }
    )

    val safeLimit = maxRows.coerceIn(1, 4)
    val visible = combined.take(safeLimit)
    val overflow = (combined.size - visible.size).coerceAtLeast(0)

    val progressText = when {
      totalScheduled > 0 && takenScheduled == totalScheduled && activePrnItems.isEmpty() -> "All done ✓"
      totalScheduled > 0 -> "$takenScheduled/$totalScheduled taken"
      activePrnItems.isNotEmpty() -> "${activePrnItems.size} PRN due"
      else -> "Today"
    }

    val (emptyTitle, emptySubtitle) = when {
      totalScheduled > 0 && takenScheduled == totalScheduled ->
        "All $totalScheduled doses taken ✓" to "Tap + Log anytime for as-needed medications."
      totalScheduled > 0 ->
        "No remaining doses today" to "Tap to open Med Notice or + Log an as-needed dose."
      else ->
        "No scheduled doses today" to "Tap to add a reminder or + Log an as-needed dose."
    }

    return UpcomingWidgetState(
      dateSubtitle = today.format(dateFormatter),
      progressPillText = progressText,
      visibleItems = visible,
      overflowCount = overflow,
      emptyTitle = emptyTitle,
      emptySubtitle = emptySubtitle,
    )
  }

  fun maxRowsForWidgetHeightDp(minHeightDp: Int): Int = when {
    minHeightDp < 155 -> 2
    minHeightDp < 230 -> 3
    else -> 4
  }
}
