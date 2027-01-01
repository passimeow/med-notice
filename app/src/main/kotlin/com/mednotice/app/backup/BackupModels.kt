package com.mednotice.app.backup

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.domain.PrnReminderRecord

enum class BackupImportMode(
  val title: String,
  val subtitle: String,
) {
  REPLACE(
    title = "Replace existing data",
    subtitle = "Clears current medications, schedules, and dose history on this device and restores the backup verbatim.",
  ),
  MERGE(
    title = "Merge with existing data",
    subtitle = "Keeps everything currently on this device and adds missing medications, schedules, and non-duplicate dose logs from the backup.",
  ),
}

data class BackupPreferences(
  val dynamicColorEnabled: Boolean = false,
  val autoCheckUpdates: Boolean = true,
  val historyFilterExpanded: Boolean = true,
)

data class MedNoticeBackupPayload(
  val format: String = FORMAT_ID,
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val appVersionName: String = "",
  val exportedAtMillis: Long = System.currentTimeMillis(),
  val medications: List<MedicationEntity> = emptyList(),
  val schedules: List<ScheduleEntity> = emptyList(),
  val doseLogs: List<DoseLogEntity> = emptyList(),
  val prnReminders: List<PrnReminderRecord> = emptyList(),
  val preferences: BackupPreferences = BackupPreferences(),
) {
  val activeMedicationsCount: Int
    get() = medications.count { !it.isArchived && it.isActive }

  val pausedMedicationsCount: Int
    get() = medications.count { !it.isArchived && !it.isActive }

  val archivedMedicationsCount: Int
    get() = medications.count { it.isArchived }

  companion object {
    const val FORMAT_ID = "med-notice-backup"
    const val CURRENT_SCHEMA_VERSION = 1
  }
}

data class BackupImportResult(
  val mode: BackupImportMode,
  val medicationsAdded: Int,
  val medicationsMatched: Int,
  val schedulesAdded: Int,
  val doseLogsAdded: Int,
  val doseLogsSkippedDuplicates: Int,
  val prnRemindersRestored: Int,
) {
  fun summaryMessage(): String = when (mode) {
    BackupImportMode.REPLACE -> {
      val medWord = if (medicationsAdded == 1) "medication" else "medications"
      val logWord = if (doseLogsAdded == 1) "dose log" else "dose logs"
      "Restored $medicationsAdded $medWord and $doseLogsAdded $logWord"
    }
    BackupImportMode.MERGE -> {
      val medWord = if (medicationsAdded == 1) "new medication" else "new medications"
      val logWord = if (doseLogsAdded == 1) "new dose log" else "new dose logs"
      "Merged $medicationsAdded $medWord and $doseLogsAdded $logWord"
    }
  }
}
