package com.eren76.mangly.composables.screens.readviewer.webtoon

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.eren76.mangly.Constants
import com.eren76.mangly.composables.screens.readviewer.PreloadPolicy
import com.eren76.mangly.composables.screens.readviewer.ReaderImageLoader
import com.eren76.mangly.composables.screens.readviewer.ReaderImageMenu
import com.eren76.mangly.composables.screens.readviewer.ReaderMode
import com.eren76.mangly.composables.screens.readviewer.ReaderModePrefs
import com.eren76.mangly.composables.screens.readviewer.ReaderPage
import com.eren76.mangly.composables.screens.readviewer.rememberReaderPreloader
import com.eren76.mangly.composables.shared.read.ReadBottomControls
import com.eren76.mangly.composables.shared.read.ReadTopControls
import com.eren76.mangly.composables.shared.read.readerGestures
import com.eren76.mangly.viewmodels.ChaptersListViewModel
import kotlinx.coroutines.launch

private const val HEADER_ITEM_COUNT = 1

private val WEBTOON_PRELOAD = PreloadPolicy(ahead = 14, maxAhead = 40, behind = 5, decodeAhead = 8)

internal object WebtoonReaderMode : ReaderMode {
    override val name: String = "Webtoon"

    @Composable
    override fun Content(
        loader: ReaderImageLoader,
        modifier: Modifier,
        onPreviousChapter: () -> Unit,
        onNextChapter: () -> Unit,
        chaptersListViewModel: ChaptersListViewModel
    ) {
        var showControls: Boolean by remember { mutableStateOf(false) }
        var selectedPage by remember { mutableStateOf<ReaderPage?>(null) }
        val preloader = rememberReaderPreloader(loader, WEBTOON_PRELOAD)
        val pages = preloader.pages
        val context = LocalContext.current

        val sharedPreferences: SharedPreferences = context.getSharedPreferences(
            Constants.READING_SETTING_KEY,
            Context.MODE_PRIVATE
        )
        val doubleTapZoomEnabled = !sharedPreferences.getBoolean(
            ReaderModePrefs.DISABLE_DOUBLE_TAP_ZOOM_SETTING_KEY,
            false
        )
        val coroutineScope = rememberCoroutineScope()

        val lazyListState = rememberLazyListState()
        val zoomState = remember { WebtoonZoomState() }
        val lastPageIndex = pages.lastIndex.coerceAtLeast(0)
        val currentPageIndex: Int by remember(lazyListState, lastPageIndex) {
            derivedStateOf {
                (lazyListState.firstVisibleItemIndex - HEADER_ITEM_COUNT)
                    .coerceIn(0, lastPageIndex)
            }
        }

        fun requestPage(pageIndex: Int) {
            if (pageIndex !in pages.indices) {
                return
            }

            lazyListState.requestScrollToItem(pageIndex + HEADER_ITEM_COUNT)
        }

        // Start at the chapter header, then preload around the visible image range.
        LaunchedEffect(preloader) {
            zoomState.reset()
            lazyListState.scrollToItem(0)
            snapshotFlow {
                val items = lazyListState.layoutInfo.visibleItemsInfo
                val first = items.firstOrNull()?.index ?: 0
                val last = items.lastOrNull()?.index ?: first
                (first - HEADER_ITEM_COUNT).coerceIn(0, lastPageIndex)..
                    (last - HEADER_ITEM_COUNT).coerceIn(0, lastPageIndex)
            }.collect { visiblePages ->
                preloader.preloadAround(visiblePages)
            }
        }

        fun showLongPressMenuAt(position: Offset) {
            val imageSavingDisabled: Boolean = sharedPreferences.getBoolean(
                ReaderModePrefs.DISABLE_IMAGE_SAVING_ON_HOLD_SETTING_KEY,
                false
            )
            if (imageSavingDisabled) {
                return
            }

            val contentPosition = zoomState.viewportToContent(position)
            val pressedItem: LazyListItemInfo =
                lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                    contentPosition.y >= item.offset &&
                            contentPosition.y < item.offset + item.size
                } ?: return
            val page = pages.getOrNull(pressedItem.index - HEADER_ITEM_COUNT) ?: return
            selectedPage = page.takeIf { it.bitmap != null }
            showControls = false
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .readerGestures(
                    onControlsTap = {
                        showControls = !showControls
                        selectedPage = null
                    },
                    onDoubleTap = { position ->
                        coroutineScope.launch {
                            zoomState.animateZoomToggleAt(position)
                        }
                    },
                    onLongPress = ::showLongPressMenuAt,
                    isDoubleTapEnabled = doubleTapZoomEnabled,
                    isControlsTapEnabled = { !lazyListState.isScrollInProgress }
                )
        ) {
            ZoomableReaderContainer(
                zoomState = zoomState,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // Header with chapter title
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chaptersListViewModel.getSelectedChapterNumber(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    items(
                        count = pages.size,
                        key = { index -> index }
                    ) { index ->
                        WebtoonImage(
                            loader = loader,
                            page = pages[index],
                            listState = lazyListState,
                            zoomState = zoomState,
                            onRetry = { preloader.retry(index) }
                        )
                    }

                    // Footer with navigation
                    item {
                        ChapterNavigationFooter(
                            onPreviousChapter = onPreviousChapter,
                            onNextChapter = onNextChapter,
                            chaptersListViewModel = chaptersListViewModel
                        )
                    }
                }
            }

            if (showControls) {
                ReadTopControls(
                    currentPage = currentPageIndex + 1,
                    totalPages = pages.size,
                    chapterTitle = chaptersListViewModel.getSelectedChapterNumber(),
                    onPreviousChapter = onPreviousChapter,
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                ReadBottomControls(
                    onNextChapter = onNextChapter,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    currentPage = currentPageIndex,
                    totalPages = pages.size,
                    onPageSelected = ::requestPage,
                    onPagePreview = ::requestPage
                )
            }

            selectedPage?.let { page ->
                ReaderImageMenu(loader, page) { selectedPage = null }
            }
        }
    }
}
