package cl.udec.cocinavecina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.min

private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/** Foto a pantalla completa: pellizco o doble toque para ampliar, deslizar en vertical o "atrás" para cerrar. */
@Composable
fun FullscreenImage(
    model: Any?,
    contentDescription: String?,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var imageSize by remember { mutableStateOf(Size.Zero) }
        val dismiss by rememberUpdatedState(onDismiss)

        // Limita el desplazamiento para que la foto ampliada no se salga de la pantalla.
        fun clamp(
            value: Offset,
            atScale: Float,
            container: IntSize,
        ): Offset {
            if (imageSize.width <= 0f || imageSize.height <= 0f) return Offset.Zero
            val fit = min(container.width / imageSize.width, container.height / imageSize.height)
            val maxX = ((imageSize.width * fit * atScale - container.width) / 2f).coerceAtLeast(0f)
            val maxY = ((imageSize.height * fit * atScale - container.height) / 2f).coerceAtLeast(0f)
            return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val fromCenter = tap - Offset(size.width / 2f, size.height / 2f)
                                scale = DOUBLE_TAP_SCALE
                                offset = clamp(fromCenter * (1f - DOUBLE_TAP_SCALE), DOUBLE_TAP_SCALE, size)
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var travelled = Offset.Zero
                        var isMoving = false
                        var isPinch = false
                        do {
                            val event = awaitPointerEvent()
                            val pan = event.calculatePan()
                            if (event.changes.count { it.pressed } > 1) isPinch = true
                            travelled += pan
                            if (isPinch || travelled.getDistance() > viewConfiguration.touchSlop) isMoving = true
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (isMoving && centroid != Offset.Unspecified) {
                                val newScale = (scale * event.calculateZoom()).coerceIn(1f, MAX_SCALE)
                                val fromCenter = centroid - Offset(size.width / 2f, size.height / 2f)
                                val moved = fromCenter - (fromCenter - offset) * (newScale / scale) + pan
                                scale = newScale
                                offset =
                                    when {
                                        newScale > 1f -> clamp(moved, newScale, size)
                                        isPinch -> Offset.Zero
                                        else -> Offset(0f, moved.y)
                                    }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (scale <= 1f) {
                            if (!isPinch && abs(offset.y) > 120.dp.toPx()) dismiss() else offset = Offset.Zero
                        }
                    }
                },
        ) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                onSuccess = {
                    val drawable = it.result.drawable
                    imageSize = Size(drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
                },
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Cerrar", tint = Color.White)
            }
        }
    }
}
