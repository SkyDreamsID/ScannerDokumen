package com.rifki.scannerdokumen

import androidx.compose.ui.graphics.ImageBitmap
import java.util.UUID

data class ScanPage(
    val id: String = UUID.randomUUID().toString(),
    val jpeg: ByteArray,
    val bitmap: ImageBitmap,
    val lines: List<String> = emptyList(),
)
