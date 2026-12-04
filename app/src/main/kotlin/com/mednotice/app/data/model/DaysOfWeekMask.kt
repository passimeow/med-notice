package com.mednotice.app.data.model

import java.time.DayOfWeek

object DaysOfWeekMask {
  const val MONDAY = 1 shl 0
  const val TUESDAY = 1 shl 1
  const val WEDNESDAY = 1 shl 2
  const val THURSDAY = 1 shl 3
  const val FRIDAY = 1 shl 4
  const val SATURDAY = 1 shl 5
  const val SUNDAY = 1 shl 6

  const val WEEKDAYS = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY
  const val WEEKENDS = SATURDAY or SUNDAY
  const val EVERY_DAY = WEEKDAYS or WEEKENDS

  val orderedDays: List<DayOfWeek> = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY,
  )

  fun bitFor(day: DayOfWeek): Int = when (day) {
    DayOfWeek.MONDAY -> MONDAY
    DayOfWeek.TUESDAY -> TUESDAY
    DayOfWeek.WEDNESDAY -> WEDNESDAY
    DayOfWeek.THURSDAY -> THURSDAY
    DayOfWeek.FRIDAY -> FRIDAY
    DayOfWeek.SATURDAY -> SATURDAY
    DayOfWeek.SUNDAY -> SUNDAY
  }

  fun shortLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Mon"
    DayOfWeek.TUESDAY -> "Tue"
    DayOfWeek.WEDNESDAY -> "Wed"
    DayOfWeek.THURSDAY -> "Thu"
    DayOfWeek.FRIDAY -> "Fri"
    DayOfWeek.SATURDAY -> "Sat"
    DayOfWeek.SUNDAY -> "Sun"
  }

  fun singleLetter(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "M"
    DayOfWeek.TUESDAY -> "T"
    DayOfWeek.WEDNESDAY -> "W"
    DayOfWeek.THURSDAY -> "T"
    DayOfWeek.FRIDAY -> "F"
    DayOfWeek.SATURDAY -> "S"
    DayOfWeek.SUNDAY -> "S"
  }

  fun contains(mask: Int, day: DayOfWeek): Boolean = (mask and bitFor(day)) != 0

  fun toggle(mask: Int, day: DayOfWeek): Int {
    val toggled = mask xor bitFor(day)
    return if (toggled == 0) mask else toggled
  }

  fun formatSummary(mask: Int): String = when (mask) {
    EVERY_DAY -> "Every day"
    WEEKDAYS -> "Weekdays"
    WEEKENDS -> "Weekends"
    0 -> "No days"
    else -> orderedDays.filter { contains(mask, it) }.joinToString(", ") { shortLabel(it) }
  }
}
