package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.local.MedicationEntity
import com.mednotice.app.data.model.DoseStatus
import com.mednotice.app.data.model.MedicationType
import com.mednotice.app.notifications.NotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PrnReminderTest {

  private val hourMs = 3_600_000L

  @Test
  fun todayVisibilityOnlyIncludesActiveCooldownOrActiveReminder() {
    val zone = ZoneOffset.UTC
    val now = LocalDate.of(2026, 12, 21).atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
    val advil = MedicationEntity(
      id = 10L,
      name = "Advil",
      dosage = "200 mg",
      type = MedicationType.AS_NEEDED,
      minIntervalHours = 6,
    )

    // 1. Never taken, no reminder -> hidden on Today
    val idleStatus = DoseIntervalCalculator.computeAsNeededStatus(
      medication = advil,
      allLogs = emptyList(),
      nowMillis = now,
      zoneId = zone,
      activeReminderAtMillis = null,
    )
    assertFalse(idleStatus.isInCooldown)
    assertFalse(idleStatus.hasActiveReminder)
    assertFalse(idleStatus.shouldShowOnToday)

    // 2. Cooldown expired (8h ago), no reminder -> hidden on Today
    val expiredLog = DoseLogEntity(
      id = 1L,
      medicationId = 10L,
      medicationName = "Advil",
      dosage = "200 mg",
      status = DoseStatus.TAKEN,
      takenAtMillis = now - 8 * hourMs,
    )
    val expiredStatus = DoseIntervalCalculator.computeAsNeededStatus(
      medication = advil,
      allLogs = listOf(expiredLog),
      nowMillis = now,
      zoneId = zone,
      activeReminderAtMillis = null,
    )
    assertFalse(expiredStatus.isInCooldown)
    assertFalse(expiredStatus.shouldShowOnToday)

    // 3. Cooldown active (2h ago, 6h interval), no reminder -> shown on Today
    val recentLog = expiredLog.copy(id = 2L, takenAtMillis = now - 2 * hourMs)
    val cooldownStatus = DoseIntervalCalculator.computeAsNeededStatus(
      medication = advil,
      allLogs = listOf(recentLog),
      nowMillis = now,
      zoneId = zone,
      activeReminderAtMillis = null,
    )
    assertTrue(cooldownStatus.isInCooldown)
    assertFalse(cooldownStatus.hasActiveReminder)
    assertTrue(cooldownStatus.shouldShowOnToday)

    // 4. Cooldown expired (or no minIntervalHours), active reminder set -> shown on Today
    val reminderOnlyStatus = DoseIntervalCalculator.computeAsNeededStatus(
      medication = advil.copy(minIntervalHours = null),
      allLogs = listOf(expiredLog),
      nowMillis = now,
      zoneId = zone,
      activeReminderAtMillis = now + 2 * hourMs,
    )
    assertFalse(reminderOnlyStatus.isInCooldown)
    assertTrue(reminderOnlyStatus.hasActiveReminder)
    assertFalse(reminderOnlyStatus.isReminderDue)
    assertTrue(reminderOnlyStatus.shouldShowOnToday)

    // 5. Reminder due (triggerAtMillis <= now) -> isReminderDue == true & shown on Today
    val dueReminderStatus = DoseIntervalCalculator.computeAsNeededStatus(
      medication = advil.copy(minIntervalHours = null),
      allLogs = listOf(expiredLog),
      nowMillis = now,
      zoneId = zone,
      activeReminderAtMillis = now - 60_000L,
    )
    assertTrue(dueReminderStatus.hasActiveReminder)
    assertTrue(dueReminderStatus.isReminderDue)
    assertTrue(dueReminderStatus.shouldShowOnToday)
  }

  @Test
  fun computesReminderTimestampFromCurrentAndBackdatedDoses() {
    val now = 1_797_800_000_000L

    // Taken right now + 6h -> now + 6h
    assertEquals(
      now + 6 * hourMs,
      PrnReminderCalculator.computeReminderFromDoseMillis(now, 6, now),
    )

    // Backdated 2h ago + 6h interval -> 4h from now
    assertEquals(
      now + 4 * hourMs,
      PrnReminderCalculator.computeReminderFromDoseMillis(now - 2 * hourMs, 6, now),
    )

    // Backdated 8h ago + 6h interval (already past) -> safely falls back to now + 6h
    assertEquals(
      now + 6 * hourMs,
      PrnReminderCalculator.computeReminderFromDoseMillis(now - 8 * hourMs, 6, now),
    )
  }

  @Test
  fun nextClockTimeRollsOverToTomorrowWhenAlreadyPassedToday() {
    val zone = ZoneOffset.UTC
    val now = LocalDate.of(2026, 12, 21).atTime(15, 30).atZone(zone).toInstant().toEpochMilli()

    // 18:00 today is still ahead -> same day
    val laterToday = PrnReminderCalculator.computeNextClockTimeMillis(18, 0, now, zone)
    assertEquals(
      LocalDate.of(2026, 12, 21).atTime(18, 0).atZone(zone).toInstant().toEpochMilli(),
      laterToday,
    )

    // 09:00 already passed today -> tomorrow at 09:00
    val tomorrowMorning = PrnReminderCalculator.computeNextClockTimeMillis(9, 0, now, zone)
    assertEquals(
      LocalDate.of(2026, 12, 22).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
      tomorrowMorning,
    )
  }

  @Test
  fun prnReminderRecordSerializationRoundTripsCleanly() {
    val records = listOf(
      PrnReminderRecord(4L, "Advil (Ibuprofen)", "200 mg", 1_797_810_000_000L, 1_797_800_000_000L),
      PrnReminderRecord(9L, "Tylenol", "500 mg", 1_797_820_000_000L, 1_797_805_000_000L),
    )
    val encoded = PrnReminderRecord.encodeAll(records)
    val decoded = PrnReminderRecord.decodeAll(encoded)

    assertEquals(2, decoded.size)
    assertEquals(records[0], decoded[4L])
    assertEquals(records[1], decoded[9L])
  }

  @Test
  fun prnNotificationIdsDoNotCollideWithScheduledOrUpdateNotifications() {
    val schedId = NotificationHelper.notificationIdFor(scheduleId = 4L, repeatCount = 0)
    val prnId = NotificationHelper.prnNotificationIdFor(medicationId = 4L, repeatCount = 0)
    val prnRepeat1 = NotificationHelper.prnNotificationIdFor(medicationId = 4L, repeatCount = 1)

    assertNotEquals(schedId, prnId)
    assertNotEquals(prnId, prnRepeat1)
    assertNotEquals(NotificationHelper.NOTIFICATION_ID_APP_UPDATE, prnId)
    assertTrue(prnId >= 600_000)
  }
}
