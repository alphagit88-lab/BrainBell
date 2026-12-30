package com.brainbell.quiz.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.AlarmManagerCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.brainbell.quiz.MainActivity
import com.brainbell.quiz.QuizApp
import com.brainbell.quiz.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Rings every day at [minute], counted from midnight. The dates are days like "2026-12-30". */
@Serializable
data class Reminder(
  val id: Int,
  val title: String,
  val minute: Int,
  val doneOn: String? = null,
  val alertedOn: String? = null,
) {
  val time: LocalTime
    get() = LocalTime.of(minute / 60, minute % 60)

  fun isDone(day: LocalDate) = doneOn == day.toString()

  fun isDue(now: LocalDateTime) = !isDone(now.toLocalDate()) && !time.isAfter(now.toLocalTime())

  /** Due, and today's alert has not been shown yet. */
  fun needsAlert(now: LocalDateTime) = isDue(now) && alertedOn != now.toLocalDate().toString()
}

/** When the phone must wake up next, or null without reminders. */
fun nextAlarm(reminders: List<Reminder>, now: LocalDateTime): LocalDateTime? =
  reminders.minOfOrNull {
    val today = now.toLocalDate().atTime(it.time)
    if (today.isAfter(now)) today else today.plusDays(1)
  }

/** Kept on this phone only. They survive a log out, so medicine alerts never stop by surprise. */
class Reminders(private val context: Context) {
  private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
  private val alarms = context.getSystemService(AlarmManager::class.java)
  private val notifications = NotificationManagerCompat.from(context)

  private val _list = MutableStateFlow(prefs.getString("list", null)?.let { Json.decodeFromString<List<Reminder>>(it) }.orEmpty())
  val list: StateFlow<List<Reminder>> = _list

  init {
    context
      .getSystemService(NotificationManager::class.java)
      .createNotificationChannel(NotificationChannel(CHANNEL, "Water & Meds", NotificationManager.IMPORTANCE_HIGH))
  }

  fun add(title: String, minute: Int) {
    val reminder = Reminder((_list.value.maxOfOrNull { it.id } ?: 0) + 1, title.trim(), minute)
    // A time that has already passed starts ringing tomorrow
    val passed = reminder.needsAlert(LocalDateTime.now())
    save(_list.value + if (passed) reminder.copy(alertedOn = LocalDate.now().toString()) else reminder)
    check()
  }

  fun remove(id: Int) {
    save(_list.value.filter { it.id != id })
    notifications.cancel(id)
    check()
  }

  fun setDone(id: Int, done: Boolean) {
    save(_list.value.map { if (it.id == id) it.copy(doneOn = LocalDate.now().toString().takeIf { done }) else it })
    notifications.cancel(id)
  }

  /** Shows the alerts that are due, also ones missed while the phone was off, and sets the next alarm. */
  fun check() {
    val now = LocalDateTime.now()
    val (alert, rest) = _list.value.partition { it.needsAlert(now) }
    if (alert.isNotEmpty()) {
      alert.forEach(::notify)
      save(rest + alert.map { it.copy(alertedOn = now.toLocalDate().toString()) })
    }

    val alarm = broadcast(0, Intent(context, ReminderReceiver::class.java))
    val next = nextAlarm(_list.value, now)
    if (next == null) {
      alarms.cancel(alarm)
      return
    }
    val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    if (exactAllowed()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
    else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
  }

  /** Without this permission (Android 14+ asks for it) Android may ring late. */
  fun exactAllowed() = AlarmManagerCompat.canScheduleExactAlarms(alarms)

  private fun notify(reminder: Reminder) {
    if (!notifications.areNotificationsEnabled()) return
    val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val done =
      Intent(context, ReminderReceiver::class.java)
        .setAction(ACTION_DONE)
        .putExtra("id", reminder.id)
        .putExtra("day", LocalDate.now().toString())
    val notification =
      NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_bell)
        .setContentTitle(reminder.title)
        .setContentText("Tap Done when you finish.")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
        .addAction(R.drawable.ic_check, "Done", broadcast(reminder.id, done))
        .build()
    try {
      notifications.notify(reminder.id, notification)
    } catch (_: SecurityException) {
      // Notifications were turned off a moment ago; the app still shows "Due now"
    }
  }

  private fun broadcast(code: Int, intent: Intent) =
    PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

  private fun save(reminders: List<Reminder>) {
    _list.value = reminders.sortedBy { it.minute }
    prefs.edit { putString("list", Json.encodeToString(_list.value)) }
  }

  companion object {
    const val ACTION_DONE = "done"
    private const val CHANNEL = "reminders"
  }
}

/** Runs for the alarm, the Done button, and when a restart or clock change would lose the alarm. */
class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val reminders = (context.applicationContext as QuizApp).reminders
    if (intent.action == Reminders.ACTION_DONE) {
      val id = intent.getIntExtra("id", 0)
      // Done on yesterday's alert must not tick off today's medicine
      if (intent.getStringExtra("day") == LocalDate.now().toString()) reminders.setDone(id, true)
      else NotificationManagerCompat.from(context).cancel(id)
    } else {
      reminders.check()
    }
  }
}
