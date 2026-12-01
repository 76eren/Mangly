package com.eren76.mangly.composables.screens.featured

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.eren76.mangly.composables.screens.search.SearchResultCard
import com.eren76.mangly.viewmodels.FeaturedUiState
import com.eren76.mangly.viewmodels.FeaturedViewModel
import com.eren76.manglyextension.plugins.LoadedSource
import com.eren76.manglyextension.plugins.Source

@Composable
fun Featured(
    loadedSource: LoadedSource,
    onItemClick: (Source.FeaturedResult) -> Unit,
    viewModel: FeaturedViewModel = hiltViewModel()
) {
    LaunchedEffect(loadedSource) {
        viewModel.load(loadedSource.source)
    }

    val uiState: FeaturedUiState = viewModel.uiState
    val sections: Map<String, List<Source.FeaturedResult>> = uiState.sections.orEmpty()
    val items: List<Source.FeaturedResult> = uiState.selectedItems

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 18.dp, top = 8.dp, end = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = loadedSource.metadata.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = uiState.selectedSection?.let { section: String ->
                        "Featured · $section · ${items.size} ${if (items.size == 1) "item" else "items"}"
                    } ?: "Featured",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (sections.size > 1) {
                FeaturedSectionFilter(
                    sections = sections,
                    selectedSection = uiState.selectedSection,
                    onSelectedSectionChange = viewModel::selectSection
                )
            }
        }

        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.semantics {
                        contentDescription = "Loading featured items"
                    })
                }
            }
            uiState.error != null -> FeaturedMessage(
                title = "Couldn't load featured items",
                message = "Try again. If the problem continues, check this extension's settings.",
                onRetry = viewModel::retry
            )
            uiState.sections == null -> FeaturedMessage(
                title = "Featured unavailable",
                message = "This extension doesn't support featured items."
            )
            sections.isEmpty() -> FeaturedMessage(
                title = "No featured items",
                message = "This extension hasn't returned any featured sections."
            )
            items.isEmpty() -> FeaturedMessage(
                title = "No featured items",
                message = "This section doesn't have any featured items yet."
            )
            else -> key(uiState.selectedSection) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = items,
                        key = { index: Int, item: Source.FeaturedResult -> "${item.url}-$index" }
                    ) { _: Int, item: Source.FeaturedResult ->
                        // This might actually be problematic long term
                        SearchResultCard(
                            searchResult = Source.SearchResult(
                                title = item.title,
                                imageUrl = item.imageUrl,
                                url = item.url,
                                headers = item.headers
                            ),
                            onClick = { onItemClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedMessage(
    title: String,
    message: String,
    onRetry: (() -> Unit)? = null
) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}
