package com.rifki.scannerdokumen

import androidx.compose.ui.graphics.ImageBitmap
import java.util.UUID

val FULL_CORNERS = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

data class ScanPage(
    val id: String = UUID.randomUUID().toString(),
    val jpeg: ByteArray,
    val bitmap: ImageBitmap,
    val lines: List<String> = emptyList(),
    // Sudut yang dipakai saat halaman dibentuk. Disimpan supaya halaman bisa di-crop ulang.
    val corners: FloatArray = FULL_CORNERS.copyOf(),
)
