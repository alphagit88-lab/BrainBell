package com.brainbell.quiz.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.brainbell.quiz.BuildConfig
import com.brainbell.quiz.MainActivity
import com.brainbell.quiz.R
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

private const val CHANNEL = "news" // the server uses this name too

// Same names as backend/config/services.php
private val TOPIC = if (BuildConfig.DEBUG) "members-test" else "members"

fun createNewsChannel(context: Context) =
  context
    .getSystemService(NotificationManager::class.java)
    .createNotificationChannel(NotificationChannel(CHANNEL, "New questions and events", NotificationManager.IMPORTANCE_HIGH))

/** Only logged-in people get news. Firebase can give up when the internet is bad, so this runs at every app start. */
fun followNews(loggedIn: Boolean) {
  val messaging = FirebaseMessaging.getInstance()
  if (loggedIn) messaging.subscribeToTopic(TOPIC) else messaging.unsubscribeFromTopic(TOPIC)
}

/** Android shows the alert itself, except while the app is open: then it comes here. */
class PushService : FirebaseMessagingService() {
  override fun onMessageReceived(message: RemoteMessage) {
    val news = message.notification ?: return
    val notifications = NotificationManagerCompat.from(this)
    if (!notifications.areNotificationsEnabled()) return
    val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val notification =
      NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_bell)
        .setContentTitle(news.title)
        .setContentText(news.body)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
        .build()
    try {
      notifications.notify(news.tag, 0, notification)
    } catch (_: SecurityException) {
      // Notifications were turned off a moment ago
    }
  }
}
