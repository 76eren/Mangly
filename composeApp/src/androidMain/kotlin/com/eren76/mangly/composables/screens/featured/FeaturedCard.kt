package com.eren76.mangly.composables.screens.featured

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.eren76.mangly.composables.shared.image.CoverCache
import com.eren76.manglyextension.plugins.Source

@Composable
internal fun FeaturedCard(
    item: Source.FeaturedResult,
    onClick: () -> Unit
) {
    val context: Context = LocalContext.current
    val imageRequest: ImageRequest = remember(context, item.imageUrl, item.headers) {
        ImageRequest.Builder(context)
            .data(item.imageUrl)
            .httpHeaders(CoverCache.buildNetworkHeaders(item.headers))
            .crossfade(true)
            .build()
    }
    var imageLoaded: Boolean by remember(imageRequest) { mutableStateOf(false) }
    var imageLoadFailed: Boolean by remember(imageRequest) { mutableStateOf(false) }

    Card(
        modifier = Modifier.width(160.dp).height(220.dp).clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!imageLoaded) {
                Text(
                    text = if (imageLoadFailed) "Cover unavailable" else "Loading cover...",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = item.title,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                onSuccess = { imageLoaded = true },
                onError = {
                    imageLoaded = false
                    imageLoadFailed = true
                }
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}
