package com.brainbell.quiz.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ApiErrorTest {
  @Test
  fun readsFieldErrors() {
    val error = parseApiError("""{"message":"Taken.","errors":{"email":["Taken."]}}""")
    assertEquals(listOf("Taken."), error.errors["email"])
  }

  @Test
  fun survivesRepliesThatAreNotJson() {
    assertEquals(ApiError(), parseApiError("<html>502</html>"))
    assertEquals(ApiError(), parseApiError(null))
  }
}
