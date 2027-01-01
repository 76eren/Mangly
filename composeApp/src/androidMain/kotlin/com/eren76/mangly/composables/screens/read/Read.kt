package com.eren76.mangly.composables.screens.read

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.eren76.mangly.Constants
import com.eren76.mangly.composables.screens.readviewer.ReaderImageLoader
import com.eren76.mangly.composables.screens.readviewer.ReaderModePrefs
import com.eren76.mangly.composables.screens.readviewer.ReaderModeType
import com.eren76.mangly.composables.screens.readviewer.createReaderMode
import com.eren76.mangly.composables.screens.readviewer.getReaderModeTypeFromPref
import com.eren76.mangly.composables.shared.cards.ErrorCard
import com.eren76.mangly.rooms.relations.DownloadWithChapters
import com.eren76.mangly.viewmodels.ChaptersListViewModel
import com.eren76.mangly.viewmodels.DownloadsViewModel
import com.eren76.mangly.viewmodels.HistoryViewModel
import com.eren76.manglyextension.plugins.LoadedSource
import com.eren76.manglyextension.plugins.Source
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface ChapterState {
    data object Loading : ChapterState
    data object Empty : ChapterState
    data class Error(val details: String) : ChapterState
    data class Ready(val chapter: Source.ChapterImages) : ChapterState
}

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
    val mangaUrl = chaptersListViewModel.getSelectedMangaUrl()
    val relatedDownload = if (download) {
        val downloads by downloadsViewModel.downloads
        remember(downloads, mangaUrl) { downloads.find { it.download.mangaUrl == mangaUrl } }
    } else null

    fun recordHistory(chapterUrl: String) {
        val extensionId = relatedDownload?.download?.extensionId
            ?: source?.metadata?.extensionId?.let(UUID::fromString)
            ?: return

        historyViewModel.ensureHistoryAndAddChapter(
            mangaUrl = mangaUrl,
            mangaName = chaptersListViewModel.getName(),
            extensionId = extensionId,
            chapterUrl = chapterUrl
        )
    }

    val state = rememberChapterState(url, source, download, relatedDownload)
    when (state) {
        ChapterState.Loading -> ReadLoadingSkeleton()
        ChapterState.Empty -> Text(
            text = "No images available for this chapter.",
            modifier = Modifier.padding(16.dp)
        )
        is ChapterState.Error -> ChapterError(state.details)
        is ChapterState.Ready -> {
            LaunchedEffect(url) { recordHistory(url) }
            ChapterReader(
                url = url,
                chapter = state.chapter,
                download = download,
                chaptersListViewModel = chaptersListViewModel,
                onChapterSelected = { chapter ->
                    url = chapter.url
                    chaptersListViewModel.setSelectedChapterNumber(chapter.title)
                    recordHistory(chapter.url)
                }
            )
        }
    }
}



@Composable
private fun rememberChapterState(
    url: String,
    source: LoadedSource?,
    download: Boolean,
    relatedDownload: DownloadWithChapters?
): ChapterState {
    val context = LocalContext.current
    // Reset to Loading immediately so the previous chapter never appears under a new URL.
    return key(url, source, download, relatedDownload) {
        val state by produceState<ChapterState>(ChapterState.Loading) {
            value = withContext(Dispatchers.IO) {
                when {
                    download -> loadDownloadedChapter(context.filesDir, url, relatedDownload)
                    source != null -> loadOnlineChapter(url, source)
                    else -> ChapterState.Loading
                }
            }
        }
        state
    }
}

private suspend fun loadOnlineChapter(url: String, source: LoadedSource): ChapterState {
    return try {
        getChapterImages(url, source).toChapterState()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        val name = source.metadata.name
        ChapterState.Error("Failed to load chapter images from $name: ${formatReadSourceError(error)}")
    }
}

suspend fun getChapterImages(url: String, source: LoadedSource): Source.ChapterImages {
    return source.source.getChapterImages(url)
}

private fun formatReadSourceError(error: Throwable): String {
    val type = error::class.java.simpleName
    val message = error.message?.takeIf { it.isNotBlank() } ?: type
    return "$type: $message"
}

private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif")

private fun loadDownloadedChapter(
    filesDir: File,
    url: String,
    download: DownloadWithChapters?
): ChapterState {
    val path = download?.chapters
        ?.firstOrNull { it.isFullyDownloaded && it.chapterUrl == url }
        ?.filePath
    if (path.isNullOrBlank()) return ChapterState.Empty

    val images = File(filesDir, path).listFiles().orEmpty()
        .filter { it.isFile && it.extension.lowercase() in imageExtensions }
        .sortedWith(
            compareBy<File> { it.nameWithoutExtension.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.name }
        )
        .map { it.absolutePath }

    return Source.ChapterImages(images, emptyList()).toChapterState()
}

private fun Source.ChapterImages.toChapterState(): ChapterState =
    if (images.isEmpty()) ChapterState.Empty else ChapterState.Ready(this)

@Composable
private fun ChapterError(details: String) {
    ErrorCard(
        title = "Couldn't load this chapter",
        message = "Go back and try opening it again. If it keeps failing, check the source's extension.",
        details = details,
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)
    )
}

@Composable
private fun ChapterReader(
    url: String,
    chapter: Source.ChapterImages,
    download: Boolean,
    chaptersListViewModel: ChaptersListViewModel,
    onChapterSelected: (Source.ChapterValue) -> Unit
) {
    val context = LocalContext.current
    val modeType = context.readerModeType()

    fun navigate(offset: Int) {
        val chapters = chaptersListViewModel.getChapters()
        val currentIndex = chapters.indexOfFirst { it.url == url }
        val target = if (currentIndex == -1) null else chapters.getOrNull(currentIndex + offset)

        if (target == null) {
            val direction = if (offset > 0) "next" else "previous"
            Toast.makeText(context, "No $direction chapter available", Toast.LENGTH_SHORT).show()
            return
        }
        onChapterSelected(target)
    }

    key(url, chapter, download, modeType) {
        val loader = remember {
            ReaderImageLoader(context, chapter.images, chapter.headers, download)
        }
        val readerMode = remember { createReaderMode(modeType) }
        readerMode.Content(
            loader = loader,
            modifier = Modifier.fillMaxSize().zIndex(1000f),
            onPreviousChapter = { navigate(-1) },
            onNextChapter = { navigate(1) },
            chaptersListViewModel = chaptersListViewModel
        )
    }
}

private fun Context.readerModeType(): ReaderModeType {
    val prefs = getSharedPreferences(Constants.READING_SETTING_KEY, Context.MODE_PRIVATE)
    val value = prefs.getString(
        ReaderModePrefs.KEY_READER_MODE,
        ReaderModePrefs.DEFAULT_READER_MODE_VALUE
    )
    return getReaderModeTypeFromPref(value)
}
