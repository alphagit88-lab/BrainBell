package com.brainbell.quiz.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoodTest {
  private val today = LocalDate.of(2026, 12, 29)

  @Test
  fun moodLastsOneDay() {
    val entry = moodEntry(Mood.Low, today)
    assertEquals(Mood.Low, moodOn(today, entry))
    assertNull(moodOn(today.plusDays(1), entry))
    assertNull(moodOn(today, null))
  }
}
