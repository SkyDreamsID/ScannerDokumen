package com.rifki.scannerdokumen.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.rifki.scannerdokumen.NativeScanner
import com.rifki.scannerdokumen.ScanPage
import com.rifki.scannerdokumen.util.AppSettings
import com.rifki.scannerdokumen.util.Ocr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private data class EnhancedResult(
    val bytes: ByteArray,
    val image: ImageBitmap?,
)

private val FILTERS = listOf(
    "Warna" to 0,
    "Abu-abu" to 1,
    "Kontras" to 2,
    "Biner" to 3,
    "Tajam" to 4,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(
    jpeg: ByteArray,
    corners: FloatArray,
    settings: AppSettings,
    onSaveDone: (ScanPage) -> Unit,
    onSaveAndScan: (ScanPage) -> Unit,
    onSaveAndImport: (ScanPage) -> Unit,
    onEdit: (ScanPage) -> Unit,
    onDiscard: () -> Unit,
    onRetake: () -> Unit,
    onRecrop: () -> Unit,
    onShare: (ScanPage) -> Unit,
    onSavePdf: (ScanPage) -> Unit,
    onToWord: (ScanPage) -> Unit,
) {
    var mode by remember { mutableIntStateOf(settings.defaultFilter) }
    var result by remember { mutableStateOf<EnhancedResult?>(null) }
    var loading by remember { mutableStateOf(true) }
    var lines by remember { mutableStateOf<List<String>>(emptyList()) }
    var ocrLoading by remember { mutableStateOf(settings.ocrEnabled) }
    var showSignature by remember { mutableStateOf(false) }
    var signature by remember { mutableStateOf<SignatureStamp?>(null) }

    LaunchedEffect(settings.defaultFilter) { mode = settings.defaultFilter }

    LaunchedEffect(jpeg, corners, settings.ocrEnabled) {
        if (!settings.ocrEnabled) {
            lines = emptyList()
            ocrLoading = false
            return@LaunchedEffect
        }
        ocrLoading = true
        val recognized = withContext(Dispatchers.IO) {
            val base = NativeScanner.enhanceDocument(jpeg, corners, 0, settings.jpegQuality)
            val bitmap = BitmapFactory.decodeByteArray(base, 0, base.size)
            if (bitmap != null) Ocr.recognize(bitmap) else emptyList()
        }
        lines = recognized
        ocrLoading = false
    }

    LaunchedEffect(jpeg, corners, mode, settings.jpegQuality, signature) {
        loading = true
        val enhanced = withContext(Dispatchers.IO) {
            var bytes = NativeScanner.enhanceDocument(jpeg, corners, mode, settings.jpegQuality)
            val stamp = signature
            if (stamp != null) bytes = applySignature(bytes, stamp, settings.jpegQuality)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            EnhancedResult(bytes, bitmap?.asImageBitmap())
        }
        result = enhanced
        loading = false
    }

    fun currentPage(): ScanPage? {
        val current = result ?: return null
        val image = current.image ?: return null
        return ScanPage(jpeg = current.bytes, bitmap = image, lines = lines)
    }

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onRetake) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Ambil ulang")
            }
            Text("Hasil pindai", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            if (signature != null) {
                TextButton(onClick = { signature = null }) { Text("Hapus tanda tangan") }
            }
            TextButton(
                onClick = { currentPage()?.let(onSaveDone) },
                enabled = !loading && result != null,
            ) { Text("Selesai") }
            TextButton(onClick = onDiscard) { Text("Hapus") }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = onRecrop) { Text("Crop ulang") }
            TextButton(onClick = { currentPage()?.let(onSaveAndScan) }, enabled = !loading && result != null) {
                Text("Foto lagi")
            }
            TextButton(onClick = { currentPage()?.let(onSaveAndImport) }, enabled = !loading && result != null) {
                Text("Galeri")
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFFECECEC)),
            contentAlignment = Alignment.Center,
        ) {
            val image = result?.image
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "Hasil scan dokumen",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                )
            }
            if (image == null && loading) CircularProgressIndicator()
        }

        Text(
            text = when {
                !settings.ocrEnabled -> "OCR dinonaktifkan di Pengaturan"
                ocrLoading -> "Membaca teks dengan OCR on-device..."
                lines.isEmpty() -> "Tidak ada teks terdeteksi (OCR on-device)"
                else -> "${lines.size} baris teks dikenali (OCR on-device)"
            },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )

        if (loading || ocrLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(3.dp),
            )
        }

        Spacer(Modifier.size(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FILTERS.forEach { (label, value) ->
                FilterChip(
                    selected = mode == value,
                    onClick = { if (mode != value) mode = value },
                    label = { Text(label) },
                )
            }
        }

        Spacer(Modifier.size(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PreviewAction(Icons.Default.Add, "Tambah", enabled = !loading && result != null) {
                currentPage()?.let(onSaveAndScan)
            }
            PreviewAction(
                Icons.Default.Edit,
                "Edit",
                enabled = !loading && result != null,
                onClick = { currentPage()?.let(onEdit) },
            )
            PreviewAction(Icons.Default.Share, "Bagikan", enabled = !loading && result != null) {
                currentPage()?.let(onShare)
            }
            PreviewAction(Icons.Default.PictureAsPdf, "Ke PDF", enabled = !loading && result != null) {
                currentPage()?.let(onSavePdf)
            }
            PreviewAction(Icons.Default.Draw, "Tanda tangan", enabled = true) {
                showSignature = true
            }
            PreviewAction(Icons.Default.Edit, "Ke Word", enabled = !loading && result != null) {
                currentPage()?.let(onToWord)
            }
        }
    }

    if (showSignature) {
        SignatureEditor(
            onDismiss = { showSignature = false },
            onApply = { stamp ->
                signature = stamp
                showSignature = false
            },
        )
    }
}

@Composable
private fun PreviewAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(bottom = 2.dp),
        )
    }
}

private fun applySignature(bytes: ByteArray, stamp: SignatureStamp, quality: Int): ByteArray {
    val base = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
    val mutable = base.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = android.graphics.Canvas(mutable)
    val paint = Paint().apply { isAntiAlias = true }
    val width = stamp.bitmap.width * stamp.scale
    val height = stamp.bitmap.height * stamp.scale
    val left = stamp.xRatio * mutable.width - width / 2f
    val top = stamp.yRatio * mutable.height - height / 2f
    canvas.drawBitmap(
        stamp.bitmap,
        null,
        RectF(left, top, left + width, top + height),
        paint,
    )
    val stream = ByteArrayOutputStream()
    mutable.compress(Bitmap.CompressFormat.JPEG, quality, stream)
    return stream.toByteArray()
}
