package com.brainbell.quiz.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brainbell.quiz.data.AnswerBody
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.Question
import com.brainbell.quiz.data.messageFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

class QuestionViewModel(private val api: Api, private val id: Long) : ViewModel() {
  var question by mutableStateOf<Question?>(null)
    private set

  var pickedId by mutableStateOf<Long?>(null)
  var busy by mutableStateOf(false)
    private set

  var message by mutableStateOf<String?>(null)
    private set

  init {
    load()
  }

  fun load() = run { question = api.question(id).data }

  fun submit() {
    val picked = pickedId ?: return
    run {
      question =
        try {
          api.answer(id, AnswerBody(picked)).data
        } catch (e: HttpException) {
          if (e.code() != 409) throw e
          api.question(id).data // already answered or just closed: show what the server has
        }
    }
  }

  private fun run(block: suspend () -> Unit) {
    if (busy) return // ignore double taps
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
