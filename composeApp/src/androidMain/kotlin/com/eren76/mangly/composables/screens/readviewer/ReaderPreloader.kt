package com.eren76.mangly.composables.screens.readviewer

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import coil3.network.HttpException
import java.io.IOException
import javax.net.ssl.SSLException
import kotlin.math.ceil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch


/** Creates the chapter's scheduler. The reader starts work by calling [ReaderPreloader.preloadAround]. */
@Composable
internal fun rememberReaderPreloader(loader: ReaderImageLoader, policy: PreloadPolicy): ReaderPreloader {
    val scope = rememberCoroutineScope()
    val preloader = remember(loader, policy) {
        ReaderPreloader(
            count = loader.size,
            scope = scope,
            policy = policy,
            inspect = loader::inspect,
            decode = { index, info -> loader.decode(index, info) },
            local = loader.local
        )
    }
    val app = LocalContext.current.applicationContext
    DisposableEffect(preloader) {
        val listener = object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            override fun onLowMemory() = preloader.trimMemory()
            override fun onTrimMemory(level: Int) = preloader.trimMemory()
        }
        app.registerComponentCallbacks(listener)
        onDispose { app.unregisterComponentCallbacks(listener) }
    }
    return preloader
}

/** Main-scope scheduler. Readers choose the window, the loader owns disk I/O and decoding. */
internal class ReaderPreloader(
    count: Int,
    private val scope: CoroutineScope,
    private val policy: PreloadPolicy,
    private val inspect: suspend (Int, Boolean) -> ImageInfo,
    private val decode: suspend (Int, ImageInfo) -> ImageBitmap,
    private val local: Boolean = false,
    heapBytes: Long = Runtime.getRuntime().maxMemory(),
    private val retryDelayMillis: Long = 500
) {
    val pages = List(count, ::ReaderPage)
    private val budget = minOf(heapBytes / 6, 48 * MIB)
    private val lead = ReadAhead(policy)
    private val fetching = mutableMapOf<Int, Job>()
    private val waiting = mutableMapOf<Int, Job>()
    private val retries = IntArray(count)
    private val refresh = mutableSetOf<Int>()
    private var decoding: Pair<Int, Job>? = null
    private var visible = IntRange.EMPTY
    private var order = emptyList<Int>()
    private var direction = 1
    private var lastTurn = 0L
    private var concurrency = 1
    private var trimmed = false

    /** Entry point for the initial viewport and every subsequent change of visible pages. */
    fun preloadAround(visiblePages: IntRange) {
        if (visiblePages.isEmpty() || visiblePages == visible) return

        updateReadingPace(visiblePages.first)
        markVisiblePages(visiblePages)
        rebuildPreloadWindow()
        schedulePageLoads()
    }

    private fun updateReadingPace(first: Int) {
        if (!visible.isEmpty() && first == visible.first) return
        val now = System.nanoTime()
        if (!visible.isEmpty()) {
            direction = if (first > visible.first) 1 else -1
            if (first - visible.first == direction) lead.onTurn((now - lastTurn) / 1_000_000)
        }
        lastTurn = now
    }

    private fun markVisiblePages(range: IntRange) {
        if (range.first !in order && pages[range.first].info == null) concurrency = 1
        trimmed = false
        for (index in visible) if (index !in range) pages[index].visible = false
        for (index in range) pages[index].visible = true
        visible = range
    }

    private fun rebuildPreloadWindow() {
        val previous = order
        order = pagesInPriorityOrder()
        releaseDistantPages(previous)
    }

    private fun pagesInPriorityOrder(): List<Int> {
        val front = if (direction > 0) visible.last else visible.first
        val back = if (direction > 0) visible.first else visible.last
        return buildList {
            addAll(visible)
            val ahead = if (local) policy.decodeAhead else lead.distance
            for (step in 1..maxOf(ahead, policy.behind * 2)) {
                val next = front + step * direction
                if (step <= ahead && next in pages.indices) add(next)
                if (step % 2 == 0 && step / 2 <= policy.behind) {
                    val behind = back - step / 2 * direction
                    if (behind in pages.indices) add(behind)
                }
            }
        }
    }

    private fun releaseDistantPages(previous: List<Int>) {
        cancelDistantDecode(order)
        for (index in previous) {
            if (index !in order) {
                fetching.remove(index)?.cancel()
                pages[index].bitmap = null
            }
        }
        for (index in waiting.keys.toList()) {
            if (!near(index)) waiting.remove(index)?.cancel()
        }
    }

    private fun cancelDistantDecode(retained: Iterable<Int>) {
        val (index, job) = decoding ?: return
        if (index !in retained) {
            job.cancel()
            decoding = null
        }
    }

    private fun near(index: Int) = index in (visible.first - 2)..(visible.last + 2)

    fun trimMemory() {
        trimmed = true
        cancelDistantDecode(visible)
        schedulePageLoads()
    }

    fun retry(index: Int) {
        if (!pages[index].failed) return
        waiting.remove(index)?.cancel()
        retries[index] = 0
        retryFresh(index)
    }

    private fun retryFresh(index: Int) {
        refresh.add(index)
        pages[index].failed = false
        schedulePageLoads()
    }

    // Called again after each fetch or decode to fill available slots in priority order.
    private fun schedulePageLoads() {
        var remaining = if (trimmed) 0L else budget
        val decodeRange = (visible.first - policy.decodeAhead)..(visible.last + policy.decodeAhead)
        for (index in order) {
            val page = pages[index]
            if (page.failed) {
                retryIfNear(index)
                continue
            }

            val info = page.info
            if (info == null || index in refresh) {
                fetchPageInfo(page)
                continue
            }

            if (!page.visible && (index !in decodeRange || info.bitmapBytes > remaining)) {
                page.bitmap = null
                continue
            }
            remaining -= info.bitmapBytes
            if (page.bitmap == null && decoding == null) decodePage(page, info)
        }
    }

    private fun retryIfNear(index: Int) {
        if (!near(index) || retries[index] !in 1..MAX_RETRIES || index in waiting) return
        waiting[index] = scope.launch {
            delay(retryDelayMillis * retries[index])
            waiting.remove(index)
            retryFresh(index)
        }
    }

    private fun fetchPageInfo(page: ReaderPage) {
        val index = page.index
        if (index in fetching) return
        if (page.visible && fetching.size >= concurrency) {
            val stale = order.lastOrNull { it !in visible && it in fetching }
            if (stale != null) fetching.remove(stale)?.cancel()
        }
        if (fetching.size >= concurrency) return

        val job = scope.launch(start = CoroutineStart.LAZY) {
            val start = System.nanoTime()
            try {
                val info = inspect(index, index in refresh)
                ensureActive()
                page.info = info
                refresh.remove(index)
                val oldDistance = lead.distance
                lead.onFetch((System.nanoTime() - start) / 1_000_000, info.fileBytes)
                if (!local && lead.distance != oldDistance) rebuildPreloadWindow()
            } catch (error: Exception) {
                ensureActive()
                fail(page, error)
            }
            fetching.remove(index)
            // Give the selected page the first request, then grow parallelism as pages finish.
            concurrency = (concurrency + 1).coerceAtMost(MAX_FETCHES)
            schedulePageLoads()
        }
        fetching[index] = job
        job.start()
    }

    private fun decodePage(page: ReaderPage, info: ImageInfo) {
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val bitmap = decode(page.index, info)
                ensureActive()
                if (page.index in order) {
                    page.bitmap = bitmap
                    retries[page.index] = 0
                }
            } catch (error: Exception) {
                ensureActive()
                if (page.index in order) fail(page, error)
            }
            decoding = null
            schedulePageLoads()
        }
        decoding = page.index to job
        job.start()
    }

    private fun fail(page: ReaderPage, error: Exception) {
        val transient = when (error) {
            is HttpException -> error.response.code in listOf(408, 429, 500, 502, 503, 504)
            is SSLException -> false
            else -> error is IOException
        }
        page.failed = true
        retries[page.index] = if (!local && transient) retries[page.index] + 1 else MAX_RETRIES + 1
    }
}

internal class ReaderPage(val index: Int) {
    var info by mutableStateOf<ImageInfo?>(null)
    var bitmap by mutableStateOf<ImageBitmap?>(null)
    var failed by mutableStateOf(false)
    var visible by mutableStateOf(false)
}

internal data class PreloadPolicy(
    val ahead: Int,
    val maxAhead: Int,
    val behind: Int,
    val decodeAhead: Int
)

private const val MAX_FETCHES = 5
private const val MAX_RETRIES = 2
private const val MIB = 1024L * 1024

// Aim for two seconds of reading plus two fetches. Ignore jumps and quick cache hits.
internal class ReadAhead(private val policy: PreloadPolicy) {
    private var pageMillis = 1500L
    private var fetchMillis = 500L
    private var fileBytes = 0L

    fun onTurn(millis: Long) {
        pageMillis = millis.coerceIn(100, 5000)
    }

    fun onFetch(millis: Long, bytes: Long) {
        if (millis >= 50) fetchMillis = (fetchMillis * 3 + millis) / 4
        fileBytes = if (fileBytes == 0L) bytes else (fileBytes * 3 + bytes) / 4
    }

    val distance: Int
        get() {
            val lead = ceil((2000.0 + fetchMillis * 2) / pageMillis).toInt()
            val bySize = (32 * MIB / fileBytes.coerceAtLeast(1)).toInt().coerceAtLeast(2)
            return minOf(maxOf(policy.ahead, lead), policy.maxAhead, bySize)
        }
}

