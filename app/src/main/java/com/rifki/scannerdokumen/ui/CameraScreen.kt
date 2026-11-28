package com.rifki.scannerdokumen.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Surface
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.rifki.scannerdokumen.NativeScanner
import com.rifki.scannerdokumen.util.toJpeg
import com.rifki.scannerdokumen.util.toJpegBytes
import java.util.concurrent.Executors

@Composable
fun CameraScreen(
    onCaptured: (ByteArray) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> permissionGranted = granted }

    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!permissionGranted) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Aplikasi butuh akses kamera untuk memindai dokumen.")
            Spacer(Modifier.size(16.dp))
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Izinkan Kamera")
            }
            TextButton(onClick = onBack) { Text("Kembali") }
        }
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        }
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var detected by remember { mutableStateOf(FloatArray(8) { 0f }) }
    val smoothedCorners = remember { FloatArray(8) }
    var detectionReady by remember { mutableStateOf(false) }
    var hasDetection by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        var boundProvider: ProcessCameraProvider? = null
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            val provider = try {
                future.get()
            } catch (e: Exception) {
                Toast.makeText(context, "Kamera tidak tersedia: ${e.message}", Toast.LENGTH_LONG).show()
                return@Runnable
            }
            boundProvider = provider

            val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
            val preview = Preview.Builder()
                .setTargetRotation(rotation)
                .build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }

            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setTargetRotation(rotation)
                .build()

            val analysis = ImageAnalysis.Builder()
                .setTargetRotation(rotation)
                .setTargetResolution(Size(640, 480))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            var lastRun = 0L
            analysis.setAnalyzer(analyzerExecutor) { proxy ->
                try {
                    val now = System.currentTimeMillis()
                    if (now - lastRun > 180L) {
                        lastRun = now
                        val jpeg = proxy.toJpeg(55)
                        val corners = NativeScanner.detectDocument(jpeg)
                        mainHandler.post {
                            if (corners.size == 8 && corners.all { it in 0f..1f }) {
                                // Frame pertama pakai hasil apa adanya (biar nggak "tumbuh" dari pojok),
                                // sesudahnya dihaluskan supaya kotak nggak kedip-kedip.
                                if (!detectionReady) {
                                    System.arraycopy(corners, 0, smoothedCorners, 0, 8)
                                    detectionReady = true
                                } else {
                                    for (i in 0..7) {
                                        smoothedCorners[i] +=
                                            (corners[i] - smoothedCorners[i]) * 0.35f
                                    }
                                }
                                detected = smoothedCorners.copyOf()
                                hasDetection = true
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Frame buram / terlalu gelap: abaikan, deteksi berikutnya tetap jalan.
                } finally {
                    proxy.close()
                }
            }

            try {
                provider.unbindAll()
                val bound = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    capture,
                    analysis,
                )
                mainHandler.post {
                    imageCapture = capture
                    camera = bound
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal membuka kamera: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            boundProvider?.unbindAll()
            analyzerExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        CanvasOverlay(detected = detected, visible = hasDetection)

        Row(
            modifier = Modifier.align(Alignment.TopStart).systemBarsPadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
            IconButton(
                onClick = {
                    val activeCamera = camera ?: return@IconButton
                    torchOn = !torchOn
                    activeCamera.cameraControl.enableTorch(torchOn)
                },
                enabled = hasFlash,
            ) {
                Icon(
                    imageVector = if (torchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = "Senter",
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    val capture = imageCapture ?: return@Button
                    capture.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val bytes = try {
                                    image.toJpegBytes(92)
                                } finally {
                                    image.close()
                                }
                                mainHandler.post { onCaptured(bytes) }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                Toast.makeText(
                                    context,
                                    "Gagal mengambil foto: ${exception.message}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                },
                enabled = imageCapture != null,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Ambil Foto")
            }
        }
    }
}

@Composable
private fun CanvasOverlay(detected: FloatArray, visible: Boolean) {
    if (!visible) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val color = Color(0xFFFFD54F)
                val area = Path().apply {
                    moveTo(detected[0] * size.width, detected[1] * size.height)
                    for (i in 1..3) {
                        lineTo(detected[i * 2] * size.width, detected[i * 2 + 1] * size.height)
                    }
                    close()
                }
                drawPath(area, Color(0x22FFD54F))
                for (i in 0..3) {
                    val a = i * 2
                    val b = ((i + 1) % 4) * 2
                    drawLine(
                        color = color,
                        start = Offset(detected[a] * size.width, detected[a + 1] * size.height),
                        end = Offset(detected[b] * size.width, detected[b + 1] * size.height),
                        strokeWidth = 3.dp.toPx(),
                    )
                }
            },
    )
}
