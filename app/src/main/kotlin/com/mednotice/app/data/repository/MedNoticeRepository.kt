package com.mednotice.app.data.repository

import androidx.room.withTransaction
import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedNoticeDao
import com.mednotice.app.data.local.MedNoticeDatabase
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.MedicationWithSchedules
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.domain.InjectionRotationInfo
import com.mednotice.app.domain.InjectionSide
import com.mednotice.app.domain.InjectionSiteTracker
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

class MedNoticeRepository(
  private val database: MedNoticeDatabase,
  private val dao: MedNoticeDao,
  private val reminderScheduler: ReminderScheduler,
) {
  fun observeAllMedicationsWithSchedules(): Flow<List<MedicationWithSchedules>> =
    dao.observeAllMedicationsWithSchedules()

  fun observeActiveMedicationsWithSchedules(): Flow<List<MedicationWithSchedules>> =
    dao.observeActiveMedicationsWithSchedules()

  fun observeAllDoseLogs(): Flow<List<DoseLogEntity>> = dao.observeAllDoseLogs()

  suspend fun getMedicationWithSchedules(id: Long): MedicationWithSchedules? =
    dao.getMedicationWithSchedulesById(id)

  suspend fun getMedicationById(id: Long): MedicationEntity? = dao.getMedicationById(id)

  suspend fun getScheduleById(scheduleId: Long): ScheduleEntity? = dao.getScheduleById(scheduleId)

  suspend fun getDoseLogForScheduleOnDate(scheduleId: Long, dateKey: String): DoseLogEntity? =
    dao.getDoseLogForScheduleOnDate(scheduleId, dateKey)

  suspend fun getInjectionRotationInfo(medication: MedicationEntity): InjectionRotationInfo? {
    val allLogs = dao.getAllDoseLogs()
    return InjectionSiteTracker.computeRotationInfo(medication, allLogs)
  }

  suspend fun saveMedicationWithSchedules(
    medication: MedicationEntity,
    schedules: List<ScheduleEntity>,
  ): Long {
    val oldSchedules = if (medication.id > 0L) {
      dao.getSchedulesForMedication(medication.id)
    } else {
      emptyList()
    }

    val (savedMedication, savedSchedules) = database.withTransaction {
      val medId = if (medication.id > 0L) {
        dao.updateMedication(medication)
        medication.id
      } else {
        dao.insertMedication(medication)
      }
      val persistedMed = medication.copy(id = medId)
      dao.deleteSchedulesForMedication(medId)

      val newSchedules = if (persistedMed.type == MedicationType.SCHEDULED && schedules.isNotEmpty()) {
        val toInsert = schedules.map { it.copy(id = 0L, medicationId = medId) }
        val ids = dao.insertSchedules(toInsert)
        toInsert.zip(ids) { schedule, id -> schedule.copy(id = id) }
      } else {
        emptyList()
      }
      persistedMed to newSchedules
    }

    oldSchedules.forEach { reminderScheduler.cancelSchedule(it.id) }
    if (savedMedication.isActive && savedMedication.type == MedicationType.SCHEDULED) {
      savedSchedules.forEach { reminderScheduler.scheduleNextOccurrence(savedMedication, it) }
    }
    return savedMedication.id
  }

  suspend fun setMedicationActive(medicationId: Long, isActive: Boolean) {
    val item = dao.getMedicationWithSchedulesById(medicationId) ?: return
    val updated = item.medication.copy(isActive = isActive)
    dao.updateMedication(updated)
    if (isActive && updated.type == MedicationType.SCHEDULED) {
      item.schedules.forEach { reminderScheduler.scheduleNextOccurrence(updated, it) }
    } else {
      item.schedules.forEach { reminderScheduler.cancelSchedule(it.id) }
    }
  }

  suspend fun deleteMedication(medicationId: Long) {
    val oldSchedules = dao.getSchedulesForMedication(medicationId)
    oldSchedules.forEach { reminderScheduler.cancelSchedule(it.id) }
    dao.deleteMedicationById(medicationId)
  }

  suspend fun markScheduledDose(
    medicationId: Long,
    scheduleId: Long,
    medicationName: String,
    dosage: String,
    status: DoseStatus,
    dateKey: String = ScheduleCalculator.dateKey(LocalDate.now()),
    scheduledTimeMillis: Long? = null,
    takenAtMillis: Long = System.currentTimeMillis(),
    notes: String = "",
    injectionSite: String? = null,
  ): Long {
    val resolvedName = medicationName.ifBlank { dao.getMedicationById(medicationId)?.name ?: "Medication" }
    val resolvedDosage = dosage.ifBlank { dao.getMedicationById(medicationId)?.dosage.orEmpty() }
    val cleanSite = injectionSite?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedScheduledMillis = scheduledTimeMillis ?: dao.getScheduleById(scheduleId)?.let { sched ->
      LocalDate.parse(dateKey)
        .atTime(sched.hour, sched.minute)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    }

    val existing = dao.getDoseLogForScheduleOnDate(scheduleId, dateKey)
    val logId = if (existing != null) {
      dao.updateDoseLog(
        existing.copy(
          medicationName = resolvedName,
          dosage = resolvedDosage,
          status = status,
          takenAtMillis = takenAtMillis,
          notes = notes,
          injectionSite = cleanSite,
        )
      )
      existing.id
    } else {
      dao.insertDoseLog(
        DoseLogEntity(
          medicationId = medicationId,
          scheduleId = scheduleId,
          medicationName = resolvedName,
          dosage = resolvedDosage,
          status = status,
          logSource = DoseSource.SCHEDULED,
          scheduledDateKey = dateKey,
          scheduledTimeMillis = resolvedScheduledMillis,
          takenAtMillis = takenAtMillis,
          notes = notes,
          injectionSite = cleanSite,
        )
      )
    }
    reminderScheduler.cancelAllFollowUps(scheduleId)
    if (status == DoseStatus.TAKEN && !cleanSite.isNullOrBlank()) {
      persistSelectedInjectionAreaIfChanged(medicationId, cleanSite)
    }
    return logId
  }

  suspend fun undoScheduledDose(scheduleId: Long, dateKey: String) {
    dao.deleteDoseLogForScheduleOnDate(scheduleId, dateKey)
  }

  suspend fun logAsNeededDose(
    medication: MedicationEntity,
    dosageOverride: String? = null,
    takenAtMillis: Long = System.currentTimeMillis(),
    notes: String = "",
    injectionSite: String? = null,
  ): Long {
    val cleanSite = injectionSite?.trim()?.takeIf { it.isNotEmpty() }
    val logId = dao.insertDoseLog(
      DoseLogEntity(
        medicationId = medication.id,
        scheduleId = null,
        medicationName = medication.name,
        dosage = dosageOverride?.takeIf { it.isNotBlank() } ?: medication.dosage,
        status = DoseStatus.TAKEN,
        logSource = DoseSource.AS_NEEDED,
        takenAtMillis = takenAtMillis,
        notes = notes.trim(),
        injectionSite = cleanSite,
      )
    )
    if (!cleanSite.isNullOrBlank() && medication.form == MedicationForm.INJECTION) {
      persistSelectedInjectionAreaIfChanged(medication.id, cleanSite)
    }
    return logId
  }

  private suspend fun persistSelectedInjectionAreaIfChanged(medicationId: Long, loggedSite: String) {
    val med = dao.getMedicationById(medicationId) ?: return
    if (med.form != MedicationForm.INJECTION) return

    val loggedParsed = InjectionSiteTracker.parseSite(loggedSite)
    val existingSites = InjectionSiteTracker.decodeSites(med.injectionSitesCsv)
    val existingParsed = existingSites.map { InjectionSiteTracker.parseSite(it) }

    // Keep multi-area custom rotations intact if the logged site is already one of their configured sites
    if (existingSites.any { it.equals(loggedSite, ignoreCase = true) }) return

    val sameSingleArea = existingParsed.isNotEmpty() &&
      existingParsed.all { InjectionSiteTracker.isSameArea(it, loggedParsed.area, loggedParsed.customAreaName) }
    if (sameSingleArea && existingSites.isNotEmpty()) return

    val shouldRotate = if (existingSites.isEmpty()) {
      loggedParsed.side != InjectionSide.NONE
    } else {
      med.rotateInjectionSites && loggedParsed.side != InjectionSide.NONE
    }
    val preferredSide = if (shouldRotate) {
      InjectionSide.LEFT
    } else {
      loggedParsed.side
    }
    val newSites = InjectionSiteTracker.buildSitesForArea(
      area = loggedParsed.area,
      customAreaName = loggedParsed.customAreaName,
      rotateSides = shouldRotate,
      preferredSide = preferredSide,
    )
    if (newSites.isNotEmpty()) {
      dao.updateMedication(
        med.copy(
          injectionSitesCsv = InjectionSiteTracker.encodeSites(newSites),
          rotateInjectionSites = shouldRotate && newSites.size > 1,
        )
      )
    }
  }

  suspend fun logAdHocManualDose(
    medicationName: String,
    dosage: String,
    takenAtMillis: Long = System.currentTimeMillis(),
    notes: String = "",
    alsoSaveAsNeeded: Boolean = false,
    minIntervalHours: Int? = null,
    injectionSite: String? = null,
  ): Long {
    val cleanName = medicationName.trim()
    val cleanDosage = dosage.trim()
    val cleanSite = injectionSite?.trim()?.takeIf { it.isNotEmpty() }
    val savedMedId = if (alsoSaveAsNeeded && cleanName.isNotEmpty()) {
      dao.insertMedication(
        MedicationEntity(
          name = cleanName,
          dosage = cleanDosage,
          type = MedicationType.AS_NEEDED,
          minIntervalHours = minIntervalHours,
          colorTag = 1,
        )
      )
    } else {
      null
    }
    return dao.insertDoseLog(
      DoseLogEntity(
        medicationId = savedMedId,
        scheduleId = null,
        medicationName = cleanName,
        dosage = cleanDosage,
        status = DoseStatus.TAKEN,
        logSource = if (savedMedId != null) DoseSource.AS_NEEDED else DoseSource.MANUAL_ADHOC,
        takenAtMillis = takenAtMillis,
        notes = notes.trim(),
        injectionSite = cleanSite,
      )
    )
  }

  suspend fun logDose(log: DoseLogEntity): Long = dao.insertDoseLog(log)

  suspend fun deleteDoseLog(logId: Long) = dao.deleteDoseLogById(logId)

  suspend fun rescheduleAllActiveReminders() {
    val active = dao.getAllActiveMedicationsWithSchedules()
    reminderScheduler.rescheduleAll(active)
  }
}
