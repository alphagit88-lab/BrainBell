package com.brainbell.quiz.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brainbell.quiz.R
import com.brainbell.quiz.data.Mood
import com.brainbell.quiz.ui.theme.Navy
import com.brainbell.quiz.ui.theme.SuccessText
import com.brainbell.quiz.ui.theme.Sunny
import com.brainbell.quiz.ui.theme.SunnyContainer

@Composable
fun MoodScreen(mood: Mood?, messages: Map<String, String>, onPick: (Mood) -> Unit, onBack: () -> Unit) {
  PageWithButton(
    button = { PrimaryButton("Back to home", onClick = onBack) },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      SecondaryButton("Back", Modifier, R.drawable.ic_back, onClick = onBack)
      Pill("Daily check-in", R.drawable.ic_smile, Sunny, Navy)
    }
    MascotCircle(132.dp)
    Text(
      "How are you feeling today?",
      Modifier.semantics { heading() },
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(12.dp)) {
      Mood.entries.forEach { MoodButton(it, it == mood, Modifier.weight(1f)) { onPick(it) } }
    }
    if (mood != null) {
      AppCard(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        IconText("Checked in", R.drawable.ic_check, SuccessText)
        Text(messages[mood.name.lowercase()] ?: mood.message)
      }
    }
  }
}

@Composable
private fun MoodButton(mood: Mood, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
  Column(
    modifier
      .clip(Rounded)
      .background(if (picked) SunnyContainer else MaterialTheme.colorScheme.surfaceContainer)
      .border(
        if (picked) 2.5.dp else 1.5.dp,
        if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        Rounded,
      )
      .selectable(picked, role = Role.RadioButton, onClick = onClick)
      .padding(vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // The label already says it, so a screen reader skips the emoji
    Text(mood.emoji, Modifier.clearAndSetSemantics {}, fontSize = 36.sp, lineHeight = 44.sp)
    Text(mood.label, style = MaterialTheme.typography.labelLarge)
  }
}
