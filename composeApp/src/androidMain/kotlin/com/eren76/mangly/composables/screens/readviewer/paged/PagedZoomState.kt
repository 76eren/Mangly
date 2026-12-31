package com.eren76.mangly.composables.screens.readviewer.paged

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.eren76.mangly.composables.screens.readviewer.ImageViewport
import com.eren76.mangly.composables.shared.read.ZoomAnimator
import com.eren76.mangly.composables.shared.read.ZoomTransform
import kotlin.math.min

private const val MINIMUM_ZOOM = 1f
private const val MAXIMUM_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val ZOOM_TOLERANCE = 0.01f

@Stable
internal class PagedZoomState {
    var scale by mutableFloatStateOf(MINIMUM_ZOOM)
        private set

    var offset by mutableStateOf(Offset.Zero)
        private set

    private var viewportSize by mutableStateOf(IntSize.Zero)
    private var imageSize by mutableStateOf(IntSize.Zero)
    private val zoomAnimator = ZoomAnimator()

    val isZoomed: Boolean
        get() = scale > MINIMUM_ZOOM + ZOOM_TOLERANCE

    private val hasZoomTransform: Boolean
        get() = scale > MINIMUM_ZOOM || offset != Offset.Zero

    fun updateViewportSize(size: IntSize) {
        if (viewportSize == size) return

        zoomAnimator.cancel()
        viewportSize = size
        offset = offset.coerceToBounds(scale)
    }

    fun updateImageSize(size: IntSize) {
        if (imageSize == size) return

        zoomAnimator.cancel()
        imageSize = size
        offset = offset.coerceToBounds(scale)
    }

    fun imageViewport(): ImageViewport {
        if (imageSize == IntSize.Zero || viewportSize == IntSize.Zero) return ImageViewport(Rect.Zero, 1f)
        val width = viewportSize.width.toFloat()
        val height = viewportSize.height.toFloat()
        val fit = min(width / imageSize.width, height / imageSize.height) * scale
        val imageWidth = imageSize.width * fit
        val imageHeight = imageSize.height * fit
        val left = 0.5f - (width / 2 + offset.x) / imageWidth
        val top = 0.5f - (height / 2 + offset.y) / imageHeight
        return ImageViewport(Rect(left, top, left + width / imageWidth, top + height / imageHeight), scale)
    }

    fun applyTransform(
        centroid: Offset,
        pan: Offset,
        zoomChange: Float
    ) {
        zoomAnimator.cancel()
        val oldScale = scale
        val newScale = (oldScale * zoomChange).coerceIn(MINIMUM_ZOOM, MAXIMUM_ZOOM)
        val transformedOffset = calculateOffsetForZoom(
            centroid = centroid,
            oldScale = oldScale,
            newScale = newScale,
            currentOffset = offset
        ) + pan

        scale = newScale
        offset = if (newScale <= MINIMUM_ZOOM + ZOOM_TOLERANCE) {
            Offset.Zero
        } else {
            transformedOffset.coerceToBounds(newScale)
        }
    }

    fun panBy(pan: Offset) {
        zoomAnimator.cancel()
        offset = (offset + pan).coerceToBounds(scale)
    }

    fun reset() {
        zoomAnimator.cancel()
        scale = MINIMUM_ZOOM
        offset = Offset.Zero
    }

    suspend fun animateZoomToggleAt(position: Offset) {
        val targetScale = if (hasZoomTransform) MINIMUM_ZOOM else DOUBLE_TAP_ZOOM
        val targetOffset = if (targetScale == MINIMUM_ZOOM) {
            Offset.Zero
        } else {
            calculateOffsetForZoom(
                centroid = position,
                oldScale = scale,
                newScale = targetScale,
                currentOffset = offset
            ).coerceToBounds(targetScale)
        }
        zoomAnimator.animateTo(
            from = ZoomTransform(scale, offset),
            to = ZoomTransform(targetScale, targetOffset)
        ) { transform ->
            scale = transform.scale
            offset = transform.offset.coerceToBounds(transform.scale)
        }
    }

    private fun calculateOffsetForZoom(
        centroid: Offset,
        oldScale: Float,
        newScale: Float,
        currentOffset: Offset
    ): Offset {
        val effectiveZoomChange = newScale / oldScale
        val viewportCenter = Offset(
            x = viewportSize.width / 2f,
            y = viewportSize.height / 2f
        )

        return currentOffset * effectiveZoomChange +
            (centroid - viewportCenter) * (1f - effectiveZoomChange)
    }

    private fun Offset.coerceToBounds(scale: Float): Offset {
        val bounds = panBounds(scale)
        return Offset(
            x = x.coerceIn(-bounds.x, bounds.x),
            y = y.coerceIn(-bounds.y, bounds.y)
        )
    }

    private fun panBounds(scale: Float): Offset {
        if (
            viewportSize.width == 0 ||
            viewportSize.height == 0 ||
            imageSize.width == 0 ||
            imageSize.height == 0
        ) {
            return Offset.Zero
        }

        val fittedScale = min(
            viewportSize.width.toFloat() / imageSize.width,
            viewportSize.height.toFloat() / imageSize.height
        )
        val scaledImageWidth = imageSize.width * fittedScale * scale
        val scaledImageHeight = imageSize.height * fittedScale * scale

        return Offset(
            x = ((scaledImageWidth - viewportSize.width) / 2f).coerceAtLeast(0f),
            y = ((scaledImageHeight - viewportSize.height) / 2f).coerceAtLeast(0f)
        )
    }
}
