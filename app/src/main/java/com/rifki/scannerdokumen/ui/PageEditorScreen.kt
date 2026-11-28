package com.rifki.scannerdokumen.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.rifki.scannerdokumen.ScanPage

/// Editor multi-halaman: tambah/hapus halaman, crop ulang, dan putar gambar.
@Composable
fun PageEditorScreen(
    pages: List<ScanPage>,
    onDone: () -> Unit,
    onAddCamera: () -> Unit,
    onAddGallery: () -> Unit,
    onDeletePage: (String) -> Unit,
    onRotatePage: (String, Int) -> Unit,
    onCropPage: (String, FloatArray) -> Unit,
    onSavePdf: () -> Unit,
) {
    var cropTarget by remember { mutableStateOf<ScanPage?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDone) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Text(
                    "Edit halaman (${pages.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDone) { Text("Selesai") }
            }

            Text(
                text = "Tambah atau hapus halaman, putar, lalu crop ulang bila perlu.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            if (pages.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Belum ada halaman. Tambah foto atau impor dari galeri.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    bitmap = page.bitmap,
                                    contentDescription = "Halaman ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                )
                                Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                    Text(
                                        "Halaman ${index + 1}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        if (page.lines.isEmpty()) "Tanpa teks OCR" else "${page.lines.size} baris teks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onRotatePage(page.id, -90) }) {
                                    Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Putar kiri")
                                }
                                IconButton(onClick = { onRotatePage(page.id, 90) }) {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Putar kanan")
                                }
                                IconButton(onClick = { cropTarget = page }) {
                                    Icon(Icons.Default.Crop, contentDescription = "Crop halaman")
                                }
                                IconButton(onClick = { onDeletePage(page.id) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Hapus halaman",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onAddCamera,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null)
                    Spacer(Modifier.size(4.dp))
                    Text("Foto", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddGallery,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.size(4.dp))
                    Text("Galeri", maxLines = 1)
                }
                IconButton(onClick = onAddCamera) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah halaman")
                }
                Button(onClick = onSavePdf, enabled = pages.isNotEmpty()) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.size(4.dp))
                    Text("PDF", maxLines = 1)
                }
            }
        }

        val target = cropTarget
        if (target != null) {
            CropView(
                jpeg = target.jpeg,
                initialCorners = target.corners,
                onApply = { corners ->
                    onCropPage(target.id, corners)
                    cropTarget = null
                },
                onBack = { cropTarget = null },
            )
        }
    }
}
