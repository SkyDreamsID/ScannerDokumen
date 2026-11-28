package com.rifki.scannerdokumen

import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.rifki.scannerdokumen.ui.CameraScreen
import com.rifki.scannerdokumen.ui.CropScreen
import com.rifki.scannerdokumen.ui.HomeScreen
import com.rifki.scannerdokumen.ui.IdCardScreen
import com.rifki.scannerdokumen.ui.PageEditorScreen
import com.rifki.scannerdokumen.ui.PreviewScreen
import com.rifki.scannerdokumen.ui.QrScreen
import com.rifki.scannerdokumen.util.AppSettings
import com.rifki.scannerdokumen.util.DocxExporter
import com.rifki.scannerdokumen.util.Ocr
import com.rifki.scannerdokumen.util.PdfExporter
import com.rifki.scannerdokumen.util.PdfImporter
import com.rifki.scannerdokumen.util.SettingsStore
import com.rifki.scannerdokumen.util.rotateJpeg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface Route {
    data object Home : Route
    data object Camera : Route
    data object Qr : Route
    data object IdCard : Route
    data object Editor : Route
    data class Crop(val jpeg: ByteArray, val corners: FloatArray? = null) : Route
    data class Preview(val jpeg: ByteArray, val corners: FloatArray) : Route
}

private fun Route.depth(): Int = when (this) {
    Route.Home -> 0
    Route.Camera -> 1
    Route.Qr -> 1
    Route.IdCard -> 1
    Route.Editor -> 2
    is Route.Crop -> 2
    is Route.Preview -> 3
}

@Composable
fun ScannerApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf<Route>(Route.Home) }
    val pages = remember { mutableStateListOf<ScanPage>() }
    val documents = remember { mutableStateListOf<ScanDocument>() }
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) }
    var renameTarget by remember { mutableStateOf<ScanDocument?>(null) }
    var pendingPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var settings by remember { mutableStateOf(SettingsStore.load(context)) }
    val snackbarHostState = remember { SnackbarHostState() }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val type = context.contentResolver.getType(uri) ?: ""
        val isPdf = type == "application/pdf" || uri.toString().endsWith(".pdf", ignoreCase = true)
        if (isPdf) {
            scope.launch {
                val imported = PdfImporter.import(context, uri, settings.ocrEnabled)
                if (imported.isEmpty()) {
                    toast(context, "PDF tidak bisa dibaca (mungkin terenkripsi)")
                } else {
                    pages.addAll(imported)
                    toast(context, "${imported.size} halaman PDF diimpor")
                }
            }
        } else {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    route = Route.Crop(stream.readBytes())
                }
            } catch (e: Exception) {
                toast(context, "Gagal membaca gambar: ${e.message}")
            }
        }
    }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            val bytes = pendingPdfBytes
            if (bytes != null) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    toast(context, "PDF tersimpan")
                } catch (e: Exception) {
                    toast(context, "Gagal menyimpan: ${e.message}", long = true)
                }
            }
        }
        pendingPdfBytes = null
    }

    fun exportPages(target: List<ScanPage>, afterExport: (File) -> Unit) {
        if (target.isEmpty()) return
        scope.launch {
            try {
                afterExport(PdfExporter.export(context, target))
            } catch (e: Exception) {
                toast(context, "Gagal membuat PDF: ${e.message}")
            }
        }
    }

    fun sharePages(target: List<ScanPage>) {
        exportPages(target) { file ->
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Bagikan PDF"))
        }
    }

    fun shareDocx(target: List<ScanPage>) {
        if (target.isEmpty()) return
        scope.launch {
            try {
                val file = DocxExporter.export(context, target)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Bagikan Word"))
            } catch (e: Exception) {
                toast(context, "Gagal membuat DOCX: ${e.message}")
            }
        }
    }

    fun saveDocumentPdf(doc: ScanDocument) {
        exportPages(doc.pages) { file ->
            pendingPdfBytes = file.readBytes()
            createDocument.launch(file.name)
        }
    }

    fun saveCurrentAsDocument() {
        if (pages.isEmpty()) return
        val doc = ScanDocument(name = "Dokumen ${documents.size + 1}", pages = pages.toList())
        exportPages(pages) { file ->
            documents.add(doc)
            pages.clear()
            pendingPdfBytes = file.readBytes()
            createDocument.launch(file.name)
        }
    }

    fun deletePage(id: String) {
        val index = pages.indexOfFirst { it.id == id }
        if (index < 0) return
        val removed = pages.removeAt(index)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Halaman dihapus",
                actionLabel = "Batal",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                pages.add(index.coerceAtMost(pages.size), removed)
            }
        }
    }

    fun rotatePage(id: String, degrees: Int) {
        val index = pages.indexOfFirst { it.id == id }
        if (index < 0) return
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                val page = pages[index]
                val rotated = rotateJpeg(page.jpeg, degrees, settings.jpegQuality)
                val bitmap = BitmapFactory.decodeByteArray(rotated, 0, rotated.size)
                val lines = if (settings.ocrEnabled && bitmap != null) {
                    Ocr.recognize(bitmap)
                } else {
                    page.lines
                }
                page.copy(
                    jpeg = rotated,
                    bitmap = bitmap?.asImageBitmap() ?: page.bitmap,
                    lines = lines,
                    corners = FULL_CORNERS.copyOf(),
                )
            }
            pages[index] = updated
        }
    }

    fun cropPage(id: String, corners: FloatArray) {
        val index = pages.indexOfFirst { it.id == id }
        if (index < 0) return
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                val page = pages[index]
                val enhanced = NativeScanner.enhanceDocument(
                    page.jpeg,
                    corners,
                    0,
                    settings.jpegQuality,
                )
                val bitmap = BitmapFactory.decodeByteArray(enhanced, 0, enhanced.size)
                val lines = if (settings.ocrEnabled && bitmap != null) {
                    Ocr.recognize(bitmap)
                } else {
                    page.lines
                }
                page.copy(
                    jpeg = enhanced,
                    bitmap = bitmap?.asImageBitmap() ?: page.bitmap,
                    lines = lines,
                    corners = FULL_CORNERS.copyOf(),
                )
            }
            pages[index] = updated
        }
    }

    fun clearPages() {
        if (pages.isEmpty()) return
        val removed = pages.toList()
        pages.clear()
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "${removed.size} halaman dihapus",
                actionLabel = "Batal",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) pages.addAll(removed)
        }
    }

    fun deleteDocument(doc: ScanDocument) {
        val index = documents.indexOfFirst { it.id == doc.id }
        if (index < 0) return
        documents.removeAt(index)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Dokumen dihapus",
                actionLabel = "Batal",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                documents.add(index.coerceAtMost(documents.size), doc)
            }
        }
    }

    fun deleteAllDocuments() {
        if (documents.isEmpty()) return
        val removed = documents.toList()
        documents.clear()
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "${removed.size} dokumen dihapus",
                actionLabel = "Batal",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) documents.addAll(removed)
        }
    }

    fun updateSettings(next: AppSettings) {
        settings = next
        SettingsStore.save(context, next)
    }

    fun addIdCardPages(captures: List<ByteArray>) {
        scope.launch {
            val created = withContext(Dispatchers.IO) {
                captures.mapNotNull { bytes ->
                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@mapNotNull null
                    val corners = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
                    val enhanced = NativeScanner.enhanceDocument(bytes, corners, 0, settings.jpegQuality)
                    val bitmap = BitmapFactory.decodeByteArray(enhanced, 0, enhanced.size) ?: decoded
                    val lines = if (settings.ocrEnabled) Ocr.recognize(bitmap) else emptyList()
                    ScanPage(
                        jpeg = enhanced,
                        bitmap = bitmap.asImageBitmap(),
                        lines = lines,
                    )
                }
            }
            pages.addAll(created)
            toast(context, "${created.size} halaman kartu ID ditambahkan")
            route = Route.Home
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                val forward = targetState.depth() >= initialState.depth()
                val offset: (Int) -> Int = { width -> if (forward) width / 12 else -width / 12 }
                (slideInHorizontally(initialOffsetX = offset) + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(targetOffsetX = { width -> -offset(width) }) +
                        fadeOut(tween(150))) using
                    SizeTransform(clip = false) { _, _ ->
                        spring(stiffness = Spring.StiffnessMedium)
                    }
            },
            label = "navigasi",
            modifier = Modifier.fillMaxSize(),
        ) { target ->
            when (val current = target) {
                Route.Home -> HomeScreen(
                    pages = pages,
                    documents = documents,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    activeTab = activeTab,
                    onTabChange = { activeTab = it },
                    settings = settings,
                    onSettingsChange = { updateSettings(it) },
                    onScan = { route = Route.Camera },
                    onScanQr = { route = Route.Qr },
                    onIdCard = { route = Route.IdCard },
                    onImportImage = { importLauncher.launch(arrayOf("image/*")) },
                    onImportFile = {
                        importLauncher.launch(arrayOf("image/*", "application/pdf"))
                    },
                    onAddPage = { route = Route.Camera },
                    onEditPages = { route = Route.Editor },
                    onDeletePage = { id -> deletePage(id) },
                    onClearPages = { clearPages() },
                    onSavePdf = { saveCurrentAsDocument() },
                    onShareDocument = { doc -> sharePages(doc.pages) },
                    onSaveDocument = { doc -> saveDocumentPdf(doc) },
                    onRenameDocument = { doc -> renameTarget = doc },
                    onDeleteDocument = { doc -> deleteDocument(doc) },
                    onDeleteAllDocuments = { deleteAllDocuments() },
                    onExportDocx = { doc -> shareDocx(doc.pages) },
                )

                Route.Camera -> CameraScreen(
                    onCaptured = { bytes, corners -> route = Route.Crop(bytes, corners) },
                    onBack = { route = Route.Home },
                )

                Route.Qr -> QrScreen(onBack = { route = Route.Home })

                Route.IdCard -> IdCardScreen(
                    onDone = { captures -> addIdCardPages(captures) },
                    onBack = { route = Route.Home },
                )

                is Route.Crop -> CropScreen(
                    jpeg = current.jpeg,
                    initialCorners = current.corners,
                    onApply = { corners -> route = Route.Preview(current.jpeg, corners) },
                    onBack = { route = Route.Camera },
                )

                is Route.Preview -> PreviewScreen(
                    jpeg = current.jpeg,
                    corners = current.corners,
                    settings = settings,
                    onSaveDone = { page ->
                        pages.add(page)
                        route = Route.Home
                    },
                    onSaveAndScan = { page ->
                        pages.add(page)
                        route = Route.Camera
                    },
                    onSaveAndImport = { page ->
                        pages.add(page)
                        importLauncher.launch(arrayOf("image/*", "application/pdf"))
                    },
                    onEdit = { page ->
                        pages.add(page)
                        route = Route.Editor
                    },
                    onDiscard = { route = Route.Home },
                    onRetake = { route = Route.Camera },
                    onRecrop = { route = Route.Crop(current.jpeg, current.corners) },
                    onShare = { page -> sharePages(listOf(page)) },
                    onSavePdf = { page ->
                        pages.add(page)
                        saveCurrentAsDocument()
                        route = Route.Home
                    },
                    onToWord = { page -> shareDocx(listOf(page)) },
                )

                Route.Editor -> PageEditorScreen(
                    pages = pages,
                    onDone = { route = Route.Home },
                    onAddCamera = { route = Route.Camera },
                    onAddGallery = {
                        importLauncher.launch(arrayOf("image/*", "application/pdf"))
                    },
                    onDeletePage = { id -> deletePage(id) },
                    onRotatePage = { id, degrees -> rotatePage(id, degrees) },
                    onCropPage = { id, corners -> cropPage(id, corners) },
                    onSavePdf = { saveCurrentAsDocument() },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .systemBarsPadding()
                .padding(16.dp),
        )
    }

    renameTarget?.let { doc ->
        var text by remember(doc.id) { mutableStateOf(doc.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Ubah nama dokumen") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Nama dokumen") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val index = documents.indexOfFirst { it.id == doc.id }
                    val newName = text.trim()
                    if (index >= 0 && newName.isNotEmpty()) {
                        documents[index] = doc.copy(name = newName)
                        toast(context, "Nama dokumen diperbarui")
                    }
                    renameTarget = null
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Batal") }
            },
        )
    }
}

private fun toast(context: android.content.Context, message: String, long: Boolean = false) {
    Toast.makeText(
        context,
        message,
        if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
    ).show()
}
