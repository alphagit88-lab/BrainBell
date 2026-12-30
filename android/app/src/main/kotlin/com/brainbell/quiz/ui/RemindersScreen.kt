package com.brainbell.quiz.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brainbell.quiz.R
import com.brainbell.quiz.data.Reminder
import com.brainbell.quiz.data.Reminders
import com.brainbell.quiz.data.timeLabel
import com.brainbell.quiz.ui.theme.ErrorText
import com.brainbell.quiz.ui.theme.Navy
import com.brainbell.quiz.ui.theme.SuccessContainer
import com.brainbell.quiz.ui.theme.SuccessText
import com.brainbell.quiz.ui.theme.Sunny
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun RemindersScreen(reminders: Reminders, onBack: () -> Unit) {
  val context = LocalContext.current
  val list by reminders.list.collectAsStateWithLifecycle()
  var now by remember(list) { mutableStateOf(LocalDateTime.now()) }
  var alertsOn by remember { mutableStateOf(notificationsOn(context)) }
  var exact by remember { mutableStateOf(reminders.exactAllowed()) }
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    reminders.check() // the exact time permission may have just changed
    now = LocalDateTime.now()
    alertsOn = notificationsOn(context)
    exact = reminders.exactAllowed()
  }
  var skipped by rememberSaveable { mutableStateOf(false) }
  var adding by rememberSaveable { mutableStateOf(false) }
  var deleting by remember { mutableStateOf<Reminder?>(null) }
  val turnOn = rememberTurnOnNotifications { alertsOn = notificationsOn(context) }

  if (!alertsOn && !skipped) {
    TurnOnScreen(turnOn, onSkip = { skipped = true })
    return
  }

  PageWithButton(button = { PrimaryButton("Add a reminder", onClick = { adding = true }) }) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      SecondaryButton("Back", Modifier, R.drawable.ic_back, onClick = onBack)
      Pill("Today", R.drawable.ic_bell, Sunny, Navy)
    }
    Text("Water & Meds", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
    Text(
      if (list.isEmpty()) "Add your first reminder. We will ring every day at that time." else "Tap Done when you finish each one.",
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (!alertsOn) {
      AppCard {
        Text("Alerts are off, so your phone will not ring.", color = MaterialTheme.colorScheme.error)
        SecondaryButton("Turn on", icon = R.drawable.ic_bell, onClick = turnOn)
      }
    } else if (!exact && list.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      AppCard {
        Text("Your phone may ring a little late.")
        SecondaryButton("Ring on time", icon = R.drawable.ic_clock) {
          context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
        }
      }
    }
    list.forEach { ReminderCard(it, now, onDone = { done -> reminders.setDone(it.id, done) }, onDelete = { deleting = it }) }
  }

  if (adding) {
    AddDialog(onAdd = reminders::add) { adding = false }
  }
  deleting?.let {
    AlertDialog(
      onDismissRequest = { deleting = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Delete this reminder?") },
      text = { Text("${it.title}, ${timeLabel(it.time)}. It will not ring again.") },
      confirmButton = {
        DialogButtons {
          SecondaryButton("Keep it", onClick = { deleting = null })
          PrimaryButton(
            "Delete",
            onClick = {
              reminders.remove(it.id)
              deleting = null
            },
            color = ErrorText,
          )
        }
      },
    )
  }
}

@Composable
private fun ReminderCard(reminder: Reminder, now: LocalDateTime, onDone: (Boolean) -> Unit, onDelete: () -> Unit) {
  val done = reminder.isDone(now.toLocalDate())
  val due = reminder.isDue(now)

  AppCard(borderColor = if (due) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant) {
    FlowRow(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      itemVerticalAlignment = Alignment.CenterVertically,
    ) {
      IconText(timeLabel(reminder.time), R.drawable.ic_clock, MaterialTheme.colorScheme.onSurfaceVariant)
      when {
        done -> Pill("Done", R.drawable.ic_check, SuccessContainer, SuccessText)
        due -> Pill("Due now", R.drawable.ic_bell, Sunny, Navy)
        else -> Pill("Later", R.drawable.ic_clock, MaterialTheme.colorScheme.primaryContainer, Navy)
      }
    }
    Text(reminder.title, style = MaterialTheme.typography.titleLarge)
    when {
      done -> SecondaryButton("Not done yet") { onDone(false) }
      due -> PrimaryButton("Done", onClick = { onDone(true) })
      else -> SecondaryButton("Done", icon = R.drawable.ic_check) { onDone(true) }
    }
    TextButton(onDelete, Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
      IconText("Delete", R.drawable.ic_trash, ErrorText)
    }
  }
}

@Composable
private fun AddDialog(onAdd: (String, Int) -> Unit, onClose: () -> Unit) {
  val context = LocalContext.current
  var title by rememberSaveable { mutableStateOf("") }
  var minute by rememberSaveable { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }

  AlertDialog(
    onDismissRequest = onClose,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Add a reminder") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextInput("What?", title, { title = it.take(60) }, "e.g. Drink water", null, contentType = null, imeAction = ImeAction.Done)
        Text("What time?", style = MaterialTheme.typography.labelLarge)
        SecondaryButton(timeLabel(LocalTime.of(minute / 60, minute % 60)), icon = R.drawable.ic_clock) {
          TimePickerDialog(
              context,
              { _, h, m -> minute = h * 60 + m },
              minute / 60,
              minute % 60,
              DateFormat.is24HourFormat(context),
            )
            .show()
        }
      }
    },
    confirmButton = {
      DialogButtons {
        PrimaryButton(
          "Save",
          title.isNotBlank(),
          {
            onAdd(title, minute)
            onClose()
          },
        )
        SecondaryButton("Cancel", onClick = onClose)
      }
    },
  )
}

@Composable
private fun TurnOnScreen(onTurnOn: () -> Unit, onSkip: () -> Unit) {
  PageWithButton(
    button = {
      PrimaryButton("Turn on", onClick = onTurnOn)
      SecondaryButton("Not now", onClick = onSkip)
    },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(Modifier.padding(top = 96.dp)) { MascotCircle(168.dp) }
    Text(
      "Get a ring when it is time",
      Modifier.semantics { heading() },
      style = MaterialTheme.typography.headlineLarge,
      textAlign = TextAlign.Center,
    )
    Text(
      "Turn on notifications so we can remind you about water and medicine.",
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

/** Asks Android for permission. Once Android stops asking, it opens the settings instead. */
@Composable
private fun rememberTurnOnNotifications(onResult: () -> Unit): () -> Unit {
  val context = LocalContext.current
  val activity = LocalActivity.current
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return { openNotificationSettings(context) }

  val permission = Manifest.permission.POST_NOTIFICATIONS
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (!granted && activity?.shouldShowRequestPermissionRationale(permission) == false) openNotificationSettings(context)
      onResult()
    }
  return { launcher.launch(permission) }
}

fun openNotificationSettings(context: Context) =
  context.startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
  )
