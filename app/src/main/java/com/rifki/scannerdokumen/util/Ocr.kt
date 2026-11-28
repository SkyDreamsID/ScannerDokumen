package com.rifki.scannerdokumen.util

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object Ocr {
    /**
     * Kenali teks on-device. Tiap baris dikodekan sebagai:
     * "x,y,w,h\tteks" dengan koordinat normal 0..1 terhadap gambar.
     * Format ini diparsing oleh sisi Rust saat menyusun PDF agar teks bisa dicari.
     */
    fun recognize(bitmap: Bitmap): List<String> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val result = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)))
            val w = bitmap.width.coerceAtLeast(1)
            val h = bitmap.height.coerceAtLeast(1)
            val lines = mutableListOf<String>()

            for (block in result.textBlocks) {
                for (line in block.lines) {
                    val box = line.boundingBox ?: continue
                    val text = line.text.replace('\t', ' ').replace('\n', ' ').trim()
                    if (text.isEmpty()) continue
                    val x = box.left.toFloat() / w
                    val y = box.top.toFloat() / h
                    val bw = box.width().toFloat() / w
                    val bh = box.height().toFloat() / h
                    lines += "$x,$y,$bw,$bh\t$text"
                }
            }
            lines
        } catch (e: Exception) {
            // OCR gagal tidak boleh menggagalkan penyimpanan halaman.
            emptyList()
        } finally {
            recognizer.close()
        }
    }
}
