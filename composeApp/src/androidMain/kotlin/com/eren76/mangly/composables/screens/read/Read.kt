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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.eren76.mangly.Constants
import com.eren76.mangly.composables.screens.readviewer.ReaderImageLoader
import com.eren76.mangly.composables.screens.readviewer.ReaderMode
import com.eren76.mangly.composables.screens.readviewer.ReaderModePrefs
import com.eren76.mangly.composables.screens.readviewer.ReaderModeType
import com.eren76.mangly.composables.screens.readviewer.createReaderMode
import com.eren76.mangly.composables.screens.readviewer.getReaderModeTypeFromPref
import com.eren76.mangly.composables.shared.cards.ErrorCard
import com.eren76.mangly.rooms.entities.DownloadedChapterEntity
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
    var chapterImages by remember(url, download) { mutableStateOf<Source.ChapterImages?>(null) }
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
        } catch (cancelled: CancellationException) {
            throw cancelled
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

    // Downloaded chapters only need a sorted list of paths here.
    LaunchedEffect(url, relatedDownload, download) {
        if (!download) return@LaunchedEffect

        isLoadingChapter = true

        val chapter: DownloadedChapterEntity? = relatedDownload
            ?.chapters
            ?.firstOrNull { it.isFullyDownloaded && it.chapterUrl == url }

        val chapterPath: String? = chapter?.filePath
        if (chapterPath.isNullOrBlank()) {
            chapterImages = null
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

        chapterImages = Source.ChapterImages(imageFiles.map { it.absolutePath }, emptyList())
        isLoadingChapter = false
    }

    val chapter = chapterImages
    if (isLoadingChapter) {
        ReadLoadingSkeleton()
    } else if (chapterImageError != null) {
        key(url, source) {
            ErrorCard(
                title = "Couldn't load this chapter",
                message = "Go back and try opening it again. If it keeps failing, check the source's extension.",
                details = chapterImageError.orEmpty(),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)
            )
        }
    } else if (chapter != null && chapter.images.isNotEmpty()) {
        key(url, chapter, download, modeType) {
            val loader = remember {
                ReaderImageLoader(context, chapter.images, chapter.headers, download)
            }
            readerMode.Content(
                loader = loader,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1000f),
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
                        addToHistoryIfPossible(url)
                    } else {
                        Toast.makeText(context, "No previous chapter available", Toast.LENGTH_SHORT)
                            .show()
                    }
                },
                chaptersListViewModel = chaptersListViewModel
            )
        }

        // Initial/refresh history update.
        LaunchedEffect(url) { addToHistoryIfPossible(url) }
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
