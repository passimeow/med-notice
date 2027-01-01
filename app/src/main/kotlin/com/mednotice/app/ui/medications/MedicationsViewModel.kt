package com.mednotice.app.ui.medications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.data.repository.MedNoticeRepository
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ScheduleCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class MedFilter(val label: String) {
  ACTIVE("Active"),
  PAUSED("Paused"),
  ARCHIVED("Archived"),
}

data class MedicationCardItem(
  val medWithSchedules: MedicationWithSchedules,
  val scheduleSummary: String,
  val lastTakenSummary: String,
  val injectionSiteSummary: String? = null,
  val asNeededStatus: AsNeededDoseStatus? = null,
  val totalTakenDosesCount: Int = 0,
  val archivedDateLabel: String? = null,
)

data class MedicationsUiState(
  val isLoading: Boolean = true,
  val filter: MedFilter = MedFilter.ACTIVE,
  val items: List<MedicationCardItem> = emptyList(),
  val activeCount: Int = 0,
  val pausedCount: Int = 0,
  val archivedCount: Int = 0,
  val totalCount: Int = 0,
) {
  fun countFor(filter: MedFilter): Int = when (filter) {
    MedFilter.ACTIVE -> activeCount
    MedFilter.PAUSED -> pausedCount
    MedFilter.ARCHIVED -> archivedCount
  }
}

class MedicationsViewModel(
  private val repository: MedNoticeRepository,
) : ViewModel() {

  private val filterFlow = MutableStateFlow(MedFilter.ACTIVE)
  private val archivedDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

  val uiState: StateFlow<MedicationsUiState> = combine(
    repository.observeAllMedicationsWithSchedules(),
    repository.observeAllDoseLogs(),
    repository.observePrnReminders(),
    filterFlow,
  ) { meds, logs, prnReminders, filter ->
    val nowMillis = System.currentTimeMillis()
    val zoneId = ZoneId.systemDefault()

    val activeCount = meds.count { !it.medication.isArchived && it.medication.isActive }
    val pausedCount = meds.count { !it.medication.isArchived && !it.medication.isActive }
    val archivedCount = meds.count { it.medication.isArchived }

    val filtered = filterMedications(meds, filter)

    val cards = filtered.map { item ->
      val med = item.medication
      val scheduleSummary = when (med.type) {
        MedicationType.SCHEDULED -> {
          val activeSchedules = item.schedules.sortedWith(compareBy({ it.hour }, { it.minute }))
          if (activeSchedules.isEmpty()) {
            "No reminder times"
          } else {
            val times = activeSchedules.joinToString(", ") { ScheduleCalculator.formatTime(it.hour, it.minute) }
            val distinctMasks = activeSchedules.map { it.daysOfWeekMask }.distinct()
            val daysLabel = if (distinctMasks.size == 1) {
              DaysOfWeekMask.formatSummary(distinctMasks.first())
            } else {
              "Custom days"
            }
            "$daysLabel · $times"
          }
        }
        MedicationType.AS_NEEDED -> {
          val interval = med.minIntervalHours?.takeIf { it > 0 }?.let { "Min ${it}h interval" } ?: "No minimum interval"
          "As needed · $interval"
        }
      }

      val takenLogsForMed = logs.filter { it.status == DoseStatus.TAKEN && it.medicationId == med.id }
      val lastLog = takenLogsForMed.maxByOrNull { it.takenAtMillis }
      val lastTakenSummary = if (lastLog != null) {
        val elapsed = DoseIntervalCalculator.formatRelativeElapsed(lastLog.takenAtMillis, nowMillis, zoneId)
        val clock = DoseIntervalCalculator.formatClockOrDateTime(lastLog.takenAtMillis, nowMillis, zoneId)
        if (elapsed.startsWith("Yesterday") || elapsed == clock) {
          "Last taken $elapsed"
        } else {
          "Last taken $elapsed ($clock)"
        }
      } else {
        "Not taken yet"
      }

      val rotationInfo = InjectionSiteTracker.computeRotationInfo(med, logs, nowMillis, zoneId)
      val injectionSiteSummary = rotationInfo?.let { info ->
        val configText = InjectionSiteTracker.formatConfiguredSummary(info.configuredSites, info.rotateSites)
        val statusText = info.reminderSummaryText()
        listOfNotNull(configText, statusText).distinct().joinToString(" · ").takeIf { it.isNotBlank() }
      }

      val asNeededStatus = if (med.type == MedicationType.AS_NEEDED && !med.isArchived) {
        DoseIntervalCalculator.computeAsNeededStatus(
          medication = med,
          allLogs = logs,
          nowMillis = nowMillis,
          zoneId = zoneId,
          activeReminderAtMillis = prnReminders[med.id]?.triggerAtMillis,
        )
      } else {
        null
      }

      val archivedDateLabel = if (med.isArchived) {
        med.archivedAtMillis?.let { millis ->
          val formatted = Instant.ofEpochMilli(millis).atZone(zoneId).format(archivedDateFormatter)
          "Archived $formatted"
        } ?: "Archived"
      } else {
        null
      }

      MedicationCardItem(
        medWithSchedules = item,
        scheduleSummary = scheduleSummary,
        lastTakenSummary = lastTakenSummary,
        injectionSiteSummary = injectionSiteSummary,
        asNeededStatus = asNeededStatus,
        totalTakenDosesCount = takenLogsForMed.size,
        archivedDateLabel = archivedDateLabel,
      )
    }

    MedicationsUiState(
      isLoading = false,
      filter = filter,
      items = cards,
      activeCount = activeCount,
      pausedCount = pausedCount,
      archivedCount = archivedCount,
      totalCount = meds.size,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000L),
    initialValue = MedicationsUiState(),
  )

  fun setFilter(filter: MedFilter) {
    filterFlow.value = filter
  }

  fun toggleActive(medicationId: Long, isActive: Boolean) {
    viewModelScope.launch {
      repository.setMedicationActive(medicationId, isActive)
    }
  }

  fun archiveMedication(
    medicationId: Long,
    onArchived: (wasActive: Boolean) -> Unit = {},
  ) {
    viewModelScope.launch {
      val wasActive = repository.archiveMedication(medicationId)
      onArchived(wasActive)
    }
  }

  fun unarchiveMedication(
    medicationId: Long,
    restoreActive: Boolean = true,
    onRestored: () -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.unarchiveMedication(medicationId, restoreActive = restoreActive)
      onRestored()
    }
  }

  companion object {
    fun filterMedications(
      meds: List<MedicationWithSchedules>,
      filter: MedFilter,
    ): List<MedicationWithSchedules> = meds.filter { item ->
      val med = item.medication
      when (filter) {
        MedFilter.ACTIVE -> !med.isArchived && med.isActive
        MedFilter.PAUSED -> !med.isArchived && !med.isActive
        MedFilter.ARCHIVED -> med.isArchived
      }
    }

    fun factory(repository: MedNoticeRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          MedicationsViewModel(repository) as T
      }
  }
}
