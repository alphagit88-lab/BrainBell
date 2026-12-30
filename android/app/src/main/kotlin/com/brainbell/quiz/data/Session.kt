package com.brainbell.quiz.data

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Holds the login token. The UI watches [token]: null means "show login". */
class Session(context: Context) {
  private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
  private val _token = MutableStateFlow(prefs.getString("token", null))
  val token: StateFlow<String?> = _token

  fun save(token: String) {
    prefs.edit { putString("token", token) }
    _token.value = token
  }

  fun clear() {
    prefs.edit {
      remove("token")
      remove("mood") // the next person on this phone must not see it
    }
    _token.value = null
  }

  /** True the first time only: asking about notifications again and again is annoying. */
  fun shouldAskNotifications(): Boolean {
    val first = !prefs.getBoolean("askedNotifications", false)
    prefs.edit { putBoolean("askedNotifications", true) }
    return first
  }

  /** Today's mood. It stays on this phone. */
  fun mood(): Mood? = moodOn(LocalDate.now(), prefs.getString("mood", null))

  fun saveMood(mood: Mood) = prefs.edit { putString("mood", moodEntry(mood, LocalDate.now())) }
}
