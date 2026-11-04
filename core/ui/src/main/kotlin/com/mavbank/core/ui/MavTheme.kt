package com.mavbank.core.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object MavTokens {
    val Brand = Color(0xFF6D2FE8)
    val Accent = Color(0xFFB79BFF)
    val Surface = Color(0xFFF0F1F7)
    val ContentPadding = PaddingValues(24.dp)
}

@Composable
fun MavTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) darkColorScheme(primary = MavTokens.Accent)
        else lightColorScheme(primary = MavTokens.Brand, surface = MavTokens.Surface),
        content = content
    )
}

@Composable
fun MavPrimaryButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick) { Text(label) }
}
