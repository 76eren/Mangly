package com.eren76.mangly.composables.screens.extensiondetails

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eren76.mangly.composables.screens.CardData
import com.eren76.mangly.composables.shared.topbar.TopBarDeleteExtensionFromExtensionDetails
import com.eren76.manglyextension.plugins.LoadedSource

@Composable
fun ExtensionDetails(cardData: CardData, loadedSource: LoadedSource?, extensionTargetApiVersion: Int?): Unit {
    Scaffold(
        topBar = { TopBarDeleteExtensionFromExtensionDetails(cardData.metadata) }
    ) { paddingValues: PaddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            ExtensionHeader(cardData)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (loadedSource == null) {
                ExtensionError(
                    cardData = cardData,
                    extensionTargetApiVersion = extensionTargetApiVersion
                )
            } else {
                ExtensionSettings(loadedSource)
            }
        }
    }
}

@Composable
private fun ExtensionHeader(cardData: CardData): Unit {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = cardData.imagePainter,
            contentDescription = null,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = cardData.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Version ${cardData.metadata.version}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
