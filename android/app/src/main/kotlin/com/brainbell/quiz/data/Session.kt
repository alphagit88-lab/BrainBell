package com.brainbell.quiz.data

import android.content.Context
import androidx.core.content.edit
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
    prefs.edit { remove("token") }
    _token.value = null
  }
}
