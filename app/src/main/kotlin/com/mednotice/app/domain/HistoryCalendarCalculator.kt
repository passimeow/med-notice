package com.mednotice.app.domain

import com.mednotice.app.data.local.DoseLogEntity
import com.mednotice.app.data.model.DoseStatus
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class CalendarDayActivity(
  val date: LocalDate,
  val takenCount: Int,
  val skippedCount: Int,
  val hasInjection: Boolean,
) {
  val totalCount: Int
    get() = takenCount + skippedCount
}

data class CalendarMonthCell(
  val date: LocalDate?,
  val isToday: Boolean = false,
  val isSelected: Boolean = false,
  val activity: CalendarDayActivity? = null,
)

data class CalendarMonthStats(
  val activeDays: Int = 0,
  val totalTaken: Int = 0,
  val totalSkipped: Int = 0,
)

object HistoryCalendarCalculator {
  val WEEKDAY_LABELS: List<String> = listOf("S", "M", "T", "W", "T", "F", "S")

  fun summarizeByDate(
    logs: List<DoseLogEntity>,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Map<LocalDate, CalendarDayActivity> {
    if (logs.isEmpty()) return emptyMap()
    return logs
      .groupBy { log ->
        Instant.ofEpochMilli(log.takenAtMillis).atZone(zoneId).toLocalDate()
      }
      .mapValues { (date, dayLogs) ->
        var taken = 0
        var skipped = 0
        var hasInjection = false
        for (log in dayLogs) {
          when (log.status) {
            DoseStatus.TAKEN -> taken++
            DoseStatus.SKIPPED -> skipped++
          }
          if (!log.injectionSite.isNullOrBlank()) {
            hasInjection = true
          }
        }
        CalendarDayActivity(
          date = date,
          takenCount = taken,
          skippedCount = skipped,
          hasInjection = hasInjection,
        )
      }
  }

  fun buildMonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    activityByDate: Map<LocalDate, CalendarDayActivity>,
  ): List<CalendarMonthCell> {
    val firstOfMonth = month.atDay(1)
    // DayOfWeek.SUNDAY has value 7 -> 7 % 7 == 0 leading blanks
    val leadingBlanks = firstOfMonth.dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()
    val trailingBlanks = (7 - ((leadingBlanks + daysInMonth) % 7)) % 7

    val cells = ArrayList<CalendarMonthCell>(leadingBlanks + daysInMonth + trailingBlanks)
    repeat(leadingBlanks) {
      cells.add(CalendarMonthCell(date = null))
    }
    for (day in 1..daysInMonth) {
      val date = month.atDay(day)
      cells.add(
        CalendarMonthCell(
          date = date,
          isToday = date == today,
          isSelected = date == selectedDate,
          activity = activityByDate[date],
        ),
      )
    }
    repeat(trailingBlanks) {
      cells.add(CalendarMonthCell(date = null))
    }
    return cells
  }

  fun computeMonthStats(
    month: YearMonth,
    activityByDate: Map<LocalDate, CalendarDayActivity>,
  ): CalendarMonthStats {
    var activeDays = 0
    var totalTaken = 0
    var totalSkipped = 0
    for ((date, activity) in activityByDate) {
      if (YearMonth.from(date) == month && activity.totalCount > 0) {
        activeDays++
        totalTaken += activity.takenCount
        totalSkipped += activity.skippedCount
      }
    }
    return CalendarMonthStats(
      activeDays = activeDays,
      totalTaken = totalTaken,
      totalSkipped = totalSkipped,
    )
  }
}
