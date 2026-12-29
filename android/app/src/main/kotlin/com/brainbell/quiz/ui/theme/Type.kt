package com.brainbell.quiz.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.brainbell.quiz.R

@OptIn(ExperimentalTextApi::class)
private val Nunito =
  FontFamily(
    listOf(600, 700, 800).map {
      Font(R.font.nunito, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    }
  )

private fun nunito(weight: Int, size: Int, lineHeight: Int) =
  TextStyle(fontFamily = Nunito, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = lineHeight.sp)

val Typography =
  Typography(
    headlineLarge = nunito(800, 32, 40),
    headlineSmall = nunito(700, 24, 32), // dialog titles
    titleLarge = nunito(700, 22, 30),
    bodyLarge = nunito(600, 18, 26),
    bodyMedium = nunito(600, 18, 26), // dialog text, kept as large as the rest
    bodySmall = nunito(600, 16, 22),
    labelLarge = nunito(700, 18, 24),
    labelMedium = nunito(700, 16, 22),
  )
