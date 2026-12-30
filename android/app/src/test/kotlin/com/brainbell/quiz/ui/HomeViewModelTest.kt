package com.brainbell.quiz.ui

import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.Envelope
import com.brainbell.quiz.data.Event
import com.brainbell.quiz.data.InterestedBody
import com.brainbell.quiz.data.PageMeta
import com.brainbell.quiz.data.Profile
import com.brainbell.quiz.data.QuestionPage
import com.brainbell.quiz.data.Today
import java.io.IOException
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
  private var online = true
  private val unused =
    Proxy.newProxyInstance(Api::class.java.classLoader, arrayOf(Api::class.java)) { _, method, _ -> error(method.name) } as Api
  private val api =
    object : Api by unused {
      override suspend fun me() = Envelope(Profile(1, "Ann", "ann@example.com", true, 0, 0, 0, 0))
      override suspend fun questions(page: Int) = QuestionPage(emptyList(), PageMeta(1, 1))
      override suspend fun today(date: String) = Envelope(Today(listOf(event(1), event(2)), emptyList(), emptyMap()))
      override suspend fun setInterested(id: Long, body: InterestedBody): Response<Unit> =
        if (online) Response.success(204, null as Unit?) else throw IOException()
    }

  private fun event(id: Long) = Event(id, "Trip", "trip", "Kandy", null, "2027-01-10T03:30:00+00:00", false)

  @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun tearDown() = Dispatchers.resetMain()

  @Test
  fun interestedChangesOnlyThatEventAndOnlyWhenSaved() {
    val vm = HomeViewModel(api)
    vm.refresh()

    vm.setInterested(2, true)
    assertEquals(listOf(false, true), vm.today!!.events.map { it.interested })

    online = false
    vm.setInterested(2, false)
    assertEquals(listOf(false, true), vm.today!!.events.map { it.interested })
    assertNotNull(vm.message)
    assertNull(vm.savingEvent)
  }
}
