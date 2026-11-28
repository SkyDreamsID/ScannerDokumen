package com.rifki.scannerdokumen.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asImageBitmap
import com.rifki.scannerdokumen.ScanPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

object PdfImporter {
    suspend fun import(context: Context, uri: Uri, ocrEnabled: Boolean): List<ScanPage> =
        withContext(Dispatchers.IO) {
            val temp = File(context.cacheDir, "pdf_import_${System.currentTimeMillis()}.pdf")
            try {
                val input = context.contentResolver.openInputStream(uri) ?: return@withContext emptyList()
                input.use { source -> temp.outputStream().use { target -> source.copyTo(target) } }

                val fd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = try {
                    PdfRenderer(fd)
                } catch (e: Exception) {
                    fd.close()
                    return@withContext emptyList()
                }

                val result = mutableListOf<ScanPage>()
                try {
                    for (i in 0 until renderer.pageCount) {
                        val page = renderer.openPage(i)
                        val bitmap = Bitmap.createBitmap(
                            page.width.coerceAtLeast(1),
                            page.height.coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888,
                        )
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val stream = ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
                        val bytes = stream.toByteArray()
                        val lines = if (ocrEnabled) Ocr.recognize(bitmap) else emptyList()
                        result += ScanPage(
                            jpeg = bytes,
                            bitmap = bitmap.asImageBitmap(),
                            lines = lines,
                        )
                    }
                } finally {
                    renderer.close()
                    fd.close()
                }
                result
            } catch (e: Exception) {
                emptyList()
            } finally {
                temp.delete()
            }
        }
}
