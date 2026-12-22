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

enum class MedFilter(val label: String) {
  ALL("All"),
  SCHEDULED("Scheduled"),
  AS_NEEDED("As Needed"),
}

data class MedicationCardItem(
  val medWithSchedules: MedicationWithSchedules,
  val scheduleSummary: String,
  val lastTakenSummary: String,
  val injectionSiteSummary: String? = null,
  val asNeededStatus: AsNeededDoseStatus? = null,
)

data class MedicationsUiState(
  val isLoading: Boolean = true,
  val filter: MedFilter = MedFilter.ALL,
  val items: List<MedicationCardItem> = emptyList(),
  val totalCount: Int = 0,
)

class MedicationsViewModel(
  private val repository: MedNoticeRepository,
) : ViewModel() {

  private val filterFlow = MutableStateFlow(MedFilter.ALL)

  val uiState: StateFlow<MedicationsUiState> = combine(
    repository.observeAllMedicationsWithSchedules(),
    repository.observeAllDoseLogs(),
    repository.observePrnReminders(),
    filterFlow,
  ) { meds, logs, prnReminders, filter ->
    val nowMillis = System.currentTimeMillis()
    val filtered = meds.filter { item ->
      when (filter) {
        MedFilter.ALL -> true
        MedFilter.SCHEDULED -> item.medication.type == MedicationType.SCHEDULED
        MedFilter.AS_NEEDED -> item.medication.type == MedicationType.AS_NEEDED
      }
    }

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

      val lastLog = logs
        .filter { it.status == DoseStatus.TAKEN && it.medicationId == med.id }
        .maxByOrNull { it.takenAtMillis }
      val lastTakenSummary = if (lastLog != null) {
        val elapsed = DoseIntervalCalculator.formatRelativeElapsed(lastLog.takenAtMillis, nowMillis)
        val clock = DoseIntervalCalculator.formatClockOrDateTime(lastLog.takenAtMillis, nowMillis)
        if (elapsed.startsWith("Yesterday") || elapsed == clock) {
          "Last taken $elapsed"
        } else {
          "Last taken $elapsed ($clock)"
        }
      } else {
        "Not taken yet"
      }

      val rotationInfo = InjectionSiteTracker.computeRotationInfo(med, logs, nowMillis)
      val injectionSiteSummary = rotationInfo?.let { info ->
        val configText = InjectionSiteTracker.formatConfiguredSummary(info.configuredSites, info.rotateSites)
        val statusText = info.reminderSummaryText()
        listOfNotNull(configText, statusText).distinct().joinToString(" · ").takeIf { it.isNotBlank() }
      }

      val asNeededStatus = if (med.type == MedicationType.AS_NEEDED) {
        DoseIntervalCalculator.computeAsNeededStatus(
          medication = med,
          allLogs = logs,
          nowMillis = nowMillis,
          activeReminderAtMillis = prnReminders[med.id]?.triggerAtMillis,
        )
      } else {
        null
      }

      MedicationCardItem(
        medWithSchedules = item,
        scheduleSummary = scheduleSummary,
        lastTakenSummary = lastTakenSummary,
        injectionSiteSummary = injectionSiteSummary,
        asNeededStatus = asNeededStatus,
      )
    }

    MedicationsUiState(
      isLoading = false,
      filter = filter,
      items = cards,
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

  companion object {
    fun factory(repository: MedNoticeRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          MedicationsViewModel(repository) as T
      }
  }
}
