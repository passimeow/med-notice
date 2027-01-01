package com.mednotice.app.ui.medications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.data.repository.MedNoticeRepository
import com.mednotice.app.domain.InjectionArea
import com.mednotice.app.domain.InjectionSide
import com.mednotice.app.domain.InjectionSiteTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek

data class EditableScheduleDraft(
  val tempId: Int,
  val hour: Int,
  val minute: Int,
  val daysOfWeekMask: Int = DaysOfWeekMask.EVERY_DAY,
)

data class AddEditMedicationUiState(
  val medicationId: Long? = null,
  val name: String = "",
  val dosage: String = "",
  val form: MedicationForm = MedicationForm.TABLET,
  val type: MedicationType = MedicationType.SCHEDULED,
  val minIntervalHours: Int? = 6,
  val instructions: String = "",
  val colorTag: Int = 0,
  val isActive: Boolean = true,
  val isArchived: Boolean = false,
  val archivedAtMillis: Long? = null,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val injectionArea: InjectionArea = InjectionArea.ARM,
  val customInjectionArea: String = "",
  val preferredInjectionSide: InjectionSide = InjectionSide.LEFT,
  val rotateInjectionSites: Boolean = true,
  val schedules: List<EditableScheduleDraft> = listOf(
    EditableScheduleDraft(tempId = 1, hour = 8, minute = 0, daysOfWeekMask = DaysOfWeekMask.EVERY_DAY)
  ),
  val isLoaded: Boolean = false,
  val isSaving: Boolean = false,
  val nameError: String? = null,
) {
  val isEditing: Boolean get() = medicationId != null
}

class AddEditMedicationViewModel(
  private val repository: MedNoticeRepository,
  private val editMedicationId: Long?,
  initialType: MedicationType,
) : ViewModel() {

  private var nextTempId = 10

  private val _uiState = MutableStateFlow(
    AddEditMedicationUiState(
      medicationId = editMedicationId,
      type = initialType,
      colorTag = if (initialType == MedicationType.AS_NEEDED) 1 else 0,
      isLoaded = editMedicationId == null,
    )
  )
  val uiState: StateFlow<AddEditMedicationUiState> = _uiState.asStateFlow()

  init {
    if (editMedicationId != null) {
      viewModelScope.launch {
        val loaded = repository.getMedicationWithSchedules(editMedicationId)
        if (loaded != null) {
          val med = loaded.medication
          val drafts = loaded.schedules
            .sortedWith(compareBy({ it.hour }, { it.minute }))
            .mapIndexed { idx, sched ->
              EditableScheduleDraft(
                tempId = idx + 1,
                hour = sched.hour,
                minute = sched.minute,
                daysOfWeekMask = sched.daysOfWeekMask,
              )
            }
            .ifEmpty {
              listOf(EditableScheduleDraft(tempId = 1, hour = 8, minute = 0))
            }
          nextTempId = drafts.size + 10

          val decodedSites = InjectionSiteTracker.decodeSites(med.injectionSitesCsv)
          val primaryParsed = decodedSites.firstOrNull()?.let { InjectionSiteTracker.parseSite(it) }

          _uiState.value = AddEditMedicationUiState(
            medicationId = med.id,
            name = med.name,
            dosage = med.dosage,
            form = med.form,
            type = med.type,
            minIntervalHours = med.minIntervalHours,
            instructions = med.instructions,
            colorTag = med.colorTag,
            isActive = med.isActive,
            isArchived = med.isArchived,
            archivedAtMillis = med.archivedAtMillis,
            createdAtMillis = med.createdAtMillis,
            injectionArea = primaryParsed?.area ?: InjectionArea.ARM,
            customInjectionArea = primaryParsed?.customAreaName.orEmpty(),
            preferredInjectionSide = primaryParsed?.side ?: InjectionSide.LEFT,
            rotateInjectionSites = if (decodedSites.isEmpty()) true else med.rotateInjectionSites,
            schedules = drafts,
            isLoaded = true,
          )
        } else {
          _uiState.update { it.copy(isLoaded = true) }
        }
      }
    }
  }

  fun updateName(value: String) = _uiState.update { it.copy(name = value, nameError = null) }
  fun updateDosage(value: String) = _uiState.update { it.copy(dosage = value) }
  fun updateForm(form: MedicationForm) = _uiState.update { it.copy(form = form) }
  fun updateType(type: MedicationType) = _uiState.update { it.copy(type = type) }
  fun updateMinInterval(hours: Int?) = _uiState.update { it.copy(minIntervalHours = hours) }
  fun updateInstructions(value: String) = _uiState.update { it.copy(instructions = value) }
  fun updateColorTag(index: Int) = _uiState.update { it.copy(colorTag = index) }

  fun updateInjectionArea(area: InjectionArea) {
    _uiState.update { state ->
      val adjustedSide = if (area != InjectionArea.OTHER && state.preferredInjectionSide == InjectionSide.NONE) {
        InjectionSide.LEFT
      } else {
        state.preferredInjectionSide
      }
      state.copy(injectionArea = area, preferredInjectionSide = adjustedSide)
    }
  }

  fun updateCustomInjectionArea(value: String) {
    _uiState.update { it.copy(customInjectionArea = value) }
  }

  fun updatePreferredInjectionSide(side: InjectionSide) {
    _uiState.update { state ->
      val rotate = if (side == InjectionSide.NONE) false else state.rotateInjectionSites
      state.copy(preferredInjectionSide = side, rotateInjectionSites = rotate)
    }
  }

  fun updateRotateInjectionSites(rotate: Boolean) {
    _uiState.update { state ->
      val adjustedSide = if (rotate && state.preferredInjectionSide == InjectionSide.NONE) {
        InjectionSide.LEFT
      } else {
        state.preferredInjectionSide
      }
      state.copy(rotateInjectionSites = rotate, preferredInjectionSide = adjustedSide)
    }
  }

  fun addScheduleTime() {
    _uiState.update { state ->
      val lastHour = state.schedules.lastOrNull()?.hour ?: 8
      val nextHour = (lastHour + 12) % 24
      val draft = EditableScheduleDraft(
        tempId = ++nextTempId,
        hour = nextHour,
        minute = 0,
        daysOfWeekMask = state.schedules.lastOrNull()?.daysOfWeekMask ?: DaysOfWeekMask.EVERY_DAY,
      )
      state.copy(schedules = state.schedules + draft)
    }
  }

  fun removeScheduleTime(tempId: Int) {
    _uiState.update { state ->
      if (state.schedules.size <= 1) state
      else state.copy(schedules = state.schedules.filterNot { it.tempId == tempId })
    }
  }

  fun updateScheduleTime(tempId: Int, hour: Int, minute: Int) {
    _uiState.update { state ->
      state.copy(
        schedules = state.schedules.map {
          if (it.tempId == tempId) it.copy(hour = hour, minute = minute) else it
        }
      )
    }
  }

  fun toggleScheduleDay(tempId: Int, day: DayOfWeek) {
    _uiState.update { state ->
      state.copy(
        schedules = state.schedules.map {
          if (it.tempId == tempId) {
            it.copy(daysOfWeekMask = DaysOfWeekMask.toggle(it.daysOfWeekMask, day))
          } else {
            it
          }
        }
      )
    }
  }

  fun setScheduleDaysMask(tempId: Int, mask: Int) {
    _uiState.update { state ->
      state.copy(
        schedules = state.schedules.map {
          if (it.tempId == tempId) it.copy(daysOfWeekMask = mask) else it
        }
      )
    }
  }

  fun save(onSaved: () -> Unit) {
    val state = _uiState.value
    val cleanName = state.name.trim()
    if (cleanName.isEmpty()) {
      _uiState.update { it.copy(nameError = "Please enter a medication name") }
      return
    }
    _uiState.update { it.copy(isSaving = true) }
    viewModelScope.launch {
      val isInjectable = state.form == MedicationForm.INJECTION
      val builtSites = if (isInjectable) {
        InjectionSiteTracker.buildSitesForArea(
          area = state.injectionArea,
          customAreaName = state.customInjectionArea,
          rotateSides = state.rotateInjectionSites,
          preferredSide = state.preferredInjectionSide,
        )
      } else {
        emptyList()
      }
      val encodedSites = InjectionSiteTracker.encodeSites(builtSites)
      val med = MedicationEntity(
        id = state.medicationId ?: 0L,
        name = cleanName,
        dosage = state.dosage.trim(),
        form = state.form,
        type = state.type,
        minIntervalHours = if (state.type == MedicationType.AS_NEEDED) state.minIntervalHours else null,
        instructions = state.instructions.trim(),
        colorTag = state.colorTag,
        isActive = if (state.isArchived) false else state.isActive,
        createdAtMillis = state.createdAtMillis,
        injectionSitesCsv = encodedSites,
        rotateInjectionSites = isInjectable && state.rotateInjectionSites && builtSites.size > 1,
        isArchived = state.isArchived,
        archivedAtMillis = state.archivedAtMillis,
      )
      val schedules = if (state.type == MedicationType.SCHEDULED) {
        state.schedules.map { draft ->
          ScheduleEntity(
            medicationId = med.id,
            hour = draft.hour,
            minute = draft.minute,
            daysOfWeekMask = draft.daysOfWeekMask,
            isEnabled = true,
          )
        }
      } else {
        emptyList()
      }
      repository.saveMedicationWithSchedules(med, schedules)
      _uiState.update { it.copy(isSaving = false) }
      onSaved()
    }
  }

  fun archive(onArchived: (wasActive: Boolean) -> Unit) {
    val id = _uiState.value.medicationId ?: return
    viewModelScope.launch {
      val wasActive = repository.archiveMedication(id)
      onArchived(wasActive)
    }
  }

  fun unarchive(onRestored: () -> Unit) {
    val id = _uiState.value.medicationId ?: return
    viewModelScope.launch {
      repository.unarchiveMedication(id, restoreActive = true)
      onRestored()
    }
  }

  fun delete(onDeleted: () -> Unit) {
    val id = _uiState.value.medicationId ?: return
    viewModelScope.launch {
      repository.deleteMedication(id)
      onDeleted()
    }
  }

  companion object {
    fun factory(
      repository: MedNoticeRepository,
      editMedicationId: Long?,
      initialType: MedicationType,
    ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T =
        AddEditMedicationViewModel(repository, editMedicationId, initialType) as T
    }
  }
}
