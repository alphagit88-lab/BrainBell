package com.brainbell.quiz.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderTest {
  private val today = LocalDate.of(2026, 12, 30)
  private val noon = Reminder(1, "Water", 12 * 60)

  @Test
  fun alertsOnceADay() {
    assertFalse(noon.needsAlert(today.atTime(11, 59)))
    assertTrue(noon.needsAlert(today.atTime(12, 0)))
    val alerted = noon.copy(alertedOn = today.toString())
    assertFalse(alerted.needsAlert(today.atTime(12, 5)))
    assertTrue(alerted.isDue(today.atTime(12, 5)))
    assertTrue(alerted.needsAlert(today.plusDays(1).atTime(12, 0)))
  }

  @Test
  fun doneLastsOneDay() {
    val done = noon.copy(doneOn = today.toString())
    assertFalse(done.needsAlert(today.atTime(13, 0)))
    assertTrue(done.needsAlert(today.plusDays(1).atTime(13, 0)))
  }

  @Test
  fun nextAlarmIsTheSoonest() {
    val morning = Reminder(2, "Vitamins", 8 * 60)
    assertEquals(today.atTime(12, 0), nextAlarm(listOf(morning, noon), today.atTime(9, 0)))
    assertEquals(today.plusDays(1).atTime(8, 0), nextAlarm(listOf(morning, noon), today.atTime(12, 0)))
    assertNull(nextAlarm(emptyList(), today.atTime(9, 0)))
  }
}
