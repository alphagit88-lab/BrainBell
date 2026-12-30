package com.brainbell.quiz.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brainbell.quiz.R
import com.brainbell.quiz.data.Mood
import com.brainbell.quiz.data.Question
import com.brainbell.quiz.data.closesLabel
import com.brainbell.quiz.data.dayLabel
import com.brainbell.quiz.data.greeting
import com.brainbell.quiz.data.localTime
import com.brainbell.quiz.ui.theme.ErrorContainer
import com.brainbell.quiz.ui.theme.ErrorText
import com.brainbell.quiz.ui.theme.Navy
import com.brainbell.quiz.ui.theme.SparkText
import com.brainbell.quiz.ui.theme.SuccessContainer
import com.brainbell.quiz.ui.theme.SuccessText
import com.brainbell.quiz.ui.theme.Sunny
import com.brainbell.quiz.ui.theme.WaterText
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  vm: HomeViewModel,
  mood: Mood?,
  reminders: String,
  onMood: () -> Unit,
  onReminders: () -> Unit,
  onEvents: () -> Unit,
  onSpark: () -> Unit,
  onOpen: (Long) -> Unit,
) {
  val questions = vm.questions
  val (open, past) = questions.orEmpty().partition { it.canAnswer }

  PullToRefreshBox(isRefreshing = vm.busy && questions != null, onRefresh = vm::refresh, Modifier.fillMaxSize()) {
    LazyColumn(
      Modifier.fillMaxSize(),
      contentPadding = PaddingValues(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(greeting(LocalTime.now().hour), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val name = vm.profile?.name?.substringBefore(' ')
        Text(
          if (name == null) "Hello!" else "Hello, $name!",
          Modifier.semantics { heading() },
          style = MaterialTheme.typography.headlineLarge,
        )
      }

      vm.message?.let { message ->
        item {
          AppCard {
            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, MaterialTheme.colorScheme.error)
            SecondaryButton("Try again", onClick = vm::refresh)
          }
        }
      }

      vm.profile?.let { profile ->
        item {
          PairRow {
            StatCard("Points", profile.points.toString(), R.drawable.ic_star, Modifier.weight(1f).fillMaxHeight())
            StatCard("Accuracy", "${profile.accuracy}%", R.drawable.ic_target, Modifier.weight(1f).fillMaxHeight())
          }
        }
      }

      if (questions == null) {
        if (vm.busy) item { Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() } }
      } else if (open.isEmpty()) {
        item {
          AppCard {
            Text("No new puzzle right now", style = MaterialTheme.typography.titleLarge)
            Text("Please check back soon.", color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
      items(open, key = { it.id }) { OpenCard(it) { onOpen(it.id) } }

      // Shown without internet too: reminders and mood live on this phone
      item { SectionTitle("Today for you") }
      item {
        PairRow {
          FeatureTile(
            "Water & Meds",
            R.drawable.ic_drop,
            WaterText,
            Modifier.weight(1f).fillMaxHeight().clip(Rounded).clickable(onClick = onReminders),
            reminders,
          )
          FeatureTile(
            "Events & Tours",
            R.drawable.ic_calendar,
            Navy,
            Modifier.weight(1f).fillMaxHeight().clip(Rounded).clickable(onClick = onEvents),
            when (val count = vm.today?.events?.size) {
              null -> "See what is on"
              0 -> "None right now"
              else -> "$count coming up"
            },
          )
        }
      }
      item {
        PairRow {
          FeatureTile(
            "Brain Spark",
            R.drawable.ic_bulb,
            SparkText,
            Modifier.weight(1f).fillMaxHeight().clip(Rounded).clickable(onClick = onSpark),
            when (val count = vm.today?.puzzles?.size) {
              null -> "Fun puzzles"
              0 -> "None today"
              1 -> "1 puzzle today"
              else -> "$count puzzles today"
            },
          )
          FeatureTile(
            "Mood Check-in",
            R.drawable.ic_smile,
            ErrorText,
            Modifier.weight(1f).fillMaxHeight().clip(Rounded).clickable(onClick = onMood),
            if (mood == null) "Tap how you feel" else "${mood.emoji} ${mood.label}",
          )
        }
      }

      if (past.isNotEmpty()) item { SectionTitle("Past questions") }
      items(past, key = { it.id }) { PastCard(it) { onOpen(it.id) } }
      if (vm.hasMore) item { SecondaryButton("Show more", enabled = !vm.busy, onClick = vm::loadMore) }
    }
  }
}

@Composable
private fun OpenCard(question: Question, onAnswer: () -> Unit) {
  AppCard(borderColor = MaterialTheme.colorScheme.secondaryContainer) {
    FlowRow(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      itemVerticalAlignment = Alignment.CenterVertically,
    ) {
      Pill("Open now", R.drawable.ic_bell, Sunny, Navy)
      question.closesAt?.let { IconText(closesLabel(localTime(it)), R.drawable.ic_clock, MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    Text("Today's puzzle is ready", style = MaterialTheme.typography.titleLarge)
    Text("One puzzle. One try. Take your time.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    PrimaryButton("Answer", onClick = onAnswer)
  }
}

@Composable
private fun PastCard(question: Question, onClick: () -> Unit) {
  AppCard(Modifier.clip(Rounded).clickable(onClick = onClick)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        question.opensAt?.let {
          Text(
            dayLabel(localTime(it).toLocalDate()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(question.body, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
      }
      when (question.myAnswer?.isCorrect) {
        true -> Pill("Correct", R.drawable.ic_check, SuccessContainer, SuccessText)
        false -> Pill("Wrong", R.drawable.ic_cross, ErrorContainer, ErrorText)
        null -> Pill("Missed", R.drawable.ic_clock, MaterialTheme.colorScheme.primaryContainer, Navy)
      }
    }
  }
}

@Composable
fun StatCard(label: String, value: String, @DrawableRes icon: Int, modifier: Modifier) {
  AppCard(modifier.semantics(mergeDescendants = true) {}) {
    IconText(label, icon, MaterialTheme.colorScheme.onSurface)
    Text(value, style = MaterialTheme.typography.headlineLarge)
  }
}

@Composable
private fun FeatureTile(
  title: String,
  @DrawableRes icon: Int,
  color: Color,
  modifier: Modifier,
  status: String,
) {
  AppCard(modifier.semantics(mergeDescendants = true) {}) {
    IconText(title, icon, color)
    Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun SectionTitle(text: String) {
  Text(text, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

/** Two cards side by side, as tall as the taller one. */
@Composable
fun PairRow(content: @Composable RowScope.() -> Unit) {
  Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}
