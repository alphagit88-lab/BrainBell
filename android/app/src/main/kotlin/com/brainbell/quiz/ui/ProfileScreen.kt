package com.brainbell.quiz.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.brainbell.quiz.R
import com.brainbell.quiz.data.Profile
import com.brainbell.quiz.ui.theme.ErrorText
import com.brainbell.quiz.ui.theme.Navy
import com.brainbell.quiz.ui.theme.Sunny

@Composable
fun ProfileScreen(vm: ProfileViewModel, home: HomeViewModel) {
  val profile = home.profile
  var editing by rememberSaveable { mutableStateOf(false) }
  var deleting by rememberSaveable { mutableStateOf(false) }

  Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("Profile", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)

    if (profile == null) {
      home.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
      SecondaryButton("Try again", enabled = !home.busy, onClick = home::refresh)
    } else {
      AppCard {
        Text("Name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(profile.name, style = MaterialTheme.typography.titleLarge)
        Text(profile.email, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SecondaryButton("Edit name", icon = R.drawable.ic_edit) { editing = true }
      }
      PairRow {
        StatCard("Points", profile.points.toString(), R.drawable.ic_star, Modifier.weight(1f).fillMaxHeight())
        StatCard("Accuracy", "${profile.accuracy}%", R.drawable.ic_target, Modifier.weight(1f).fillMaxHeight())
      }
      AppCard {
        Row(
          Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
          Arrangement.spacedBy(12.dp),
          Alignment.CenterVertically,
        ) {
          Text("Questions answered", Modifier.weight(1f))
          Text(profile.answered.toString(), style = MaterialTheme.typography.titleLarge)
        }
      }
    }

    NotificationRow()
    SecondaryButton(
      if (vm.busy) "Please wait..." else "Log out",
      icon = R.drawable.ic_logout,
      enabled = !vm.busy,
      onClick = vm::logout,
    )
    if (profile != null) {
      TextButton(onClick = { deleting = true }, Modifier.align(Alignment.CenterHorizontally).heightIn(min = 56.dp)) {
        IconText("Delete account", R.drawable.ic_trash, ErrorText)
      }
    }
  }

  if (editing && profile != null) {
    EditNameDialog(vm, profile, onSaved = { home.profile = it }) {
      editing = false
      vm.message = null
    }
  }
  if (deleting && profile != null) {
    DeleteDialog(vm, profile) {
      deleting = false
      vm.message = null
    }
  }
}

/** Android already has the on/off switch, so this opens it. */
@Composable
private fun NotificationRow() {
  val context = LocalContext.current
  var on by remember { mutableStateOf(notificationsOn(context)) }
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { on = notificationsOn(context) }

  AppCard(
    Modifier.clip(Rounded).clickable(role = Role.Button) {
      context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      )
    }
  ) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
      Text("Notification settings", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
      if (on) Pill("On", R.drawable.ic_bell, Sunny, Navy)
      else Pill("Off", R.drawable.ic_bell, MaterialTheme.colorScheme.primaryContainer, Navy)
    }
  }
}

private fun notificationsOn(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

@Composable
private fun EditNameDialog(vm: ProfileViewModel, profile: Profile, onSaved: (Profile) -> Unit, onClose: () -> Unit) {
  var name by rememberSaveable { mutableStateOf(profile.name) }
  val ready = name.isNotBlank() && !vm.busy
  val save = {
    vm.saveName(name) {
      onSaved(it)
      onClose()
    }
  }

  AlertDialog(
    onDismissRequest = onClose,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Edit name") },
    text = {
      TextInput(
        "Name", name, { name = it }, "e.g. Maya", vm.message, ContentType.PersonFullName,
        imeAction = ImeAction.Done, onDone = { if (ready) save() },
      )
    },
    confirmButton = {
      DialogButtons {
        PrimaryButton(if (vm.busy) "Please wait..." else "Save", ready, save)
        SecondaryButton("Cancel", onClick = onClose)
      }
    },
  )
}

@Composable
private fun DeleteDialog(vm: ProfileViewModel, profile: Profile, onClose: () -> Unit) {
  var password by remember { mutableStateOf("") } // not rememberSaveable: a password must not reach the disk
  val ready = (!profile.hasPassword || password.isNotEmpty()) && !vm.busy

  AlertDialog(
    onDismissRequest = onClose,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Delete your account?") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Your points and answers will be gone forever. This cannot be undone.")
        if (profile.hasPassword) {
          PasswordInput(password, { password = it }, "Your password", vm.message, ContentType.Password, onDone = {})
        } else {
          vm.message?.let {
            Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
          }
        }
      }
    },
    confirmButton = {
      DialogButtons {
        SecondaryButton("Keep my account", onClick = onClose)
        PrimaryButton(if (vm.busy) "Please wait..." else "Delete forever", ready, { vm.deleteAccount(password) }, ErrorText)
      }
    },
  )
}

@Composable
private fun DialogButtons(content: @Composable () -> Unit) {
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}
