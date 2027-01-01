package com.mednotice.app.backup

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import java.util.Locale

/**
 * Pure matching / deduplication helpers shared by repository backup imports and JVM unit tests.
 */
object BackupMergeMatcher {

  data class MedicationKey(
    val normalizedName: String,
    val normalizedDosage: String,
    val formName: String,
    val typeName: String,
  )

  data class ScheduleKey(
    val medicationId: Long,
    val hour: Int,
    val minute: Int,
    val daysOfWeekMask: Int,
  )

  data class DoseLogKey(
    val normalizedName: String,
    val normalizedDosage: String,
    val statusName: String,
    val takenAtMillis: Long,
  )

  fun medicationKey(med: MedicationEntity): MedicationKey = MedicationKey(
    normalizedName = med.name.trim().lowercase(Locale.US),
    normalizedDosage = med.dosage.trim().lowercase(Locale.US),
    formName = med.form.name,
    typeName = med.type.name,
  )

  fun scheduleKey(medicationId: Long, schedule: ScheduleEntity): ScheduleKey = ScheduleKey(
    medicationId = medicationId,
    hour = schedule.hour,
    minute = schedule.minute,
    daysOfWeekMask = schedule.daysOfWeekMask,
  )

  fun doseLogKey(log: DoseLogEntity): DoseLogKey = DoseLogKey(
    normalizedName = log.medicationName.trim().lowercase(Locale.US),
    normalizedDosage = log.dosage.trim().lowercase(Locale.US),
    statusName = log.status.name,
    takenAtMillis = log.takenAtMillis,
  )
}
