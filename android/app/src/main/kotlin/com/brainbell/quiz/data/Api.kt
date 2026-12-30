package com.brainbell.quiz.data

import android.util.Log
import com.brainbell.quiz.BuildConfig
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface Api {
  @POST("auth/register") suspend fun register(@Body body: RegisterBody): TokenResponse
  @POST("auth/login") suspend fun login(@Body body: LoginBody): TokenResponse
  @POST("auth/google") suspend fun googleLogin(@Body body: GoogleBody): TokenResponse
  @POST("auth/forgot-password") suspend fun forgotPassword(@Body body: EmailBody)
  @POST("auth/logout") suspend fun logout()

  @GET("app-version") suspend fun appVersion(@Query("version") version: String): Envelope<AppUpdate>

  @GET("me") suspend fun me(): Envelope<Profile>
  @PATCH("me") suspend fun updateName(@Body body: NameBody): Envelope<Profile>
  @HTTP(method = "DELETE", path = "me", hasBody = true) suspend fun deleteAccount(@Body body: PasswordBody): Response<Unit>

  @GET("questions") suspend fun questions(@Query("page") page: Int): QuestionPage
  @GET("questions/{id}") suspend fun question(@Path("id") id: Long): Envelope<Question>
  @POST("questions/{id}/answer") suspend fun answer(@Path("id") id: Long, @Body body: AnswerBody): Envelope<Question>

  /** [date] is this phone's own day, such as 2026-12-30. */
  @GET("today") suspend fun today(@Query("date") date: String): Envelope<Today>
  @PUT("events/{id}/interested") suspend fun setInterested(@Path("id") id: Long, @Body body: InterestedBody): Response<Unit>
}

private val json = Json { ignoreUnknownKeys = true } // the server can add fields without breaking old apps

fun parseApiError(body: String?): ApiError =
  try {
    json.decodeFromString(body.orEmpty())
  } catch (e: SerializationException) {
    ApiError() // not JSON, such as an error page from a proxy
  }

/** Plain words for a failed request. */
fun messageFor(e: Exception): String {
  if (e is IOException) return "No connection. Check your internet and try again."
  if (e is HttpException) {
    if (e.code() == 404) return "This is not available any more."
    val error = parseApiError(e.response()?.errorBody()?.string())
    if (e.code() == 422) error.errors.values.firstOrNull()?.firstOrNull()?.let { return it }
    if (e.code() == 403 && error.message.isNotEmpty()) return error.message // blocked account
  } else {
    Log.e("Api", "Unexpected error", e)
  }
  return "Something went wrong. Please try again."
}

fun createApi(session: Session): Api {
  val client =
    OkHttpClient.Builder()
      .addInterceptor { chain ->
        val sentToken = session.token.value
        val request =
          chain.request().newBuilder()
            .header("Accept", "application/json")
            .apply { sentToken?.let { header("Authorization", "Bearer $it") } }
            .build()
        val response = chain.proceed(request)
        // Token was removed on the server: log out here too
        if (response.code == 401 && sentToken != null && sentToken == session.token.value) {
          session.clear()
        }
        response
      }
      .build()

  return Retrofit.Builder()
    .baseUrl(BuildConfig.API_URL)
    .client(client)
    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
    .build()
    .create(Api::class.java)
}
