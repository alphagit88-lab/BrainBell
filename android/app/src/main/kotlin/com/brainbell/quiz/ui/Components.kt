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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brainbell.quiz.R
import com.brainbell.quiz.ui.theme.SunnyContainer

internal val Rounded = RoundedCornerShape(20.dp)

@Composable
fun PrimaryButton(
  text: String,
  enabled: Boolean = true,
  onClick: () -> Unit,
  color: Color = MaterialTheme.colorScheme.primary,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    shape = Rounded,
    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = color,
        disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      ),
    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
  ) {
    Text(text)
  }
}

@Composable
fun SecondaryButton(
  text: String,
  modifier: Modifier = Modifier.fillMaxWidth(),
  @DrawableRes icon: Int? = null,
  tintIcon: Boolean = true,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = Rounded,
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
    colors =
      ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
      ),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    modifier = modifier.heightIn(min = 60.dp),
  ) {
    if (icon != null) {
      Icon(
        painterResource(icon),
        contentDescription = null,
        tint = if (tintIcon) LocalContentColor.current else Color.Unspecified,
        modifier = Modifier.size(22.dp),
      )
      Spacer(Modifier.width(8.dp))
    }
    Text(text)
  }
}

@Composable
fun TextInput(
  label: String,
  value: String,
  onChange: (String) -> Unit,
  hint: String,
  error: String?,
  contentType: ContentType?,
  modifier: Modifier = Modifier,
  keyboardType: KeyboardType = KeyboardType.Text,
  imeAction: ImeAction = ImeAction.Next,
  onDone: () -> Unit = {},
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    InputBox(label, value, onChange, hint, error, contentType, Modifier.fillMaxWidth(), keyboardType, imeAction, onDone)
  }
}

@Composable
fun PasswordInput(
  value: String,
  onChange: (String) -> Unit,
  hint: String,
  error: String?,
  contentType: ContentType,
  onDone: () -> Unit,
) {
  var visible by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("Password", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      InputBox(
        "Password", value, onChange, hint, error, contentType, Modifier.weight(1f),
        KeyboardType.Password, ImeAction.Done, onDone,
        if (visible) VisualTransformation.None else PasswordVisualTransformation(),
      )
      SecondaryButton(if (visible) "Hide" else "Show", Modifier, R.drawable.ic_eye) { visible = !visible }
    }
  }
}

@Composable
private fun InputBox(
  label: String,
  value: String,
  onChange: (String) -> Unit,
  hint: String,
  error: String?,
  contentType: ContentType?,
  modifier: Modifier,
  keyboardType: KeyboardType,
  imeAction: ImeAction,
  onDone: () -> Unit,
  transformation: VisualTransformation = VisualTransformation.None,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onChange,
    placeholder = { Text(hint) },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    singleLine = true,
    shape = Rounded,
    visualTransformation = transformation,
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
    colors =
      OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        errorContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier =
      modifier.heightIn(min = 60.dp).semantics {
        contentDescription = label
        if (contentType != null) this.contentType = contentType
      },
  )
}

@Composable
fun AppCard(
  modifier: Modifier = Modifier,
  borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.surfaceContainer, Rounded)
      .border(1.5.dp, borderColor, Rounded)
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
  )
}

@Composable
fun Pill(text: String, @DrawableRes icon: Int, background: Color, color: Color) {
  Box(Modifier.background(background, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp)) { IconText(text, icon, color) }
}

@Composable
fun IconText(text: String, @DrawableRes icon: Int, color: Color) {
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(painterResource(icon), null, Modifier.size(20.dp), color)
    Text(text, color = color, style = MaterialTheme.typography.labelMedium)
  }
}

@Composable
fun MascotCircle(size: Dp) {
  Box(Modifier.size(size).background(SunnyContainer, CircleShape), contentAlignment = Alignment.Center) {
    Image(painterResource(R.drawable.bell_mascot), contentDescription = null, Modifier.size(size * 0.74f))
  }
}
