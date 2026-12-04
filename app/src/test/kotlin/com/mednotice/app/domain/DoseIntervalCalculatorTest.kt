package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseSource
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class DoseIntervalCalculatorTest {

  private val zone = ZoneId.of("America/Chicago")

  @Test
  fun advilTakenTwoHoursAgoShowsCooldownAndRemainingTime() {
    val now = ZonedDateTime.of(2026, 12, 1, 17, 30, 0, 0, zone)
    val nowMillis = now.toInstant().toEpochMilli()
    val twoHoursFifteenAgo = now.minusHours(2).minusMinutes(15).toInstant().toEpochMilli()

    val advil = MedicationEntity(
      id = 5L,
      name = "Advil",
      dosage = "200 mg",
      type = MedicationType.AS_NEEDED,
      minIntervalHours = 6,
    )
    val log = DoseLogEntity(
      id = 1L,
      medicationId = 5L,
      medicationName = "Advil",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.AS_NEEDED,
      takenAtMillis = twoHoursFifteenAgo,
    )

    val status = DoseIntervalCalculator.computeAsNeededStatus(advil, listOf(log), nowMillis, zone)

    assertEquals("2h 15m ago", status.elapsedLabel)
    assertTrue(status.isInCooldown)
    assertEquals("3h 45m", status.remainingCooldownLabel)
    assertEquals(1, status.dosesTakenLast24Hours)
  }

  @Test
  fun advilTakenSevenHoursAgoIsReadyToTakeAgain() {
    val now = ZonedDateTime.of(2026, 12, 1, 17, 30, 0, 0, zone)
    val nowMillis = now.toInstant().toEpochMilli()
    val sevenHoursAgo = now.minusHours(7).toInstant().toEpochMilli()

    val advil = MedicationEntity(
      id = 5L,
      name = "Advil",
      dosage = "200 mg",
      type = MedicationType.AS_NEEDED,
      minIntervalHours = 6,
    )
    val log = DoseLogEntity(
      id = 1L,
      medicationId = 5L,
      medicationName = "Advil",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      logSource = DoseSource.AS_NEEDED,
      takenAtMillis = sevenHoursAgo,
    )

    val status = DoseIntervalCalculator.computeAsNeededStatus(advil, listOf(log), nowMillis, zone)

    assertEquals("7h ago", status.elapsedLabel)
    assertFalse(status.isInCooldown)
    assertNull(status.remainingCooldownLabel)
    assertEquals(1, status.dosesTakenLast24Hours)
  }

  @Test
  fun skippedLogsDoNotTriggerCooldown() {
    val now = ZonedDateTime.of(2026, 12, 1, 17, 30, 0, 0, zone)
    val nowMillis = now.toInstant().toEpochMilli()

    val advil = MedicationEntity(id = 5L, name = "Advil", dosage = "200 mg", type = MedicationType.AS_NEEDED, minIntervalHours = 6)
    val skippedLog = DoseLogEntity(
      id = 2L,
      medicationId = 5L,
      medicationName = "Advil",
      dosage = "200 mg",
      status = DoseStatus.SKIPPED,
      takenAtMillis = now.minusMinutes(30).toInstant().toEpochMilli(),
    )

    val status = DoseIntervalCalculator.computeAsNeededStatus(advil, listOf(skippedLog), nowMillis, zone)
    assertNull(status.lastTakenAtMillis)
    assertFalse(status.isInCooldown)
    assertEquals(0, status.dosesTakenLast24Hours)
  }
}
