package com.eren76.mangly.composables.screens.featured

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eren76.mangly.R
import com.eren76.manglyextension.plugins.Source

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeaturedSectionFilter(
    sections: Map<String, List<Source.FeaturedResult>>,
    selectedSection: String?,
    onSelectedSectionChange: (String) -> Unit
) {
    var showSheet: Boolean by remember { mutableStateOf(false) }

    FilledTonalIconButton(
        onClick = { showSheet = true },
        modifier = Modifier.size(40.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.filter_list_24),
            contentDescription = "Filter by section. Current section: $selectedSection"
        )
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text("Filter by section", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Choose which featured items to show",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(items = sections.keys.toList(), key = { section: String -> section }) { section: String ->
                    ListItem(
                        headlineContent = {
                            Text(section, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier.fillMaxWidth().clickable {
                            showSheet = false
                            onSelectedSectionChange(section)
                        },
                        leadingContent = {
                            RadioButton(selected = section == selectedSection, onClick = null)
                        },
                        trailingContent = {
                            Text(
                                text = sections.getValue(section).size.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = if (section == selectedSection) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        )
                    )
                }
            }
        }
    }
}
