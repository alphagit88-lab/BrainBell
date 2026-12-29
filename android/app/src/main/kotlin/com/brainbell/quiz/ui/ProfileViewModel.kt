package com.brainbell.quiz.ui

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.NameBody
import com.brainbell.quiz.data.PasswordBody
import com.brainbell.quiz.data.Profile
import com.brainbell.quiz.data.messageFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

class ProfileViewModel(private val api: Api, private val endSession: () -> Unit) : ViewModel() {
  var busy by mutableStateOf(false)
    private set

  /** Shown inside the open dialog. */
  var message by mutableStateOf<String?>(null)

  fun saveName(name: String, onSaved: (Profile) -> Unit) = run { onSaved(api.updateName(NameBody(name.trim())).data) }

  /** Leaves the app only after the server confirms, so nobody thinks their data is gone when it is not. */
  fun deleteAccount(password: String) = run {
    val response = api.deleteAccount(PasswordBody(password))
    if (!response.isSuccessful) throw HttpException(response)
    endSession()
  }

  fun logout() = run {
    try {
      api.logout()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w("Profile", "Logged out on this phone only", e)
    }
    endSession()
  }

  private fun run(block: suspend () -> Unit) {
    if (busy) return
    busy = true
    message = null
    viewModelScope.launch {
      try {
        block()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        message = messageFor(e)
      } finally {
        busy = false
      }
    }
  }
}
