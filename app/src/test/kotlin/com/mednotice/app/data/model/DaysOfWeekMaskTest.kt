package com.mednotice.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class DaysOfWeekMaskTest {

  @Test
  fun everyDayContainsAllWeekdays() {
    for (day in DayOfWeek.entries) {
      assertTrue(DaysOfWeekMask.contains(DaysOfWeekMask.EVERY_DAY, day))
    }
    assertEquals("Every day", DaysOfWeekMask.formatSummary(DaysOfWeekMask.EVERY_DAY))
  }

  @Test
  fun weekdaysAndWeekendsFormatCleanly() {
    assertEquals("Weekdays", DaysOfWeekMask.formatSummary(DaysOfWeekMask.WEEKDAYS))
    assertEquals("Weekends", DaysOfWeekMask.formatSummary(DaysOfWeekMask.WEEKENDS))
    assertTrue(DaysOfWeekMask.contains(DaysOfWeekMask.WEEKDAYS, DayOfWeek.MONDAY))
    assertFalse(DaysOfWeekMask.contains(DaysOfWeekMask.WEEKDAYS, DayOfWeek.SATURDAY))
    assertTrue(DaysOfWeekMask.contains(DaysOfWeekMask.WEEKENDS, DayOfWeek.SUNDAY))
  }

  @Test
  fun toggleCannotClearLastRemainingDay() {
    val onlyMonday = DaysOfWeekMask.MONDAY
    assertEquals(onlyMonday, DaysOfWeekMask.toggle(onlyMonday, DayOfWeek.MONDAY))

    val monWedFri = DaysOfWeekMask.MONDAY or DaysOfWeekMask.WEDNESDAY or DaysOfWeekMask.FRIDAY
    assertEquals("Mon, Wed, Fri", DaysOfWeekMask.formatSummary(monWedFri))
    val monFri = DaysOfWeekMask.toggle(monWedFri, DayOfWeek.WEDNESDAY)
    assertEquals("Mon, Fri", DaysOfWeekMask.formatSummary(monFri))
  }
}
