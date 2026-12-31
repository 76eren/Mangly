package com.eren76.mangly.composables.screens.readviewer.webtoon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.eren76.mangly.composables.screens.readviewer.ImageViewport
import com.eren76.mangly.composables.screens.readviewer.ReaderImage
import com.eren76.mangly.composables.screens.readviewer.ReaderImageLoader
import com.eren76.mangly.composables.screens.readviewer.ReaderPage
import com.eren76.mangly.composables.shared.image.ImageLoadingComposable
import com.eren76.mangly.composables.shared.image.ImageLoadingErrorComposable

@Composable
internal fun WebtoonImage(
    loader: ReaderImageLoader,
    page: ReaderPage,
    listState: LazyListState,
    zoomState: WebtoonZoomState,
    onRetry: () -> Unit
) {
    val bitmap = page.bitmap
    if (bitmap == null) {
        val ratio = page.info?.aspectRatio
        val modifier = Modifier.fillMaxWidth()
        Box(
            modifier = if (ratio == null) modifier else modifier.aspectRatio(ratio),
            propagateMinConstraints = true
        ) {
            if (page.failed) {
                ImageLoadingErrorComposable(index = page.index, onRetry = onRetry)
            } else {
                ImageLoadingComposable(index = page.index, minHeight = 200.dp)
            }
        }
        return
    }

    ReaderImage(loader, page, bitmap, Modifier.fillMaxWidth()) {
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == page.index }
            ?: return@ReaderImage ImageViewport(Rect.Zero, 1f)
        val width = layout.viewportSize.width.toFloat()
        val topLeft = zoomState.viewportToContent(Offset.Zero)
        val bottomRight = zoomState.viewportToContent(Offset(width, layout.viewportSize.height.toFloat()))
        val clip = Rect(
            topLeft.x / width, (topLeft.y - item.offset) / item.size,
            bottomRight.x / width, (bottomRight.y - item.offset) / item.size
        )
        ImageViewport(clip, zoomState.scale)
    }
}
