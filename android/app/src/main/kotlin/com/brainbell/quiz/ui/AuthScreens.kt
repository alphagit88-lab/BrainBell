package com.brainbell.quiz.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.brainbell.quiz.QuizApp
import com.brainbell.quiz.R

@Composable
fun AuthNavigation(app: QuizApp) {
  val nav = rememberNavController()
  val back: () -> Unit = { nav.popBackStack() }

  NavHost(nav, startDestination = "welcome") {
    composable("welcome") {
      WelcomeScreen(onRegister = { nav.navigate("register") }, onLogin = { nav.navigate("login") })
    }
    composable("register") { RegisterScreen(viewModel { AuthViewModel(app.api, app.session) }, back) }
    composable("login") {
      LoginScreen(viewModel { AuthViewModel(app.api, app.session) }, back, onForgot = { nav.navigate("forgot") })
    }
    composable("forgot") { ForgotPasswordScreen(viewModel { AuthViewModel(app.api, app.session) }, back) }
  }
}

@Composable
private fun WelcomeScreen(onRegister: () -> Unit, onLogin: () -> Unit) {
  Column(
    Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(
      Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
      Image(
        painterResource(R.drawable.logo),
        "Primelife Club",
        Modifier.size(220.dp).clip(RoundedCornerShape(36.dp)).semantics { heading() },
      )
      Row(
        Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(painterResource(R.drawable.ic_bell), null, Modifier.size(18.dp), MaterialTheme.colorScheme.onPrimaryContainer)
        Text(
          "Daily puzzle",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
      Text(
        "One puzzle. One try.\nHave fun!",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
    PrimaryButton("Create account", onClick = onRegister)
    SecondaryButton("Log in", onClick = onLogin)
  }
}

@Composable
private fun RegisterScreen(vm: AuthViewModel, onBack: () -> Unit) {
  val ready = vm.name.isNotBlank() && vm.email.isNotBlank() && vm.password.isNotEmpty()

  FormScreen(
    "Create account", "Save your points and daily answers.", onBack, vm,
    button = { PrimaryButton(if (vm.busy) "Please wait..." else "Create account", ready && !vm.busy, vm::register) },
  ) {
    TextInput("Name", vm.name, { vm.name = it }, "e.g. Maya", vm.fieldErrors["name"], ContentType.PersonFullName)
    EmailInput(vm)
    PasswordInput(
      vm.password, { vm.password = it }, "8 or more letters", vm.fieldErrors["password"], ContentType.NewPassword,
      onDone = { if (ready) vm.register() },
    )
    OrGoogle(vm)
  }
}

@Composable
private fun LoginScreen(vm: AuthViewModel, onBack: () -> Unit, onForgot: () -> Unit) {
  val ready = vm.email.isNotBlank() && vm.password.isNotEmpty()

  FormScreen(
    "Log in", "Welcome back to Primelife Club.", onBack, vm,
    button = { PrimaryButton(if (vm.busy) "Please wait..." else "Log in", ready && !vm.busy, vm::login) },
  ) {
    EmailInput(vm)
    PasswordInput(
      vm.password, { vm.password = it }, "Your password", vm.fieldErrors["password"], ContentType.Password,
      onDone = { if (ready) vm.login() },
    )
    TextButton(onClick = onForgot) { Text("Forgot password?", textDecoration = TextDecoration.Underline) }
    OrGoogle(vm)
  }
}

@Composable
private fun ForgotPasswordScreen(vm: AuthViewModel, onBack: () -> Unit) {
  if (vm.resetSent) {
    FormScreen(
      "Check your email", "If that email is registered, a reset link is on its way.", onBack, vm,
      button = { PrimaryButton("Back to log in", onClick = onBack) },
    ) {}
    return
  }

  val ready = vm.email.isNotBlank()
  FormScreen(
    "Forgot password?", "We will email you a link to choose a new one.", onBack, vm,
    button = { PrimaryButton(if (vm.busy) "Please wait..." else "Send link", ready && !vm.busy, vm::forgotPassword) },
  ) {
    EmailInput(vm, ImeAction.Done) { if (ready) vm.forgotPassword() }
  }
}

@Composable
private fun EmailInput(vm: AuthViewModel, imeAction: ImeAction = ImeAction.Next, onDone: () -> Unit = {}) {
  TextInput(
    "Email", vm.email, { vm.email = it }, "you@email.com", vm.fieldErrors["email"], ContentType.EmailAddress,
    keyboardType = KeyboardType.Email, imeAction = imeAction, onDone = onDone,
  )
}

@Composable
private fun OrGoogle(vm: AuthViewModel) {
  Text(
    "or",
    Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
  )
  GoogleButton(vm)
}

/** Back button, title, scrolling fields, and the main button fixed above the keyboard. */
@Composable
private fun FormScreen(
  title: String,
  subtitle: String,
  onBack: () -> Unit,
  vm: AuthViewModel,
  button: @Composable () -> Unit,
  fields: @Composable ColumnScope.() -> Unit,
) {
  // Close the keyboard when the form is sent, otherwise it can hide the error text
  val focus = LocalFocusManager.current
  LaunchedEffect(vm.busy) { if (vm.busy) focus.clearFocus() }

  Column(
    Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(
      Modifier.weight(1f).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      SecondaryButton("Back", Modifier, R.drawable.ic_back, onClick = onBack)
      Column {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      fields()
    }
    vm.message?.let {
      Text(
        it,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
      )
    }
    button()
  }
}
