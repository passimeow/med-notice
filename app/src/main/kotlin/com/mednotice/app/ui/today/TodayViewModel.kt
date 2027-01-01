package com.mednotice.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.data.repository.MedNoticeRepository
import com.mednotice.app.domain.AsNeededDoseStatus
import com.mednotice.app.domain.DoseIntervalCalculator
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.SampleDataSeeder
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.domain.ScheduledDoseState
import com.mednotice.app.domain.TodayScheduledDose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TodayUiState(
  val isLoading: Boolean = true,
  val dateSubtitle: String = "",
  val scheduledDoses: List<TodayScheduledDose> = emptyList(),
  val takenScheduledCount: Int = 0,
  val totalScheduledCount: Int = 0,
  val asNeededStatuses: List<AsNeededDoseStatus> = emptyList(),
  val allAsNeededStatuses: List<AsNeededDoseStatus> = emptyList(),
  val todayManualLogs: List<DoseLogEntity> = emptyList(),
  val activeMedications: List<MedicationEntity> = emptyList(),
  val injectionRotationByMedId: Map<Long, InjectionRotationInfo> = emptyMap(),
  val hasAnyMedications: Boolean = false,
)

class TodayViewModel(
  private val repository: MedNoticeRepository,
) : ViewModel() {

  private val dateFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())

  private val minuteTicker = flow {
    while (true) {
      emit(ZonedDateTime.now())
      delay(60_000L)
    }
  }

  val uiState: StateFlow<TodayUiState> = combine(
    repository.observeAllMedicationsWithSchedules(),
    repository.observeAllDoseLogs(),
    repository.observePrnReminders(),
    minuteTicker,
  ) { medsWithSchedules, allLogs, prnReminders, now ->
    val today = now.toLocalDate()
    val nowMillis = now.toInstant().toEpochMilli()
    val zoneId = now.zone

    val scheduled = ScheduleCalculator.buildTodayDoses(medsWithSchedules, allLogs, now)
    val takenCount = scheduled.count { it.state == ScheduledDoseState.TAKEN }

    val activeMeds = medsWithSchedules.map { it.medication }.filter { it.isActive && !it.isArchived }
    val allPrnStatuses = activeMeds
      .filter { it.type == MedicationType.AS_NEEDED }
      .map { med ->
        DoseIntervalCalculator.computeAsNeededStatus(
          medication = med,
          allLogs = allLogs,
          nowMillis = nowMillis,
          zoneId = zoneId,
          activeReminderAtMillis = prnReminders[med.id]?.triggerAtMillis,
        )
      }
    val visibleTodayPrn = allPrnStatuses
      .filter { it.shouldShowOnToday }
      .sortedWith(
        compareByDescending<AsNeededDoseStatus> { it.isReminderDue }
          .thenByDescending { it.hasActiveReminder }
          .thenBy { it.activeReminderAtMillis ?: it.nextSafeAtMillis ?: Long.MAX_VALUE }
      )

    val todayManual = allLogs.filter { log ->
      val logDate = Instant.ofEpochMilli(log.takenAtMillis).atZone(zoneId).toLocalDate()
      logDate == today && log.logSource != DoseSource.SCHEDULED
    }

    val rotationByMedId = activeMeds
      .mapNotNull { med ->
        InjectionSiteTracker.computeRotationInfo(med, allLogs, nowMillis, zoneId)?.let { med.id to it }
      }
      .toMap()

    TodayUiState(
      isLoading = false,
      dateSubtitle = today.format(dateFormatter),
      scheduledDoses = scheduled,
      takenScheduledCount = takenCount,
      totalScheduledCount = scheduled.size,
      asNeededStatuses = visibleTodayPrn,
      allAsNeededStatuses = allPrnStatuses,
      todayManualLogs = todayManual,
      activeMedications = activeMeds,
      injectionRotationByMedId = rotationByMedId,
      hasAnyMedications = medsWithSchedules.isNotEmpty(),
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000L),
    initialValue = TodayUiState(),
  )

  fun markScheduledDose(
    dose: TodayScheduledDose,
    status: DoseStatus,
    injectionSite: String? = null,
  ) {
    viewModelScope.launch {
      repository.markScheduledDose(
        medicationId = dose.medication.id,
        scheduleId = dose.schedule.id,
        medicationName = dose.medication.name,
        dosage = dose.medication.dosage,
        status = status,
        dateKey = dose.dateKey,
        scheduledTimeMillis = dose.scheduledTimeMillis,
        injectionSite = injectionSite,
      )
    }
  }

  fun markScheduledDoseFromPrompt(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    status: DoseStatus,
    injectionSite: String? = null,
  ) {
    if (medicationId <= 0L || scheduleId <= 0L) return
    viewModelScope.launch {
      repository.markScheduledDose(
        medicationId = medicationId,
        scheduleId = scheduleId,
        medicationName = medicationName,
        dosage = dosage,
        status = status,
        injectionSite = injectionSite,
      )
    }
  }

  fun undoScheduledDose(dose: TodayScheduledDose) {
    viewModelScope.launch {
      repository.undoScheduledDose(dose.schedule.id, dose.dateKey)
    }
  }

  fun quickLogAsNeeded(
    medication: MedicationEntity,
    injectionSite: String? = null,
    onLogged: (Long) -> Unit = {},
  ) {
    viewModelScope.launch {
      val logId = repository.logAsNeededDose(
        medication = medication,
        injectionSite = injectionSite,
      )
      onLogged(logId)
    }
  }

  fun logSavedDoseManual(
    medication: MedicationEntity,
    dosage: String,
    takenAtMillis: Long,
    notes: String,
    injectionSite: String? = null,
    nextReminderAtMillis: Long? = null,
    onLogged: (Long) -> Unit = {},
  ) {
    viewModelScope.launch {
      val logId = repository.logAsNeededDose(
        medication = medication,
        dosageOverride = dosage,
        takenAtMillis = takenAtMillis,
        notes = notes,
        injectionSite = injectionSite,
        nextReminderAtMillis = nextReminderAtMillis,
      )
      onLogged(logId)
    }
  }

  fun logAdHocDose(
    name: String,
    dosage: String,
    takenAtMillis: Long,
    notes: String,
    saveAsNeeded: Boolean,
    minIntervalHours: Int?,
    nextReminderAtMillis: Long? = null,
    onLogged: (Long) -> Unit = {},
  ) {
    viewModelScope.launch {
      val logId = repository.logAdHocManualDose(
        medicationName = name,
        dosage = dosage,
        takenAtMillis = takenAtMillis,
        notes = notes,
        alsoSaveAsNeeded = saveAsNeeded,
        minIntervalHours = minIntervalHours,
        nextReminderAtMillis = nextReminderAtMillis,
      )
      onLogged(logId)
    }
  }

  fun schedulePrnReminder(
    medication: MedicationEntity,
    triggerAtMillis: Long,
  ) {
    viewModelScope.launch {
      repository.schedulePrnReminder(medication, triggerAtMillis)
    }
  }

  fun cancelPrnReminder(medicationId: Long) {
    repository.cancelPrnReminder(medicationId)
  }

  fun takePrnDoseFromPrompt(
    medicationId: Long,
    medicationName: String,
    dosage: String,
    injectionSite: String? = null,
    nextReminderAtMillis: Long? = null,
  ) {
    viewModelScope.launch {
      val med = if (medicationId > 0L) repository.getMedicationById(medicationId) else null
      if (med != null) {
        repository.logAsNeededDose(
          medication = med,
          dosageOverride = dosage.takeIf { it.isNotBlank() },
          injectionSite = injectionSite,
          nextReminderAtMillis = nextReminderAtMillis,
        )
      } else if (medicationName.isNotBlank()) {
        repository.logAdHocManualDose(
          medicationName = medicationName,
          dosage = dosage,
          injectionSite = injectionSite,
          nextReminderAtMillis = nextReminderAtMillis,
        )
      }
    }
  }

  fun deleteDoseLog(logId: Long) {
    viewModelScope.launch {
      repository.deleteDoseLog(logId)
    }
  }

  fun loadSampleData() {
    viewModelScope.launch {
      SampleDataSeeder.seedDemoData(repository)
    }
  }

  companion object {
    fun factory(repository: MedNoticeRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          TodayViewModel(repository) as T
      }
  }
}
