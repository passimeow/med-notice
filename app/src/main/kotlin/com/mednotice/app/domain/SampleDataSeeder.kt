package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.local.ScheduleEntity
import com.mednotice.app.data.model.DaysOfWeekMask
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationForm
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.data.repository.MedNoticeRepository
import java.time.ZonedDateTime

object SampleDataSeeder {
  suspend fun seedDemoData(
    repository: MedNoticeRepository,
    now: ZonedDateTime = ZonedDateTime.now(),
  ) {
    val lisinoprilId = repository.saveMedicationWithSchedules(
      medication = MedicationEntity(
        name = "Lisinopril",
        dosage = "10 mg",
        form = MedicationForm.TABLET,
        type = MedicationType.SCHEDULED,
        instructions = "Take in the morning with water",
        colorTag = 0,
      ),
      schedules = listOf(
        ScheduleEntity(
          medicationId = 0L,
          hour = 8,
          minute = 0,
          daysOfWeekMask = DaysOfWeekMask.EVERY_DAY,
        )
      ),
    )

    val vitDId = repository.saveMedicationWithSchedules(
      medication = MedicationEntity(
        name = "Vitamin D3",
        dosage = "2000 IU",
        form = MedicationForm.CAPSULE,
        type = MedicationType.SCHEDULED,
        instructions = "Take with breakfast",
        colorTag = 2,
      ),
      schedules = listOf(
        ScheduleEntity(
          medicationId = 0L,
          hour = 8,
          minute = 30,
          daysOfWeekMask = DaysOfWeekMask.EVERY_DAY,
        )
      ),
    )

    val weeklyInjectionId = repository.saveMedicationWithSchedules(
      medication = MedicationEntity(
        name = "Weekly B12",
        dosage = "1 mL",
        form = MedicationForm.INJECTION,
        type = MedicationType.SCHEDULED,
        instructions = "Rotate arms weekly",
        colorTag = 4,
        injectionSitesCsv = InjectionSiteTracker.encodeSites(listOf("Left Arm", "Right Arm")),
        rotateInjectionSites = true,
      ),
      schedules = listOf(
        ScheduleEntity(
          medicationId = 0L,
          hour = 19,
          minute = 0,
          daysOfWeekMask = DaysOfWeekMask.bitFor(now.dayOfWeek),
        )
      ),
    )

    val advilId = repository.saveMedicationWithSchedules(
      medication = MedicationEntity(
        name = "Advil (Ibuprofen)",
        dosage = "200 mg",
        form = MedicationForm.TABLET,
        type = MedicationType.AS_NEEDED,
        minIntervalHours = 6,
        instructions = "Take with food for headache or soreness",
        colorTag = 1,
      ),
      schedules = emptyList(),
    )

    repository.saveMedicationWithSchedules(
      medication = MedicationEntity(
        name = "Zyrtec (Cetirizine)",
        dosage = "10 mg",
        form = MedicationForm.TABLET,
        type = MedicationType.AS_NEEDED,
        minIntervalHours = 24,
        instructions = "For seasonal allergies",
        colorTag = 3,
      ),
      schedules = emptyList(),
    )

    // Log realistic sample history so "Last taken" and History look alive immediately
    val lisinoprilSchedules = repository.getMedicationWithSchedules(lisinoprilId)?.schedules.orEmpty()
    val todayKey = ScheduleCalculator.dateKey(now.toLocalDate())
    val morningMillis = now.toLocalDate().atTime(8, 5).atZone(now.zone).toInstant().toEpochMilli()
    if (lisinoprilSchedules.isNotEmpty() && now.hour >= 8) {
      repository.logDose(
        DoseLogEntity(
          medicationId = lisinoprilId,
          scheduleId = lisinoprilSchedules.first().id,
          medicationName = "Lisinopril",
          dosage = "10 mg",
          status = DoseStatus.TAKEN,
          logSource = DoseSource.SCHEDULED,
          scheduledDateKey = todayKey,
          scheduledTimeMillis = now.toLocalDate().atTime(8, 0).atZone(now.zone).toInstant().toEpochMilli(),
          takenAtMillis = morningMillis,
        )
      )
    }

    // Advil taken 2 hours 15 minutes ago
    val twoHoursAgo = now.minusHours(2).minusMinutes(15).toInstant().toEpochMilli()
    repository.logDose(
      DoseLogEntity(
        medicationId = advilId,
        medicationName = "Advil (Ibuprofen)",
        dosage = "200 mg",
        status = DoseStatus.TAKEN,
        logSource = DoseSource.AS_NEEDED,
        takenAtMillis = twoHoursAgo,
        notes = "Afternoon headache",
      )
    )

    // Yesterday's Vitamin D3
    val yesterdayMorning = now.minusDays(1).toLocalDate().atTime(8, 40).atZone(now.zone).toInstant().toEpochMilli()
    repository.logDose(
      DoseLogEntity(
        medicationId = vitDId,
        medicationName = "Vitamin D3",
        dosage = "2000 IU",
        status = DoseStatus.TAKEN,
        logSource = DoseSource.SCHEDULED,
        scheduledDateKey = ScheduleCalculator.dateKey(now.toLocalDate().minusDays(1)),
        takenAtMillis = yesterdayMorning,
      )
    )
    // Last week's B12 injection in Left Arm so Today suggests Right Arm
    val lastWeekInjection = now.minusDays(7).toLocalDate().atTime(19, 10).atZone(now.zone).toInstant().toEpochMilli()
    repository.logDose(
      DoseLogEntity(
        medicationId = weeklyInjectionId,
        medicationName = "Weekly B12",
        dosage = "1 mL",
        status = DoseStatus.TAKEN,
        logSource = DoseSource.SCHEDULED,
        scheduledDateKey = ScheduleCalculator.dateKey(now.toLocalDate().minusDays(7)),
        takenAtMillis = lastWeekInjection,
        injectionSite = "Left Arm",
      )
    )
  }
}
