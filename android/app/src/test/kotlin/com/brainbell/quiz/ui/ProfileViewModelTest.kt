package com.brainbell.quiz.ui

import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.PasswordBody
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
  private var loggedOut = false

  private fun viewModel(reply: Response<Unit>): ProfileViewModel {
    val unused =
      Proxy.newProxyInstance(Api::class.java.classLoader, arrayOf(Api::class.java)) { _, method, _ -> error(method.name) } as Api
    val api =
      object : Api by unused {
        override suspend fun deleteAccount(body: PasswordBody) = reply
      }
    return ProfileViewModel(api) { loggedOut = true }
  }

  @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun tearDown() = Dispatchers.resetMain()

  @Test
  fun wrongPasswordKeepsTheUserLoggedInAndSaysWhy() {
    val body = """{"message":"x","errors":{"password":["The password is incorrect."]}}""".toResponseBody()
    val vm = viewModel(Response.error(422, body))
    vm.deleteAccount("nope")
    assertFalse(loggedOut)
    assertEquals("The password is incorrect.", vm.message)
  }

  @Test
  fun deletedAccountIsLoggedOut() {
    viewModel(Response.success(204, null as Unit?)).deleteAccount("right")
    assertTrue(loggedOut)
  }
}
