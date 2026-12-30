package com.brainbell.quiz.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.brainbell.quiz.BuildConfig
import com.brainbell.quiz.R
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.AppUpdate
import java.io.IOException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

private const val STORE_PAGE = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"

/** Shows [content], unless the admin says this version is too old. A failed check never stops anyone. */
@Composable
fun UpdateGate(api: Api, content: @Composable () -> Unit) {
  var found by remember { mutableStateOf<AppUpdate?>(null) }
  var later by rememberSaveable { mutableStateOf(false) } // until the app is opened again
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val uriHandler = LocalUriHandler.current
  val openStore = {
    try {
      uriHandler.openUri(STORE_PAGE)
    } catch (_: IllegalArgumentException) {
      // No Play Store and no browser on this phone
    }
  }

  LaunchedEffect(lifecycle) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      try {
        found = api.appVersion(BuildConfig.VERSION_NAME).data
      } catch (_: IOException) {
      } catch (_: HttpException) {
      } catch (_: SerializationException) {
      }
    }
  }

  val update = found
  if (update?.update == "required") {
    MustUpdateScreen(update.message, openStore)
    return
  }
  content()
  if (update?.update == "optional" && !later) {
    AlertDialog(
      onDismissRequest = { later = true },
      title = { Text("Update available") },
      text = { Text(update.message ?: "A new version of Primelife Club is ready.") },
      confirmButton = {
        TextButton({
          later = true
          openStore()
        }) { Text("Update") }
      },
      dismissButton = { TextButton({ later = true }) { Text("Later") } },
    )
  }
}

@Composable
private fun MustUpdateScreen(message: String?, onUpdate: () -> Unit) {
  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
    Column(
      Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
      Image(painterResource(R.drawable.logo), null, Modifier.size(168.dp).clip(RoundedCornerShape(28.dp)))
      Text(
        "Please update",
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
      )
      Text(
        "This version is too old. Update the app to continue.",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      message?.let { Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
    }
    PrimaryButton("Update", onClick = onUpdate)
  }
}
