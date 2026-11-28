package com.rifki.scannerdokumen.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

data class SignatureStamp(
    val bitmap: Bitmap,
    val xRatio: Float,
    val yRatio: Float,
    val scale: Float,
)

@Composable
fun SignatureEditor(
    onApply: (SignatureStamp) -> Unit,
    onDismiss: () -> Unit,
) {
    val strokes: SnapshotStateList<List<Offset>> = remember { mutableStateListOf() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var drawSize by remember { mutableStateOf(Size(1f, 1f)) }
    var pageOffset by remember { mutableStateOf(IntOffset.Zero) }
    var pageScale by remember { mutableFloatStateOf(1f) }
    var pageSize by remember { mutableStateOf(Size(1f, 1f)) }

    val signatureBitmap = remember(strokes, currentStroke, drawSize) {
        buildSignatureBitmap(
            strokes = strokes + listOfNotNull(currentStroke.takeIf { it.isNotEmpty() }),
            canvasWidth = drawSize.width,
            canvasHeight = drawSize.height,
        )
    }
    val signatureImage: ImageBitmap = signatureBitmap.asImageBitmap()

    LaunchedEffect(pageSize) {
        if (pageOffset == IntOffset.Zero && pageSize.width > 0f) {
            pageOffset = IntOffset(
                (pageSize.width * 0.5f).roundToInt() - 150,
                (pageSize.height * 0.78f).roundToInt() - 75,
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Batal")
                }
                Text("Tanda tangan", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { strokes.removeLastOrNull() }) { Text("Hapus") }
                TextButton(onClick = {
                    strokes.clear()
                    currentStroke = emptyList()
                }) { Text("Ulangi") }
            }

            Text(
                "Gambar tanda tangan di kotak ini",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(10.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    .onSizeChanged { drawSize = Size(it.width.toFloat(), it.height.toFloat()) }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset -> currentStroke = listOf(offset) },
                            onDrag = { change, _ ->
                                currentStroke = currentStroke + change.position
                                change.consume()
                            },
                            onDragEnd = {
                                if (currentStroke.isNotEmpty()) strokes.add(currentStroke)
                                currentStroke = emptyList()
                            },
                            onDragCancel = { currentStroke = emptyList() },
                        )
                    },
            ) {
                val all = strokes + listOfNotNull(currentStroke.takeIf { it.isNotEmpty() })
                val strokeWidth = 4.dp.toPx()
                for (stroke in all) {
                    for (i in 1 until stroke.size) {
                        drawLine(
                            start = stroke[i - 1],
                            end = stroke[i],
                            color = androidx.compose.ui.graphics.Color.Black,
                            strokeWidth = strokeWidth,
                        )
                    }
                }
            }

            Spacer(Modifier.size(12.dp))

            Text("Atur posisi & ukuran", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.size(6.dp))

            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(0.62f)
                    .aspectRatio(0.707f)
                    .background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(4.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                    .onSizeChanged { pageSize = Size(it.width.toFloat(), it.height.toFloat()) }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            pageOffset = IntOffset(
                                pageOffset.x + dragAmount.x.roundToInt(),
                                pageOffset.y + dragAmount.y.roundToInt(),
                            )
                            change.consume()
                        }
                    },
            ) {
                androidx.compose.foundation.Image(
                    bitmap = signatureImage,
                    contentDescription = "Pratinjau tanda tangan",
                    modifier = Modifier
                        .offset { pageOffset }
                        .graphicsLayer(scaleX = pageScale, scaleY = pageScale),
                )
            }

            Spacer(Modifier.size(8.dp))
            Slider(
                value = pageScale,
                valueRange = 0.5f..2f,
                onValueChange = { pageScale = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Ukuran ${"%.1f".format(pageScale)}× — geser pratinjau untuk memindahkan",
                style = MaterialTheme.typography.bodySmall,
            )

            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Batal") }
                Button(
                    onClick = {
                        val sigWidth = 600f * pageScale
                        val sigHeight = 300f * pageScale
                        val centerX = pageOffset.x + sigWidth / 2f
                        val centerY = pageOffset.y + sigHeight / 2f
                        onApply(
                            SignatureStamp(
                                bitmap = signatureBitmap,
                                xRatio = (centerX / pageSize.width.coerceAtLeast(1f)).coerceIn(0f, 1f),
                                yRatio = (centerY / pageSize.height.coerceAtLeast(1f)).coerceIn(0f, 1f),
                                scale = pageScale,
                            ),
                        )
                    },
                    enabled = strokes.isNotEmpty() || currentStroke.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Pakai") }
            }
        }
    }
}

private fun buildSignatureBitmap(
    strokes: List<List<Offset>>,
    canvasWidth: Float,
    canvasHeight: Float,
): Bitmap {
    val width = 600
    val height = 300
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = Paint().apply {
        color = AndroidColor.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
    }
    val sx = width / canvasWidth.coerceAtLeast(1f)
    val sy = height / canvasHeight.coerceAtLeast(1f)
    for (stroke in strokes) {
        if (stroke.isEmpty()) continue
        val path = android.graphics.Path()
        stroke.forEachIndexed { index, offset ->
            val x = offset.x * sx
            val y = offset.y * sy
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }
    return bitmap
}
