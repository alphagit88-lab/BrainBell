package com.brainbell.quiz.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.brainbell.quiz.QuizApp
import com.brainbell.quiz.R
import com.brainbell.quiz.ui.theme.SparkText
import java.time.LocalDate

/** Everything a logged-in user sees. */
@Composable
fun MainNavigation(app: QuizApp) {
  val nav = rememberNavController()

  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (app.session.shouldAskNotifications()) ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
  }

  NavHost(nav, startDestination = "main") {
    composable("main") {
      val vm = viewModel { HomeViewModel(app.api) }
      // Also runs when coming back from a question, so an answered one moves to "Past"
      var mood by remember { mutableStateOf(app.session.mood()) }
      var today by remember { mutableStateOf(LocalDate.now()) }
      val reminders by app.reminders.list.collectAsStateWithLifecycle()
      LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refresh()
        mood = app.session.mood()
        today = LocalDate.now()
      }
      val left = reminders.count { !it.isDone(today) }
      val status = if (reminders.isEmpty()) "Add a reminder" else if (left == 0) "All done today" else "$left left today"
      Tabs(app, vm) {
        HomeScreen(
          vm,
          mood,
          status,
          onMood = { nav.navigate("mood") },
          onReminders = { nav.navigate("reminders") },
          onEvents = { nav.navigate("events") },
          onSpark = { nav.navigate("spark") },
          onOpen = { nav.navigate("question/$it") },
        )
      }
    }
    composable("reminders") { RemindersScreen(app.reminders, onBack = { nav.popBackStack() }) }
    composable("events") { EventsScreen(homeViewModel(nav, it), onBack = { nav.popBackStack() }) }
    composable("spark") { SparkScreen(homeViewModel(nav, it), onBack = { nav.popBackStack() }) }
    composable("mood") {
      val home = homeViewModel(nav, it)
      var mood by remember { mutableStateOf(app.session.mood()) }
      LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { mood = app.session.mood() } // a new day starts empty
      MoodScreen(
        mood,
        home.today?.moodMessages.orEmpty(),
        onPick = {
          app.session.saveMood(it)
          mood = it
        },
        onBack = { nav.popBackStack() },
      )
    }
    composable("question/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
      val id = entry.arguments!!.getLong("id")
      QuestionScreen(viewModel { QuestionViewModel(app.api, id) }, onBack = { nav.popBackStack() })
    }
  }
}

/** Home's own ViewModel, so the pages behind Home show the same data without loading it again. */
@Composable
private fun homeViewModel(nav: NavController, entry: NavBackStackEntry): HomeViewModel =
  viewModel(remember(entry) { nav.getBackStackEntry("main") })

@Composable
private fun Tabs(app: QuizApp, vm: HomeViewModel, home: @Composable () -> Unit) {
  var onProfile by rememberSaveable { mutableStateOf(false) }

  Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).statusBarsPadding()) {
      if (onProfile) ProfileScreen(viewModel { ProfileViewModel(app.api, app.session::clear) }, vm) else home()
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TabButton("Home", R.drawable.ic_home, !onProfile) { onProfile = false }
      TabButton("Profile", R.drawable.ic_person, onProfile) { onProfile = true }
    }
  }
}

@Composable
private fun RowScope.TabButton(text: String, @DrawableRes icon: Int, selected: Boolean, onClick: () -> Unit) {
  val color = if (selected) SparkText else MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    Modifier.weight(1f)
      .clip(Rounded)
      .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
      .selectable(selected, role = Role.Tab, onClick = onClick)
      .heightIn(min = 56.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(icon), null, Modifier.size(24.dp), color)
    Text(text, color = color, style = MaterialTheme.typography.labelLarge)
  }
}
