package com.mednotice.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType

@Entity(tableName = "medications")
data class MedicationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val dosage: String,
  val form: MedicationForm = MedicationForm.TABLET,
  val type: MedicationType = MedicationType.SCHEDULED,
  val minIntervalHours: Int? = null,
  val instructions: String = "",
  val colorTag: Int = 0,
  val isActive: Boolean = true,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val injectionSitesCsv: String = "",
  val rotateInjectionSites: Boolean = false,
  val isArchived: Boolean = false,
  val archivedAtMillis: Long? = null,
)
