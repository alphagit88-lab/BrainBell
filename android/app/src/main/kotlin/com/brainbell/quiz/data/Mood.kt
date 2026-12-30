package com.brainbell.quiz.data

import java.time.LocalDate

/** The messages here show only when none came from the server. */
enum class Mood(val emoji: String, val label: String, val message: String) {
  Good("😊", "Good", "That's wonderful to hear! Enjoy the rest of your day."),
  Okay("😐", "Okay", "Thanks for sharing. A small walk or a nice drink can brighten the day."),
  Low("😔", "Low", "Thank you for telling us. Be kind to yourself today. Talking to someone you trust can help."),
}

fun moodEntry(mood: Mood, day: LocalDate): String = "$day ${mood.name}"

/** The mood in [entry], or null when it is from another day. */
fun moodOn(day: LocalDate, entry: String?): Mood? = Mood.entries.find { moodEntry(it, day) == entry }
