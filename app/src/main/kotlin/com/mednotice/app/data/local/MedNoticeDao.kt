package com.mednotice.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedNoticeDao {
  @Transaction
  @Query("SELECT * FROM medications ORDER BY isArchived ASC, isActive DESC, name COLLATE NOCASE ASC")
  fun observeAllMedicationsWithSchedules(): Flow<List<MedicationWithSchedules>>

  @Transaction
  @Query("SELECT * FROM medications WHERE isActive = 1 AND isArchived = 0 ORDER BY name COLLATE NOCASE ASC")
  fun observeActiveMedicationsWithSchedules(): Flow<List<MedicationWithSchedules>>

  @Transaction
  @Query("SELECT * FROM medications WHERE id = :id")
  suspend fun getMedicationWithSchedulesById(id: Long): MedicationWithSchedules?

  @Transaction
  @Query("SELECT * FROM medications WHERE isActive = 1 AND isArchived = 0")
  suspend fun getAllActiveMedicationsWithSchedules(): List<MedicationWithSchedules>

  @Query("SELECT * FROM medications ORDER BY id ASC")
  suspend fun getAllMedications(): List<MedicationEntity>

  @Query("SELECT * FROM schedules ORDER BY id ASC")
  suspend fun getAllSchedules(): List<ScheduleEntity>

  @Query("SELECT * FROM medications WHERE id = :id")
  suspend fun getMedicationById(id: Long): MedicationEntity?

  @Query("SELECT * FROM schedules WHERE id = :scheduleId")
  suspend fun getScheduleById(scheduleId: Long): ScheduleEntity?

  @Query("SELECT * FROM schedules WHERE medicationId = :medicationId")
  suspend fun getSchedulesForMedication(medicationId: Long): List<ScheduleEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMedication(medication: MedicationEntity): Long

  @Update
  suspend fun updateMedication(medication: MedicationEntity)

  @Query("DELETE FROM medications WHERE id = :id")
  suspend fun deleteMedicationById(id: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSchedules(schedules: List<ScheduleEntity>): List<Long>

  @Query("DELETE FROM schedules WHERE medicationId = :medicationId")
  suspend fun deleteSchedulesForMedication(medicationId: Long)

  @Query("SELECT * FROM dose_logs ORDER BY takenAtMillis DESC, id DESC")
  fun observeAllDoseLogs(): Flow<List<DoseLogEntity>>

  @Query("SELECT * FROM dose_logs WHERE takenAtMillis >= :sinceMillis ORDER BY takenAtMillis DESC, id DESC")
  fun observeDoseLogsSince(sinceMillis: Long): Flow<List<DoseLogEntity>>

  @Query("SELECT * FROM dose_logs ORDER BY takenAtMillis DESC, id DESC")
  suspend fun getAllDoseLogs(): List<DoseLogEntity>

  @Query("SELECT * FROM dose_logs WHERE takenAtMillis >= :sinceMillis ORDER BY takenAtMillis DESC, id DESC")
  suspend fun getDoseLogsSince(sinceMillis: Long): List<DoseLogEntity>

  @Query(
    "SELECT * FROM dose_logs WHERE scheduleId = :scheduleId AND scheduledDateKey = :dateKey ORDER BY id DESC LIMIT 1"
  )
  suspend fun getDoseLogForScheduleOnDate(scheduleId: Long, dateKey: String): DoseLogEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDoseLog(log: DoseLogEntity): Long

  @Update
  suspend fun updateDoseLog(log: DoseLogEntity)

  @Query("DELETE FROM dose_logs WHERE id = :logId")
  suspend fun deleteDoseLogById(logId: Long)

  @Query("DELETE FROM dose_logs WHERE medicationId = :medicationId")
  suspend fun deleteDoseLogsForMedication(medicationId: Long)

  @Query("DELETE FROM dose_logs")
  suspend fun deleteAllDoseLogs()

  @Query("DELETE FROM schedules")
  suspend fun deleteAllSchedules()

  @Query("DELETE FROM medications")
  suspend fun deleteAllMedications()

  @Query("DELETE FROM dose_logs WHERE scheduleId = :scheduleId AND scheduledDateKey = :dateKey")
  suspend fun deleteDoseLogForScheduleOnDate(scheduleId: Long, dateKey: String)

  @Query("SELECT COUNT(*) FROM medications")
  suspend fun countMedications(): Int
}
