package com.rifki.scannerdokumen.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rifki.scannerdokumen.ScanDocument
import com.rifki.scannerdokumen.ScanPage
import com.rifki.scannerdokumen.util.AppSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DATE_FORMAT = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

private val FILTER_LABELS = listOf("Warna", "Abu-abu", "Kontras", "Biner", "Tajam")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    pages: List<ScanPage>,
    documents: List<ScanDocument>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    activeTab: Int,
    onTabChange: (Int) -> Unit,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onScan: () -> Unit,
    onScanQr: () -> Unit,
    onIdCard: () -> Unit,
    onImportImage: () -> Unit,
    onImportFile: () -> Unit,
    onAddPage: () -> Unit,
    onEditPages: () -> Unit,
    onDeletePage: (String) -> Unit,
    onClearPages: () -> Unit,
    onSavePdf: () -> Unit,
    onShareDocument: (ScanDocument) -> Unit,
    onSaveDocument: (ScanDocument) -> Unit,
    onRenameDocument: (ScanDocument) -> Unit,
    onDeleteDocument: (ScanDocument) -> Unit,
    onDeleteAllDocuments: () -> Unit,
    onExportDocx: (ScanDocument) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scan Dokumen") },
                actions = {
                    if (pages.isNotEmpty()) {
                        IconButton(onClick = onEditPages) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit halaman")
                        }
                        IconButton(onClick = onClearPages) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Hapus semua halaman")
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { onTabChange(0) },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Beranda") },
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { onTabChange(1) },
                    icon = { Icon(Icons.Default.Build, contentDescription = null) },
                    label = { Text("Alat") },
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { onTabChange(2) },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("Saya") },
                )
            }
        },
    ) { padding ->
        when (activeTab) {
            0 -> HomeTab(
                padding = padding,
                pages = pages,
                documents = documents,
                searchQuery = searchQuery,
                onSearchChange = onSearchChange,
                onScan = onScan,
                onScanQr = onScanQr,
                onIdCard = onIdCard,
                onImportImage = onImportImage,
                onImportFile = onImportFile,
                onAddPage = onAddPage,
                onEditPages = onEditPages,
                onDeletePage = onDeletePage,
                onSavePdf = onSavePdf,
                onShareDocument = onShareDocument,
                onSaveDocument = onSaveDocument,
                onRenameDocument = onRenameDocument,
                onDeleteDocument = onDeleteDocument,
            )

            1 -> ToolsTab(
                padding = padding,
                documents = documents,
                onScanQr = onScanQr,
                onIdCard = onIdCard,
                onImportFile = onImportFile,
                onExportDocx = onExportDocx,
            )

            else -> ProfileTab(
                padding = padding,
                settings = settings,
                onSettingsChange = onSettingsChange,
                onDeleteAllDocuments = onDeleteAllDocuments,
            )
        }
    }
}

@Composable
private fun HomeTab(
    padding: androidx.compose.foundation.layout.PaddingValues,
    pages: List<ScanPage>,
    documents: List<ScanDocument>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onScan: () -> Unit,
    onScanQr: () -> Unit,
    onIdCard: () -> Unit,
    onImportImage: () -> Unit,
    onImportFile: () -> Unit,
    onAddPage: () -> Unit,
    onEditPages: () -> Unit,
    onDeletePage: (String) -> Unit,
    onSavePdf: () -> Unit,
    onShareDocument: (ScanDocument) -> Unit,
    onSaveDocument: (ScanDocument) -> Unit,
    onRenameDocument: (ScanDocument) -> Unit,
    onDeleteDocument: (ScanDocument) -> Unit,
) {
    var showAll by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (showAll) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showAll = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Text("Semua dokumen", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.size(8.dp))
            DocumentList(
                documents = documents,
                onShare = onShareDocument,
                onSave = onSaveDocument,
                onRename = onRenameDocument,
                onDelete = onDeleteDocument,
            )
            return@Column
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Cari dokumen") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.size(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionCard("Scan", Icons.Default.PhotoCamera, onScan)
            ActionCard("Kartu ID", Icons.Default.CreditCard, onIdCard)
            ActionCard("Impor Gambar", Icons.Default.Image, onImportImage)
            ActionCard("Scan Kode QR", Icons.Default.QrCode, onScanQr)
            ActionCard("Impor File", Icons.AutoMirrored.Filled.InsertDriveFile, onImportFile)
        }

        Spacer(Modifier.size(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Halaman saat ini (${pages.size})",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAddPage) { Text("+ Tambah") }
            TextButton(onClick = onEditPages, enabled = pages.isNotEmpty()) { Text("Edit") }
            TextButton(onClick = onSavePdf, enabled = pages.isNotEmpty()) { Text("Simpan PDF") }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Card(
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(68.dp).clickable(onClick = onAddPage),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah halaman")
                }
            }
            pages.forEach { page ->
                Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.size(68.dp)) {
                    Box {
                        Image(
                            bitmap = page.bitmap,
                            contentDescription = "Halaman dokumen",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        IconButton(
                            onClick = { onDeletePage(page.id) },
                            modifier = Modifier.align(Alignment.TopEnd).size(24.dp),
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Hapus halaman",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.size(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Terkini", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showAll = true }) { Text("Lihat Semua >") }
        }

        val filtered = documents.filter { it.name.contains(searchQuery, ignoreCase = true) }
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (documents.isEmpty()) {
                        "Belum ada dokumen.\nScan halaman pertama laprak lu."
                    } else {
                        "Tidak ada dokumen yang cocok."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            DocumentList(
                documents = filtered,
                onShare = onShareDocument,
                onSave = onSaveDocument,
                onRename = onRenameDocument,
                onDelete = onDeleteDocument,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ToolsTab(
    padding: androidx.compose.foundation.layout.PaddingValues,
    documents: List<ScanDocument>,
    onScanQr: () -> Unit,
    onIdCard: () -> Unit,
    onImportFile: () -> Unit,
    onExportDocx: (ScanDocument) -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text("Alat", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(12.dp))
        TextButton(onClick = onScanQr, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.QrCode, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Scan Kode QR", modifier = Modifier.weight(1f))
        }
        TextButton(onClick = onIdCard, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.CreditCard, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Kartu ID", modifier = Modifier.weight(1f))
        }
        TextButton(onClick = onImportFile, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Impor File", modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.size(16.dp))
        Text("Ke Word", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(6.dp))
        if (documents.isEmpty()) {
            Text(
                "Belum ada dokumen untuk diekspor.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(documents, key = { it.id }) { doc ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                doc.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onExportDocx(doc) }) { Text("Ke Word") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileTab(
    padding: androidx.compose.foundation.layout.PaddingValues,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onDeleteAllDocuments: () -> Unit,
) {
    var showAbout by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text("Saya", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(12.dp))

        TextButton(onClick = { showAbout = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Tentang aplikasi", modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.size(12.dp))
        Text("Pengaturan", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Aktifkan OCR", modifier = Modifier.weight(1f))
            Switch(
                checked = settings.ocrEnabled,
                onCheckedChange = { onSettingsChange(settings.copy(ocrEnabled = it)) },
            )
        }

        Spacer(Modifier.size(12.dp))
        Text("Filter default", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FILTER_LABELS.forEachIndexed { index, label ->
                FilterChip(
                    selected = settings.defaultFilter == index,
                    onClick = { onSettingsChange(settings.copy(defaultFilter = index)) },
                    label = { Text(label) },
                )
            }
        }

        Spacer(Modifier.size(12.dp))
        Text("Kualitas JPEG", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(80, 88, 95).forEach { quality ->
                FilterChip(
                    selected = settings.jpegQuality == quality,
                    onClick = { onSettingsChange(settings.copy(jpegQuality = quality)) },
                    label = { Text("$quality") },
                )
            }
        }

        Spacer(Modifier.size(20.dp))
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(
                Icons.Default.DeleteSweep,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.size(8.dp))
            Text("Hapus semua dokumen", color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
        }
        TextButton(
            onClick = { onSettingsChange(AppSettings()) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Reset pengaturan", modifier = Modifier.weight(1f)) }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Tentang aplikasi") },
            text = {
                Text(
                    "Scan Dokumen 1.4\n\n" +
                        "Pindai laprak jadi PDF gratis, tanpa login, upload, watermark, atau paywall.\n\n" +
                        "Fitur: deteksi tepi otomatis, crop, filter, OCR on-device, " +
                        "kartu ID, kode QR, tanda tangan, ekspor PDF dan Word.\n\n" +
                        "Dibuat untuk kebutuhan lokal. Semua proses berjalan di perangkat.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("Tutup") }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus semua dokumen?") },
            text = { Text("Dokumen yang tersimpan di sesi ini akan dihapus. Bisa dibatalkan lewat snackbar.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAllDocuments()
                    confirmDelete = false
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun DocumentList(
    documents: List<ScanDocument>,
    onShare: (ScanDocument) -> Unit,
    onSave: (ScanDocument) -> Unit,
    onRename: (ScanDocument) -> Unit,
    onDelete: (ScanDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(documents, key = { it.id }) { doc ->
            DocumentRow(
                doc = doc,
                onClick = { onSave(doc) },
                onShare = { onShare(doc) },
                onRename = { onRename(doc) },
                onDelete = { onDelete(doc) },
            )
        }
    }
}

@Composable
private fun ActionCard(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .size(width = 88.dp, height = 74.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DocumentRow(
    doc: ScanDocument,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val cover = doc.pages.firstOrNull()?.bitmap
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null)
                }
            }
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    doc.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${DATE_FORMAT.format(Date(doc.createdAt))}  •  ${doc.pages.size} halaman",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Default.Edit, contentDescription = "Ubah nama")
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = "Bagikan")
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Hapus dokumen",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
