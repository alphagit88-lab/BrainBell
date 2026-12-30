package com.brainbell.quiz

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brainbell.quiz.ui.AuthNavigation
import com.brainbell.quiz.ui.MainNavigation
import com.brainbell.quiz.ui.UpdateGate
import com.brainbell.quiz.ui.theme.BrainBellTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // The app is always light, so the system bar icons must stay dark
    val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)

    val app = application as QuizApp
    setContent {
      BrainBellTheme {
        Surface(Modifier.fillMaxSize()) {
          UpdateGate(app.api) {
            val token by app.session.token.collectAsStateWithLifecycle()
            if (token == null) AuthNavigation(app) else MainNavigation(app)
          }
        }
      }
    }
  }
}
