package com.rifki.scannerdokumen.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rifki.scannerdokumen.NativeScanner
import com.rifki.scannerdokumen.util.decodeJpeg

private val DEFAULT_CORNERS = floatArrayOf(
    0.03f, 0.03f,
    0.97f, 0.03f,
    0.97f, 0.97f,
    0.03f, 0.97f,
)

@Composable
fun CropScreen(
    jpeg: ByteArray,
    initialCorners: FloatArray? = null,
    onApply: (FloatArray) -> Unit,
    onBack: () -> Unit,
) {
    CropView(
        jpeg = jpeg,
        initialCorners = initialCorners,
        onApply = onApply,
        onBack = onBack,
    )
}

/// Bisa dipakai sebagai layar penuh maupun sebagai overlay di editor halaman.
@Composable
fun CropView(
    jpeg: ByteArray,
    initialCorners: FloatArray? = null,
    onApply: (FloatArray) -> Unit,
    onBack: () -> Unit,
) {
    val bitmap = remember(jpeg) { decodeJpeg(jpeg) }
    var corners by remember(jpeg, initialCorners?.contentHashCode()) {
        val detected = initialCorners ?: try {
            NativeScanner.detectDocument(jpeg)
        } catch (e: Exception) {
            DEFAULT_CORNERS
        }
        mutableStateOf(if (detected.size == 8) detected.copyOf() else DEFAULT_CORNERS.copyOf())
    }
    val latestCorners = rememberUpdatedState(corners)
    val ratio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)

    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Text("Atur batas dokumen")
        }

        Text(
            text = "Geser 4 titik sudut supaya pas dengan pinggiran kertas.",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.size(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .pointerInput(Unit) {
                    var active = -1
                    detectDragGestures(
                        onDragStart = { offset ->
                            val current = latestCorners.value
                            var best = 0
                            var bestDistance = Float.MAX_VALUE
                            for (i in 0..3) {
                                val dx = current[i * 2] * size.width - offset.x
                                val dy = current[i * 2 + 1] * size.height - offset.y
                                val distance = dx * dx + dy * dy
                                if (distance < bestDistance) {
                                    bestDistance = distance
                                    best = i
                                }
                            }
                            active = if (bestDistance < 60f * 60f) best else -1
                        },
                        onDrag = { change, _ ->
                            if (active >= 0) {
                                val next = latestCorners.value.copyOf()
                                next[active * 2] = (change.position.x / size.width).coerceIn(0f, 1f)
                                next[active * 2 + 1] = (change.position.y / size.height).coerceIn(0f, 1f)
                                corners = next
                            }
                        },
                        onDragEnd = { active = -1 },
                        onDragCancel = { active = -1 },
                    )
                },
        ) {
            drawImage(
                image = bitmap,
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            )

            val lineColor = Color(0xFFFFD54F)
            for (i in 0..3) {
                val a = i * 2
                val b = ((i + 1) % 4) * 2
                drawLine(
                    color = lineColor,
                    start = Offset(corners[a] * size.width, corners[a + 1] * size.height),
                    end = Offset(corners[b] * size.width, corners[b + 1] * size.height),
                    strokeWidth = 3.dp.toPx(),
                )
            }
            for (i in 0..3) {
                val center = Offset(corners[i * 2] * size.width, corners[i * 2 + 1] * size.height)
                drawCircle(color = Color.White, radius = 16.dp.toPx(), center = center)
                drawCircle(color = Color(0xFFE53935), radius = 11.dp.toPx(), center = center)
            }
        }

        Spacer(Modifier.size(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val next = try {
                        NativeScanner.detectDocument(jpeg)
                    } catch (e: Exception) {
                        DEFAULT_CORNERS
                    }
                    corners = if (next.size == 8) next.copyOf() else DEFAULT_CORNERS.copyOf()
                },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Text("Deteksi ulang")
            }
            Button(
                onClick = { onApply(corners.copyOf()) },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Text("Lanjut")
            }
        }
    }
}
