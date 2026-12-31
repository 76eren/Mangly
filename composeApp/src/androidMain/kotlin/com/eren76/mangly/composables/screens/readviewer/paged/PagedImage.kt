package com.eren76.mangly.composables.screens.readviewer.paged

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.eren76.mangly.composables.screens.readviewer.ReaderImage
import com.eren76.mangly.composables.screens.readviewer.ReaderImageLoader
import com.eren76.mangly.composables.screens.readviewer.ReaderPage
import com.eren76.mangly.composables.shared.image.ImageLoadingComposable
import com.eren76.mangly.composables.shared.image.ImageLoadingErrorComposable

@Composable
internal fun PagedImage(
    loader: ReaderImageLoader,
    page: ReaderPage,
    zoomState: PagedZoomState,
    onRetry: () -> Unit
) {
    val bitmap = page.bitmap
    val info = page.info
    LaunchedEffect(info) {
        if (info != null) zoomState.updateImageSize(IntSize(info.width, info.height))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged(zoomState::updateViewportSize)
            .pagedZoomGestures(
                pageKey = page.index,
                zoomState = zoomState
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            page.failed -> ImageLoadingErrorComposable(index = page.index, onRetry = onRetry)
            bitmap == null -> ImageLoadingComposable(index = page.index)
            else -> Box(
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoomState.scale
                    scaleY = zoomState.scale
                    translationX = zoomState.offset.x
                    translationY = zoomState.offset.y
                },
                contentAlignment = Alignment.Center
            ) {
                ReaderImage(loader, page, bitmap, Modifier) { zoomState.imageViewport() }
            }
        }
    }
}

private fun Modifier.pagedZoomGestures(
    pageKey: Int,
    zoomState: PagedZoomState
): Modifier = pointerInput(pageKey, zoomState) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)

        do {
            val event = awaitPointerEvent()
            val pressedPointers = event.changes.count { it.pressed }
            val pan = event.calculatePan()

            when {
                pressedPointers > 1 -> {
                    zoomState.applyTransform(
                        centroid = event.calculateCentroid(useCurrent = false),
                        pan = pan,
                        zoomChange = event.calculateZoom()
                    )
                    event.changes.consumePositionChanges()
                }

                zoomState.isZoomed -> {
                    zoomState.panBy(pan)
                    event.changes.consumePositionChanges()
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

private fun List<PointerInputChange>.consumePositionChanges() {
    forEach { change ->
        if (change.positionChanged()) {
            change.consume()
        }
    }
}
