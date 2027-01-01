package com.mednotice.app.data.repository

import androidx.room.withTransaction
import com.mednotice.app.backup.BackupImportMode
import com.mednotice.app.backup.BackupImportResult
import com.mednotice.app.backup.BackupMergeMatcher
import com.mednotice.app.backup.BackupPreferences
import com.mednotice.app.backup.MedNoticeBackupPayload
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
import com.mednotice.app.domain.PrnReminderRecord
import com.mednotice.app.domain.ScheduleCalculator
import com.mednotice.app.notifications.PrnReminderStore
import com.mednotice.app.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.ZoneId

class MedNoticeRepository(
  private val database: MedNoticeDatabase,
  private val dao: MedNoticeDao,
  private val reminderScheduler: ReminderScheduler,
  private val prnReminderStore: PrnReminderStore,
  private val onDataChanged: () -> Unit = {},
) {
  fun observeAllMedicationsWithSchedules(): Flow<List<MedicationWithSchedules>> =
    dao.observeAllMedicationsWithSchedules()

  fun observeActiveMedicationsWithSchedules(): Flow<List<MedicationWithSchedules>> =
    dao.observeActiveMedicationsWithSchedules()

  fun observeAllDoseLogs(): Flow<List<DoseLogEntity>> = dao.observeAllDoseLogs()

  fun observePrnReminders(): StateFlow<Map<Long, PrnReminderRecord>> = prnReminderStore.reminders

  suspend fun getMedicationWithSchedules(id: Long): MedicationWithSchedules? =
    dao.getMedicationWithSchedulesById(id)

  suspend fun getMedicationById(id: Long): MedicationEntity? = dao.getMedicationById(id)

  suspend fun getScheduleById(scheduleId: Long): ScheduleEntity? = dao.getScheduleById(scheduleId)

  suspend fun getDoseLogForScheduleOnDate(scheduleId: Long, dateKey: String): DoseLogEntity? =
    dao.getDoseLogForScheduleOnDate(scheduleId, dateKey)

  suspend fun getAllActiveMedicationsWithSchedules(): List<MedicationWithSchedules> =
    dao.getAllActiveMedicationsWithSchedules()

  suspend fun getAllDoseLogs(): List<DoseLogEntity> = dao.getAllDoseLogs()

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
    if (savedMedication.isActive && !savedMedication.isArchived && savedMedication.type == MedicationType.SCHEDULED) {
      savedSchedules.forEach { reminderScheduler.scheduleNextOccurrence(savedMedication, it) }
    }
    onDataChanged()
    return savedMedication.id
  }

  suspend fun setMedicationActive(medicationId: Long, isActive: Boolean) {
    val item = dao.getMedicationWithSchedulesById(medicationId) ?: return
    if (item.medication.isArchived) return
    val updated = item.medication.copy(isActive = isActive)
    dao.updateMedication(updated)
    if (isActive && updated.type == MedicationType.SCHEDULED) {
      item.schedules.forEach { reminderScheduler.scheduleNextOccurrence(updated, it) }
    } else {
      item.schedules.forEach { reminderScheduler.cancelSchedule(it.id) }
      if (!isActive) {
        cancelPrnReminder(medicationId)
      }
    }
    onDataChanged()
  }

  /**
   * Archives a medication while retaining all schedules, settings, injection configuration,
   * and dose history (including last dose taken). Cancels all active reminders.
   *
   * @return true if the medication was active before archiving (useful for Undo).
   */
  suspend fun archiveMedication(
    medicationId: Long,
    archivedAtMillis: Long = System.currentTimeMillis(),
  ): Boolean {
    val item = dao.getMedicationWithSchedulesById(medicationId) ?: return false
    val wasActive = item.medication.isActive
    val updated = item.medication.copy(
      isActive = false,
      isArchived = true,
      archivedAtMillis = archivedAtMillis,
    )
    dao.updateMedication(updated)
    item.schedules.forEach { reminderScheduler.cancelSchedule(it.id) }
    cancelPrnReminder(medicationId)
    onDataChanged()
    return wasActive
  }

  /**
   * Restores an archived medication back to Active (default) or Paused, preserving all
   * schedules, injection history, and past dose logs.
   */
  suspend fun unarchiveMedication(
    medicationId: Long,
    restoreActive: Boolean = true,
  ) {
    val item = dao.getMedicationWithSchedulesById(medicationId) ?: return
    val updated = item.medication.copy(
      isActive = restoreActive,
      isArchived = false,
      archivedAtMillis = null,
    )
    dao.updateMedication(updated)
    if (restoreActive && updated.type == MedicationType.SCHEDULED) {
      item.schedules.forEach { reminderScheduler.scheduleNextOccurrence(updated, it) }
    }
    onDataChanged()
  }

  suspend fun deleteMedication(
    medicationId: Long,
    alsoDeleteDoseLogs: Boolean = false,
  ) {
    val oldSchedules = dao.getSchedulesForMedication(medicationId)
    oldSchedules.forEach { reminderScheduler.cancelSchedule(it.id) }
    cancelPrnReminder(medicationId)
    database.withTransaction {
      if (alsoDeleteDoseLogs) {
        dao.deleteDoseLogsForMedication(medicationId)
      }
      dao.deleteMedicationById(medicationId)
    }
    onDataChanged()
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
    onDataChanged()
    return logId
  }

  suspend fun undoScheduledDose(scheduleId: Long, dateKey: String) {
    dao.deleteDoseLogForScheduleOnDate(scheduleId, dateKey)
    onDataChanged()
  }

  suspend fun logAsNeededDose(
    medication: MedicationEntity,
    dosageOverride: String? = null,
    takenAtMillis: Long = System.currentTimeMillis(),
    notes: String = "",
    injectionSite: String? = null,
    nextReminderAtMillis: Long? = null,
  ): Long {
    val cleanSite = injectionSite?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedDosage = dosageOverride?.takeIf { it.isNotBlank() } ?: medication.dosage
    val logId = dao.insertDoseLog(
      DoseLogEntity(
        medicationId = medication.id,
        scheduleId = null,
        medicationName = medication.name,
        dosage = resolvedDosage,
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
    if (nextReminderAtMillis != null && nextReminderAtMillis > System.currentTimeMillis()) {
      schedulePrnReminder(
        medication = medication.copy(dosage = resolvedDosage),
        triggerAtMillis = nextReminderAtMillis,
      )
    } else {
      cancelPrnReminder(medication.id)
    }
    onDataChanged()
    return logId
  }

  suspend fun schedulePrnReminder(
    medication: MedicationEntity,
    triggerAtMillis: Long,
    isSnooze: Boolean = false,
  ) {
    val rotationInfo = getInjectionRotationInfo(medication)
    val record = PrnReminderRecord(
      medicationId = medication.id,
      medicationName = medication.name,
      dosage = medication.dosage,
      triggerAtMillis = triggerAtMillis,
      createdAtMillis = System.currentTimeMillis(),
    )
    prnReminderStore.upsert(record)
    reminderScheduler.schedulePrnReminder(
      medicationId = medication.id,
      medicationName = medication.name,
      dosage = medication.dosage,
      triggerAtMillis = triggerAtMillis,
      isSnooze = isSnooze,
      injectionGuidance = rotationInfo?.reminderSummaryText(),
      suggestedInjectionSite = rotationInfo?.nextRecommendedSite,
    )
    onDataChanged()
  }

  fun snoozePrnReminder(
    medicationId: Long,
    medicationName: String,
    dosage: String,
    snoozeMinutes: Int,
    injectionGuidance: String? = null,
    suggestedInjectionSite: String? = null,
  ) {
    val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
    val record = PrnReminderRecord(
      medicationId = medicationId,
      medicationName = medicationName,
      dosage = dosage,
      triggerAtMillis = triggerAtMillis,
      createdAtMillis = System.currentTimeMillis(),
    )
    prnReminderStore.upsert(record)
    reminderScheduler.schedulePrnReminder(
      medicationId = medicationId,
      medicationName = medicationName,
      dosage = dosage,
      triggerAtMillis = triggerAtMillis,
      isSnooze = true,
      injectionGuidance = injectionGuidance,
      suggestedInjectionSite = suggestedInjectionSite,
    )
    onDataChanged()
  }

  fun cancelPrnReminder(medicationId: Long) {
    prnReminderStore.remove(medicationId)
    reminderScheduler.cancelPrnReminder(medicationId)
    onDataChanged()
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
    nextReminderAtMillis: Long? = null,
  ): Long {
    val cleanName = medicationName.trim()
    val cleanDosage = dosage.trim()
    val cleanSite = injectionSite?.trim()?.takeIf { it.isNotEmpty() }
    val wantsReminder = nextReminderAtMillis != null && nextReminderAtMillis > System.currentTimeMillis()
    val shouldSaveMed = (alsoSaveAsNeeded || wantsReminder) && cleanName.isNotEmpty()
    val savedMed = if (shouldSaveMed) {
      val med = MedicationEntity(
        name = cleanName,
        dosage = cleanDosage,
        type = MedicationType.AS_NEEDED,
        minIntervalHours = minIntervalHours,
        colorTag = 1,
      )
      val medId = dao.insertMedication(med)
      med.copy(id = medId)
    } else {
      null
    }
    val logId = dao.insertDoseLog(
      DoseLogEntity(
        medicationId = savedMed?.id,
        scheduleId = null,
        medicationName = cleanName,
        dosage = cleanDosage,
        status = DoseStatus.TAKEN,
        logSource = if (savedMed != null) DoseSource.AS_NEEDED else DoseSource.MANUAL_ADHOC,
        takenAtMillis = takenAtMillis,
        notes = notes.trim(),
        injectionSite = cleanSite,
      )
    )
    if (savedMed != null && nextReminderAtMillis != null && nextReminderAtMillis > System.currentTimeMillis()) {
      schedulePrnReminder(savedMed, nextReminderAtMillis)
    }
    onDataChanged()
    return logId
  }

  suspend fun logDose(log: DoseLogEntity): Long {
    val id = dao.insertDoseLog(log)
    onDataChanged()
    return id
  }

  suspend fun deleteDoseLog(logId: Long) {
    dao.deleteDoseLogById(logId)
    onDataChanged()
  }

  suspend fun exportBackupPayload(
    appVersionName: String,
    preferences: BackupPreferences,
    exportedAtMillis: Long = System.currentTimeMillis(),
  ): MedNoticeBackupPayload {
    return database.withTransaction {
      MedNoticeBackupPayload(
        appVersionName = appVersionName,
        exportedAtMillis = exportedAtMillis,
        medications = dao.getAllMedications(),
        schedules = dao.getAllSchedules(),
        doseLogs = dao.getAllDoseLogs(),
        prnReminders = prnReminderStore.getAll(),
        preferences = preferences,
      )
    }
  }

  suspend fun importBackupPayload(
    payload: MedNoticeBackupPayload,
    mode: BackupImportMode,
  ): BackupImportResult {
    // Cancel active alarms cleanly before mutating database tables
    val priorSchedules = dao.getAllSchedules()
    priorSchedules.forEach { reminderScheduler.cancelSchedule(it.id) }
    if (mode == BackupImportMode.REPLACE) {
      prnReminderStore.getAll().forEach { reminderScheduler.cancelPrnReminder(it.medicationId) }
    }

    var medicationsAdded = 0
    var medicationsMatched = 0
    var schedulesAdded = 0
    var doseLogsAdded = 0
    var doseLogsSkippedDuplicates = 0
    val remappedPrnReminders = mutableListOf<PrnReminderRecord>()

    database.withTransaction {
      val medIdMap = HashMap<Long, Long>()
      val scheduleIdMap = HashMap<Long, Long>()
      val activeMedIds = HashSet<Long>()

      if (mode == BackupImportMode.REPLACE) {
        dao.deleteAllDoseLogs()
        dao.deleteAllSchedules()
        dao.deleteAllMedications()

        for (med in payload.medications) {
          val normalized = if (med.isArchived) med.copy(id = 0L, isActive = false) else med.copy(id = 0L)
          val newId = dao.insertMedication(normalized)
          if (med.id > 0L) medIdMap[med.id] = newId
          if (normalized.isActive && !normalized.isArchived) activeMedIds.add(newId)
          medicationsAdded++
        }

        for (schedule in payload.schedules) {
          val targetMedId = medIdMap[schedule.medicationId] ?: continue
          val insertedIds = dao.insertSchedules(listOf(schedule.copy(id = 0L, medicationId = targetMedId)))
          val newSchedId = insertedIds.firstOrNull() ?: continue
          if (schedule.id > 0L) scheduleIdMap[schedule.id] = newSchedId
          schedulesAdded++
        }

        for (log in payload.doseLogs) {
          val mappedMedId = log.medicationId?.let { medIdMap[it] }
          val mappedSchedId = log.scheduleId?.let { scheduleIdMap[it] }
          dao.insertDoseLog(
            log.copy(
              id = 0L,
              medicationId = mappedMedId,
              scheduleId = mappedSchedId,
            )
          )
          doseLogsAdded++
        }
      } else {
        // MERGE mode: keep existing records and deduplicate incoming medications, schedules, and logs
        val existingMeds = dao.getAllMedications()
        val existingMedByKey = HashMap<BackupMergeMatcher.MedicationKey, MedicationEntity>()
        existingMeds.forEach { existing ->
          existingMedByKey.putIfAbsent(BackupMergeMatcher.medicationKey(existing), existing)
          if (existing.isActive && !existing.isArchived) activeMedIds.add(existing.id)
        }

        for (med in payload.medications) {
          val key = BackupMergeMatcher.medicationKey(med)
          val existing = existingMedByKey[key]
          if (existing != null) {
            if (med.id > 0L) medIdMap[med.id] = existing.id
            medicationsMatched++
          } else {
            val normalized = if (med.isArchived) med.copy(id = 0L, isActive = false) else med.copy(id = 0L)
            val newId = dao.insertMedication(normalized)
            val persisted = normalized.copy(id = newId)
            existingMedByKey[key] = persisted
            if (med.id > 0L) medIdMap[med.id] = newId
            if (persisted.isActive && !persisted.isArchived) activeMedIds.add(newId)
            medicationsAdded++
          }
        }

        val existingSchedules = dao.getAllSchedules()
        val existingSchedByKey = HashMap<BackupMergeMatcher.ScheduleKey, ScheduleEntity>()
        existingSchedules.forEach { existing ->
          existingSchedByKey.putIfAbsent(BackupMergeMatcher.scheduleKey(existing.medicationId, existing), existing)
        }

        for (schedule in payload.schedules) {
          val targetMedId = medIdMap[schedule.medicationId] ?: continue
          val key = BackupMergeMatcher.scheduleKey(targetMedId, schedule)
          val existing = existingSchedByKey[key]
          if (existing != null) {
            if (schedule.id > 0L) scheduleIdMap[schedule.id] = existing.id
          } else {
            val toInsert = schedule.copy(id = 0L, medicationId = targetMedId)
            val newSchedId = dao.insertSchedules(listOf(toInsert)).firstOrNull() ?: continue
            existingSchedByKey[key] = toInsert.copy(id = newSchedId)
            if (schedule.id > 0L) scheduleIdMap[schedule.id] = newSchedId
            schedulesAdded++
          }
        }

        val existingLogKeys = dao.getAllDoseLogs()
          .map { BackupMergeMatcher.doseLogKey(it) }
          .toHashSet()

        for (log in payload.doseLogs) {
          val key = BackupMergeMatcher.doseLogKey(log)
          if (!existingLogKeys.add(key)) {
            doseLogsSkippedDuplicates++
            continue
          }
          val mappedMedId = log.medicationId?.let { medIdMap[it] }
          val mappedSchedId = log.scheduleId?.let { scheduleIdMap[it] }
          dao.insertDoseLog(
            log.copy(
              id = 0L,
              medicationId = mappedMedId,
              scheduleId = mappedSchedId,
            )
          )
          doseLogsAdded++
        }
      }

      for (prn in payload.prnReminders) {
        val mappedMedId = medIdMap[prn.medicationId] ?: continue
        if (mappedMedId in activeMedIds) {
          remappedPrnReminders += prn.copy(medicationId = mappedMedId)
        }
      }
    }

    if (mode == BackupImportMode.REPLACE) {
      prnReminderStore.replaceAll(remappedPrnReminders)
    } else {
      prnReminderStore.mergeAll(remappedPrnReminders)
    }

    rescheduleAllActiveReminders()
    onDataChanged()

    return BackupImportResult(
      mode = mode,
      medicationsAdded = medicationsAdded,
      medicationsMatched = medicationsMatched,
      schedulesAdded = schedulesAdded,
      doseLogsAdded = doseLogsAdded,
      doseLogsSkippedDuplicates = doseLogsSkippedDuplicates,
      prnRemindersRestored = remappedPrnReminders.size,
    )
  }

  suspend fun rescheduleAllActiveReminders() {
    val active = dao.getAllActiveMedicationsWithSchedules()
    reminderScheduler.rescheduleAll(active)
    reminderScheduler.reschedulePrnReminders(prnReminderStore.getAll())
  }
}
