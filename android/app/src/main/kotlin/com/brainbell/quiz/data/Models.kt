package com.brainbell.quiz.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class Envelope<T>(val data: T)

@Serializable
data class RegisterBody(
  val name: String,
  val email: String,
  val password: String,
  @SerialName("device_name") val deviceName: String,
)

@Serializable
data class LoginBody(
  val email: String,
  val password: String,
  @SerialName("device_name") val deviceName: String,
)

@Serializable
data class GoogleBody(
  @SerialName("id_token") val idToken: String,
  @SerialName("device_name") val deviceName: String,
)

@Serializable data class EmailBody(val email: String)

@Serializable data class NameBody(val name: String)

@Serializable data class PasswordBody(val password: String)

@Serializable data class TokenResponse(val token: String)

@Serializable
data class Profile(
  val id: Long,
  val name: String,
  val email: String,
  @SerialName("has_password") val hasPassword: Boolean, // false for Google accounts
  val points: Int,
  val answered: Int,
  val correct: Int,
  val accuracy: Int,
)

@Serializable
data class Question(
  val id: Long,
  val body: String,
  @SerialName("opens_at") val opensAt: String?,
  @SerialName("closes_at") val closesAt: String?,
  @SerialName("can_answer") val canAnswer: Boolean,
  val options: List<Option>,
  @SerialName("my_answer") val myAnswer: MyAnswer?,
  // The server leaves these two out until the user has answered or the question has closed
  @SerialName("correct_option_id") val correctOptionId: Long? = null,
  val explanation: String? = null,
)

@Serializable data class Option(val id: Long, val body: String)

@Serializable
data class MyAnswer(
  @SerialName("option_id") val optionId: Long,
  @SerialName("is_correct") val isCorrect: Boolean,
  @SerialName("points_awarded") val pointsAwarded: Int,
)

@Serializable data class AnswerBody(@SerialName("option_id") val optionId: Long)

@Serializable data class QuestionPage(val data: List<Question>, val meta: PageMeta)

@Serializable
data class PageMeta(@SerialName("current_page") val currentPage: Int, @SerialName("last_page") val lastPage: Int)

/** What the admin has sent for today. */
@Serializable
data class Today(
  val events: List<Event>,
  val puzzles: List<Puzzle>,
  @SerialName("mood_messages") val moodMessages: Map<String, String>,
)

@Serializable
data class Event(
  val id: Long,
  val title: String,
  val kind: String,
  val place: String,
  val details: String?,
  @SerialName("starts_at") val startsAt: String,
  val interested: Boolean,
)

@Serializable data class Puzzle(val id: Long, val kind: String, val body: String, val answer: String)

@Serializable data class InterestedBody(val interested: Boolean)

/** [update] is "none", "optional" or "required". */
@Serializable data class AppUpdate(val update: String, val message: String?)

/** What Laravel sends with a 4xx reply. */
@Serializable
data class ApiError(val message: String = "", val errors: Map<String, List<String>> = emptyMap())
