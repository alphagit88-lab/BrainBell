package com.brainbell.quiz.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brainbell.quiz.R
import com.brainbell.quiz.data.Question
import com.brainbell.quiz.data.dayLabel
import com.brainbell.quiz.data.localTime
import com.brainbell.quiz.ui.theme.ErrorContainer
import com.brainbell.quiz.ui.theme.ErrorText
import com.brainbell.quiz.ui.theme.Navy
import com.brainbell.quiz.ui.theme.SparkText
import com.brainbell.quiz.ui.theme.SuccessContainer
import com.brainbell.quiz.ui.theme.SuccessText
import com.brainbell.quiz.ui.theme.Sunny

@Composable
fun QuestionScreen(vm: QuestionViewModel, onBack: () -> Unit) {
  val question = vm.question
  when {
    question == null -> LoadingScreen(vm, onBack)
    question.canAnswer -> AnswerScreen(question, vm, onBack)
    else -> ResultScreen(question, onBack)
  }
}

/** Scrolling content with the main button always in view. */
@Composable
private fun PageWithButton(
  button: @Composable () -> Unit,
  horizontalAlignment: Alignment.Horizontal = Alignment.Start,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Column(
      Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = horizontalAlignment,
      content = content,
    )
    button()
  }
}

@Composable
private fun LoadingScreen(vm: QuestionViewModel, onBack: () -> Unit) {
  PageWithButton(button = { if (!vm.busy) PrimaryButton("Try again", onClick = vm::load) }) {
    SecondaryButton("Back", Modifier, R.drawable.ic_back, onClick = onBack)
    if (vm.busy) Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() }
    ErrorMessage(vm.message)
  }
}

@Composable
private fun AnswerScreen(question: Question, vm: QuestionViewModel, onBack: () -> Unit) {
  PageWithButton(
    button = {
      ErrorMessage(vm.message)
      PrimaryButton(if (vm.busy) "Checking..." else "Submit answer", vm.pickedId != null && !vm.busy, vm::submit)
    }
  ) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      SecondaryButton("Back", Modifier, R.drawable.ic_back, onClick = onBack)
      question.opensAt?.let { Pill(dayLabel(localTime(it).toLocalDate()), R.drawable.ic_bell, Sunny, Navy) }
    }
    QuestionText(question)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      question.options.forEachIndexed { index, option ->
        val picked = option.id == vm.pickedId
        OptionRow(
          index,
          option.body,
          if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
          if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
          Modifier.selectable(picked, enabled = !vm.busy, role = Role.RadioButton) { vm.pickedId = option.id },
          letterBackground = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
          letterColor = if (picked) Color.White else Navy,
        ) {
          if (picked) IconText("Picked", R.drawable.ic_check, SparkText)
        }
      }
    }
  }
}

/** After answering, or for a question that closed without an answer. */
@Composable
private fun ResultScreen(question: Question, onBack: () -> Unit) {
  val mine = question.myAnswer
  val correctIndex = question.options.indexOfFirst { it.id == question.correctOptionId }
  val correct = question.options.getOrNull(correctIndex)

  PageWithButton(
    button = { PrimaryButton("Back to home", onClick = onBack) },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(Modifier.padding(top = 16.dp), contentAlignment = Alignment.Center) {
      MascotCircle(132.dp)
      if (mine?.isCorrect == true) Image(painterResource(R.drawable.confetti), null, Modifier.size(204.dp, 170.dp))
    }
    Text(
      when {
        mine == null -> "This puzzle has closed"
        mine.isCorrect -> "Correct! +${mine.pointsAwarded} points"
        else -> "Not quite!"
      },
      Modifier.semantics {
        heading()
        liveRegion = LiveRegionMode.Polite
      },
      style = MaterialTheme.typography.headlineLarge,
      textAlign = TextAlign.Center,
    )
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      QuestionText(question)
      question.options.forEachIndexed { index, option ->
        if (option.id == mine?.optionId && !mine.isCorrect) {
          ResultRow(index, option.body, "Your answer", R.drawable.ic_cross, ErrorContainer, ErrorText)
        }
      }
      if (correct != null) {
        ResultRow(correctIndex, correct.body, "Correct", R.drawable.ic_check, SuccessContainer, SuccessText)
      }
      question.explanation?.let {
        AppCard {
          Text("Why?", style = MaterialTheme.typography.titleLarge)
          Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}

// shortcut: does not show image_url yet, add Coil before admins can upload pictures
@Composable
private fun QuestionText(question: Question) {
  Text(question.body, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun ResultRow(index: Int, text: String, label: String, @DrawableRes icon: Int, background: Color, color: Color) {
  OptionRow(index, text, background, color, Modifier.semantics(mergeDescendants = true) {}, textColor = color) {
    IconText(label, icon, color)
  }
}

@Composable
private fun OptionRow(
  index: Int,
  text: String,
  background: Color,
  border: Color,
  modifier: Modifier,
  textColor: Color = Navy,
  letterBackground: Color = MaterialTheme.colorScheme.surfaceContainer,
  letterColor: Color = Navy,
  label: @Composable () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth()
      .clip(Rounded)
      .background(background)
      .border(BorderStroke(1.5.dp, border), Rounded)
      .then(modifier)
      .heightIn(min = 64.dp)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(36.dp).background(letterBackground, CircleShape), Alignment.Center) {
      Text(('A' + index).toString(), color = letterColor, style = MaterialTheme.typography.labelMedium)
    }
    Text(text, Modifier.weight(1f), color = textColor, style = MaterialTheme.typography.labelLarge)
    label()
  }
}

@Composable
private fun ErrorMessage(message: String?) {
  if (message != null) {
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
  }
}
