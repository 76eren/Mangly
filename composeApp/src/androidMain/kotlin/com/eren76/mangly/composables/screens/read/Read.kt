package com.eren76.mangly.composables.screens.read

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.SingletonImageLoader
import coil3.network.NetworkHeaders
import com.eren76.mangly.Constants
import com.eren76.mangly.composables.screens.readviewer.ReaderMode
import com.eren76.mangly.composables.screens.readviewer.ReaderModePrefs
import com.eren76.mangly.composables.screens.readviewer.ReaderModeType
import com.eren76.mangly.composables.screens.readviewer.ReaderPage
import com.eren76.mangly.composables.screens.readviewer.ReaderPageState
import com.eren76.mangly.composables.screens.readviewer.createReaderMode
import com.eren76.mangly.composables.screens.readviewer.getReaderModeTypeFromPref
import com.eren76.mangly.composables.screens.readviewer.loadReaderPage
import com.eren76.mangly.composables.screens.readviewer.loadReaderPagesIncrementally
import com.eren76.mangly.rooms.entities.DownloadedChapterEntity
import com.eren76.mangly.rooms.relations.DownloadWithChapters
import com.eren76.mangly.viewmodels.ChaptersListViewModel
import com.eren76.mangly.viewmodels.DownloadsViewModel
import com.eren76.mangly.viewmodels.HistoryViewModel
import com.eren76.manglyextension.plugins.LoadedSource
import com.eren76.manglyextension.plugins.Source
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Read(
    targetUrl: String,
    source: LoadedSource?,
    chaptersListViewModel: ChaptersListViewModel,
    historyViewModel: HistoryViewModel,
    downloadsViewModel: DownloadsViewModel,
    download: Boolean
) {
    var url by remember(targetUrl) { mutableStateOf(targetUrl) }
    var chapterImages by remember { mutableStateOf<Source.ChapterImages?>(null) }
    val pages = remember(url) { mutableStateListOf<ReaderPage>() }
    var isLoadingChapter by remember(url, download) { mutableStateOf(true) }
    var chapterImageError by remember(url, download) { mutableStateOf<String?>(null) }

    val relatedDownload: DownloadWithChapters? = remember(
        downloadsViewModel.downloads.value,
        chaptersListViewModel.getSelectedMangaUrl(),
        download
    ) {
        if (!download) null
        else downloadsViewModel.downloads.value.find { it.download.mangaUrl == chaptersListViewModel.getSelectedMangaUrl() }
    }

    val resolvedExtensionId: UUID? = relatedDownload?.download?.extensionId
        ?: source?.metadata?.extensionId?.let { UUID.fromString(it) }

    fun addToHistoryIfPossible(chapterUrl: String) {
        val extId = resolvedExtensionId ?: return
        historyViewModel.ensureHistoryAndAddChapter(
            mangaUrl = chaptersListViewModel.getSelectedMangaUrl(),
            mangaName = chaptersListViewModel.getName(),
            extensionId = extId,
            chapterUrl = chapterUrl
        )
    }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val imageLoader = remember(context) { SingletonImageLoader.get(context) }
    val networkHeaders = remember(chapterImages?.headers) {
        NetworkHeaders.Builder().apply {
            chapterImages?.headers.orEmpty().forEach { header ->
                this[header.name] = header.value
            }
        }.build()
    }
    val prefs = remember {
        context.getSharedPreferences(
            Constants.READING_SETTING_KEY,
            Context.MODE_PRIVATE
        )
    }

    val modeValue = prefs.getString(
        ReaderModePrefs.KEY_READER_MODE,
        ReaderModePrefs.DEFAULT_READER_MODE_VALUE
    )
    val modeType: ReaderModeType = getReaderModeTypeFromPref(modeValue)
    val readerMode: ReaderMode = createReaderMode(modeType)

    // Online mode: fetch chapter images from the extension source.
    LaunchedEffect(url, source, download) {
        if (download) return@LaunchedEffect
        val onlineSource = source ?: return@LaunchedEffect

        chapterImages = null
        chapterImageError = null
        isLoadingChapter = true
        try {
            chapterImages = withContext(Dispatchers.IO) {
                getChapterImages(url, onlineSource)
            }
        } catch (error: Exception) {
            chapterImageError =
                "Failed to load chapter images from ${onlineSource.metadata.name}: ${
                    formatReadSourceError(
                        error
                    )
                }"
        }
        isLoadingChapter = false
    }

    // Online mode: load pages through Coi
    LaunchedEffect(chapterImages, download) {
        if (download) return@LaunchedEffect

        val imgs: List<String> = chapterImages?.images.orEmpty()
        if (imgs.isEmpty()) return@LaunchedEffect

        pages.clear()
        pages.addAll(imgs.mapIndexed { index, imageUrl ->
            ReaderPage(index = index, url = imageUrl)
        })

        loadReaderPagesIncrementally(
            context = context,
            imageLoader = imageLoader,
            pages = pages,
            headers = networkHeaders
        )
    }

    // Download mode: list local image files and load bytes from disk.
    LaunchedEffect(url, relatedDownload, download) {
        if (!download) return@LaunchedEffect

        isLoadingChapter = true
        pages.clear()

        val chapter: DownloadedChapterEntity? = relatedDownload
            ?.chapters
            ?.firstOrNull { it.isFullyDownloaded && it.chapterUrl == url }

        val chapterPath: String? = chapter?.filePath
        if (chapterPath.isNullOrBlank()) {
            pages.clear()
            isLoadingChapter = false
            return@LaunchedEffect
        }

        val imageFiles: List<File> = withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, chapterPath)
            val unsortedImageFiles: List<File> = dir.listFiles()?.toList().orEmpty()

            unsortedImageFiles
                .filter {
                    it.isFile && it.extension.lowercase() in setOf(
                        "jpg",
                        "jpeg",
                        "png",
                        "webp",
                        "gif"
                    )
                }
                .sortedWith(
                    compareBy<File> {
                        it.nameWithoutExtension.toIntOrNull() ?: Int.MAX_VALUE
                    }.thenBy { it.name }
                )
        }


        pages.clear()
        pages.addAll(imageFiles.mapIndexed { index, file ->
            ReaderPage(index = index, url = file.absolutePath)
        })

        val loadedPages = withContext(Dispatchers.IO) {
            pages.map { page ->
                val bytes = runCatching { File(page.url).readBytes() }.getOrNull()
                if (bytes == null) page.copy(state = ReaderPageState.Error())
                else page.copy(state = ReaderPageState.Success(bytes))
            }
        }

        pages.clear()
        pages.addAll(loadedPages)
        isLoadingChapter = false
    }

    val hasImageUrls = !download && chapterImages?.images?.isNotEmpty() == true
    val canRender = if (download) {
        pages.isNotEmpty()
    } else {
        hasImageUrls && pages.isNotEmpty()
    }
    val isLoading = isLoadingChapter || (hasImageUrls && pages.isEmpty())

    fun retryPage(pageIndex: Int) {
        val page: ReaderPage = pages.getOrNull(pageIndex) ?: return
        if (page.state is ReaderPageState.Loading) return

        coroutineScope.launch {
            if (download) {
                pages[pageIndex] = page.copy(state = ReaderPageState.Loading)
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { File(page.url).readBytes() }.getOrNull()
                }
                val currentPage = pages.getOrNull(pageIndex) ?: return@launch
                if (currentPage.url == page.url) {
                    pages[pageIndex] = currentPage.copy(
                        state = bytes
                            ?.let(ReaderPageState::Success)
                            ?: ReaderPageState.Error()
                    )
                }
            } else {
                loadReaderPage(
                    context = context,
                    imageLoader = imageLoader,
                    pages = pages,
                    pageIndex = pageIndex,
                    headers = networkHeaders,
                    forceRefresh = true
                )
            }
        }
    }

    if (isLoading) {
        ReadLoadingSkeleton()
    } else if (chapterImageError != null) {
        var showChapterErrorDetails by remember(url, source) { mutableStateOf(false) }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)
                .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Warning, contentDescription = null,
                tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
            Text("Couldn't load this chapter", style = MaterialTheme.typography.titleLarge)
            Text("Go back and try opening it again. If it keeps failing, check the source's extension.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { showChapterErrorDetails = !showChapterErrorDetails }, contentPadding = PaddingValues(0.dp)) {
                Text(if (showChapterErrorDetails) "Hide error details" else "Show error details")
            }
            if (showChapterErrorDetails) {
                Text(chapterImageError.orEmpty(), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else if (canRender) {
        readerMode.Content(
            pages = pages,
            headers = if (download) emptyList() else chapterImages!!.headers,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1000f),
            onRetryPage = ::retryPage,
            onNextChapter = {
                val chapters = chaptersListViewModel.getChapters()
                val currentIndex = chapters.indexOfFirst { it.url == url }
                if (currentIndex >= 0 && currentIndex + 1 < chapters.size) {
                    url = chapters[currentIndex + 1].url
                    chaptersListViewModel.setSelectedChapterNumber(chapters[currentIndex + 1].title)
                    addToHistoryIfPossible(url)
                } else {
                    Toast.makeText(context, "No next chapter available", Toast.LENGTH_SHORT).show()
                }
            },
            onPreviousChapter = {
                val chapters = chaptersListViewModel.getChapters()
                val currentIndex = chapters.indexOfFirst { it.url == url }
                if (currentIndex > 0) {
                    url = chapters[currentIndex - 1].url
                    chaptersListViewModel.setSelectedChapterNumber(chapters[currentIndex - 1].title)
                    Log.d("lol", "onPreviousChapter: $url")

                    addToHistoryIfPossible(url)
                } else {
                    Toast.makeText(context, "No previous chapter available", Toast.LENGTH_SHORT)
                        .show()
                }
            },
            chaptersListViewModel = chaptersListViewModel
        )

        // Initial/refresh history update.
        addToHistoryIfPossible(url)

    } else {
        Text(
            text = "No images available for this chapter.",
            modifier = Modifier.padding(16.dp)
        )
    }
}


suspend fun getChapterImages(url: String, source: LoadedSource): Source.ChapterImages {
    return source.source.getChapterImages(url)
}

private fun formatReadSourceError(error: Throwable): String {
    val message = error.message
        ?.takeIf { it.isNotBlank() }
        ?: error::class.java.simpleName

    return "${error::class.java.simpleName}: $message"
}
