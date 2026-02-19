package com.example.phonetodo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val AppColorScheme = lightColorScheme(
    primary = BottomButtonDoing,
    secondary = BottomButtonTodo,
    tertiary = BottomButtonWrite,
    background = ScreenBackgroundTop,
    onBackground = BodyText,
    surface = SectionBackground,
    onSurface = BodyText
)

@Composable
fun PhoneTodoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = AppTypography,
        content = content
    )
}
