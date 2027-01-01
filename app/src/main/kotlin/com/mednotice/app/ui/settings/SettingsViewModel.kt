package com.mednotice.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.data.repository.MedNoticeRepository
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ScheduleCalculator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ArchivedMedicationItem(
  val medWithSchedules: MedicationWithSchedules,
  val scheduleSummary: String,
  val lastTakenSummary: String,
  val injectionSiteSummary: String? = null,
  val totalDoseLogsCount: Int = 0,
  val archivedDateLabel: String = "Archived",
)

data class SettingsUiState(
  val isLoading: Boolean = true,
  val totalMedicationsCount: Int = 0,
  val activeMedicationsCount: Int = 0,
  val pausedMedicationsCount: Int = 0,
  val archivedMedications: List<ArchivedMedicationItem> = emptyList(),
  val totalDoseLogsCount: Int = 0,
) {
  val archivedCount: Int get() = archivedMedications.size
}

class SettingsViewModel(
  private val repository: MedNoticeRepository,
) : ViewModel() {

  private val archivedDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

  val uiState: StateFlow<SettingsUiState> = combine(
    repository.observeAllMedicationsWithSchedules(),
    repository.observeAllDoseLogs(),
  ) { meds, logs ->
    val nowMillis = System.currentTimeMillis()
    val zoneId = ZoneId.systemDefault()

    val activeCount = meds.count { !it.medication.isArchived && it.medication.isActive }
    val pausedCount = meds.count { !it.medication.isArchived && !it.medication.isActive }

    val archivedItems = meds
      .filter { it.medication.isArchived }
      .sortedWith(
        compareByDescending<MedicationWithSchedules> { it.medication.archivedAtMillis ?: 0L }
          .thenBy { it.medication.name.lowercase(Locale.getDefault()) }
      )
      .map { item ->
        val med = item.medication
        val scheduleSummary = when (med.type) {
          MedicationType.SCHEDULED -> {
            val sorted = item.schedules.sortedWith(compareBy({ it.hour }, { it.minute }))
            if (sorted.isEmpty()) {
              "No reminder times"
            } else {
              val times = sorted.joinToString(", ") { ScheduleCalculator.formatTime(it.hour, it.minute) }
              val masks = sorted.map { it.daysOfWeekMask }.distinct()
              val daysLabel = if (masks.size == 1) DaysOfWeekMask.formatSummary(masks.first()) else "Custom days"
              "$daysLabel · $times"
            }
          }
          MedicationType.AS_NEEDED -> {
            val interval = med.minIntervalHours?.takeIf { it > 0 }?.let { "Min ${it}h interval" } ?: "No minimum interval"
            "As needed · $interval"
          }
        }

        val logsForMed = logs.filter { it.medicationId == med.id }
        val lastTaken = logsForMed
          .filter { it.status == DoseStatus.TAKEN }
          .maxByOrNull { it.takenAtMillis }
        val lastTakenSummary = if (lastTaken != null) {
          val elapsed = DoseIntervalCalculator.formatRelativeElapsed(lastTaken.takenAtMillis, nowMillis, zoneId)
          val clock = DoseIntervalCalculator.formatClockOrDateTime(lastTaken.takenAtMillis, nowMillis, zoneId)
          if (elapsed.startsWith("Yesterday") || elapsed == clock) {
            "Last taken $elapsed"
          } else {
            "Last taken $elapsed ($clock)"
          }
        } else {
          "Not taken yet"
        }

        val rotationInfo = InjectionSiteTracker.computeRotationInfo(med, logs, nowMillis, zoneId)
        val injectionSummary = rotationInfo?.let { info ->
          val config = InjectionSiteTracker.formatConfiguredSummary(info.configuredSites, info.rotateSites)
          val status = info.reminderSummaryText()
          listOfNotNull(config, status).distinct().joinToString(" · ").takeIf { it.isNotBlank() }
        }

        val archivedDateLabel = med.archivedAtMillis?.let { millis ->
          val formatted = Instant.ofEpochMilli(millis).atZone(zoneId).format(archivedDateFormatter)
          "Archived $formatted"
        } ?: "Archived"

        ArchivedMedicationItem(
          medWithSchedules = item,
          scheduleSummary = scheduleSummary,
          lastTakenSummary = lastTakenSummary,
          injectionSiteSummary = injectionSummary,
          totalDoseLogsCount = logsForMed.size,
          archivedDateLabel = archivedDateLabel,
        )
      }

    SettingsUiState(
      isLoading = false,
      totalMedicationsCount = meds.size,
      activeMedicationsCount = activeCount,
      pausedMedicationsCount = pausedCount,
      archivedMedications = archivedItems,
      totalDoseLogsCount = logs.size,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000L),
    initialValue = SettingsUiState(),
  )

  fun restoreMedication(medicationId: Long, onRestored: () -> Unit = {}) {
    viewModelScope.launch {
      repository.unarchiveMedication(medicationId, restoreActive = true)
      onRestored()
    }
  }

  fun deleteArchivedMedication(
    medicationId: Long,
    alsoDeleteDoseLogs: Boolean,
    onDeleted: () -> Unit = {},
  ) {
    viewModelScope.launch {
      repository.deleteMedication(
        medicationId = medicationId,
        alsoDeleteDoseLogs = alsoDeleteDoseLogs,
      )
      onDeleted()
    }
  }

  companion object {
    fun factory(repository: MedNoticeRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          SettingsViewModel(repository) as T
      }
  }
}
