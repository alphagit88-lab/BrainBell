package com.brainbell.quiz.ui

import com.brainbell.quiz.data.AnswerBody
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.Envelope
import com.brainbell.quiz.data.MyAnswer
import com.brainbell.quiz.data.Option
import com.brainbell.quiz.data.Question
import java.io.IOException
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class QuestionViewModelTest {
  private val open = Question(1, "2 + 2?", null, null, true, listOf(Option(10, "4"), Option(11, "5")), null)
  private val answered = open.copy(canAnswer = false, myAnswer = MyAnswer(10, true, 10), correctOptionId = 10)

  private val unused =
    Proxy.newProxyInstance(Api::class.java.classLoader, arrayOf(Api::class.java)) { _, method, _ -> error(method.name) } as Api

  private class FakeApi(unused: Api, var onServer: Question, val reply: () -> Question) : Api by unused {
    override suspend fun question(id: Long) = Envelope(onServer)
    override suspend fun answer(id: Long, body: AnswerBody) = Envelope(reply())
  }

  @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun tearDown() = Dispatchers.resetMain()

  @Test
  fun nothingIsSentUntilAnOptionIsPicked() {
    val vm = QuestionViewModel(FakeApi(unused, open) { error("sent") }, 1)
    vm.submit()
    assertEquals(open, vm.question)
  }

  @Test
  fun alreadyAnsweredShowsTheSavedResultInsteadOfAnError() {
    val api = FakeApi(unused, open) { throw HttpException(Response.error<Any>(409, "{}".toResponseBody())) }
    val vm = QuestionViewModel(api, 1)
    vm.pickedId = 11
    api.onServer = answered // the first try did arrive, only its reply was lost
    vm.submit()
    assertEquals(answered, vm.question)
    assertEquals(null, vm.message)
  }

  @Test
  fun lostConnectionKeepsThePickSoTheUserCanTryAgain() {
    val vm = QuestionViewModel(FakeApi(unused, open) { throw IOException() }, 1)
    vm.pickedId = 11
    vm.submit()
    assertTrue(vm.message!!.startsWith("No connection"))
    assertEquals(11L, vm.pickedId)
    assertTrue(!vm.busy)
  }
}
