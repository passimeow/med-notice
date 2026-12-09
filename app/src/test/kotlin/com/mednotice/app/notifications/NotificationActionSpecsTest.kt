package com.mednotice.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationActionSpecsTest {

  @Test
  fun actionSpecsAreOrderedTakeRemind5MinSnooze1HrSkip() {
    val specs = NotificationHelper.orderedActionSpecs()
    assertEquals(4, specs.size)

    assertEquals(ReminderReceiver.ACTION_MARK_TAKEN, specs[0].action)
    assertEquals("Take", specs[0].label)
    assertTrue(specs[0].displayInlineOnWatch)
    assertNotEquals(0, specs[0].iconRes)

    assertEquals(ReminderReceiver.ACTION_SNOOZE, specs[1].action)
    assertEquals("Remind in 5 min", specs[1].label)
    assertFalse(specs[1].displayInlineOnWatch)
    assertNotEquals(0, specs[1].iconRes)

    assertEquals(ReminderReceiver.ACTION_SNOOZE_1H, specs[2].action)
    assertEquals("Snooze 1 hr", specs[2].label)
    assertFalse(specs[2].displayInlineOnWatch)
    assertNotEquals(0, specs[2].iconRes)

    assertEquals(ReminderReceiver.ACTION_SKIP, specs[3].action)
    assertEquals("Skip", specs[3].label)
    assertFalse(specs[3].displayInlineOnWatch)
    assertNotEquals(0, specs[3].iconRes)

    // All 4 RemoteViews buttons must map to distinct view IDs
    assertEquals(4, specs.map { it.remoteViewButtonId }.distinct().size)
  }

  @Test
  fun snoozeAndRepeatIntervalsMatchConfiguredValues() {
    assertEquals(5, ReminderReceiver.DEFAULT_SNOOZE_MINUTES)
    assertEquals(60, ReminderReceiver.DEFAULT_SNOOZE_1H_MINUTES)
    assertEquals(3, ReminderReceiver.DEFAULT_REPEAT_INTERVAL_MINUTES)
    assertEquals(20, ReminderReceiver.MAX_REPEAT_ATTEMPTS)
  }

  @Test
  fun reminderTitleReflectsInitialSnoozeAndRepeatStates() {
    assertEquals(
      "Time for Lisinopril (10 mg)",
      NotificationHelper.buildReminderTitle("Lisinopril", "10 mg", isSnooze = false, repeatCount = 0),
    )
    assertEquals(
      "Reminder: Lisinopril (10 mg)",
      NotificationHelper.buildReminderTitle("Lisinopril", "10 mg", isSnooze = true, repeatCount = 0),
    )
    assertEquals(
      "Still due: Lisinopril (10 mg)",
      NotificationHelper.buildReminderTitle("Lisinopril", "10 mg", isSnooze = false, repeatCount = 1),
    )
    assertEquals(
      "Time for Aspirin",
      NotificationHelper.buildReminderTitle("Aspirin", "", isSnooze = false, repeatCount = 0),
    )
  }

  @Test
  fun repeatNotificationsUseFreshNotificationAndDismissalIds() {
    val id0 = NotificationHelper.notificationIdFor(42L, repeatCount = 0)
    val id1 = NotificationHelper.notificationIdFor(42L, repeatCount = 1)
    val id2 = NotificationHelper.notificationIdFor(42L, repeatCount = 2)
    val otherSchedId0 = NotificationHelper.notificationIdFor(43L, repeatCount = 0)

    assertNotEquals(id0, id1)
    assertNotEquals(id1, id2)
    assertNotEquals(id0, otherSchedId0)

    assertEquals("med_notice_42_2026-12-05", NotificationHelper.dismissalIdFor(42L, "2026-12-05", 0))
    assertEquals("med_notice_42_2026-12-05_r1", NotificationHelper.dismissalIdFor(42L, "2026-12-05", 1))
    assertEquals("med_notice_42_2026-12-05_r2", NotificationHelper.dismissalIdFor(42L, "2026-12-05", 2))
  }

  @Test
  fun schedulerRequestCodesAreDisjointAcrossScheduleSnoozeAndRepeat() {
    val schedCode = AndroidReminderScheduler.requestCodeForSchedule(42L)
    val snoozeCode = AndroidReminderScheduler.requestCodeForSnooze(42L)
    val repeatCode = AndroidReminderScheduler.requestCodeForRepeat(42L)

    assertNotEquals(schedCode, snoozeCode)
    assertNotEquals(schedCode, repeatCode)
    assertNotEquals(snoozeCode, repeatCode)
  }
}
