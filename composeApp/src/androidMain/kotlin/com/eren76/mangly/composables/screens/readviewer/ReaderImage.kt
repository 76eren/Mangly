package com.eren76.mangly.composables.screens.readviewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.eren76.mangly.composables.shared.read.LongPressImageMenu
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException

/** Both reading modes enter here. ImageInfo chooses the sample size from the original dimensions. */
@Composable
internal fun ReaderImage(
    loader: ReaderImageLoader,
    page: ReaderPage,
    bitmap: ImageBitmap,
    modifier: Modifier,
    viewport: () -> ImageViewport
) {
    val info = checkNotNull(page.info)
    val description = "Page ${page.index + 1} of ${loader.size}"
    val frame = modifier.aspectRatio(info.aspectRatio)

    if (info.usesTiles) {
        var width by remember { mutableIntStateOf(0) }
        val tiles = rememberVisibleTiles(loader, page, info, bitmap, width, viewport)
        RenderTiledBitmap(bitmap, tiles, info, description, frame.onSizeChanged { width = it.width })
    } else {
        RenderSingleBitmap(bitmap, description, frame)
    }
}

@Composable
private fun RenderSingleBitmap(bitmap: ImageBitmap, description: String, modifier: Modifier) {
    Image(bitmap, description, modifier, contentScale = ContentScale.FillBounds)
}

/** The preview covers the entire page. Each ready tile replaces its part of the preview. */
@Composable
private fun RenderTiledBitmap(
    preview: ImageBitmap,
    tiles: List<ReaderTile>,
    info: ImageInfo,
    description: String,
    modifier: Modifier
) {
    Canvas(
        modifier.semantics { contentDescription = description }
    ) {
        drawImage(preview, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        for ((region, state) in tiles) {
            val tile = state.value ?: continue
            val left = (region.left * size.width / info.width).roundToInt()
            val top = (region.top * size.height / info.height).roundToInt()
            val right = (region.right * size.width / info.width).roundToInt()
            val bottom = (region.bottom * size.height / info.height).roundToInt()
            drawImage(tile, dstOffset = IntOffset(left, top), dstSize = IntSize(right - left, bottom - top))
        }
    }
}

@Composable
private fun rememberVisibleTiles(
    loader: ReaderImageLoader,
    page: ReaderPage,
    info: ImageInfo,
    preview: ImageBitmap,
    width: Int,
    viewport: () -> ImageViewport
): List<ReaderTile> {
    val currentViewport by rememberUpdatedState(viewport)
    val regions by remember(page, info, preview, width) {
        derivedStateOf {
            if (page.visible) info.regions(currentViewport(), width) else emptyList()
        }
    }
    return regions.map { region ->
        key(preview, region) {
            val bitmap = produceState<ImageBitmap?>(null) {
                try {
                    value = loader.decode(page.index, info, region)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Some formats cannot be region-decoded. Keep the sampled image visible.
                }
            }
            ReaderTile(region, bitmap)
        }
    }
}

internal fun ImageInfo.regions(viewport: ImageViewport, displayWidth: Int): List<ImageRegion> {
    if (!usesTiles || displayWidth == 0) return emptyList()
    val bounds = viewport.bounds
    val left = (bounds.left * width).toInt().coerceIn(0, width)
    val top = (bounds.top * height).toInt().coerceIn(0, height)
    val right = kotlin.math.ceil(bounds.right * width).toInt().coerceIn(0, width)
    val bottom = kotlin.math.ceil(bounds.bottom * height).toInt().coerceIn(0, height)
    if (left >= right || top >= bottom) return emptyList()

    var factor = 1
    while (factor < sample) {
        val step = 1024 * factor
        // Budget for the worst alignment, so crossing a tile edge doesn't change resolution.
        val paddedWidth = minOf(width, right - left + 2 * step)
        val paddedHeight = minOf(height, bottom - top + 2 * step)
        val fits = paddedWidth.toLong() * paddedHeight <= 8L * step * step
        if (fits && width / (factor * 2) < displayWidth * viewport.zoom) {
            return buildList {
                for (y in top / step * step until bottom step step) {
                    for (x in left / step * step until right step step) {
                        add(ImageRegion(x, y, minOf(x + step, width), minOf(y + step, height), factor))
                    }
                }
            }
        }
        factor *= 2
    }
    return emptyList()
}

@Composable
internal fun ReaderImageMenu(loader: ReaderImageLoader, page: ReaderPage, onDismiss: () -> Unit) {
    val bitmap = page.bitmap ?: return
    val info = page.info ?: return
    LongPressImageMenu(
        bitmap = bitmap,
        mimeType = info.mimeType,
        writeOriginal = { loader.copyOriginal(page.index, it) },
        onDismiss = onDismiss
    )
}

internal data class ImageInfo(
    val width: Int,
    val height: Int,
    val mimeType: String,
    val fileBytes: Long
) {
    val aspectRatio = width.toFloat() / height

    // Normal pages are decoded once at full resolution. Large pages get a small base
    // image so scrolling never has to wait for every high-resolution region.
    val sample: Int = run {
        var factor = 1
        if (maxOf(width, height) > 4096 || width.toLong() * height > 4_194_304) {
            while (maxOf(width, height) > 2048L * factor) factor *= 2
        }
        factor
    }
    val usesTiles = sample > 1
    val bitmapBytes = ((width + sample - 1L) / sample) * ((height + sample - 1L) / sample) * 4
}

internal data class ImageRegion(
    val left: Int, val top: Int, val right: Int, val bottom: Int, val sample: Int
)

// Coordinates are fractions of the original page. Both readers supply their own clip and zoom.
internal data class ImageViewport(val bounds: Rect, val zoom: Float)

// Read bitmap state during drawing so a completed tile only invalidates the canvas.
private data class ReaderTile(val region: ImageRegion, val bitmap: State<ImageBitmap?>)