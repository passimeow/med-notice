package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.model.DoseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class HistoryCalendarCalculatorTest {

  @Test
  fun monthGridAlignsSundayFirstAndPadsFullWeeks() {
    // December 2026 starts on Tuesday (2 leading blanks: Sun, Mon) and has 31 days -> 33 -> 35 cells (5 rows)
    val dec2026 = YearMonth.of(2026, 12)
    val today = LocalDate.of(2026, 12, 17)
    val selected = LocalDate.of(2026, 12, 10)

    val cells = HistoryCalendarCalculator.buildMonthGrid(
      month = dec2026,
      selectedDate = selected,
      today = today,
      activityByDate = emptyMap(),
    )

    assertEquals(35, cells.size)
    assertNull(cells[0].date)
    assertNull(cells[1].date)
    assertEquals(LocalDate.of(2026, 12, 1), cells[2].date)
    assertEquals(LocalDate.of(2026, 12, 31), cells[32].date)
    assertNull(cells[33].date)
    assertNull(cells[34].date)

    val selectedCell = cells.first { it.date == selected }
    assertTrue(selectedCell.isSelected)
    assertFalse(selectedCell.isToday)

    val todayCell = cells.first { it.date == today }
    assertTrue(todayCell.isToday)
    assertFalse(todayCell.isSelected)
  }

  @Test
  fun monthGridHandlesExactFourWeekFebruaryStartingOnSunday() {
    // February 2026 starts on Sunday and has 28 days -> exact 28 cells (0 leading, 0 trailing)
    val feb2026 = YearMonth.of(2026, 2)
    val cells = HistoryCalendarCalculator.buildMonthGrid(
      month = feb2026,
      selectedDate = LocalDate.of(2026, 2, 14),
      today = LocalDate.of(2026, 2, 14),
      activityByDate = emptyMap(),
    )

    assertEquals(28, cells.size)
    assertEquals(LocalDate.of(2026, 2, 1), cells.first().date)
    assertEquals(LocalDate.of(2026, 2, 28), cells.last().date)
  }

  @Test
  fun summarizesTakenSkippedInjectionsAndMonthStats() {
    val zone = ZoneOffset.UTC
    fun utcMillis(year: Int, month: Int, day: Int, hour: Int): Long =
      LocalDate.of(year, month, day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    val logs = listOf(
      DoseLogEntity(
        id = 1L,
        medicationName = "Lisinopril",
        dosage = "10 mg",
        status = DoseStatus.TAKEN,
        takenAtMillis = utcMillis(2026, 12, 17, 8),
      ),
      DoseLogEntity(
        id = 2L,
        medicationName = "Weekly B12",
        dosage = "1 mL",
        status = DoseStatus.TAKEN,
        takenAtMillis = utcMillis(2026, 12, 17, 9),
        injectionSite = "Right Stomach",
      ),
      DoseLogEntity(
        id = 3L,
        medicationName = "Vitamin D3",
        dosage = "2000 IU",
        status = DoseStatus.SKIPPED,
        takenAtMillis = utcMillis(2026, 12, 15, 20),
      ),
      // Different month (November) should not count toward December month stats
      DoseLogEntity(
        id = 4L,
        medicationName = "Lisinopril",
        dosage = "10 mg",
        status = DoseStatus.TAKEN,
        takenAtMillis = utcMillis(2026, 11, 30, 8),
      ),
    )

    val byDate = HistoryCalendarCalculator.summarizeByDate(logs, zone)
    val dec17 = byDate[LocalDate.of(2026, 12, 17)]
    assertNotNull(dec17)
    assertEquals(2, dec17!!.takenCount)
    assertEquals(0, dec17.skippedCount)
    assertTrue(dec17.hasInjection)
    assertEquals(2, dec17.totalCount)

    val dec15 = byDate[LocalDate.of(2026, 12, 15)]
    assertNotNull(dec15)
    assertEquals(0, dec15!!.takenCount)
    assertEquals(1, dec15.skippedCount)
    assertFalse(dec15.hasInjection)

    val decStats = HistoryCalendarCalculator.computeMonthStats(YearMonth.of(2026, 12), byDate)
    assertEquals(2, decStats.activeDays)
    assertEquals(2, decStats.totalTaken)
    assertEquals(1, decStats.totalSkipped)
  }
}
