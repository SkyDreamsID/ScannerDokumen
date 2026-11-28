package com.rifki.scannerdokumen

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val ScannerColors = lightColorScheme(
    primary = Color(0xFFFF8F00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0B2),
    onPrimaryContainer = Color(0xFF5D3400),
    secondary = Color(0xFFFFB300),
    onSecondary = Color(0xFF3D2800),
    secondaryContainer = Color(0xFFFFF0C2),
    onSecondaryContainer = Color(0xFF3D2800),
    tertiary = Color(0xFFFF7043),
    error = Color(0xFFD32F2F),
    surface = Color(0xFFFFFDF8),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = ScannerColors) {
                ScannerApp()
            }
        }
    }
}
