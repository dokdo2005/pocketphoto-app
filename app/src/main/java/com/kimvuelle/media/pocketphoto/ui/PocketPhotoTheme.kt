package com.kimvuelle.media.pocketphoto.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun PocketPhotoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF8B2E4B),
            secondary = Color(0xFF536B75),
            tertiary = Color(0xFF8B6A2D),
            background = Color(0xFFF8F7F5),
            surface = Color(0xFFFFFFFF),
        ),
        content = content,
    )
}
