package com.brainbell.quiz.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The server sends UTC; people read their own phone's time. */
fun localTime(serverTime: String, zone: ZoneId = ZoneId.systemDefault()): LocalDateTime =
  OffsetDateTime.parse(serverTime).atZoneSameInstant(zone).toLocalDateTime()

fun dayLabel(day: LocalDate, today: LocalDate = LocalDate.now()): String =
  when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    today.plusDays(1) -> "Tomorrow"
    else -> day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "MMM d" else "MMM d, yyyy"))
  }

fun timeLabel(time: LocalTime): String = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

fun closesLabel(closes: LocalDateTime, today: LocalDate = LocalDate.now()): String {
  val time = timeLabel(closes.toLocalTime())
  return if (closes.toLocalDate() == today) "Closes $time" else "Closes ${dayLabel(closes.toLocalDate(), today)}, $time"
}

fun eventTime(starts: LocalDateTime, today: LocalDate = LocalDate.now()): String {
  val day = starts.toLocalDate()
  val weekday = if (day <= today.plusDays(1)) "" else day.format(DateTimeFormatter.ofPattern("EEE, "))
  return "$weekday${dayLabel(day, today)}, ${timeLabel(starts.toLocalTime())}"
}

fun greeting(hour: Int): String =
  when (hour) {
    in 5..11 -> "Good morning,"
    in 12..16 -> "Good afternoon,"
    else -> "Good evening,"
  }
