package com.eren76.mangly.composables.screens.featured

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.eren76.mangly.composables.shared.collection.CollectionGridState
import com.eren76.mangly.composables.shared.collection.GridViewMode
import com.eren76.mangly.composables.shared.collection.PageInfo
import com.eren76.mangly.composables.shared.collection.rememberCollectionGridState
import com.eren76.mangly.preferences.rememberGridViewMode
import com.eren76.manglyextension.plugins.Source

internal data class FeaturedPaginationState(
    val collectionState: CollectionGridState,
    val indexedItems: List<IndexedValue<Source.FeaturedResult>>
) {
    val pageInfo: PageInfo?
        get() = collectionState.pageInfo
}

@Composable
internal fun rememberFeaturedPaginationState(
    items: List<Source.FeaturedResult>,
    selectedSection: String?
): FeaturedPaginationState {
    val context: Context = LocalContext.current
    val viewMode: GridViewMode = rememberGridViewMode(context)
    val collectionState: CollectionGridState = rememberCollectionGridState(
        viewMode = viewMode,
        itemCount = items.size,
        resetKey = selectedSection
    )
    val indexedItems: List<IndexedValue<Source.FeaturedResult>> = remember(items) {
        items.withIndex().toList()
    }

    return remember(collectionState, indexedItems) {
        FeaturedPaginationState(
            collectionState = collectionState,
            indexedItems = indexedItems
        )
    }
}
