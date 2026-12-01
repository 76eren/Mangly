package com.eren76.mangly.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eren76.manglyextension.plugins.Source
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class FeaturedViewModel @Inject constructor() : ViewModel() {
    var uiState: FeaturedUiState by mutableStateOf(FeaturedUiState())
        private set

    private var currentSource: Source? = null
    private var loadJob: Job? = null

    fun load(source: Source) {
        if (currentSource === source) return
        currentSource = source
        fetch(source)
    }

    fun retry() {
        val source: Source = currentSource ?: return
        fetch(source)
    }

    fun selectSection(section: String) {
        if (section !in uiState.sections.orEmpty()) return
        uiState = uiState.copy(selectedSection = section)
    }

    private fun fetch(source: Source) {
        loadJob?.cancel()
        uiState = FeaturedUiState()
        loadJob = viewModelScope.launch {
            uiState = loadFeaturedPage(source)
        }
    }
}

internal suspend fun loadFeaturedPage(source: Source): FeaturedUiState {
    return withContext(Dispatchers.IO) {
        try {
            val sections: Map<String, List<Source.FeaturedResult>>? = source.getFeaturedPage()
            FeaturedUiState(
                isLoading = false,
                sections = sections,
                selectedSection = sections?.keys?.firstOrNull()
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            FeaturedUiState(isLoading = false, error = error.message ?: error.javaClass.simpleName)
        }
    }

}

data class FeaturedUiState(
    val isLoading: Boolean = true,
    val sections: Map<String, List<Source.FeaturedResult>>? = null,
    val selectedSection: String? = null,
    val error: String? = null
) {
    val selectedItems: List<Source.FeaturedResult>
        get() = sections?.get(selectedSection).orEmpty()
}
