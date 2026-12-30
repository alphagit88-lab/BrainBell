package com.brainbell.quiz.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.brainbell.quiz.R
import com.brainbell.quiz.data.Event
import com.brainbell.quiz.data.Puzzle
import com.brainbell.quiz.data.Today
import com.brainbell.quiz.data.eventTime
import com.brainbell.quiz.data.localTime
import com.brainbell.quiz.ui.theme.Navy
import com.brainbell.quiz.ui.theme.PrimarySoft
import com.brainbell.quiz.ui.theme.SparkText
import com.brainbell.quiz.ui.theme.SuccessText
import com.brainbell.quiz.ui.theme.Sunny

@Composable
fun EventsScreen(vm: HomeViewModel, onBack: () -> Unit) {
  TodayPage(vm, "Events & Tours", R.drawable.ic_calendar, "What is coming up", onBack) { today ->
    if (today.events.isEmpty()) EmptyCard("No events right now")
    today.events.forEach { event ->
      EventCard(event, enabled = vm.savingEvent == null) { vm.setInterested(event.id, !event.interested) }
    }
  }
}

@Composable
private fun EventCard(event: Event, enabled: Boolean, onToggle: () -> Unit) {
  AppCard {
    Pill(eventKind(event.kind), R.drawable.ic_star, Sunny, Navy)
    Text(event.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    IconText(eventTime(localTime(event.startsAt)), R.drawable.ic_calendar, MaterialTheme.colorScheme.onSurface)
    IconText(event.place, R.drawable.ic_place, MaterialTheme.colorScheme.onSurface)
    event.details?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (event.interested) {
      IconText("You are interested", R.drawable.ic_check, SuccessText)
      SecondaryButton("Not interested any more", enabled = enabled, onClick = onToggle)
    } else {
      PrimaryButton("Interested", enabled = enabled, onClick = onToggle)
    }
  }
}

private fun eventKind(kind: String) =
  when (kind) {
    "show" -> "Show"
    "trip" -> "Local trip"
    "checkup" -> "Health checkup"
    "charity" -> "Charity drive"
    "tour" -> "International tour"
    else -> "Event" // a kind added on the server later
  }

@Composable
fun SparkScreen(vm: HomeViewModel, onBack: () -> Unit) {
  TodayPage(vm, "Brain Spark", R.drawable.ic_bulb, "Today's fun puzzles", onBack) { today ->
    if (today.puzzles.isEmpty()) {
      EmptyCard("No puzzles today")
    } else {
      Text("No timer. No points. Just for fun!", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    today.puzzles.forEach { key(it.id) { PuzzleCard(it) } }
  }
}

@Composable
private fun PuzzleCard(puzzle: Puzzle) {
  var open by rememberSaveable { mutableStateOf(false) }
  AppCard {
    val kind =
      when (puzzle.kind) {
        "song" -> "Song"
        "word" -> "Word game"
        "memory" -> "Memory game"
        else -> "Puzzle"
      }
    Pill(kind, R.drawable.ic_bulb, PrimarySoft, SparkText)
    Text(puzzle.body, style = MaterialTheme.typography.titleLarge)
    if (open) {
      AppCard(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        IconText("Answer", R.drawable.ic_check, SuccessText)
        Text(puzzle.answer, style = MaterialTheme.typography.titleLarge)
      }
      SecondaryButton("Hide answer") { open = false }
    } else {
      PrimaryButton("Show answer", onClick = { open = true })
    }
  }
}

@Composable
private fun EmptyCard(title: String) {
  AppCard {
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text("Please check back soon.", color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

/** A page with something the admin sent: shows loading and errors until [content] has data. */
@Composable
private fun TodayPage(
  vm: HomeViewModel,
  name: String,
  @DrawableRes icon: Int,
  title: String,
  onBack: () -> Unit,
  content: @Composable ColumnScope.(Today) -> Unit,
) {
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshIfOld() }
  PageWithButton(button = { PrimaryButton("Back to home", onClick = onBack) }) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      SecondaryButton("Back", Modifier, R.drawable.ic_back, onClick = onBack)
      Pill(name, icon, Sunny, Navy)
    }
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
    vm.message?.let { message ->
      AppCard {
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, MaterialTheme.colorScheme.error)
        SecondaryButton("Try again", onClick = vm::refresh)
      }
    }
    val today = vm.today
    if (today != null) {
      content(today)
    } else if (vm.busy) {
      Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() }
    }
  }
}
