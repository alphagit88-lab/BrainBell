package com.brainbell.quiz.ui

import android.util.Log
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.brainbell.quiz.QuizApp
import com.brainbell.quiz.R
import com.brainbell.quiz.ui.theme.SparkText
import java.io.IOException
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Everything a logged-in user sees. */
@Composable
fun MainNavigation(app: QuizApp) {
  val nav = rememberNavController()

  NavHost(nav, startDestination = "main") {
    composable("main") {
      val vm = viewModel { HomeViewModel(app.api) }
      // Also runs when coming back from a question, so an answered one moves to "Past"
      LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
      Tabs(app, vm, onOpen = { nav.navigate("question/$it") })
    }
    composable("question/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
      val id = entry.arguments!!.getLong("id")
      QuestionScreen(viewModel { QuestionViewModel(app.api, id) }, onBack = { nav.popBackStack() })
    }
  }
}

@Composable
private fun Tabs(app: QuizApp, vm: HomeViewModel, onOpen: (Long) -> Unit) {
  var onProfile by rememberSaveable { mutableStateOf(false) }

  Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).statusBarsPadding()) {
      if (onProfile) ProfileScreen(app, vm) else HomeScreen(vm, onOpen)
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

// shortcut: name and log out only, replace with the full Profile design in its own step
@Composable
private fun ProfileScreen(app: QuizApp, vm: HomeViewModel) {
  val scope = rememberCoroutineScope()

  Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text("Profile", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
    vm.profile?.let {
      Text(it.name, style = MaterialTheme.typography.titleLarge)
      Text(it.email, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SecondaryButton("Log out") {
      scope.launch {
        try {
          app.api.logout()
        } catch (e: IOException) {
          Log.w("Profile", "Logged out on this phone only", e)
        } catch (e: HttpException) {
          Log.w("Profile", "Logged out on this phone only", e)
        }
        app.session.clear()
      }
    }
  }
}
