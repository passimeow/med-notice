package com.mednotice.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.repository.MedNoticeRepository
import com.mednotice.app.domain.DoseIntervalCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LastTakenSummary(
  val medicationName: String,
  val dosage: String,
  val takenAtMillis: Long,
  val elapsedLabel: String,
  val clockLabel: String,
  val lastInjectionSite: String? = null,
)

data class DayLogGroup(
  val dateKey: String,
  val dayHeader: String,
  val logs: List<DoseLogEntity>,
)

data class HistoryUiState(
  val isLoading: Boolean = true,
  val searchQuery: String = "",
  val selectedMedicationFilter: String? = null,
  val medicationFilterOptions: List<String> = emptyList(),
  val lastTakenSummaries: List<LastTakenSummary> = emptyList(),
  val dayGroups: List<DayLogGroup> = emptyList(),
  val allMedications: List<MedicationWithSchedules> = emptyList(),
  val allLogs: List<DoseLogEntity> = emptyList(),
)

class HistoryViewModel(
  private val repository: MedNoticeRepository,
) : ViewModel() {

  private val searchQueryFlow = MutableStateFlow("")
  private val selectedMedFilterFlow = MutableStateFlow<String?>(null)
  private val dayHeaderFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())

  val uiState: StateFlow<HistoryUiState> = combine(
    repository.observeAllMedicationsWithSchedules(),
    repository.observeAllDoseLogs(),
    searchQueryFlow,
    selectedMedFilterFlow,
  ) { meds, logs, query, medFilter ->
    val nowMillis = System.currentTimeMillis()
    val zoneId = ZoneId.systemDefault()
    val today = LocalDate.now(zoneId)

    val distinctNames = logs.map { it.medicationName }.distinct().sorted()

    val lastTakenList = logs
      .filter { it.status == DoseStatus.TAKEN }
      .groupBy { it.medicationName.lowercase(Locale.getDefault()) }
      .values
      .mapNotNull { group -> group.maxByOrNull { it.takenAtMillis } }
      .sortedByDescending { it.takenAtMillis }
      .map { log ->
        LastTakenSummary(
          medicationName = log.medicationName,
          dosage = log.dosage,
          takenAtMillis = log.takenAtMillis,
          elapsedLabel = DoseIntervalCalculator.formatRelativeElapsed(log.takenAtMillis, nowMillis, zoneId),
          clockLabel = DoseIntervalCalculator.formatClockOrDateTime(log.takenAtMillis, nowMillis, zoneId),
          lastInjectionSite = log.injectionSite?.takeIf { it.isNotBlank() },
        )
      }

    val trimmedQuery = query.trim().lowercase(Locale.getDefault())
    val filteredLogs = logs.filter { log ->
      val matchesMed = medFilter == null || log.medicationName.equals(medFilter, ignoreCase = true)
      val matchesQuery = trimmedQuery.isEmpty() ||
        log.medicationName.lowercase(Locale.getDefault()).contains(trimmedQuery) ||
        log.dosage.lowercase(Locale.getDefault()).contains(trimmedQuery) ||
        log.notes.lowercase(Locale.getDefault()).contains(trimmedQuery) ||
        (log.injectionSite?.lowercase(Locale.getDefault())?.contains(trimmedQuery) == true)
      matchesMed && matchesQuery
    }

    val grouped = filteredLogs
      .groupBy { log ->
        Instant.ofEpochMilli(log.takenAtMillis).atZone(zoneId).toLocalDate()
      }
      .entries
      .sortedByDescending { it.key }
      .map { (date, dayLogs) ->
        val header = when (date) {
          today -> "Today"
          today.minusDays(1) -> "Yesterday"
          else -> date.format(dayHeaderFormatter)
        }
        DayLogGroup(
          dateKey = date.toString(),
          dayHeader = header,
          logs = dayLogs.sortedByDescending { it.takenAtMillis },
        )
      }

    HistoryUiState(
      isLoading = false,
      searchQuery = query,
      selectedMedicationFilter = medFilter,
      medicationFilterOptions = distinctNames,
      lastTakenSummaries = lastTakenList,
      dayGroups = grouped,
      allMedications = meds,
      allLogs = logs,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000L),
    initialValue = HistoryUiState(),
  )

  fun setSearchQuery(query: String) {
    searchQueryFlow.value = query
  }

  fun selectMedicationFilter(name: String?) {
    selectedMedFilterFlow.value = if (selectedMedFilterFlow.value == name) null else name
  }

  fun deleteDoseLog(logId: Long) {
    viewModelScope.launch {
      repository.deleteDoseLog(logId)
    }
  }

  companion object {
    fun factory(repository: MedNoticeRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          HistoryViewModel(repository) as T
      }
  }
}
