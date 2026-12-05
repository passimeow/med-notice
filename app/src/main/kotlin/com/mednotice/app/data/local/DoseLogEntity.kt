package com.mednotice.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus

@Entity(
  tableName = "dose_logs",
  foreignKeys = [
    ForeignKey(
      entity = MedicationEntity::class,
      parentColumns = ["id"],
      childColumns = ["medicationId"],
      onDelete = ForeignKey.SET_NULL,
    )
  ],
  indices = [
    Index(value = ["medicationId"]),
    Index(value = ["takenAtMillis"]),
    Index(value = ["scheduleId", "scheduledDateKey"]),
  ],
)
data class DoseLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val medicationId: Long? = null,
  val scheduleId: Long? = null,
  val medicationName: String,
  val dosage: String,
  val status: DoseStatus = DoseStatus.TAKEN,
  val logSource: DoseSource = DoseSource.SCHEDULED,
  val scheduledDateKey: String? = null,
  val scheduledTimeMillis: Long? = null,
  val takenAtMillis: Long = System.currentTimeMillis(),
  val notes: String = "",
  val injectionSite: String? = null,
)
