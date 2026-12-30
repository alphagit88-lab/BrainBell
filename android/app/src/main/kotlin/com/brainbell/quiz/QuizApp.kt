package com.brainbell.quiz

import android.app.Application
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.Reminders
import com.brainbell.quiz.data.Session
import com.brainbell.quiz.data.createApi
import com.brainbell.quiz.data.createNewsChannel
import com.brainbell.quiz.data.followNews
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class QuizApp : Application() {
  lateinit var session: Session
    private set

  lateinit var api: Api
    private set

  lateinit var reminders: Reminders
    private set

  override fun onCreate() {
    super.onCreate()
    session = Session(this)
    api = createApi(session)
    reminders = Reminders(this)
    reminders.check()

    createNewsChannel(this)
    MainScope().launch { session.token.map { it != null }.distinctUntilChanged().collect(::followNews) }
  }
}
