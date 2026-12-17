package com.mednotice.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.repository.MedNoticeRepository
import com.mednotice.app.domain.CalendarMonthCell
import com.mednotice.app.domain.CalendarMonthStats
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.HistoryCalendarCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class HistoryViewMode {
  CALENDAR,
  LIST,
}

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
  val viewMode: HistoryViewMode = HistoryViewMode.CALENDAR,
  val isFilterExpanded: Boolean = true,
  val searchQuery: String = "",
  val selectedMedicationFilter: String? = null,
  val medicationFilterOptions: List<String> = emptyList(),
  val lastTakenSummaries: List<LastTakenSummary> = emptyList(),
  val displayedMonth: YearMonth = YearMonth.now(),
  val displayedMonthLabel: String = "",
  val selectedDate: LocalDate = LocalDate.now(),
  val selectedDateHeader: String = "",
  val isTodaySelected: Boolean = true,
  val isCurrentMonthDisplayed: Boolean = true,
  val calendarCells: List<CalendarMonthCell> = emptyList(),
  val monthStats: CalendarMonthStats = CalendarMonthStats(),
  val selectedDayLogs: List<DoseLogEntity> = emptyList(),
  val latestMatchingDate: LocalDate? = null,
  val filteredTotalCount: Int = 0,
  val totalLoggedDays: Int = 0,
  val dayGroups: List<DayLogGroup> = emptyList(),
  val allMedications: List<MedicationWithSchedules> = emptyList(),
  val allLogs: List<DoseLogEntity> = emptyList(),
)

private data class HistoryControlsState(
  val viewMode: HistoryViewMode = HistoryViewMode.CALENDAR,
  val isFilterExpanded: Boolean = true,
  val searchQuery: String = "",
  val selectedMedicationFilter: String? = null,
  val displayedMonth: YearMonth = YearMonth.now(),
  val selectedDate: LocalDate = LocalDate.now(),
)

class HistoryViewModel(
  private val repository: MedNoticeRepository,
  initialFilterExpanded: Boolean = true,
  private val onPersistFilterExpanded: (Boolean) -> Unit = {},
) : ViewModel() {

  private val controlsFlow = MutableStateFlow(
    HistoryControlsState(isFilterExpanded = initialFilterExpanded)
  )
  private val dayHeaderFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
  private val shortDayFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
  private val monthTitleFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

  val uiState: StateFlow<HistoryUiState> = combine(
    repository.observeAllMedicationsWithSchedules(),
    repository.observeAllDoseLogs(),
    controlsFlow,
  ) { meds, logs, controls ->
    val nowMillis = System.currentTimeMillis()
    val zoneId = ZoneId.systemDefault()
    val today = LocalDate.now(zoneId)
    val currentMonth = YearMonth.from(today)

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

    val trimmedQuery = controls.searchQuery.trim().lowercase(Locale.getDefault())
    val medFilter = controls.selectedMedicationFilter
    val filteredLogs = logs.filter { log ->
      val matchesMed = medFilter == null || log.medicationName.equals(medFilter, ignoreCase = true)
      val matchesQuery = trimmedQuery.isEmpty() ||
        log.medicationName.lowercase(Locale.getDefault()).contains(trimmedQuery) ||
        log.dosage.lowercase(Locale.getDefault()).contains(trimmedQuery) ||
        log.notes.lowercase(Locale.getDefault()).contains(trimmedQuery) ||
        (log.injectionSite?.lowercase(Locale.getDefault())?.contains(trimmedQuery) == true)
      matchesMed && matchesQuery
    }

    val logsByDate = filteredLogs.groupBy { log ->
      Instant.ofEpochMilli(log.takenAtMillis).atZone(zoneId).toLocalDate()
    }

    val totalLoggedDays = logs
      .map { Instant.ofEpochMilli(it.takenAtMillis).atZone(zoneId).toLocalDate() }
      .distinct()
      .size

    val grouped = logsByDate.entries
      .sortedByDescending { it.key }
      .map { (date, dayLogs) ->
        DayLogGroup(
          dateKey = date.toString(),
          dayHeader = formatDayHeader(date, today),
          logs = dayLogs.sortedByDescending { it.takenAtMillis },
        )
      }

    val activityByDate = HistoryCalendarCalculator.summarizeByDate(filteredLogs, zoneId)
    val calendarCells = HistoryCalendarCalculator.buildMonthGrid(
      month = controls.displayedMonth,
      selectedDate = controls.selectedDate,
      today = today,
      activityByDate = activityByDate,
    )
    val monthStats = HistoryCalendarCalculator.computeMonthStats(
      month = controls.displayedMonth,
      activityByDate = activityByDate,
    )

    val selectedDayLogs = logsByDate[controls.selectedDate]
      ?.sortedByDescending { it.takenAtMillis }
      .orEmpty()

    val latestMatchingDate = logsByDate.keys.maxOrNull()

    HistoryUiState(
      isLoading = false,
      viewMode = controls.viewMode,
      isFilterExpanded = controls.isFilterExpanded,
      searchQuery = controls.searchQuery,
      selectedMedicationFilter = medFilter,
      medicationFilterOptions = distinctNames,
      lastTakenSummaries = lastTakenList,
      displayedMonth = controls.displayedMonth,
      displayedMonthLabel = controls.displayedMonth.format(monthTitleFormatter),
      selectedDate = controls.selectedDate,
      selectedDateHeader = formatSelectedDateHeader(controls.selectedDate, today),
      isTodaySelected = controls.selectedDate == today,
      isCurrentMonthDisplayed = controls.displayedMonth == currentMonth,
      calendarCells = calendarCells,
      monthStats = monthStats,
      selectedDayLogs = selectedDayLogs,
      latestMatchingDate = latestMatchingDate,
      filteredTotalCount = filteredLogs.size,
      totalLoggedDays = totalLoggedDays,
      dayGroups = grouped,
      allMedications = meds,
      allLogs = logs,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000L),
    initialValue = HistoryUiState(),
  )

  fun setViewMode(mode: HistoryViewMode) {
    controlsFlow.update { it.copy(viewMode = mode) }
  }

  fun toggleFilterExpanded() {
    val next = !controlsFlow.value.isFilterExpanded
    controlsFlow.update { it.copy(isFilterExpanded = next) }
    onPersistFilterExpanded(next)
  }

  fun setSearchQuery(query: String) {
    controlsFlow.update { it.copy(searchQuery = query) }
  }

  fun selectMedicationFilter(name: String?) {
    val nextFilter = if (controlsFlow.value.selectedMedicationFilter == name) null else name
    val targetDate = if (nextFilter != null) {
      val zoneId = ZoneId.systemDefault()
      uiState.value.allLogs
        .filter { it.medicationName.equals(nextFilter, ignoreCase = true) }
        .maxByOrNull { it.takenAtMillis }
        ?.let { Instant.ofEpochMilli(it.takenAtMillis).atZone(zoneId).toLocalDate() }
    } else {
      null
    }

    controlsFlow.update { state ->
      if (targetDate != null && targetDate != state.selectedDate) {
        state.copy(
          selectedMedicationFilter = nextFilter,
          selectedDate = targetDate,
          displayedMonth = YearMonth.from(targetDate),
        )
      } else {
        state.copy(selectedMedicationFilter = nextFilter)
      }
    }
  }

  fun selectDate(date: LocalDate) {
    controlsFlow.update {
      it.copy(
        selectedDate = date,
        displayedMonth = YearMonth.from(date),
      )
    }
  }

  fun stepMonth(deltaMonths: Long) {
    val today = LocalDate.now()
    controlsFlow.update { state ->
      val nextMonth = state.displayedMonth.plusMonths(deltaMonths)
      val nextSelected = if (nextMonth == YearMonth.from(today)) {
        today
      } else {
        nextMonth.atDay(state.selectedDate.dayOfMonth.coerceAtMost(nextMonth.lengthOfMonth()))
      }
      state.copy(
        displayedMonth = nextMonth,
        selectedDate = nextSelected,
      )
    }
  }

  fun jumpToToday() {
    val today = LocalDate.now()
    controlsFlow.update {
      it.copy(
        displayedMonth = YearMonth.from(today),
        selectedDate = today,
      )
    }
  }

  fun deleteDoseLog(logId: Long) {
    viewModelScope.launch {
      repository.deleteDoseLog(logId)
    }
  }

  private fun formatDayHeader(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(dayHeaderFormatter)
  }

  private fun formatSelectedDateHeader(date: LocalDate, today: LocalDate): String {
    val formatted = date.format(shortDayFormatter)
    return when (date) {
      today -> "Today · $formatted"
      today.minusDays(1) -> "Yesterday · $formatted"
      else -> date.format(dayHeaderFormatter)
    }
  }

  companion object {
    fun factory(
      repository: MedNoticeRepository,
      initialFilterExpanded: Boolean = true,
      onPersistFilterExpanded: (Boolean) -> Unit = {},
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          HistoryViewModel(
            repository = repository,
            initialFilterExpanded = initialFilterExpanded,
            onPersistFilterExpanded = onPersistFilterExpanded,
          ) as T
      }
  }
}
