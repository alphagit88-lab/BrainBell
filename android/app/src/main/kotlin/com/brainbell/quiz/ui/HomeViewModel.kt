package com.brainbell.quiz.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.InterestedBody
import com.brainbell.quiz.data.Profile
import com.brainbell.quiz.data.Question
import com.brainbell.quiz.data.Today
import com.brainbell.quiz.data.messageFor
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

class HomeViewModel(private val api: Api) : ViewModel() {
  var profile by mutableStateOf<Profile?>(null) // the Profile tab sets it after a name change

  /** Null until the first load finishes. */
  var questions by mutableStateOf<List<Question>?>(null)
    private set

  /** Events, puzzles and mood messages. Null until the first load finishes. */
  var today by mutableStateOf<Today?>(null)
    private set

  /** The event whose "Interested" is being saved. */
  var savingEvent by mutableStateOf<Long?>(null)
    private set

  private var loadedOn: LocalDate? = null

  var hasMore by mutableStateOf(false)
    private set

  var busy by mutableStateOf(false)
    private set

  var message by mutableStateOf<String?>(null)
    private set

  private var page = 1

  fun refresh() = load {
    profile = api.me().data
    questions = fetch(1)
    val day = LocalDate.now()
    today = api.today(day.toString()).data
    loadedOn = day
  }

  /** For the pages behind Home: a new day brings new puzzles. */
  fun refreshIfOld() {
    if (loadedOn != LocalDate.now()) refresh()
  }

  fun setInterested(id: Long, interested: Boolean) {
    if (savingEvent != null) return
    savingEvent = id
    message = null
    viewModelScope.launch {
      try {
        val response = api.setInterested(id, InterestedBody(interested))
        if (!response.isSuccessful) throw HttpException(response)
        today = today?.let { now -> now.copy(events = now.events.map { if (it.id == id) it.copy(interested = interested) else it }) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        message = messageFor(e)
      } finally {
        savingEvent = null
      }
    }
  }

  fun loadMore() = load {
    val more = fetch(page + 1)
    // A question that opened meanwhile shifts the pages, so one can arrive twice
    questions = (questions.orEmpty() + more).distinctBy { it.id }
  }

  private suspend fun fetch(number: Int): List<Question> {
    val result = api.questions(number)
    page = result.meta.currentPage
    hasMore = page < result.meta.lastPage
    return result.data
  }

  private fun load(block: suspend () -> Unit) {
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
