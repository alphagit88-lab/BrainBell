package com.brainbell.quiz.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDataTest {
  private val today = LocalDate.of(2026, 12, 29)

  @Test
  fun serverTimeBecomesPhoneTime() {
    // 20:00 UTC is already the next day in Sri Lanka
    val local = localTime("2026-12-28T20:00:00+00:00", ZoneId.of("Asia/Colombo"))
    assertEquals(LocalDateTime.of(2026, 12, 29, 1, 30), local)
  }

  @Test
  fun namesNearbyDays() {
    assertEquals("Today", dayLabel(today, today))
    assertEquals("Yesterday", dayLabel(today.minusDays(1), today))
    assertTrue(dayLabel(LocalDate.of(2025, 12, 29), today).endsWith("2025"))
  }

  @Test
  fun closingDayIsShownOnlyWhenItIsNotToday() {
    assertTrue(!closesLabel(today.atTime(20, 0), today).contains("Today"))
    assertTrue(closesLabel(today.plusDays(1).atTime(20, 0), today).startsWith("Closes Tomorrow, "))
  }

  @Test
  fun greetsByTimeOfDay() {
    assertEquals("Good morning,", greeting(8))
    assertEquals("Good afternoon,", greeting(12))
    assertEquals("Good evening,", greeting(1))
  }
}
