package com.mednotice.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mednotice.app.data.model.DaysOfWeekMask

@Entity(
  tableName = "schedules",
  foreignKeys = [
    ForeignKey(
      entity = MedicationEntity::class,
      parentColumns = ["id"],
      childColumns = ["medicationId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["medicationId"])],
)
data class ScheduleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val medicationId: Long,
  val hour: Int,
  val minute: Int,
  val daysOfWeekMask: Int = DaysOfWeekMask.EVERY_DAY,
  val isEnabled: Boolean = true,
)
