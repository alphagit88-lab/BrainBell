package com.brainbell.quiz.ui

import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.EmailBody
import com.brainbell.quiz.data.GoogleBody
import com.brainbell.quiz.data.LoginBody
import com.brainbell.quiz.data.RegisterBody
import com.brainbell.quiz.data.Session
import com.brainbell.quiz.data.parseApiError
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

class AuthViewModel(private val api: Api, private val session: Session) : ViewModel() {
  // Typed text lives here, not in saved state, so a password is never written to disk
  var name by mutableStateOf("")
  var email by mutableStateOf("")
  var password by mutableStateOf("")

  var busy by mutableStateOf(false)
    private set

  var message by mutableStateOf<String?>(null)
  var fieldErrors by mutableStateOf<Map<String, String>>(emptyMap())
    private set

  var resetSent by mutableStateOf(false)
    private set

  fun register() = submit {
    session.save(api.register(RegisterBody(name.trim(), email.trim(), password, Build.MODEL)).token)
  }

  fun login() = submit { session.save(api.login(LoginBody(email.trim(), password, Build.MODEL)).token) }

  fun google(idToken: String) = submit { session.save(api.googleLogin(GoogleBody(idToken, Build.MODEL)).token) }

  fun forgotPassword() = submit {
    api.forgotPassword(EmailBody(email.trim()))
    resetSent = true
  }

  private fun submit(block: suspend () -> Unit) {
    if (busy) return // ignore double taps
    busy = true
    message = null
    fieldErrors = emptyMap()
    viewModelScope.launch {
      try {
        block()
      } catch (e: CancellationException) {
        throw e
      } catch (e: HttpException) {
        val error = parseApiError(e.response()?.errorBody()?.string())
        fieldErrors = error.errors.mapValues { it.value.first() }
        if (fieldErrors.isEmpty()) {
          message =
            when (e.code()) {
              403, 503 -> error.message.ifEmpty { TRY_AGAIN }
              429 -> "Too many tries. Please wait a minute."
              else -> TRY_AGAIN
            }
        }
      } catch (e: IOException) {
        message = "No connection. Check your internet and try again."
      } catch (e: Exception) {
        Log.e("Auth", "Unexpected error", e)
        message = TRY_AGAIN
      } finally {
        busy = false
      }
    }
  }

  private companion object {
    const val TRY_AGAIN = "Something went wrong. Please try again."
  }
}
