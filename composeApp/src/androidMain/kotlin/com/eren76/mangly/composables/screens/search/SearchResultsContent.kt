package com.eren76.mangly.composables.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eren76.mangly.composables.shared.cards.ErrorCard
import com.eren76.mangly.viewmodels.SearchUiState
import com.eren76.manglyextension.plugins.ExtensionMetadata
import com.eren76.manglyextension.plugins.Source

@Composable
fun SearchResultsContent(
    uiState: SearchUiState,
    onResultClick: (Source.SearchResult, ExtensionMetadata) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState())
    ) {
        uiState.workingSourceMetadataInOrder.forEach { extensionMetadata ->
            key(extensionMetadata.extensionId) {
                val results = uiState.resultsByWorkingSource[extensionMetadata]
                if (results == null && extensionMetadata in uiState.pendingWorkingSourceMetadata) {
                    SearchSourceLoading(extensionMetadata = extensionMetadata)
                } else if (results != null) {
                    SearchSourceResults(
                        extensionMetadata = extensionMetadata,
                        results = results,
                        error = uiState.errorsByWorkingSource[extensionMetadata],
                        query = uiState.query,
                        onResultClick = onResultClick
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSourceResults(
    extensionMetadata: ExtensionMetadata,
    results: List<Source.SearchResult>,
    error: String?,
    query: String,
    onResultClick: (Source.SearchResult, ExtensionMetadata) -> Unit
) {
    Text(
        text = extensionMetadata.name,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(vertical = 8.dp)
    )

    when {
        error != null -> {
            key(query, extensionMetadata.extensionId) {
                ErrorCard(
                    title = "Couldn't search this source",
                    message = "Try searching again. If it keeps failing, check this extension's settings.",
                    details = error,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
        }

        results.isEmpty() -> {
            Text(
                text = "No results found.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        else -> {
            key(query) {
                val listState = rememberLazyListState()

                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = results,
                        key = { index, result -> "${result.url}-$index" }
                    ) { _, result ->
                        SearchResultCard(
                            searchResult = result,
                            onClick = { onResultClick(result, extensionMetadata) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSourceLoading(
    extensionMetadata: ExtensionMetadata
) {
    Text(
        text = extensionMetadata.name,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(vertical = 8.dp)
    )

    SearchResultCardsSkeleton()
}
