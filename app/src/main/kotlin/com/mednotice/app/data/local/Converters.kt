package com.mednotice.app.data.local

import androidx.room.TypeConverter
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType

class Converters {
  @TypeConverter fun fromMedicationType(value: MedicationType): String = value.name
  @TypeConverter fun toMedicationType(value: String): MedicationType = MedicationType.valueOf(value)

  @TypeConverter fun fromMedicationForm(value: MedicationForm): String = value.name
  @TypeConverter fun toMedicationForm(value: String): MedicationForm = MedicationForm.valueOf(value)

  @TypeConverter fun fromDoseStatus(value: DoseStatus): String = value.name
  @TypeConverter fun toDoseStatus(value: String): DoseStatus = DoseStatus.valueOf(value)

  @TypeConverter fun fromDoseSource(value: DoseSource): String = value.name
  @TypeConverter fun toDoseSource(value: String): DoseSource = DoseSource.valueOf(value)
}
