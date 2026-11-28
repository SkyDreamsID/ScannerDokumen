package com.rifki.scannerdokumen.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

fun decodeJpeg(bytes: ByteArray): ImageBitmap {
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        ?: throw IllegalArgumentException("Gagal membaca gambar")
    return bitmap.asImageBitmap()
}

/// Konversi frame YUV_420_888 CameraX ke NV21 (format yang diterima YuvImage).
fun ImageProxy.toNv21(): ByteArray {
    require(format == ImageFormat.YUV_420_888) { "Format kamera tidak didukung: $format" }

    val yPlane = planes[0]
    val uPlane = planes[1]
    val vPlane = planes[2]
    val output = ByteArray(width * height * 3 / 2)
    var index = 0

    for (row in 0 until height) {
        yPlane.buffer.position(row * yPlane.rowStride)
        yPlane.buffer.get(output, index, width)
        index += width
    }

    // NV21 menyimpan V lebih dulu, lalu U (berselang-seling).
    for (row in 0 until height / 2) {
        for (col in 0 until width / 2) {
            output[index++] = vPlane.buffer.get(row * vPlane.rowStride + col * vPlane.pixelStride)
            output[index++] = uPlane.buffer.get(row * uPlane.rowStride + col * uPlane.pixelStride)
        }
    }
    return output
}

fun ImageProxy.toJpeg(quality: Int = 90): ByteArray {
    val nv21 = toNv21()
    val yuv = YuvImage(nv21, ImageFormat.NV21, width, height, null)
    val stream = ByteArrayOutputStream()
    yuv.compressToJpeg(Rect(0, 0, width, height), quality, stream)
    return stream.toByteArray()
}

/// Hasil ImageCapture.onCaptureSuccess umumnya sudah JPEG (atau JPEG_R);
/// frame ImageAnalysis adalah YUV_420_888.
fun ImageProxy.toJpegBytes(quality: Int = 92): ByteArray {
    if (format != ImageFormat.YUV_420_888) {
        val buffer = planes[0].buffer
        buffer.rewind()
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        return data
    }
    return toJpeg(quality)
}

/// Putar JPEG 90 derajat (positif = searah jarum jam) tanpa mengubah file aslinya.
fun rotateJpeg(bytes: ByteArray, degrees: Int, quality: Int = 92): ByteArray {
    val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        ?: throw IllegalArgumentException("Gagal membaca gambar untuk diputar")
    val matrix = Matrix().apply {
        postRotate(degrees.toFloat())
    }
    val rotated = Bitmap.createBitmap(
        source,
        0,
        0,
        source.width,
        source.height,
        matrix,
        true,
    )
    val stream = ByteArrayOutputStream()
    rotated.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(40, 98), stream)
    return stream.toByteArray()
}
