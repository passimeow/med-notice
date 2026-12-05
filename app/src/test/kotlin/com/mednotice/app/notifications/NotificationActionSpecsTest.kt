package com.mednotice.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationActionSpecsTest {

  @Test
  fun actionSpecsAreOrderedTakeRemind5MinSkip() {
    val specs = NotificationHelper.orderedActionSpecs()
    assertEquals(3, specs.size)

    assertEquals(ReminderReceiver.ACTION_MARK_TAKEN, specs[0].action)
    assertEquals("Take", specs[0].label)
    assertTrue(specs[0].displayInlineOnWatch)
    assertNotEquals(0, specs[0].iconRes)

    assertEquals(ReminderReceiver.ACTION_SNOOZE, specs[1].action)
    assertEquals("Remind in 5 min", specs[1].label)
    assertFalse(specs[1].displayInlineOnWatch)
    assertNotEquals(0, specs[1].iconRes)

    assertEquals(ReminderReceiver.ACTION_SKIP, specs[2].action)
    assertEquals("Skip", specs[2].label)
    assertFalse(specs[2].displayInlineOnWatch)
    assertNotEquals(0, specs[2].iconRes)
  }

  @Test
  fun defaultSnoozeIsFiveMinutes() {
    assertEquals(5, ReminderReceiver.DEFAULT_SNOOZE_MINUTES)
  }

  @Test
  fun reminderTitleIncludesDosageAndSnoozePrefix() {
    assertEquals(
      "Time for Lisinopril (10 mg)",
      NotificationHelper.buildReminderTitle("Lisinopril", "10 mg", isSnooze = false),
    )
    assertEquals(
      "Reminder: Lisinopril (10 mg)",
      NotificationHelper.buildReminderTitle("Lisinopril", "10 mg", isSnooze = true),
    )
    assertEquals(
      "Time for Aspirin",
      NotificationHelper.buildReminderTitle("Aspirin", "", isSnooze = false),
    )
  }

  @Test
  fun dismissalIdIsDeterministicPerScheduleAndDate() {
    assertEquals(
      "med_notice_42_2026-12-05",
      NotificationHelper.dismissalIdFor(42L, "2026-12-05"),
    )
  }
}
