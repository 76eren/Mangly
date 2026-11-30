package com.eren76.mangly.composables.screens.history

import android.widget.Toast
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eren76.mangly.composables.shared.dropdowns.DeleteDropdownMenu
import com.eren76.mangly.rooms.entities.HistoryEntity
import com.eren76.mangly.viewmodels.HistoryViewModel
import com.eren76.manglyextension.plugins.ExtensionMetadata
import com.eren76.manglyextension.plugins.LoadedSource

@Composable
internal fun HistoryRow(
    historyEntity: HistoryEntity,
    lastReadAt: Long,
    extensionMetadata: ExtensionMetadata?,
    loadedSource: LoadedSource?,
    historyViewModel: HistoryViewModel,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var isDeleteDropdownMenuExpanded by remember(historyEntity.id) { mutableStateOf(false) }

    val canOpenCard = extensionMetadata?.canSourceBeLoaded == true
    val isSourceDisabled = extensionMetadata?.canSourceBeLoaded == false

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .combinedClickable(
                onClickLabel = if (canOpenCard) null else "Show delete options",
                onClick = { if (canOpenCard) onClick() else isDeleteDropdownMenuExpanded = true },
                onLongClick = { isDeleteDropdownMenuExpanded = true }
            ),
        elevation = CardDefaults.cardElevation(4.dp),
        colors = if (isSourceDisabled) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HistoryCoverImage(
                    historyEntity = historyEntity,
                    source = loadedSource,
                    historyViewModel = historyViewModel,
                    modifier = Modifier
                        .width(110.dp)
                        .height(110.dp)
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = historyEntity.mangaName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Last read: " + formatLastRead(lastReadAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isSourceDisabled) {
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Warning, contentDescription = null,
                                tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                            Text("Source unavailable", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }

            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                DeleteDropdownMenu(
                    expanded = isDeleteDropdownMenuExpanded,
                    onDismissRequest = { isDeleteDropdownMenuExpanded = false },
                    text = "Delete history",
                    onDeleteClick = {
                        isDeleteDropdownMenuExpanded = false
                        historyViewModel.deleteWholeHistoryByHistoryEntity(historyEntity, context)
                        Toast.makeText(context, "History deleted", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

