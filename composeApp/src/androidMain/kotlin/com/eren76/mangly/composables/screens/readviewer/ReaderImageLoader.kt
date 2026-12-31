package com.eren76.mangly.composables.screens.readviewer

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.decode.BlackholeDecoder
import coil3.network.httpHeaders
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.size.Size
import com.eren76.mangly.composables.shared.image.CoverCache
import com.eren76.manglyextension.plugins.Source
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal class ReaderImageLoader(
    context: Context,
    private val paths: List<String>,
    headers: List<Source.Header>,
    val local: Boolean
) {
    private val app = context.applicationContext
    private val coil = SingletonImageLoader.get(app)
    private val networkHeaders = CoverCache.buildNetworkHeaders(headers)
    private val decodeSlot = Semaphore(1)
    val size get() = paths.size

    suspend fun inspect(index: Int, refresh: Boolean): ImageInfo =
        withFile(index, refresh) { file ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            check(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid reader image" }
            ImageInfo(bounds.outWidth, bounds.outHeight, bounds.outMimeType, file.length())
        }

    suspend fun decode(index: Int, info: ImageInfo, region: ImageRegion? = null): ImageBitmap =
        withFile(index) { file ->
            decodeSlot.withPermit {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = region?.sample ?: info.sample
                    inScaled = false
                }
                val bitmap = if (region == null) {
                    BitmapFactory.decodeFile(file.path, options)
                } else {
                    val decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        BitmapRegionDecoder.newInstance(file.path)
                    } else {
                        BitmapRegionDecoder.newInstance(file.path, false)
                    }
                    checkNotNull(decoder)
                    try {
                        decoder.decodeRegion(Rect(region.left, region.top, region.right, region.bottom), options)
                    } finally {
                        decoder.recycle()
                    }
                }
                checkNotNull(bitmap) { "Cannot decode reader image" }
                bitmap.prepareToDraw()
                bitmap.asImageBitmap()
            }
        }

    suspend fun copyOriginal(index: Int, output: OutputStream) {
        withFile(index) { file -> file.inputStream().use { it.copyTo(output) } }
    }

    // Open a snapshot only while reading. Another chapter may have evicted it since prefetch.
    @OptIn(ExperimentalCoilApi::class)
    private suspend fun <T> withFile(
        index: Int,
        refresh: Boolean = false,
        read: suspend (File) -> T
    ): T = withContext(Dispatchers.IO) {
        val path = paths[index]
        if (local) return@withContext read(File(path))

        val cache = checkNotNull(coil.diskCache)
        if (!refresh) {
            cache.openSnapshot(path)?.use { return@withContext read(it.data.toFile()) }
        }

        val request = ImageRequest.Builder(app)
            .data(path)
            .httpHeaders(networkHeaders)
            .diskCacheKey(path)
            .diskCachePolicy(if (refresh) CachePolicy.WRITE_ONLY else CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .decoderFactory(BlackholeDecoder.Factory())
            .size(Size.ORIGINAL)
            .build()
        val result = coil.execute(request)
        if (result is ErrorResult) throw result.throwable
        val snapshot = cache.openSnapshot(path) ?: throw IOException("Reader cache entry unavailable")
        snapshot.use { read(it.data.toFile()) }
    }
}
