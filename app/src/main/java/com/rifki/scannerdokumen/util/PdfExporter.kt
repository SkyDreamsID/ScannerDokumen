package com.rifki.scannerdokumen.util

import android.content.Context
import com.rifki.scannerdokumen.NativeScanner
import com.rifki.scannerdokumen.ScanPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {
    suspend fun export(context: Context, pages: List<ScanPage>): File = withContext(Dispatchers.IO) {
        val images = pages.map { it.jpeg }.toTypedArray()
        val layers = pages.map { it.lines.toTypedArray() }.toTypedArray()
        val bytes = NativeScanner.buildPdf(images, layers)

        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        File(directory, "laprak_$stamp.pdf").apply { writeBytes(bytes) }
    }
}
