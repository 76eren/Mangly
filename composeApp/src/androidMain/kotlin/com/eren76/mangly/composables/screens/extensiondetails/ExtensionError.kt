package com.eren76.mangly.composables.screens.extensiondetails

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.eren76.mangly.composables.screens.CardData
import com.eren76.manglyextension.plugins.Source

@Composable
internal fun ExtensionError(cardData: CardData, extensionTargetApiVersion: Int?): Unit {
    val context: Context = LocalContext.current
    var showTechnicalDetails: Boolean by remember(cardData.metadata.extensionId, extensionTargetApiVersion) {
        mutableStateOf(false)
    }

    val (errorTitle: String, errorMessage: String) = when {
        extensionTargetApiVersion == null ->
            "Couldn't load this extension" to
                "This extension doesn't report an API version and couldn't be loaded. " +
                "Try an updated version, or contact its developer."
        extensionTargetApiVersion < Source.API_VERSION ->
            "Update this extension" to
                "This extension was built for an older version of Mangly. " +
                "Install an updated extension to use it."
        extensionTargetApiVersion > Source.API_VERSION ->
            "Check for a Mangly update" to
                "This extension was built for a newer version of Mangly. " +
                "Check for an app update, or ask its developer for a compatible version."
        else ->
            "This extension couldn't start" to
                "The API versions match, but source functions may be incompatible " +
                "or initialization may have failed. Contact the extension developer for a fix."
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Warning, contentDescription = null,
                tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text("Extension unavailable", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error)
        }
        Text(errorTitle, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() })
        Text(errorMessage, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            TextButton(
                onClick = { showTechnicalDetails = !showTechnicalDetails },
                modifier = Modifier.fillMaxWidth().semantics {
                    stateDescription = if (showTechnicalDetails) "Expanded" else "Collapsed"
                },
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Text("Technical details", modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium)
                Icon(
                    if (showTechnicalDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(visible = showTechnicalDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Extension target API", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(extensionTargetApiVersion?.toString() ?: "Not declared",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Mangly API", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Source.API_VERSION.toString(), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(
                        onClick = {
                            val details: String = "${cardData.title} (${cardData.metadata.version})\n" +
                                "$errorTitle\n$errorMessage\n\n" +
                                "Extension target API: ${extensionTargetApiVersion ?: "Not declared"}\n" +
                                "Mangly API: ${Source.API_VERSION}"
                            context.getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("Extension compatibility", details))
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("Copy details") }
                }
            }
        }
    }
}
